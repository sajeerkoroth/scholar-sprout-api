package org.scholarstride.scholarsprout.content.pack;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Chapter;
import org.scholarstride.scholarsprout.content.pack.PackFormat.ChapterSkill;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Content;
import org.scholarstride.scholarsprout.content.pack.PackFormat.ErrorTag;
import org.scholarstride.scholarsprout.content.pack.PackFormat.ItemHead;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Manifest;
import org.scholarstride.scholarsprout.content.pack.PackFormat.MediaData;
import org.scholarstride.scholarsprout.content.pack.PackFormat.MediaEntry;
import org.scholarstride.scholarsprout.content.pack.PackFormat.MediaManifest;
import org.scholarstride.scholarsprout.content.pack.PackFormat.MediaPin;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Mission;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Passage;
import org.scholarstride.scholarsprout.content.pack.PackFormat.PassagePart;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Prerequisite;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Skill;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Wordlist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Imports a released content pack into the {@code content} schema.
 * <ol>
 *   <li>Fetch manifest.json and content.json for the tag.</li>
 *   <li>Check format, tag and the sha256 of content.json before touching the database.</li>
 *   <li>If the pack pins a media release, fetch it and check the sha256 of its manifest, of media.json and of every
 *       file, and that every image of an item, mission or passage is in it.</li>
 *   <li>Write everything in one transaction and make the pack the only active one.</li>
 * </ol>
 * The same tag with the same checksum is a no-op once active and its chapters, missions and passages are stored; with a different checksum it is refused.
 * Skill, chapter, mission and passage codes are never deleted (they are permanent); word lists are replaced; item versions are kept.
 */
@Service
public class ContentPackImporter {

    private static final Logger log = LoggerFactory.getLogger(ContentPackImporter.class);
    static final Pattern TAG = Pattern.compile("^content-v\\d+\\.\\d+\\.\\d+$");
    static final Pattern MEDIA_TAG = Pattern.compile("^media-v\\d+\\.\\d+\\.\\d+$");
    static final Set<String> MIME = Set.of("image/svg+xml", "image/webp", "image/png");

    /** One verified image, ready to store. */
    record Blob(MediaEntry entry, byte[] data) {
    }

    private final PackSource source;
    private final MediaPackSource mediaSource;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    ContentPackImporter(PackSource source, MediaPackSource mediaSource, JdbcClient jdbc, TransactionTemplate tx, JsonMapper json,
                        ApplicationEventPublisher events) {
        this.source = source;
        this.mediaSource = mediaSource;
        this.jdbc = jdbc;
        this.tx = tx;
        this.json = json;
        this.events = events;
    }

    public ImportResult importPack(String tag) {
        if (tag == null || !TAG.matcher(tag).matches()) {
            throw ContentPackException.notFound(String.valueOf(tag));
        }
        PackFiles files = source.fetch(tag).orElseThrow(() -> ContentPackException.notFound(tag));
        Manifest manifest = read(tag, files.manifest(), Manifest.class);
        if (manifest.format() != PackFormat.FORMAT) {
            throw ContentPackException.corrupt(tag, "unknown pack format " + manifest.format());
        }
        if (!tag.equals(manifest.tag())) {
            throw ContentPackException.corrupt(tag, "manifest is for " + manifest.tag());
        }
        String sha = sha256(files.content());
        if (!sha.equals(manifest.contentSha256())) {
            throw ContentPackException.corrupt(tag, "content.json checksum does not match the manifest");
        }
        Content content = read(tag, files.content(), Content.class);
        if (content.format() != PackFormat.FORMAT || !manifest.version().equals(content.version())) {
            throw ContentPackException.corrupt(tag, "content.json version does not match the manifest");
        }

        checkChapters(tag, content);
        checkMissions(tag, content);
        checkPassages(tag, content);
        List<Blob> media = media(tag, manifest.media(), content);

        ImportResult result = tx.execute(status -> write(tag, manifest, content, sha, media));
        if (!result.alreadyImported()) {
            log.info("Imported content pack {} ({} skills, {} items, {} word lists, {} chapters, {} missions, {} passages)", tag,
                result.counts().skills(), result.counts().items(), result.counts().wordlists(),
                result.counts().chapters(), result.counts().missions(), result.counts().passages());
            events.publishEvent(new ContentPackImported(tag));
        }
        return result;
    }

