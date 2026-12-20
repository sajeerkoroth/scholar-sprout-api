package org.scholarstride.scholarsprout.content.generator;

import java.util.Set;

/**
 * Error tags the generators emit. They must also be in the content repo's
 * {@code schemas/error-tags.yaml}; tags are permanent once attempts store them.
 */
public final class ErrorTags {

    public static final String NEIGHBOUR_FACT = "NEIGHBOUR_FACT";
    public static final String ADD_NOT_MULTIPLY = "ADD_NOT_MULTIPLY";
    public static final String SWAPPED_DIGITS = "SWAPPED_DIGITS";
    public static final String OFF_BY_ONE_GROUP = "OFF_BY_ONE_GROUP";
    public static final String AI_AY_SWAP = "AI_AY_SWAP";
    public static final String LONG_A_A_E = "LONG_A_A_E";
    public static final String VOWEL_DROPPED = "VOWEL_DROPPED";
    public static final String VOWEL_TEAM_SWAP = "VOWEL_TEAM_SWAP";
    public static final String MAGIC_E_FOR_TEAM = "MAGIC_E_FOR_TEAM";

    // Grade 2 number strand (docs#59)
    public static final String OFF_BY_ONE = "OFF_BY_ONE";
    public static final String OFF_BY_TEN = "OFF_BY_TEN";
    public static final String FORGOT_CARRY = "FORGOT_CARRY";
    public static final String FORGOT_BORROW = "FORGOT_BORROW";
    public static final String SMALLER_FROM_LARGER = "SMALLER_FROM_LARGER";
    public static final String OPPOSITE_OPERATION = "OPPOSITE_OPERATION";
    public static final String TENS_ONES_MIXED = "TENS_ONES_MIXED";
    public static final String WRONG_STEP = "WRONG_STEP";
    public static final String WRONG_DIRECTION = "WRONG_DIRECTION";
    public static final String COMPARED_ONES_FIRST = "COMPARED_ONES_FIRST";
    public static final String COMPARED_TENS_ONLY = "COMPARED_TENS_ONLY";
    public static final String COUNTED_FROM_END = "COUNTED_FROM_END";
    public static final String COUNTED_COINS_NOT_VALUE = "COUNTED_COINS_NOT_VALUE";
    public static final String MISSED_AN_ITEM = "MISSED_AN_ITEM";
    public static final String PAISE_RUPEE_MIXED = "PAISE_RUPEE_MIXED";
    public static final String ZERO_RULE_MIXED = "ZERO_RULE_MIXED";
    public static final String FACT_FAMILY_BROKEN = "FACT_FAMILY_BROKEN";

    public static final Set<String> ALL = Set.of(NEIGHBOUR_FACT, ADD_NOT_MULTIPLY, SWAPPED_DIGITS,
        OFF_BY_ONE_GROUP, AI_AY_SWAP, LONG_A_A_E, VOWEL_DROPPED, VOWEL_TEAM_SWAP, MAGIC_E_FOR_TEAM,
        OFF_BY_ONE, OFF_BY_TEN, FORGOT_CARRY, FORGOT_BORROW, SMALLER_FROM_LARGER, OPPOSITE_OPERATION,
        TENS_ONES_MIXED, WRONG_STEP, WRONG_DIRECTION, COMPARED_ONES_FIRST, COMPARED_TENS_ONLY, COUNTED_FROM_END,
        COUNTED_COINS_NOT_VALUE, MISSED_AN_ITEM, PAISE_RUPEE_MIXED, ZERO_RULE_MIXED, FACT_FAMILY_BROKEN);

    private ErrorTags() {
    }
}
