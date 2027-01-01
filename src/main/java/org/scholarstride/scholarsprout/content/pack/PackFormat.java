package org.scholarstride.scholarsprout.content.pack;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.JsonNode;

/** The JSON shapes written by the content repo's tools/build-pack.mjs (format 1). */
final class PackFormat {

    static final int FORMAT = 1;

    private PackFormat() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Manifest(int format, String version, String tag, String commit, String contentSha256, long contentBytes,
                    MediaPin media) {
    }

    /** The media release a content pack was built against, and the sha256 of that release's manifest.json. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MediaPin(String tag, String manifestSha256) {
    }

    /** manifest.json of a media release (scholar-sprout-media tools/build-pack.mjs, format 1). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MediaManifest(int format, String tag, String dataSha256, List<MediaEntry> media) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record MediaEntry(String id, String sha256, String mime, long bytes, String alt, String licence, String credit,
                      String url, String changes) {
    }

    /** media.json: base64 bytes keyed by sha256. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MediaData(int format, String tag, Map<String, String> files) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(int format, String version, List<Skill> skills, List<ErrorTag> errorTags, List<JsonNode> items,
                   Map<String, Wordlist> wordlists, List<Chapter> chapters, List<Mission> missions, List<Passage> passages) {

        /** Packs before content-v0.4.0 have no chapters, those before docs#106 no missions and before docs#179 no passages. */
        Content {
            chapters = chapters == null ? List.of() : chapters;
            missions = missions == null ? List.of() : missions;
            passages = passages == null ? List.of() : passages;
        }
    }

    /**
     * A human-reviewed chapter card (content schemas/chapter.schema.json); only the parts the API uses. NCERT cards have
     * no {@code publisher}, other publishers' cards no {@code source}.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Chapter(String code, String publisher, String book, int grade, int chapter, String title, String edition,
                   String source, List<Outcome> outcomes, List<ChapterSkill> skills,
                   @JsonProperty("offline_activities") List<String> offlineActivities, Boolean retired,
                   String replacedBy) {

        Chapter {
            publisher = publisher == null ? "NCERT" : publisher;
        }

        boolean isRetired() {
            return Boolean.TRUE.equals(retired);
        }
    }

    record Outcome(String id, String text) {
    }

    /** A skill the chapter teaches, the ids of the outcomes it covers and the chapters whose question limits it follows. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChapterSkill(String code, List<String> outcomes, @JsonProperty("limits_from") List<String> limitsFrom) {

        ChapterSkill {
            limitsFrom = limitsFrom == null ? List.of() : limitsFrom;
        }
    }

    /**
     * A mission (content schemas/mission.schema.json); its steps are served as they are, except that
     * an image gets its url and alt text (docs#182). It has a chapter, or,
     * as a topic lesson (docs#181), a skill and a grade.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Mission(String code, String chapter, String skill, Integer grade, int number, String title, int minutes, List<Check> check,
                   JsonNode steps, Boolean retired) {

        boolean isRetired() {
            return Boolean.TRUE.equals(retired);
        }
    }

    /** One question of a mission's quick check: an atom, or the id of a written question (docs#184). */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Check(String skill, String atom, String item) {
    }

    /** A reading story (docs#179, content schemas/passage.schema.json); its pictures are stored as a mission's are. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Passage(String code, String title, String level, int grade, JsonNode cover, List<PassagePart> parts,
                   List<Word> words, Credit credit, Boolean retired) {

        boolean isRetired() {
            return Boolean.TRUE.equals(retired);
        }
    }

    /** {@code pages}: picture and text, paragraphs of sentences. {@code questions}: written questions, in story order. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PassagePart(JsonNode pages, List<Check> questions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Word(String word, String meaning) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Credit(String text, String licence, String sourceUrl, String changes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Skill(String code, String title, int grade, Integer gradeTo, List<Prerequisite> prerequisites,
                 Boolean retired, String replacedBy, List<String> words) {

        /** Packs before topic search (docs#190) have no words. */
        Skill {
            words = words == null ? List.of() : words;
        }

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