    /** The content repo checks its cards in full; this only refuses what the chapter tables could not hold. */
    private static void checkChapters(String tag, Content content) {
        Set<String> known = content.skills().stream().map(Skill::code).collect(Collectors.toSet());
        for (Chapter c : content.chapters()) {
            if (Stream.of(c.code(), c.book(), c.title(), c.edition(), c.outcomes(), c.offlineActivities(), c.skills())
                    .anyMatch(Objects::isNull) || c.skills().isEmpty()
                    || c.source() == null && c.publisher().equals("NCERT")
                    || c.skills().stream().anyMatch(s -> s.outcomes() == null)) {
                throw ContentPackException.corrupt(tag, "chapter " + c.code() + " is incomplete");
            }
            List<String> codes = c.skills().stream().map(ChapterSkill::code).toList();
            if (!known.containsAll(codes) || Set.copyOf(codes).size() != codes.size()) {
                throw ContentPackException.corrupt(tag, "chapter " + c.code() + " maps a missing or repeated skill");
            }
            if (!codes.stream().allMatch(code -> code.matches("[MES]\\..+"))) {
                throw ContentPackException.corrupt(tag, "chapter " + c.code() + " maps a skill of an unknown subject");
            }
            if (codes.stream().map(SkillCatalog::subject).distinct().count() != 1) {
                throw ContentPackException.corrupt(tag, "chapter " + c.code() + " maps skills of more than one subject");
            }
        }
    }

    /**
     * As {@link #checkChapters}; each question must be on a skill the mission's chapter teaches or, for a topic lesson
     * (docs#181), on its skill or a prerequisite of it. A written question (docs#184) must be in the pack, on that skill.
     */
    private static void checkMissions(String tag, Content content) {
        Map<String, Set<String>> taught = content.chapters().stream().collect(Collectors.toMap(Chapter::code,
            c -> c.skills().stream().map(ChapterSkill::code).collect(Collectors.toSet()), (a, b) -> a));
        Map<String, Skill> known = content.skills().stream()
            .collect(Collectors.toMap(Skill::code, Function.identity(), (a, b) -> a));
        Set<String> questions = content.items().stream().filter(i -> "MCQ".equals(i.path("type").asString("")))
            .map(i -> i.path("id").asString("") + " " + i.path("skill").asString("")).collect(Collectors.toSet());
        for (Mission m : content.missions()) {
            if (Stream.of(m.code(), m.title(), m.check(), m.steps()).anyMatch(Objects::isNull)
                    || m.check().isEmpty() || !m.steps().isArray() || m.steps().isEmpty()) {
                throw ContentPackException.corrupt(tag, "mission " + m.code() + " is incomplete");
            }
            if (m.chapter() == null ? m.skill() == null || m.grade() == null : m.skill() != null || m.grade() != null) {
                throw ContentPackException.corrupt(tag, "mission " + m.code()
                    + " must have a chapter, or a skill and a grade");
            }
            Set<String> skills = m.chapter() != null ? taught.getOrDefault(m.chapter(), Set.of())
                : topic(tag, m, known.get(m.skill()));
            if (!m.check().stream().allMatch(c -> c.skill() != null && skills.contains(c.skill())
                    && (c.item() == null ? c.atom() != null && c.atom().matches("[a-z0-9+-]+")
                        : c.atom() == null && questions.contains(c.item() + " " + c.skill())))) {
                throw ContentPackException.corrupt(tag, "mission " + m.code() + " checks something its chapter or topic does not teach, or a question the pack does not have");
            }
        }
    }

    /**
     * As {@link #checkMissions}, for reading stories (docs#179): every page has a picture and sentences, and every
     * question is in the pack, on its skill, in no practice pool (it makes no sense without the story) and proved by
     * sentences that are there.
     */
    private static void checkPassages(String tag, Content content) {
        Map<String, JsonNode> questions = content.items().stream().filter(i -> "MCQ".equals(i.path("type").asString("")))
            .collect(Collectors.toMap(i -> i.path("id").asString("") + " " + i.path("skill").asString(""),
                Function.identity(), (a, b) -> a.path("version").asInt() > b.path("version").asInt() ? a : b));
        for (Passage p : content.passages()) {
            if (Stream.of(p.code(), p.title(), p.level(), p.cover(), p.parts(), p.words(), p.credit()).anyMatch(Objects::isNull)
                    || !p.level().matches("R[1-4]") || !isImage(p.cover()) || p.parts().isEmpty()
                    || Stream.of(p.credit().text(), p.credit().licence(), p.credit().sourceUrl()).anyMatch(Objects::isNull)
                    || p.parts().stream().anyMatch(t -> !complete(t))) {
                throw ContentPackException.corrupt(tag, "passage " + p.code() + " is incomplete");
            }
            for (PassagePart part : p.parts()) {
                if (!part.questions().stream().allMatch(q -> proved(part, questions.get(q.item() + " " + q.skill())))) {
                    throw ContentPackException.corrupt(tag, "passage " + p.code() + " asks a question the pack does not"
                        + " have, one that is also in practice, or one that no sentence proves");
                }
            }
        }
    }

