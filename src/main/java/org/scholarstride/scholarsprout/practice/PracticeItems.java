package org.scholarstride.scholarsprout.practice;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Function;

import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog;
import org.scholarstride.scholarsprout.content.generator.AiAyWordGenerator;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator;
import org.scholarstride.scholarsprout.content.generator.VowelTeamWordGenerator;
import org.scholarstride.scholarsprout.content.generator.GenRequest;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem;
import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry;
import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry.AdvancedKind;
import org.scholarstride.scholarsprout.content.generator.ItemGenerator;
import org.scholarstride.scholarsprout.practice.PracticeItem.Choice;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Picks the item for a session slot and rebuilds an item from its {@link ItemRef}.
 * Items follow the child's working level for the skill ({@link SkillLevels}, docs#14); a static item is served at
 * most once per session.
 * Static items are served only for types the grader handles; the active packs hold MCQ only.
 */
@Component
public class PracticeItems {

    private static final String ACTIVE_STATIC = """
        SELECT i.id, i.version, i.difficulty
        FROM content.item i
        JOIN content.pack_item p ON p.item_id = i.id AND p.item_version = i.version
        JOIN content.content_pack c ON c.id = p.pack_id AND c.active
        WHERE i.skill_code = ? AND i.type = 'MCQ' AND i.body -> 'pools' @> '["PRACTICE"]'::jsonb
        ORDER BY i.id, i.version
        """;

    /** Skills with at least one item {@link #ACTIVE_STATIC} would serve. */
    private static final String ACTIVE_STATIC_SKILLS = """
        SELECT DISTINCT i.skill_code
        FROM content.item i
        JOIN content.pack_item p ON p.item_id = i.id AND p.item_version = i.version
        JOIN content.content_pack c ON c.id = p.pack_id AND c.active
        WHERE i.type = 'MCQ' AND i.body -> 'pools' @> '["PRACTICE"]'::jsonb
        """;

    /** Generators whose items are about hearing a word (dictation, spoken spelling prompts). */
    static final Set<String> SPOKEN_WORD_GENERATORS = Set.of(AiAyWordGenerator.ID, VowelTeamWordGenerator.ID);

    /** The generator param that names the chapters an item stays inside. */
    private static final String CHAPTERS = ItemGenerator.CHAPTERS;

    /** A written question a lesson asks by its id: its newest version in the active pack, in PRACTICE or not. */
    private static final String ACTIVE_BY_ID = """
        SELECT i.version
        FROM content.item i
        JOIN content.pack_item p ON p.item_id = i.id AND p.item_version = i.version
        JOIN content.content_pack c ON c.id = p.pack_id AND c.active
        WHERE i.id = ? AND i.skill_code = ? AND i.type = 'MCQ'
        ORDER BY i.version DESC LIMIT 1
        """;

    /** How often, and when last, the child answered each written question of a skill, in any kind of session. */
    private static final String ASKED = """
        SELECT item_id, count(*) AS times, max(answered_at) AS last
        FROM learner.attempt
        WHERE child_sub = ? AND item_kind = 'STATIC' AND skill_code = ?
        GROUP BY item_id
        """;

    private record StaticRow(UUID id, int version, int difficulty) {
    }

    private record Asked(UUID itemId, long times, OffsetDateTime last) {
        static final Asked NEVER = new Asked(null, 0, OffsetDateTime.MIN);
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

    /** The playable skills among {@code skills}, in the same order; one query for all of them. */
    public List<String> playableAmong(List<String> skills) {
        Set<String> withStatic = Set.copyOf(jdbc.sql(ACTIVE_STATIC_SKILLS).query(String.class).list());
        return skills.stream().filter(s -> withStatic.contains(s) || generators.forSkill(s).isPresent()).toList();
    }

    /**
     * How many items one session can serve of a skill: unbounded (empty) with a generator, otherwise the active
     * pack's servable static items, each served at most once per session.
     */
    Optional<Integer> sessionCapacity(String skill) {
        return generators.forSkill(skill).isPresent() ? Optional.empty() : Optional.of(staticItems(skill).size());
    }

