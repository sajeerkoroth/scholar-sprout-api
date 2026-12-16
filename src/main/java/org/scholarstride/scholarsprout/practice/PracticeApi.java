package org.scholarstride.scholarsprout.practice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the practice endpoints; each matches the schema of the same name in the contract. */
final class PracticeApi {

    private PracticeApi() {
    }

    record SessionStart(@NotBlank String skillCode) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PracticeSession(UUID id, String skillCode, String status, OffsetDateTime startedAt, ServedItem item) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ServedItem(int slot, String type, String skillCode, int difficulty, Stem stem, String speak,
                      List<ServedOption> options, String unit, String hint) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Stem(String text, MediaRef media) {
    }

    record MediaRef(String url, String alt, String mime) {
    }

    record ServedOption(String id, String text) {
    }

    record AttemptRequest(@NotNull UUID attemptId, @NotNull @Min(0) Integer slot,
                          @NotNull @Size(max = 200) String response) {
    }

    record AttemptResult(UUID attemptId, int slot, boolean correct, String errorTag, boolean hintUsed,
                         int pointsAwarded, Feedback feedback) {
    }

    record Feedback(String hint, String explanation, String correctAnswer) {
    }

    record Hint(int slot, String hint) {
    }

    record SessionSummary(UUID id, String skillCode, String status, OffsetDateTime startedAt,
                          OffsetDateTime finishedAt, int attempts, int correct, int pointsAwarded) {
    }
}