    private static boolean complete(PassagePart part) {
        return part.pages() != null && part.questions() != null && !part.questions().isEmpty()
            && part.pages().isArray() && !part.pages().isEmpty()
            && part.pages().valueStream().allMatch(page -> isImage(page.path("picture")) && sentences(page) > 0);
    }

    private static long sentences(JsonNode page) {
        return page.path("text").valueStream().flatMap(JsonNode::valueStream).filter(JsonNode::isString).count();
    }

    private static boolean proved(PassagePart part, JsonNode question) {
        if (question == null || !question.path("pools").isMissingNode()) {
            return false;
        }
        int page = question.path("evidence").path("page").asInt(0);
        JsonNode proof = question.path("evidence").path("sentences");
        return page >= 1 && page <= part.pages().size() && proof.isArray() && !proof.isEmpty()
            && proof.valueStream().allMatch(s -> s.asInt(0) >= 1 && s.asInt(0) <= sentences(part.pages().get(page - 1)));
    }

    /** The skills a topic lesson may ask: its own and the prerequisites. */
    private static Set<String> topic(String tag, Mission m, Skill skill) {
        if (skill == null || !skill.code().matches("[MES]\\..+") || m.grade() < skill.grade()
                || m.grade() > (skill.gradeTo() == null ? skill.grade() : skill.gradeTo())) {
            throw ContentPackException.corrupt(tag, "mission " + m.code() + " has an unknown skill or a grade outside it");
        }
        return Stream.concat(Stream.of(skill.code()), skill.prerequisites().stream().map(Prerequisite::code))
            .collect(Collectors.toSet());
    }

    /** Fetches and verifies the pinned media release; empty when the pack pins none and no item or mission needs an image. */
    private List<Blob> media(String tag, MediaPin pin, Content content) {
        List<JsonNode> refs = Stream.concat(
            content.items().stream().flatMap(ContentPackImporter::itemMedia),
            Stream.concat(content.missions().stream().flatMap(m -> images(m.steps())),
                content.passages().stream().flatMap(p -> Stream.concat(images(p.cover()),
                    p.parts().stream().flatMap(t -> images(t.pages())))))).toList();
        if (pin == null) {
            if (!refs.isEmpty()) {
                throw ContentPackException.corrupt(tag, "items, missions or passages show images but the pack pins no media release");
            }
            return List.of();
        }
        if (pin.tag() == null || !MEDIA_TAG.matcher(pin.tag()).matches()) {
            throw ContentPackException.corrupt(tag, "bad media tag " + pin.tag());
        }
        PackFiles files = mediaSource.fetch(pin.tag())
            .orElseThrow(() -> ContentPackException.corrupt(tag, "media release " + pin.tag()
                + " not found, or the server's GitHub token cannot read the media repo"));
        if (!sha256(files.manifest()).equals(pin.manifestSha256())) {
            throw ContentPackException.corrupt(tag, "media manifest of " + pin.tag() + " is not the one the pack pins");
        }
        MediaManifest manifest = read(tag, files.manifest(), MediaManifest.class);
        if (manifest.format() != PackFormat.FORMAT || !pin.tag().equals(manifest.tag()) || manifest.media() == null) {
            throw ContentPackException.corrupt(tag, "media manifest of " + pin.tag() + " is malformed");
        }
        if (!sha256(files.content()).equals(manifest.dataSha256())) {
            throw ContentPackException.corrupt(tag, "media.json checksum does not match its manifest");
        }
        MediaData data = read(tag, files.content(), MediaData.class);
        List<Blob> blobs = new ArrayList<>();
        for (MediaEntry e : manifest.media()) {
            if (!MIME.contains(e.mime())) {
                throw ContentPackException.corrupt(tag, "media " + e.id() + " has unsupported type " + e.mime());
            }
            String base64 = data.files() == null ? null : data.files().get(e.sha256());
            if (base64 == null) {
                throw ContentPackException.corrupt(tag, "media " + e.id() + " is missing from media.json");
            }
            byte[] bytes;
            try {
                bytes = Base64.getDecoder().decode(base64);
            } catch (IllegalArgumentException ex) {
                throw ContentPackException.corrupt(tag, "media " + e.id() + " is not valid base64");
            }
            if (!sha256(bytes).equals(e.sha256()) || bytes.length != e.bytes()) {
                throw ContentPackException.corrupt(tag, "media " + e.id() + " does not match its checksum");
            }
            blobs.add(new Blob(e, bytes));
        }
        Map<String, MediaEntry> byId = manifest.media().stream()
            .collect(Collectors.toMap(MediaEntry::id, Function.identity(), (a, b) -> a));
        for (JsonNode ref : refs) {
            String id = ref.path("id").asString("");
            MediaEntry e = byId.get(id);
            if (e == null || !e.sha256().equals(ref.path("sha256").asString(""))) {
                throw ContentPackException.corrupt(tag, "an item or mission shows image " + id + ", which " + pin.tag()
                    + " does not provide with that checksum");
            }
        }
        return blobs;
    }