    /** {@code count} items, or fewer when the skills hold fewer than that in one session (static items only). */
    int capped(int count, Set<String> skills) {
        int capacity = 0;
        for (String skill : skills) {
            Optional<Integer> c = sessionCapacity(skill);
            if (c.isEmpty()) {
                return count;
            }
            capacity += c.get();
        }
        return Math.min(count, capacity);
    }

    /** The written question {@code id} of a skill (docs#184), or empty when the active pack does not hold it. */
    Optional<SlotPlan.Written> written(UUID id, String skill) {
        return jdbc.sql(ACTIVE_BY_ID).params(id, skill).query(Integer.class).optional()
            .map(version -> new SlotPlan.Written(id, version));
    }

    /** The planned written question, at its own difficulty; items are never deleted, so a later pack does not matter. */
    ItemRef refForWritten(String childSub, UUID sessionId, int slot, SlotPlan.Written question) {
        int difficulty = jdbc.sql("SELECT difficulty FROM content.item WHERE id = ? AND version = ?")
            .params(question.id(), question.version()).query(Integer.class).single();
        return ItemRef.ofStatic(question.id(), question.version(), seed(childSub, sessionId, slot), difficulty);
    }

    /**
     * The item for a new slot at the child's working level (docs#14), or empty when the skill has nothing more to
     * serve. An unserved static item at the level comes first, then a generated item at the level. A skill without
     * a generator falls back to the unserved static item nearest the level.
     * A static item the child has answered before waits until the others of the skill have been asked as often
     * (docs#213); a new version of an item counts as the same question.
     *
     * @param servedStatic static items this session has already served, as "id/version"
     */
    Optional<ItemRef> refFor(String childSub, UUID sessionId, String skill, int slot, int level,
                             Set<String> servedStatic) {
        return refFor(childSub, sessionId, skill, slot, level, servedStatic, List.of());
    }

    /**
     * As above, inside the scope of {@code chapters} (docs#102): the chosen chapters that map the skill, or none for
     * the whole skill. Where they limit the skill only its generator is used, because a static item does not say
     * which chapter it belongs to.
     */
    Optional<ItemRef> refFor(String childSub, UUID sessionId, String skill, int slot, int level,
                             Set<String> servedStatic, Collection<String> chapters) {
        Optional<ItemGenerator> generator = generators.forSkill(skill);
        Map<String, String> limits = generator.map(g -> limits(g, childSub, skill, chapters)).orElse(Map.of());
        long seed = seed(childSub, sessionId, slot);
        List<StaticRow> unserved = limits.containsKey(CHAPTERS) ? List.of() : staticItems(skill).stream()
            .filter(r -> !servedStatic.contains(r.id() + "/" + r.version())).toList();
        unserved = leastAsked(childSub, skill, unserved);
        Optional<StaticRow> atLevel = unserved.stream().filter(r -> r.difficulty() == level).findFirst();
        if (atLevel.isPresent()) {
            return Optional.of(ItemRef.ofStatic(atLevel.get().id(), atLevel.get().version(), seed, level));
        }
        Optional<ItemRef> generated = generator
            .map(g -> ItemRef.ofGenerated(g.id(), g.version(), seed,
                merge(pinnedParams(g, seed, skill, level), limits), level));
        if (generated.isPresent()) {
            return generated;
        }
        return unserved.stream().min(Comparator.comparingInt(r -> Math.abs(r.difficulty() - level)))
            .map(r -> ItemRef.ofStatic(r.id(), r.version(), seed, r.difficulty()));
    }

    /** The items the child has answered the fewest times, the one answered longest ago first. */
    private List<StaticRow> leastAsked(String childSub, String skill, List<StaticRow> rows) {
        if (rows.size() < 2) {
            return rows;
        }
        Map<UUID, Asked> asked = new HashMap<>();
        jdbc.sql(ASKED).params(childSub, skill).query(Asked.class).list().forEach(a -> asked.put(a.itemId(), a));
        Function<StaticRow, Asked> of = r -> asked.getOrDefault(r.id(), Asked.NEVER);
        long fewest = rows.stream().mapToLong(r -> of.apply(r).times()).min().orElseThrow();
        return rows.stream().filter(r -> of.apply(r).times() == fewest)
            .sorted(Comparator.comparing(r -> of.apply(r).last())).toList();
    }

