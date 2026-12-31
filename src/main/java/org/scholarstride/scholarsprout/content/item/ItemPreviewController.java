package org.scholarstride.scholarsprout.content.item;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * ADMIN only (SecurityConfig: /api/v1/admin/**). Contract: listItems, getItemPreview.
 * Shows the static items of the active content pack, answers included, so content can be checked on screen.
 */
@RestController
@RequestMapping("/api/v1/admin/items")
class ItemPreviewController {

    /** Contract: ItemSummary. */
    record ItemSummary(UUID id, int version, String skillCode, String type, int difficulty, boolean hasMedia) {
    }

    /** Contract: ItemPreview. */
    record ItemPreview(UUID id, int version, String skillCode, String type, int difficulty, Stem stem, JsonNode body,
                       String hint, String explanation) {
    }

    /** Contract: ItemStem; media is null when the item has no image. */
    record Stem(String text, MediaRef media) {
    }

    /** Contract: MediaRef. */
    record MediaRef(String url, String alt, String mime) {
    }

    private static final String ACTIVE_ITEMS = """
        SELECT i.id, i.version, i.skill_code, i.type, i.difficulty, i.body
        FROM content.item i
        JOIN content.pack_item p ON p.item_id = i.id AND p.item_version = i.version
        JOIN content.content_pack c ON c.id = p.pack_id AND c.active
        """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    ItemPreviewController(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @GetMapping
    List<ItemSummary> list() {
        return jdbc.sql(ACTIVE_ITEMS + " ORDER BY i.skill_code, i.id, i.version")
            .query((rs, n) -> new ItemSummary(rs.getObject("id", UUID.class), rs.getInt("version"),
                rs.getString("skill_code"), rs.getString("type"), rs.getInt("difficulty"),
                json.readTree(rs.getString("body")).path("stem").path("media").isObject()))
            .list();
    }

    @GetMapping("/{itemId}")
    ItemPreview preview(@PathVariable UUID itemId) {
        Map<String, Object> row = jdbc.sql(ACTIVE_ITEMS + " WHERE i.id = ? ORDER BY i.version DESC LIMIT 1")
            .param(itemId).query().listOfRows().stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such item in the active pack"));
        JsonNode item = json.readTree(String.valueOf(row.get("body")));
        JsonNode stem = item.path("stem");
        for (JsonNode option : item.path("body").path("options")) {
            if (option instanceof ObjectNode o && o.path("media").isObject()) {
                o.set("media", json.valueToTree(media(o.path("media"))));
            }
        }
        return new ItemPreview(itemId, ((Number) row.get("version")).intValue(), (String) row.get("skill_code"),
            (String) row.get("type"), ((Number) row.get("difficulty")).intValue(),
            new Stem(stem.path("text").asString(""), media(stem.path("media"))), item.path("body"),
            item.path("hint").asString(""), item.path("explanation").asString(""));
    }

    private MediaRef media(JsonNode ref) {
        if (!ref.isObject()) {
            return null;
        }
        String sha = ref.path("sha256").asString("");
        return jdbc.sql("SELECT alt_text, mime FROM content.media WHERE sha256 = ?").param(sha)
            .query((rs, n) -> new MediaRef("/api/v1/media/" + sha, rs.getString("alt_text"), rs.getString("mime")))
            .optional().orElse(null);
    }
}