    /** The pictures of an item: its question's and its answers' (docs#184). */
    private static Stream<JsonNode> itemMedia(JsonNode item) {
        return Stream.concat(Stream.of(item.path("stem")), item.path("body").path("options").valueStream())
            .map(n -> n.path("media")).filter(JsonNode::isObject);
    }

    /** Every picture of type image in a mission's steps, wherever it stands in a step (docs#182). */
    private static Stream<JsonNode> images(JsonNode node) {
        Stream<JsonNode> below = node.valueStream().flatMap(ContentPackImporter::images);
        return isImage(node) ? Stream.concat(Stream.of(node), below) : below;
    }

    private static boolean isImage(JsonNode node) {
        return node.isObject() && "image".equals(node.path("type").asString(""));
    }

    /** A copy of the steps as the contract serves them: an image has its url and alt text, not its id and checksum. */
    private static JsonNode served(JsonNode steps, Map<String, String> altBySha) {
        JsonNode copy = steps.deepCopy();
        images(copy).toList().forEach(n -> {
            ObjectNode image = (ObjectNode) n;
            String sha = image.path("sha256").asString("");
            image.remove(List.of("id", "sha256"));
            image.put("url", "/api/v1/media/" + sha).put("alt", altBySha.get(sha));
        });
        return copy;
    }