    /**
     * A generated item on one atom (a fact such as 7x8, or a word) for a Power-up (docs#37), or empty when the skill
     * has no generator or the generator does not make that atom; the caller then serves an ordinary item.
     */
    Optional<ItemRef> refForAtom(String childSub, UUID sessionId, String skill, int slot, int level, String atom) {
        return refForAtom(childSub, sessionId, skill, slot, level, atom, List.of());
    }

    /** As above, inside the scope of {@code chapters}; also empty when the atom is outside it. */
    Optional<ItemRef> refForAtom(String childSub, UUID sessionId, String skill, int slot, int level, String atom,
                                 Collection<String> chapters) {
        long seed = seed(childSub, sessionId, slot);
        return generators.forSkill(skill).flatMap(g -> {
            try {
                Map<String, String> params = merge(atomParams(g, seed, skill, level, atom),
                    limits(g, childSub, skill, chapters));
                ItemRef ref = ItemRef.ofGenerated(g.id(), g.version(), seed, params, level);
                GeneratedItem item = g.generate(new GenRequest(seed, skill, level, params));
                return atom.equals(item.atom()) ? Optional.of(ref) : Optional.empty();
            } catch (IllegalArgumentException | IllegalStateException e) {
                return Optional.empty();
            }
        });
    }

    /** The kinds of advanced question (docs#131) a chapter has on the skills it maps; none for most chapters. */
    public List<AdvancedKind> advancedKinds(ChapterCatalog.MappedChapter chapter) {
        return generators.advancedKinds(chapter.chapter().code(),
            chapter.skills().stream().map(ChapterCatalog.MappedSkill::code).toList());
    }

    /** An advanced item of one kind, always at the top difficulty; empty when the chapter no longer has the kind. */
    Optional<ItemRef> refForAdvanced(String childSub, UUID sessionId, int slot, String chapterCode, AdvancedKind kind) {
        return generators.advanced(chapterCode)
            .filter(g -> generators.advancedKinds(chapterCode, List.of(kind.skill())).contains(kind))
            .map(g -> ItemRef.ofGenerated(g.id(), g.version(), seed(childSub, sessionId, slot),
                Map.of("atom", kind.atom()), SkillLevels.MAX));
    }

    /** Whether a fact is in the scope of {@code chapters}, so an exam quest may plan it (docs#102). */
    boolean inScope(String skill, String atom, Collection<String> chapters) {
        return generators.forSkill(skill).map(g -> g.inScope(skill, atom, chapters)).orElse(true);
    }

    /** Whether an item already served is sure to be inside the scope of {@code chapters} (docs#102). */
    boolean inScope(String childSub, ItemRef ref, String skill, Collection<String> chapters) {
        if (chapters.isEmpty()) {
            return true;
        }
        String allowed = generators.forSkill(skill).map(g -> limits(g, childSub, skill, chapters).get(CHAPTERS))
            .orElse(null);
        String served = ref.params().get(CHAPTERS);
        return allowed == null || served != null
            && Set.of(allowed.split(",")).containsAll(List.of(served.split(",")));
    }

    /**
     * What limits an item of a skill, stored with it so grading rebuilds the same one: the child's grade where the
     * limits differ by grade (docs#60), and the chosen chapters where they differ by chapter (docs#102). Nothing for
     * other skills, and nothing (no extra query) when the generator has one set of limits.
     */
    private Map<String, String> limits(ItemGenerator g, String childSub, String skill, Collection<String> chapters) {
        if (!g.usesGrade(skill)) {
            return g.paramsFor(skill, 0, chapters);
        }
        return jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional().map(grade -> g.paramsFor(skill, grade, chapters)).orElse(Map.of());
    }

    private static Map<String, String> merge(Map<String, String> a, Map<String, String> b) {
        if (b.isEmpty()) {
            return a;
        }
        Map<String, String> all = new HashMap<>(a);
        all.putAll(b);
        return Map.copyOf(all);
    }

