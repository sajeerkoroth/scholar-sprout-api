package org.scholarstride.scholarsprout.practice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.scholarstride.scholarsprout.content.diagram.Diagram;
import org.scholarstride.scholarsprout.reward.Rewards;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the practice endpoints; each matches the schema of the same name in the contract. */
final class PracticeApi {

    private PracticeApi() {
    }

    /** SKILL: one skill, open-ended (docs#13). DAILY_MIX: mixed skills, a fixed number of items (docs#16). EXAM: the day's exam quest (docs#64). MISSION: a chapter mission's quick check (docs#106). BOOK: practice on one chapter of the child's textbook (docs#120). PASSAGE: the questions of one part of a reading story (docs#179). PROOF: the week's Proof Round (docs#160). */
    enum Kind { SKILL, DAILY_MIX, PLACEMENT, EXAM, MISSION, BOOK, PASSAGE, PROOF }

    /** kind defaults to SKILL; skillCode is required for SKILL, missionCode for MISSION, chapterCode for BOOK, and passageCode and part for PASSAGE; no other kind takes one. advanced (docs#131) is for BOOK only. */
    record SessionStart(Kind kind, String skillCode, String missionCode, String chapterCode, Boolean advanced,
                        String passageCode, Integer part) {

        boolean wantsAdvanced() {
            return Boolean.TRUE.equals(advanced);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PracticeSession(UUID id, Kind kind, String skillCode, String missionCode, String chapterCode,
                           String passageCode, Integer part, List<String> skills, Integer itemCount,
                           Integer answered, ExamQuest.Phase questPhase, String status, OffsetDateTime startedAt,
                           ServedItem item) {

        /** A session of any kind but PASSAGE. */
        PracticeSession(UUID id, Kind kind, String skillCode, String missionCode, String chapterCode,
                        List<String> skills, Integer itemCount, Integer answered, ExamQuest.Phase questPhase,
                        String status, OffsetDateTime startedAt, ServedItem item) {
            this(id, kind, skillCode, missionCode, chapterCode, null, null, skills, itemCount, answered, questPhase,
                status, startedAt, item);
        }
    }

    /** Matches {@code PlacementStart}. */
    record PlacementStart(@NotNull Placement.Subject subject) {
    }

    /** Matches {@code PlacementOverview}. */
    record PlacementOverview(List<Placement.Status> subjects) {
    }

    record FocusSkills(@NotNull @Size(max = 50) List<@NotBlank String> skillCodes) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ServedItem(int slot, String type, String skillCode, int difficulty, Stem stem, String speak,
                      List<ServedOption> options, Boolean readOptions, String unit, String hint, String role,
                      Integer secondsLeft) {

        /** A Proof Round's question, with the time left to answer it (docs#160). */
        ServedItem timed(int seconds) {
            return new ServedItem(slot, type, skillCode, difficulty, stem, speak, options, readOptions, unit, hint, role,
                seconds);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Stem(String text, MediaRef media, Diagram diagram) {
    }

    record MediaRef(String url, String alt, String mime) {
    }

    /** {@code text} is empty when the picture is the whole answer (docs#184). */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ServedOption(String id, String text, MediaRef media) {
    }

    record AttemptRequest(@NotNull UUID attemptId, @NotNull @Min(0) Integer slot,
                          @NotNull @Size(max = 200) String response) {
    }

    record AttemptResult(UUID attemptId, int slot, boolean correct, String errorTag, boolean hintUsed,
                         int pointsAwarded, @JsonInclude(JsonInclude.Include.NON_NULL) Boolean late, Feedback feedback) {
    }

    /** Matches {@code AnsweredItem}. */
    record AnsweredItem(int number, ServedItem item, String response, AttemptResult result) {
    }

    record Feedback(String hint, String explanation, String correctAnswer,
                    @JsonInclude(JsonInclude.Include.NON_NULL) MediaRef correctMedia,
                    @JsonInclude(JsonInclude.Include.NON_NULL) PassageEvidence evidence) {
    }

    /** Where a story proves the answer (docs#179): a page of its part and sentences of that page, both from 1. */
    record PassageEvidence(int page, List<Integer> sentences) {
    }

    record Hint(int slot, String hint) {
    }

    record SessionSummary(UUID id, Kind kind, @JsonInclude(JsonInclude.Include.NON_NULL) String skillCode,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Integer itemCount,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Boolean complete,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Integer rightNeeded,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Boolean passed,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Rewards.ProofOutcome proof, String status,
                          OffsetDateTime startedAt, OffsetDateTime finishedAt, int attempts, int correct,
                          int pointsAwarded, int bonusPoints) {
    }
}