    private ImportResult write(String tag, Manifest manifest, Content content, String sha, List<Blob> media) {
        Optional<Map<String, Object>> existing = jdbc.sql(
                "SELECT id, sha256, active, imported_at FROM content.content_pack WHERE tag = ? FOR UPDATE")
            .param(tag).query().listOfRows().stream().findFirst();
        ImportResult.Counts counts = new ImportResult.Counts(content.skills().size(), content.items().size(),
            content.wordlists().size(), media.size(), content.chapters().size(), content.missions().size(),
            content.passages().size());

        if (existing.isPresent()) {
            Map<String, Object> row = existing.get();
            if (!sha.equals(row.get("sha256"))) {
                throw ContentPackException.conflict(tag);
            }
            // A pack made active by an API from before chapters (docs#62), missions (docs#106) or passages (docs#179) is imported again.
            if (Boolean.TRUE.equals(row.get("active")) && chaptersStored(content) && missionsStored(content)
                    && passagesStored(content)) {
                return new ImportResult(tag, manifest.version(), sha, time(row.get("imported_at")), true,
                    true, counts);
            }
        }

        for (Skill s : content.skills()) {
            jdbc.sql("""
                    INSERT INTO content.skill (code, title, grade, grade_to, retired, replaced_by, search_words)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (code) DO UPDATE SET title = EXCLUDED.title, grade = EXCLUDED.grade,
                      grade_to = EXCLUDED.grade_to, retired = EXCLUDED.retired, replaced_by = EXCLUDED.replaced_by,
                      search_words = EXCLUDED.search_words
                    """)
                .params(s.code(), s.title(), s.grade(), s.gradeTo(), s.isRetired(), s.replacedBy(),
                    s.words().toArray(String[]::new)).update();
        }
        jdbc.sql("DELETE FROM content.skill_prerequisite").update();
        for (Skill s : content.skills()) {
            for (Prerequisite p : s.prerequisites()) {
                jdbc.sql("INSERT INTO content.skill_prerequisite (skill_code, prerequisite_code, strength) VALUES (?, ?, ?)")
                    .params(s.code(), p.code(), p.strength()).update();
            }
        }
        for (ErrorTag t : content.errorTags()) {
            jdbc.sql("""
                    INSERT INTO content.error_tag (tag, meaning) VALUES (?, ?)
                    ON CONFLICT (tag) DO UPDATE SET meaning = EXCLUDED.meaning
                    """).params(t.tag(), t.meaning()).update();
        }

        long packId;
        OffsetDateTime importedAt;
        if (existing.isPresent()) {
            packId = ((Number) existing.get().get("id")).longValue();
            importedAt = time(existing.get().get("imported_at"));
            jdbc.sql("DELETE FROM content.pack_item WHERE pack_id = ?").param(packId).update();
        } else {
            Map<String, Object> row = jdbc.sql("""
                    INSERT INTO content.content_pack (tag, version, sha256, git_commit)
                    VALUES (?, ?, ?, ?) RETURNING id, imported_at
                    """).params(tag, manifest.version(), sha, manifest.commit()).query().singleRow();
            packId = ((Number) row.get("id")).longValue();
            importedAt = time(row.get("imported_at"));
        }

        for (JsonNode item : content.items()) {
            ItemHead head = json.treeToValue(item, ItemHead.class);
            jdbc.sql("""
                    INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                    VALUES (CAST(? AS uuid), ?, ?, ?, ?, CAST(? AS jsonb))
                    ON CONFLICT (id, version) DO NOTHING
                    """)
                .params(head.id(), head.version(), head.skill(), head.type(), head.difficulty(),
                    json.writeValueAsString(item))
                .update();
            jdbc.sql("INSERT INTO content.pack_item (pack_id, item_id, item_version) VALUES (?, CAST(? AS uuid), ?)")
                .params(packId, head.id(), head.version()).update();
        }

        jdbc.sql("DELETE FROM content.wordlist").update();
        for (Map.Entry<String, Wordlist> w : content.wordlists().entrySet()) {
            jdbc.sql("INSERT INTO content.wordlist (name, skill_code, words) VALUES (?, ?, CAST(? AS jsonb))")
                .params(w.getKey(), w.getValue().skill(), json.writeValueAsString(w.getValue().words())).update();
        }

        for (Chapter c : content.chapters()) {
            // Chapter cards carry no subject; checkChapters made sure all their skills share one.
            String subject = SkillCatalog.subject(c.skills().getFirst().code());
            jdbc.sql("""
                    INSERT INTO content.chapter (code, publisher, book, grade, subject, number, title, edition, source_url,
                      outcomes, offline_activities, retired, replaced_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?)
                    ON CONFLICT (code) DO UPDATE SET publisher = EXCLUDED.publisher, book = EXCLUDED.book, grade = EXCLUDED.grade,
                      subject = EXCLUDED.subject, number = EXCLUDED.number, title = EXCLUDED.title,
                      edition = EXCLUDED.edition, source_url = EXCLUDED.source_url, outcomes = EXCLUDED.outcomes,
                      offline_activities = EXCLUDED.offline_activities, retired = EXCLUDED.retired,
                      replaced_by = EXCLUDED.replaced_by
                    """)
                .params(c.code(), c.publisher(), c.book(), c.grade(), subject, c.chapter(), c.title(), c.edition(), c.source(),
                    json.writeValueAsString(c.outcomes()), json.writeValueAsString(c.offlineActivities()),
                    c.isRetired(), c.replacedBy())
                .update();
            jdbc.sql("DELETE FROM content.chapter_skill WHERE chapter_code = ?").param(c.code()).update();
            for (ChapterSkill s : c.skills()) {
                jdbc.sql("""
                        INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes, limits_from)
                        VALUES (?, ?, CAST(? AS jsonb), CAST(? AS jsonb))
                        """).params(c.code(), s.code(), json.writeValueAsString(s.outcomes()),
                    json.writeValueAsString(s.limitsFrom())).update();
            }
        }

        Map<String, String> altBySha = media.stream()
            .collect(Collectors.toMap(b -> b.entry().sha256(), b -> b.entry().alt(), (a, b) -> a));
        for (Mission m : content.missions()) {
            jdbc.sql("""
                    INSERT INTO content.mission (code, chapter_code, skill_code, grade, number, title, minutes, checks, steps, retired)
                    VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?)
                    ON CONFLICT (code) DO UPDATE SET chapter_code = EXCLUDED.chapter_code, skill_code = EXCLUDED.skill_code,
                      grade = EXCLUDED.grade, number = EXCLUDED.number, title = EXCLUDED.title, minutes = EXCLUDED.minutes, checks = EXCLUDED.checks,
                      steps = EXCLUDED.steps, retired = EXCLUDED.retired
                    """)
                .params(m.code(), m.chapter(), m.skill(), m.grade(), m.number(), m.title(), m.minutes(), json.writeValueAsString(m.check()),
                    json.writeValueAsString(served(m.steps(), altBySha)), m.isRetired())
                .update();
        }

        for (Passage p : content.passages()) {
            jdbc.sql("""
                    INSERT INTO content.passage (code, title, level, grade, cover, parts, questions, words, credit, retired)
                    VALUES (?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb),
                      CAST(? AS jsonb), ?)
                    ON CONFLICT (code) DO UPDATE SET title = EXCLUDED.title, level = EXCLUDED.level, grade = EXCLUDED.grade,
                      cover = EXCLUDED.cover, parts = EXCLUDED.parts, questions = EXCLUDED.questions,
                      words = EXCLUDED.words, credit = EXCLUDED.credit, retired = EXCLUDED.retired
                    """)
                .params(p.code(), p.title(), p.level(), p.grade(), json.writeValueAsString(served(p.cover(), altBySha)),
                    json.writeValueAsString(p.parts().stream().map(t -> served(t.pages(), altBySha)).toList()),
                    json.writeValueAsString(p.parts().stream().map(PassagePart::questions).toList()),
                    json.writeValueAsString(p.words()), json.writeValueAsString(p.credit()), p.isRetired())
                .update();
        }

        for (Blob b : media) {
            jdbc.sql("""
                    INSERT INTO content.media (sha256, media_id, mime, alt_text, bytes, data, media_tag, licence, credit,
                      source_url, changes)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (sha256) DO UPDATE SET media_id = EXCLUDED.media_id, alt_text = EXCLUDED.alt_text,
                      media_tag = EXCLUDED.media_tag, licence = EXCLUDED.licence, credit = EXCLUDED.credit,
                      source_url = EXCLUDED.source_url, changes = EXCLUDED.changes
                    """)
                .params(b.entry().sha256(), b.entry().id(), b.entry().mime(), b.entry().alt(), b.data().length,
                    b.data(), manifest.media().tag(), b.entry().licence(), b.entry().credit(), b.entry().url(),
                    b.entry().changes())
                .update();
        }

        jdbc.sql("UPDATE content.content_pack SET active = FALSE WHERE active AND id <> ?").param(packId).update();
        jdbc.sql("UPDATE content.content_pack SET active = TRUE WHERE id = ?").param(packId).update();
        return new ImportResult(tag, manifest.version(), sha, importedAt, true, false, counts);
    }