    private static Map<String, String> atomParams(ItemGenerator g, long seed, String skill, int level, String atom) {
        if (g instanceof SpellingGenerator s) {
            return s.pinned(new GenRequest(seed, skill, level, Map.of("atom", atom)));
        }
        return Map.of(SPOKEN_WORD_GENERATORS.contains(g.id()) ? "word" : "atom", atom);
    }

    /**
     * Word generators draw their word from the active pack's word list, which an import replaces. Pinning the word
     * in params keeps the item rebuilt for grading the same as the one served.
     */
    private static Map<String, String> pinnedParams(ItemGenerator g, long seed, String skill, int difficulty) {
        if (g instanceof SpellingGenerator s) {
            return s.pinned(new GenRequest(seed, skill, difficulty));
        }
        if (!SPOKEN_WORD_GENERATORS.contains(g.id())) {
            return Map.of();
        }
        GeneratedItem item = g.generate(new GenRequest(seed, skill, difficulty));
        String word = switch (item.body()) {
            case GeneratedItem.Dictation d -> d.word();
            case GeneratedItem.FillBlank f -> f.word();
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
        ItemGenerator generator = generators.made(ref.generator(), skill)
            .filter(g -> g.version() == ref.generatorVersion())
            .orElseThrow(() -> new IllegalStateException("generator " + ref.generator() + " v"
                + ref.generatorVersion() + " is not available for " + skill));
        GeneratedItem item = generator.generate(new GenRequest(ref.seed(), skill, ref.difficulty(), ref.params()));
        // The one exception to "answers never reach the device" (DECISIONS, M3 practice): only items where hearing
        // the word is the task carry the text the browser speaks. Until server-made audio exists. (A sentence with
        // a gap is read with "blank" for its gap, so it gives nothing away.)
        String speak = (SPOKEN_WORD_GENERATORS.contains(generator.id()) || generator instanceof SpellingGenerator) && item.stemAudio() != null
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
            case GeneratedItem.FillBlank f -> {
                word = f.word();
                tags = f.errorTags();
            }
        }
        return new PracticeItem(ref, item.type(), skill, item.difficulty(), item.stem(), null, speak, choices,
            number, word, false, tags, item.hint(), item.explanation(), item.atom(), item.diagram());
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
        JsonNode body = item.path("body");
        List<Choice> choices = new ArrayList<>();
        JsonNode options = body.path("options");
        for (int i = 0; i < options.size(); i++) {
            JsonNode o = options.get(i);
            String tag = o.path("errorTag").isString() ? o.path("errorTag").asString() : null;
            choices.add(new Choice(Integer.toString(i), o.path("text").asString(""), o.path("correct").asBoolean(false),
                tag, media(o.path("media"))));
        }
        if (body.path("shuffle").asBoolean(false)) {
            shuffle(choices, new SplittableRandom(ref.seed()));
        }
        return new PracticeItem(ref, type, (String) row.get("skill_code"), ((Number) row.get("difficulty")).intValue(),
            stem.path("text").asString(""), media(stem.path("media")), null, List.copyOf(choices), null, null,
            body.path("caseSensitive").asBoolean(false), Map.of(), item.path("hint").asString(""),
            item.path("explanation").asString(""), item.path("atom").isString() ? item.path("atom").asString() : null,
            null, body.path("readOptions").asBoolean(true), evidence(item.path("evidence")));
    }

    private static PracticeApi.PassageEvidence evidence(JsonNode e) {
        return !e.isObject() ? null : new PracticeApi.PassageEvidence(e.path("page").asInt(),
            e.path("sentences").valueStream().map(JsonNode::asInt).toList());
    }

    /** The picture an item names, or null when it names none. */
    private PracticeApi.MediaRef media(JsonNode ref) {
        if (!ref.isObject()) {
            return null;
        }
        String sha = ref.path("sha256").asString("");
        return jdbc.sql("SELECT alt_text, mime FROM content.media WHERE sha256 = ?").param(sha)
            .query((rs, n) -> new PracticeApi.MediaRef("/api/v1/media/" + sha, rs.getString("alt_text"),
                rs.getString("mime")))
            .optional().orElse(null);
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
