package org.scholarstride.scholarsprout.reward;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the reward endpoints; each matches the schema of the same name in the contract. */
public final class RewardApi {

    private RewardApi() {
    }

    public enum RewardKind { NONE, MONEY, GIFT }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RewardValue(RewardKind kind, BigDecimal amount, String currency, BigDecimal weeklyBudget,
                              String giftName, Integer giftPoints, Boolean giftEarned) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record MyReward(ProofRound proof, MyRewardWeek lastWeek) {
    }

    record ProofRound(LocalDate weekStart, LocalDate lastDay, int questions, int answered, int secondsPerQuestion) {
    }

    enum MyWeekStatus { CHECKING, APPROVED, GIVEN }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record MyRewardWeek(LocalDate weekStart, MyWeekStatus status, int points, int payablePoints, RewardValue reward) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ChildRewards(RewardSetting setting, RewardSetting nextSetting, List<RewardWeek> weeks,
                        List<RewardCurrency> currencies, boolean signInAgain) {
    }

    record RewardCurrency(String code, BigDecimal step) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RewardSetting(LocalDate fromWeek, RewardKind kind, String currency, BigDecimal weeklyBudget, String giftName,
                         Integer giftPoints) {
    }

    record RewardSettingInput(@NotNull RewardKind kind, String currency,
                              @DecimalMin(value = "0", inclusive = false) @DecimalMax("100000")
                              @Digits(integer = 6, fraction = 2) BigDecimal weeklyBudget,
                              @Size(max = 60) String giftName, @Min(100) @Max(1000) Integer giftPoints) {
    }

    enum WeekStatus { CURRENT, PROOF_OPEN, WAITING, HELD, APPROVED, GIVEN }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RewardWeek(LocalDate weekStart, LocalDate weekEnd, WeekStatus status, int points, int weeklyCap,
                      ProofResult proof, int payablePoints, RewardValue workedOut, RewardValue approved, Instant givenAt) {
    }

    enum ProofStatus { NOT_YET, NOT_NEEDED, OPEN, DONE, MISSED }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ProofResult(ProofStatus status, BigDecimal factor, Integer questions, Integer right, Integer proofPercent,
                       Integer practicePercent) {
    }

    enum Decision { HELD, APPROVED, GIVEN }

    record RewardDecision(@NotNull Decision status, @DecimalMin("0") @Digits(integer = 6, fraction = 2) BigDecimal amount,
                          Boolean giftApproved) {
    }
}
