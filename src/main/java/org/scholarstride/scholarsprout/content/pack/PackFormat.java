package org.scholarstride.scholarsprout.content.pack;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.JsonNode;

/** The JSON shapes written by the content repo's tools/build-pack.mjs (format 1). */
final class PackFormat {

    static final int FORMAT = 1;

    private PackFormat() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Manifest(int format, String version, String tag, String commit, String contentSha256, long contentBytes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(int format, String version, List<Skill> skills, List<ErrorTag> errorTags, List<JsonNode> items,
                   Map<String, Wordlist> wordlists) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Skill(String code, String title, int grade, Integer gradeTo, List<Prerequisite> prerequisites,
                 Boolean retired, String replacedBy) {

        boolean isRetired() {
            return Boolean.TRUE.equals(retired);
        }
    }

    record Prerequisite(String code, String strength) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorTag(String tag, String meaning) {
    }

    /** The indexed fields of an item; the whole item is stored as JSONB. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ItemHead(String id, int version, String skill, String type, int difficulty) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Wordlist(String skill, String rule, List<String> words) {
    }
}