    private boolean chaptersStored(Content content) {
        return Set.copyOf(jdbc.sql("SELECT code FROM content.chapter").query(String.class).list())
            .containsAll(content.chapters().stream().map(Chapter::code).toList());
    }

    private boolean missionsStored(Content content) {
        return Set.copyOf(jdbc.sql("SELECT code FROM content.mission").query(String.class).list())
            .containsAll(content.missions().stream().map(Mission::code).toList());
    }

    private boolean passagesStored(Content content) {
        return Set.copyOf(jdbc.sql("SELECT code FROM content.passage").query(String.class).list())
            .containsAll(content.passages().stream().map(Passage::code).toList());
    }

    private <T> T read(String tag, byte[] bytes, Class<T> type) {
        try {
            return json.readValue(bytes, type);
        } catch (JacksonException e) {
            log.warn("Content pack {}: cannot read {}: {}", tag, type.getSimpleName(), e.getOriginalMessage());
            throw ContentPackException.corrupt(tag, "unreadable " + type.getSimpleName().toLowerCase());
        }
    }

    private static OffsetDateTime time(Object value) {
        return switch (value) {
            case OffsetDateTime odt -> odt;
            case java.sql.Timestamp ts -> ts.toInstant().atOffset(java.time.ZoneOffset.UTC);
            default -> throw new IllegalStateException("unexpected timestamp type " + value);
        };
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
