package org.scholarstride.scholarsprout.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import org.scholarstride.scholarsprout.content.generator.AiAyWordGenerator;
import org.scholarstride.scholarsprout.content.generator.GenRequest;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem;
import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry;
import org.scholarstride.scholarsprout.content.generator.ItemGenerator;
import org.scholarstride.scholarsprout.practice.PracticeItem.Choice;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Picks the item for a session slot and rebuilds an item from its {@link ItemRef}.
 * M3 minimal selection (docs#13): the skill's static practice items of the active pack first (once each), then
 * generated items whose difficulty steps up every 3 slots. Adaptive difficulty is docs#14.
 * Static items are served only for types the grader handles; the active packs hold MCQ only.
 */
@Component
class PracticeItems {

    private static final String ACTIVE_STATIC = """
        SELECT i.id, i.version, i.difficulty
        FROM content.item i
        JOIN content.pack_item p ON p.item_id = i.id AND p.item_version = i.version
        JOIN content.content_pack c ON c.id = p.pack_id AND c.active
        WHERE i.skill_code = ? AND i.type = 'MCQ' AND i.body -> 'pools' @> '["PRACTICE"]'::jsonb
        ORDER BY i.id, i.version
        """;

    /** Generators whose items are about hearing a word (dictation, spoken spelling prompts). */
    static final Set<String> SPOKEN_WORD_GENERATORS = Set.of(AiAyWordGenerator.ID);

    private record StaticRow(UUID id, int version, int difficulty) {
    }

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final GeneratorRegistry generators;

    PracticeItems(JdbcClient jdbc, JsonMapper json, GeneratorRegistry generators) {
        this.jdbc = jdbc;
        this.json = json;
        this.generators = generators;
    }

    boolean playable(String skill) {
        return generators.forSkill(skill).isPresent() || !staticItems(skill).isEmpty();
    }

    /** The item for a new slot, or empty when the skill has nothing more to serve. */
    Optional<ItemRef> refFor(String childSub, UUID sessionId, String skill, int slot) {
        long seed = seed(childSub, sessionId, slot);
        List<StaticRow> statics = staticItems(skill);
        if (slot < statics.size()) {
            StaticRow row = statics.get(slot);
            return Optional.of(ItemRef.ofStatic(row.id(), row.version(), seed, row.difficulty()));
        }
        int difficulty = Math.min(5, 1 + (slot - statics.size()) / 3);
        return generators.forSkill(skill)
            .map(g -> ItemRef.ofGenerated(g.id(), g.version(), seed, pinnedParams(g, seed, skill, difficulty), difficulty));
    }

    /**
     * Word generators draw their word from the active pack's word list, which an import replaces. Pinning the word
     * in params keeps the item rebuilt for grading the same as the one served.
     */
    private static Map<String, String> pinnedParams(ItemGenerator g, long seed, String skill, int difficulty) {
        if (!AiAyWordGenerator.ID.equals(g.id())) {
            return Map.of();
        }
        GeneratedItem item = g.generate(new GenRequest(seed, skill, difficulty));
        String word = switch (item.body()) {
            case GeneratedItem.Dictation d -> d.word();
            case GeneratedItem.Mcq m -> m.options().stream().filter(GeneratedItem.Option::correct).findFirst()
                .orElseThrow().text();
            case GeneratedItem.NumberAnswer n -> throw new IllegalStateException("word generator made a number item");
        };
        return Map.of("word", word);
    }

    PracticeItem build(ItemRef ref, String skill) {
        return ref.isStatic() ? buildStatic(ref) : buildGenerated(ref, skill);
    }

    private List<StaticRow> staticItems(String skill) {
        return jdbc.sql(ACTIVE_STATIC).param(skill).query(StaticRow.class).list();
    }

    private PracticeItem buildGenerated(ItemRef ref, String skill) {
        ItemGenerator generator = generators.forSkill(skill)
            .filter(g -> g.id().equals(ref.generator()) && g.version() == ref.generatorVersion())
            .orElseThrow(() -> new IllegalStateException("generator " + ref.generator() + " v"
                + ref.generatorVersion() + " is not available for " + skill));
        GeneratedItem item = generator.generate(new GenRequest(ref.seed(), skill, ref.difficulty(), ref.params()));
        // The one exception to "answers never reach the device" (DECISIONS, M3 practice): only items where hearing
        // the word is the task carry the text the browser speaks. Until server-made audio exists.
        String speak = SPOKEN_WORD_GENERATORS.contains(generator.id()) && item.stemAudio() != null
            && item.stemAudio().startsWith("tts:") ? item.stemAudio().substring(4) : null;
        List<Choice> choices = List.of();
        String number = null;
        String word = null;
        Map<String, String> tags = Map.of();
        switch (item.body()) {
            case GeneratedItem.Mcq mcq -> {
                List<Choice> list = new ArrayList<>();
                for (int i = 0; i < mcq.options().size(); i++) {
                    GeneratedItem.Option o = mcq.options().get(i);
                    list.add(new Choice(Integer.toString(i), o.text(), o.correct(), o.errorTag()));
                }
                choices = List.copyOf(list);
            }
            case GeneratedItem.NumberAnswer n -> {
                number = Integer.toString(n.answer());
                tags = n.errorTags();
            }
            case GeneratedItem.Dictation d -> {
                word = d.word();
                tags = d.errorTags();
            }
        }
        return new PracticeItem(ref, item.type(), skill, item.difficulty(), item.stem(), null, speak, choices,
            number, word, false, tags, item.hint(), item.explanation());
    }

    private PracticeItem buildStatic(ItemRef ref) {
        Map<String, Object> row = jdbc.sql("SELECT skill_code, type, difficulty, body FROM content.item WHERE id = ? AND version = ?")
            .params(ref.id(), ref.version()).query().listOfRows().stream().findFirst()
            .orElseThrow(() -> new IllegalStateException("static item " + ref.id() + " v" + ref.version() + " is gone"));
        String type = (String) row.get("type");
        if (!"MCQ".equals(type)) {
            throw new IllegalStateException("static " + type + " items are not served yet");
        }
        JsonNode item = json.readTree(String.valueOf(row.get("body")));
        JsonNode stem = item.path("stem");
        PracticeApi.MediaRef media = null;
        if (stem.path("media").isObject()) {
            String sha = stem.path("media").path("sha256").asString("");
            media = jdbc.sql("SELECT alt_text, mime FROM content.media WHERE sha256 = ?").param(sha)
                .query((rs, n) -> new PracticeApi.MediaRef("/api/v1/media/" + sha, rs.getString("alt_text"),
                    rs.getString("mime")))
                .optional().orElse(null);
        }
        JsonNode body = item.path("body");
        List<Choice> choices = new ArrayList<>();
        JsonNode options = body.path("options");
        for (int i = 0; i < options.size(); i++) {
            JsonNode o = options.get(i);
            String tag = o.path("errorTag").isString() ? o.path("errorTag").asString() : null;
            choices.add(new Choice(Integer.toString(i), o.path("text").asString(""), o.path("correct").asBoolean(false),
                tag));
        }
        if (body.path("shuffle").asBoolean(false)) {
            shuffle(choices, new SplittableRandom(ref.seed()));
        }
        return new PracticeItem(ref, type, (String) row.get("skill_code"), ((Number) row.get("difficulty")).intValue(),
            stem.path("text").asString(""), media, null, List.copyOf(choices), null, null,
            body.path("caseSensitive").asBoolean(false), Map.of(), item.path("hint").asString(""),
            item.path("explanation").asString(""));
    }

    /** Design doc seed scheme: hash(child, session, slot), so sessions replay and children differ. */
    static long seed(String childSub, UUID sessionId, int slot) {
        long h = sessionId.getMostSignificantBits() * 0x9E3779B97F4A7C15L ^ sessionId.getLeastSignificantBits();
        h ^= childSub.hashCode() * 0xC2B2AE3D27D4EB4FL;
        h += slot * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static <T> void shuffle(List<T> list, SplittableRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            T t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }
}
