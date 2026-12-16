package org.scholarstride.scholarsprout.content.pack;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.scholarstride.scholarsprout.content.pack.PackFormat.Content;
import org.scholarstride.scholarsprout.content.pack.PackFormat.ErrorTag;
import org.scholarstride.scholarsprout.content.pack.PackFormat.ItemHead;
import org.scholarstride.scholarsprout.content.pack.PackFormat.Manifest;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Imports a released content pack into the {@code content} schema.
 * <ol>
 *   <li>Fetch manifest.json and content.json for the tag.</li>
 *   <li>Check format, tag and the sha256 of content.json before touching the database.</li>
 *   <li>Write everything in one transaction and make the pack the only active one.</li>
 * </ol>
 * The same tag with the same checksum is a no-op once active; with a different checksum it is refused.
 * Skill codes are never deleted (they are permanent); word lists are replaced; item versions are kept.
 */
@Service
public class ContentPackImporter {

    private static final Logger log = LoggerFactory.getLogger(ContentPackImporter.class);
    static final Pattern TAG = Pattern.compile("^content-v\\d+\\.\\d+\\.\\d+$");

    private final PackSource source;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    ContentPackImporter(PackSource source, JdbcClient jdbc, TransactionTemplate tx, JsonMapper json,
                        ApplicationEventPublisher events) {
        this.source = source;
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

        ImportResult result = tx.execute(status -> write(tag, manifest, content, sha));
        if (!result.alreadyImported()) {
            log.info("Imported content pack {} ({} skills, {} items, {} word lists)", tag,
                result.counts().skills(), result.counts().items(), result.counts().wordlists());
            events.publishEvent(new ContentPackImported(tag));
        }
        return result;
    }

    private ImportResult write(String tag, Manifest manifest, Content content, String sha) {
        Optional<Map<String, Object>> existing = jdbc.sql(
                "SELECT id, sha256, active, imported_at FROM content.content_pack WHERE tag = ? FOR UPDATE")
            .param(tag).query().listOfRows().stream().findFirst();
        ImportResult.Counts counts = new ImportResult.Counts(content.skills().size(), content.items().size(),
            content.wordlists().size());

        if (existing.isPresent()) {
            Map<String, Object> row = existing.get();
            if (!sha.equals(row.get("sha256"))) {
                throw ContentPackException.conflict(tag);
            }
            if (Boolean.TRUE.equals(row.get("active"))) {
                return new ImportResult(tag, manifest.version(), sha, time(row.get("imported_at")), true,
                    true, counts);
            }
        }

        for (Skill s : content.skills()) {
            jdbc.sql("""
                    INSERT INTO content.skill (code, title, grade, grade_to, retired, replaced_by)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (code) DO UPDATE SET title = EXCLUDED.title, grade = EXCLUDED.grade,
                      grade_to = EXCLUDED.grade_to, retired = EXCLUDED.retired, replaced_by = EXCLUDED.replaced_by
                    """)
                .params(s.code(), s.title(), s.grade(), s.gradeTo(), s.isRetired(), s.replacedBy()).update();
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

        jdbc.sql("UPDATE content.content_pack SET active = FALSE WHERE active AND id <> ?").param(packId).update();
        jdbc.sql("UPDATE content.content_pack SET active = TRUE WHERE id = ?").param(packId).update();
        return new ImportResult(tag, manifest.version(), sha, importedAt, true, false, counts);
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
