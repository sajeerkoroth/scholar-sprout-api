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

    // Grade 2 multiply/divide, time and measurement (docs#59)
    public static final String ORDER_SWAP_MISSED = "ORDER_SWAP_MISSED";
    public static final String GROUPS_FOR_SIZE = "GROUPS_FOR_SIZE";
    public static final String SUBTRACTED_NOT_SHARED = "SUBTRACTED_NOT_SHARED";
    public static final String MONTH_LENGTH_MIXED = "MONTH_LENGTH_MIXED";
    public static final String WRONG_TIME_UNIT = "WRONG_TIME_UNIT";
    public static final String COUNTED_BOTH_ENDS = "COUNTED_BOTH_ENDS";
    public static final String TIME_NOT_DURATION = "TIME_NOT_DURATION";
    public static final String HANDS_SWAPPED = "HANDS_SWAPPED";
    public static final String OPPOSITE_COMPARISON = "OPPOSITE_COMPARISON";
    public static final String NOT_COMPARED_ALL = "NOT_COMPARED_ALL";
    public static final String BALANCE_MISREAD = "BALANCE_MISREAD";
    public static final String WHOLE_NOT_DIFFERENCE = "WHOLE_NOT_DIFFERENCE";
    public static final String UNIT_SIZE_IGNORED = "UNIT_SIZE_IGNORED";

    // Grade 2 shapes, patterns, directions and data (docs#59)
    public static final String PATTERN_UNIT_BROKEN = "PATTERN_UNIT_BROKEN";
    public static final String SHAPE_NAME_MIXED = "SHAPE_NAME_MIXED";
    public static final String SOLID_NAME_MIXED = "SOLID_NAME_MIXED";
    public static final String FACE_EDGE_CORNER_MIXED = "FACE_EDGE_CORNER_MIXED";
    public static final String CURVED_HAS_CORNER = "CURVED_HAS_CORNER";
    public static final String LINE_KIND_MIXED = "LINE_KIND_MIXED";
    public static final String STRAIGHT_CURVED_MIXED = "STRAIGHT_CURVED_MIXED";
    public static final String LEFT_RIGHT_MIXED = "LEFT_RIGHT_MIXED";
    public static final String DIRECTION_MIXED = "DIRECTION_MIXED";
    public static final String WRONG_CATEGORY = "WRONG_CATEGORY";
    public static final String COUNTED_ALL = "COUNTED_ALL";

    // Grade 5 number strand (docs#60)
    public static final String ZERO_PLACE_DROPPED = "ZERO_PLACE_DROPPED";
    public static final String PLACE_VALUE_SHIFTED = "PLACE_VALUE_SHIFTED";
    public static final String FACE_VALUE_FOR_PLACE = "FACE_VALUE_FOR_PLACE";
    public static final String REGROUP_MISSED = "REGROUP_MISSED";
    public static final String MORE_DIGITS_IGNORED = "MORE_DIGITS_IGNORED";
    public static final String MORE_THAN_ONE_SWAP = "MORE_THAN_ONE_SWAP";
    public static final String ROUNDED_WRONG_WAY = "ROUNDED_WRONG_WAY";
    public static final String ROUNDED_WRONG_PLACE = "ROUNDED_WRONG_PLACE";
    public static final String DIGITS_NOT_ALIGNED = "DIGITS_NOT_ALIGNED";
    public static final String BORROW_ACROSS_ZERO = "BORROW_ACROSS_ZERO";
    public static final String COMPENSATION_MISSED = "COMPENSATION_MISSED";
    public static final String COMPENSATION_WRONG_WAY = "COMPENSATION_WRONG_WAY";
    public static final String ESTIMATE_OFF = "ESTIMATE_OFF";
    public static final String PARITY_MIXED = "PARITY_MIXED";
    public static final String PARITY_RULE_UNKNOWN = "PARITY_RULE_UNKNOWN";

    // Grade 5 measurement, time and multiplication/division stories (docs#60)
    public static final String UNIT_NOT_SENSIBLE = "UNIT_NOT_SENSIBLE";
    public static final String RULER_START_IGNORED = "RULER_START_IGNORED";
    public static final String CONVERSION_FACTOR_WRONG = "CONVERSION_FACTOR_WRONG";
    public static final String SMALL_PART_MISPLACED = "SMALL_PART_MISPLACED";
    public static final String PART_LEFT_OUT = "PART_LEFT_OUT";
    public static final String UNITS_NOT_REGROUPED = "UNITS_NOT_REGROUPED";
    public static final String TIME_AS_DECIMAL = "TIME_AS_DECIMAL";
    public static final String AM_PM_MIXED = "AM_PM_MIXED";
    public static final String HOUR_24_WRONG = "HOUR_24_WRONG";
    public static final String OFF_BY_ONE_HOUR = "OFF_BY_ONE_HOUR";
    public static final String AREA_PERIMETER_MIXED = "AREA_PERIMETER_MIXED";
    public static final String SIDES_NOT_DOUBLED = "SIDES_NOT_DOUBLED";
    public static final String HALF_SQUARES_MISCOUNTED = "HALF_SQUARES_MISCOUNTED";
    public static final String RATE_ADDED = "RATE_ADDED";
    public static final String STOPPED_AT_UNIT_RATE = "STOPPED_AT_UNIT_RATE";
    public static final String REMAINDER_IGNORED = "REMAINDER_IGNORED";

    // Grade 5 multiplication, division, factors and primes (docs#60)
    public static final String HALVED_BOTH = "HALVED_BOTH";
    public static final String FRIENDLY_NOT_ADJUSTED = "FRIENDLY_NOT_ADJUSTED";
    public static final String ADJUSTED_WRONG_WAY = "ADJUSTED_WRONG_WAY";
    public static final String TIMES_ZERO_WRONG = "TIMES_ZERO_WRONG";
    public static final String PLACE_ZERO_MISSED = "PLACE_ZERO_MISSED";
    public static final String CROSS_PRODUCTS_MISSED = "CROSS_PRODUCTS_MISSED";
    public static final String ADDED_WRONG_FACTOR = "ADDED_WRONG_FACTOR";
    public static final String ZERO_IN_QUOTIENT_MISSED = "ZERO_IN_QUOTIENT_MISSED";
    public static final String PART_NOT_DIVIDED = "PART_NOT_DIVIDED";
    public static final String HALVED_TOO_FEW = "HALVED_TOO_FEW";
    public static final String REMAINDER_NOT_ADDED = "REMAINDER_NOT_ADDED";
    public static final String REMAINDER_NOT_LESS = "REMAINDER_NOT_LESS";
    public static final String QUOTIENT_FOR_REMAINDER = "QUOTIENT_FOR_REMAINDER";
    public static final String ROUNDED_UP_NOT_NEEDED = "ROUNDED_UP_NOT_NEEDED";
    public static final String FACTOR_MULTIPLE_MIXED = "FACTOR_MULTIPLE_MIXED";
    public static final String FACTOR_PAIR_MISSED = "FACTOR_PAIR_MISSED";
    public static final String FACTOR_OF_ONE_ONLY = "FACTOR_OF_ONE_ONLY";
    public static final String NOT_ALL_CLUES = "NOT_ALL_CLUES";
    public static final String PRODUCT_NOT_FIRST_COMMON = "PRODUCT_NOT_FIRST_COMMON";
    public static final String ODD_MEANS_PRIME = "ODD_MEANS_PRIME";
    public static final String ONE_IS_PRIME = "ONE_IS_PRIME";
    public static final String DIV_RULE_MIXED = "DIV_RULE_MIXED";

    // Grade 5 fractions (docs#60)
    public static final String FRAC_PICKED_SMALLER = "FRAC_PICKED_SMALLER";
    public static final String FRAC_EQUAL_MIXUP = "FRAC_EQUAL_MIXUP";
    public static final String FRAC_BIGGER_DENOMINATOR = "FRAC_BIGGER_DENOMINATOR";
    public static final String FRAC_BIGGER_NUMBERS = "FRAC_BIGGER_NUMBERS";
    public static final String FRAC_HALF_MISJUDGED = "FRAC_HALF_MISJUDGED";
    public static final String FRAC_DIFFERENT_WHOLES = "FRAC_DIFFERENT_WHOLES";
    public static final String FRAC_PIECES_IN_WHOLE = "FRAC_PIECES_IN_WHOLE";
    public static final String FRAC_PIECE_SIZE_IGNORED = "FRAC_PIECE_SIZE_IGNORED";
    public static final String FRAC_ADDED_SAME = "FRAC_ADDED_SAME";
    public static final String FRAC_SCALED_ONE_TERM = "FRAC_SCALED_ONE_TERM";
    public static final String FRAC_FLIPPED = "FRAC_FLIPPED";
    public static final String FRAC_MULTIPLIER_GIVEN = "FRAC_MULTIPLIER_GIVEN";
    public static final String FRAC_ADDED_DENOMINATORS = "FRAC_ADDED_DENOMINATORS";
    public static final String FRAC_NUMERATORS_NOT_ADDED = "FRAC_NUMERATORS_NOT_ADDED";
    public static final String FRAC_MIXED_FORGOT_PART = "FRAC_MIXED_FORGOT_PART";
    public static final String FRAC_MIXED_ADDED = "FRAC_MIXED_ADDED";
    public static final String FRAC_MIXED_SWAPPED = "FRAC_MIXED_SWAPPED";
    public static final String FRAC_NUMERATOR_AS_WHOLES = "FRAC_NUMERATOR_AS_WHOLES";
    public static final String FRAC_COUNTED_MARKS = "FRAC_COUNTED_MARKS";
    public static final String FRAC_LINE_AS_WHOLE = "FRAC_LINE_AS_WHOLE";

    // Grade 5 data and number patterns (docs#60)
    public static final String ICON_SCALE_IGNORED = "ICON_SCALE_IGNORED";
    public static final String HALF_ICON_MISCOUNTED = "HALF_ICON_MISCOUNTED";
    public static final String SCALE_NOT_FITTING = "SCALE_NOT_FITTING";
    public static final String AXIS_SCALE_IGNORED = "AXIS_SCALE_IGNORED";
    public static final String DATA_CONDITION_MISSED = "DATA_CONDITION_MISSED";
    public static final String CONSECUTIVE_END_USED = "CONSECUTIVE_END_USED";

    // Grade 5 turns, maps and symmetry (docs#60)
    public static final String TURN_SIZE_MIXED = "TURN_SIZE_MIXED";
    public static final String CLOCKWISE_MIXED = "CLOCKWISE_MIXED";
    public static final String TURN_PARTS_MISCOUNTED = "TURN_PARTS_MISCOUNTED";
    public static final String CLOCK_NUMBER_AS_MINUTES = "CLOCK_NUMBER_AS_MINUTES";
    public static final String ANGLE_KIND_MIXED = "ANGLE_KIND_MIXED";
    public static final String LINE_DIRECTION_MIXED = "LINE_DIRECTION_MIXED";
    public static final String SYMMETRY_LINES_MISCOUNTED = "SYMMETRY_LINES_MISCOUNTED";
    public static final String ROTATION_REFLECTION_MIXED = "ROTATION_REFLECTION_MIXED";
    public static final String SYMMETRY_NOT_CHECKED = "SYMMETRY_NOT_CHECKED";
    public static final String HALF_FOR_QUARTER_TURN = "HALF_FOR_QUARTER_TURN";
    public static final String MAP_NORTH_IGNORED = "MAP_NORTH_IGNORED";
    public static final String KEY_MISREAD = "KEY_MISREAD";
    public static final String MORE_STOPS_CHOSEN = "MORE_STOPS_CHOSEN";
    public static final String ROUTE_PART_LEFT_OUT = "ROUTE_PART_LEFT_OUT";
    public static final String COLUMN_ROW_SWAPPED = "COLUMN_ROW_SWAPPED";
    public static final String GRID_LINE_MISREAD = "GRID_LINE_MISREAD";
    public static final String ACROSS_UP_ADDED = "ACROSS_UP_ADDED";
    public static final String TRIANGLE_KIND_MIXED = "TRIANGLE_KIND_MIXED";
    public static final String EQUAL_ANGLE_MISPLACED = "EQUAL_ANGLE_MISPLACED";
    public static final String QUADRILATERAL_MIXED = "QUADRILATERAL_MIXED";
    public static final String GENERAL_NAME_CHOSEN = "GENERAL_NAME_CHOSEN";
    public static final String TILE_GAP_MISJUDGED = "TILE_GAP_MISJUDGED";
    public static final String TILES_AT_POINT_MISCOUNTED = "TILES_AT_POINT_MISCOUNTED";
    public static final String TILING_SHAPE_MIXED = "TILING_SHAPE_MIXED";
    public static final String JOINED_SHAPE_MIXED = "JOINED_SHAPE_MIXED";
    public static final String PIECE_SIDES_COUNTED = "PIECE_SIDES_COUNTED";
    public static final String TANGRAM_SIZE_IGNORED = "TANGRAM_SIZE_IGNORED";
    public static final String DIAMETER_MISSED_CENTRE = "DIAMETER_MISSED_CENTRE";
    public static final String DIAMETER_CROSSING_IGNORED = "DIAMETER_CROSSING_IGNORED";
    public static final String NET_FACES_OVERLAP = "NET_FACES_OVERLAP";
    public static final String NET_NEIGHBOUR_NOT_OPPOSITE = "NET_NEIGHBOUR_NOT_OPPOSITE";
    public static final String HIDDEN_CUBES_MISSED = "HIDDEN_CUBES_MISSED";
    public static final String PAINTED_FACES_MIXED = "PAINTED_FACES_MIXED";
    public static final String SHARED_EDGES_NOT_HALVED = "SHARED_EDGES_NOT_HALVED";
    public static final String WEAVE_RULE_REVERSED = "WEAVE_RULE_REVERSED";
    public static final String WEAVE_ROW_MIXED = "WEAVE_ROW_MIXED";

    // Number sentences with two sides (docs#60)
    public static final String EQUALS_AS_ANSWER = "EQUALS_AS_ANSWER";
    public static final String SIDES_NOT_EQUAL = "SIDES_NOT_EQUAL";
    public static final String ONE_CASE_AS_RULE = "ONE_CASE_AS_RULE";
    public static final String RULE_SEEN_AS_SOMETIMES = "RULE_SEEN_AS_SOMETIMES";
    public static final String STATEMENT_REVERSED = "STATEMENT_REVERSED";

    // Decimals, decimal money and percentages (chapters CORDOVA.MME5.C06 to C08)
    public static final String DEC_POINT_MISPLACED = "DEC_POINT_MISPLACED";
    public static final String DEC_ZERO_MISSED = "DEC_ZERO_MISSED";
    public static final String DEC_DIGITS_COPIED = "DEC_DIGITS_COPIED";
    public static final String DEC_LONGER_IS_BIGGER = "DEC_LONGER_IS_BIGGER";
    public static final String DEC_PLACE_SLIP = "DEC_PLACE_SLIP";
    public static final String PERCENT_NOT_SCALED = "PERCENT_NOT_SCALED";
    public static final String PERCENT_REST_GIVEN = "PERCENT_REST_GIVEN";
    public static final String PERCENT_AS_NUMBER = "PERCENT_AS_NUMBER";

    // Lakhs, temperature, degrees and volume (chapters CORDOVA.MME5.C01, C10, C11 and C12)
    public static final String COMMA_SYSTEM_MIXED = "COMMA_SYSTEM_MIXED";
    public static final String COMMA_MISPLACED = "COMMA_MISPLACED";
    public static final String SCALE_MARKS_MISREAD = "SCALE_MARKS_MISREAD";
    public static final String TEMPERATURE_NOT_SENSIBLE = "TEMPERATURE_NOT_SENSIBLE";
    public static final String PROTRACTOR_SCALE_MIXED = "PROTRACTOR_SCALE_MIXED";
    public static final String LAYERS_IGNORED = "LAYERS_IGNORED";
    public static final String DIMENSIONS_ADDED = "DIMENSIONS_ADDED";
    public static final String SHAPE_TAKEN_AS_FULL = "SHAPE_TAKEN_AS_FULL";

    // HCF and LCM, unlike fractions and multiplying fractions (chapters CORDOVA.MME5.C04 and C05, docs#117)
    public static final String HCF_LCM_MIXED = "HCF_LCM_MIXED";
    public static final String COMMON_FACTOR_NOT_HIGHEST = "COMMON_FACTOR_NOT_HIGHEST";
    public static final String COMMON_MULTIPLE_NOT_LOWEST = "COMMON_MULTIPLE_NOT_LOWEST";
    public static final String FRAC_DENOMINATORS_DIFFERENT = "FRAC_DENOMINATORS_DIFFERENT";
    public static final String FRAC_SUBTRACTED_DENOMINATORS = "FRAC_SUBTRACTED_DENOMINATORS";
    public static final String FRAC_WHOLE_TIMES_BOTH = "FRAC_WHOLE_TIMES_BOTH";
    public static final String FRAC_TIMES_WRONG_PART = "FRAC_TIMES_WRONG_PART";
    public static final String FRAC_DENOMINATOR_NOT_MULTIPLIED = "FRAC_DENOMINATOR_NOT_MULTIPLIED";
    public static final String FRAC_MIXED_PART_NOT_MULTIPLIED = "FRAC_MIXED_PART_NOT_MULTIPLIED";

    // Order of operations (chapter CORDOVA.MME5.C03, docs#117)
    public static final String ORDER_NOT_FOLLOWED = "ORDER_NOT_FOLLOWED";

    // Reciprocals and dividing fractions (chapter CORDOVA.MME5.C05, docs#117)
    public static final String FRAC_NOT_INVERTED = "FRAC_NOT_INVERTED";
    public static final String FRAC_WRONG_PART_INVERTED = "FRAC_WRONG_PART_INVERTED";

    // English spelling (docs#173)
    public static final String CK_K_SWAP = "CK_K_SWAP";
    public static final String Y_END_SPELLING = "Y_END_SPELLING";
    public static final String Y_SOUND_MIXED = "Y_SOUND_MIXED";
    public static final String SOFT_C_AS_S = "SOFT_C_AS_S";
    public static final String SOFT_C_LETTER_AFTER = "SOFT_C_LETTER_AFTER";
    public static final String DOUBLE_MISSED = "DOUBLE_MISSED";
    public static final String SUFFIX_NOT_DOUBLED = "SUFFIX_NOT_DOUBLED";
    public static final String SUFFIX_KEPT_E = "SUFFIX_KEPT_E";
    public static final String SUFFIX_KEPT_Y = "SUFFIX_KEPT_Y";
    public static final String SUFFIX_Y_CHANGED = "SUFFIX_Y_CHANGED";
    public static final String SUFFIX_S_ES = "SUFFIX_S_ES";
    public static final String SUFFIX_EXTRA_DOUBLE = "SUFFIX_EXTRA_DOUBLE";
    public static final String SUFFIX_ED_BY_SOUND = "SUFFIX_ED_BY_SOUND";
    public static final String HOMOPHONE_MIXED = "HOMOPHONE_MIXED";
    public static final String SILENT_DROPPED = "SILENT_DROPPED";
    public static final String SILENT_LETTER_MIXED = "SILENT_LETTER_MIXED";
    public static final String PREFIX_MIXED = "PREFIX_MIXED";

    // English grammar (docs#174)
    public static final String ARTICLE_A_AN = "ARTICLE_A_AN";
    public static final String ARTICLE_BY_LETTER = "ARTICLE_BY_LETTER";
    public static final String ARTICLE_THE_MISSED = "ARTICLE_THE_MISSED";
    public static final String PLURAL_REGULAR = "PLURAL_REGULAR";
    public static final String PLURAL_DOUBLE = "PLURAL_DOUBLE";
    public static final String PLURAL_F_VES = "PLURAL_F_VES";
    public static final String PLURAL_O_ES = "PLURAL_O_ES";
    public static final String PRONOUN_WHO = "PRONOUN_WHO";
    public static final String PRONOUN_NUMBER = "PRONOUN_NUMBER";
    public static final String PRONOUN_FORM = "PRONOUN_FORM";
    public static final String TENSE_REGULAR_PAST = "TENSE_REGULAR_PAST";
    public static final String TENSE_TIME_WORD = "TENSE_TIME_WORD";
    public static final String TENSE_FORM = "TENSE_FORM";
    public static final String AGREEMENT_NUMBER = "AGREEMENT_NUMBER";
    public static final String AGREEMENT_NEAREST_WORD = "AGREEMENT_NEAREST_WORD";

    public static final Set<String> ALL = Set.of(NEIGHBOUR_FACT, ADD_NOT_MULTIPLY, SWAPPED_DIGITS,
        OFF_BY_ONE_GROUP, AI_AY_SWAP, LONG_A_A_E, VOWEL_DROPPED, VOWEL_TEAM_SWAP, MAGIC_E_FOR_TEAM,
        OFF_BY_ONE, OFF_BY_TEN, FORGOT_CARRY, FORGOT_BORROW, SMALLER_FROM_LARGER, OPPOSITE_OPERATION,
        TENS_ONES_MIXED, WRONG_STEP, WRONG_DIRECTION, COMPARED_ONES_FIRST, COMPARED_TENS_ONLY, COUNTED_FROM_END,
        COUNTED_COINS_NOT_VALUE, MISSED_AN_ITEM, PAISE_RUPEE_MIXED, ZERO_RULE_MIXED, FACT_FAMILY_BROKEN,
        ORDER_SWAP_MISSED, GROUPS_FOR_SIZE, SUBTRACTED_NOT_SHARED, MONTH_LENGTH_MIXED, WRONG_TIME_UNIT,
        COUNTED_BOTH_ENDS, TIME_NOT_DURATION, HANDS_SWAPPED, OPPOSITE_COMPARISON, NOT_COMPARED_ALL, BALANCE_MISREAD,
        WHOLE_NOT_DIFFERENCE, UNIT_SIZE_IGNORED, PATTERN_UNIT_BROKEN, SHAPE_NAME_MIXED, SOLID_NAME_MIXED,
        FACE_EDGE_CORNER_MIXED, CURVED_HAS_CORNER, LINE_KIND_MIXED, STRAIGHT_CURVED_MIXED, LEFT_RIGHT_MIXED,
        DIRECTION_MIXED, WRONG_CATEGORY, COUNTED_ALL, ZERO_PLACE_DROPPED, PLACE_VALUE_SHIFTED, FACE_VALUE_FOR_PLACE,
        REGROUP_MISSED, MORE_DIGITS_IGNORED, MORE_THAN_ONE_SWAP, ROUNDED_WRONG_WAY, ROUNDED_WRONG_PLACE,
        DIGITS_NOT_ALIGNED, BORROW_ACROSS_ZERO, COMPENSATION_MISSED, COMPENSATION_WRONG_WAY, ESTIMATE_OFF,
        PARITY_MIXED, PARITY_RULE_UNKNOWN, UNIT_NOT_SENSIBLE, RULER_START_IGNORED, CONVERSION_FACTOR_WRONG,
        SMALL_PART_MISPLACED, PART_LEFT_OUT, UNITS_NOT_REGROUPED, TIME_AS_DECIMAL, AM_PM_MIXED, HOUR_24_WRONG,
        OFF_BY_ONE_HOUR, AREA_PERIMETER_MIXED, SIDES_NOT_DOUBLED, HALF_SQUARES_MISCOUNTED, RATE_ADDED,
        STOPPED_AT_UNIT_RATE, REMAINDER_IGNORED, HALVED_BOTH, FRIENDLY_NOT_ADJUSTED, ADJUSTED_WRONG_WAY,
        TIMES_ZERO_WRONG, PLACE_ZERO_MISSED, CROSS_PRODUCTS_MISSED, ADDED_WRONG_FACTOR, ZERO_IN_QUOTIENT_MISSED,
        PART_NOT_DIVIDED, HALVED_TOO_FEW, REMAINDER_NOT_ADDED, REMAINDER_NOT_LESS, QUOTIENT_FOR_REMAINDER,
        ROUNDED_UP_NOT_NEEDED, FACTOR_MULTIPLE_MIXED, FACTOR_PAIR_MISSED, FACTOR_OF_ONE_ONLY, NOT_ALL_CLUES, PRODUCT_NOT_FIRST_COMMON,
        ODD_MEANS_PRIME, ONE_IS_PRIME, DIV_RULE_MIXED,
        FRAC_PICKED_SMALLER, FRAC_EQUAL_MIXUP, FRAC_BIGGER_DENOMINATOR, FRAC_BIGGER_NUMBERS,
        FRAC_HALF_MISJUDGED, FRAC_DIFFERENT_WHOLES, FRAC_PIECES_IN_WHOLE, FRAC_PIECE_SIZE_IGNORED,
        FRAC_ADDED_SAME, FRAC_SCALED_ONE_TERM, FRAC_FLIPPED, FRAC_MULTIPLIER_GIVEN,
        FRAC_ADDED_DENOMINATORS, FRAC_NUMERATORS_NOT_ADDED, FRAC_MIXED_FORGOT_PART, FRAC_MIXED_ADDED,
        FRAC_MIXED_SWAPPED, FRAC_NUMERATOR_AS_WHOLES, FRAC_COUNTED_MARKS, FRAC_LINE_AS_WHOLE,
        ICON_SCALE_IGNORED, HALF_ICON_MISCOUNTED, SCALE_NOT_FITTING, AXIS_SCALE_IGNORED, DATA_CONDITION_MISSED,
        CONSECUTIVE_END_USED,
        TURN_SIZE_MIXED, CLOCKWISE_MIXED, TURN_PARTS_MISCOUNTED, CLOCK_NUMBER_AS_MINUTES, ANGLE_KIND_MIXED,
        LINE_DIRECTION_MIXED, SYMMETRY_LINES_MISCOUNTED, ROTATION_REFLECTION_MIXED, SYMMETRY_NOT_CHECKED,
        HALF_FOR_QUARTER_TURN, MAP_NORTH_IGNORED, KEY_MISREAD, MORE_STOPS_CHOSEN, ROUTE_PART_LEFT_OUT,
        COLUMN_ROW_SWAPPED, GRID_LINE_MISREAD, ACROSS_UP_ADDED,
        TRIANGLE_KIND_MIXED, EQUAL_ANGLE_MISPLACED, QUADRILATERAL_MIXED, GENERAL_NAME_CHOSEN, TILE_GAP_MISJUDGED,
        TILES_AT_POINT_MISCOUNTED, TILING_SHAPE_MIXED, JOINED_SHAPE_MIXED, PIECE_SIDES_COUNTED, TANGRAM_SIZE_IGNORED,
        DIAMETER_MISSED_CENTRE, DIAMETER_CROSSING_IGNORED, NET_FACES_OVERLAP, NET_NEIGHBOUR_NOT_OPPOSITE,
        HIDDEN_CUBES_MISSED, PAINTED_FACES_MIXED, SHARED_EDGES_NOT_HALVED, WEAVE_RULE_REVERSED, WEAVE_ROW_MIXED,
        EQUALS_AS_ANSWER, SIDES_NOT_EQUAL, ONE_CASE_AS_RULE, RULE_SEEN_AS_SOMETIMES, STATEMENT_REVERSED,
        DEC_POINT_MISPLACED, DEC_ZERO_MISSED, DEC_DIGITS_COPIED, DEC_LONGER_IS_BIGGER, DEC_PLACE_SLIP,
        PERCENT_NOT_SCALED, PERCENT_REST_GIVEN, PERCENT_AS_NUMBER,
        COMMA_SYSTEM_MIXED, COMMA_MISPLACED, SCALE_MARKS_MISREAD, TEMPERATURE_NOT_SENSIBLE, PROTRACTOR_SCALE_MIXED,
        LAYERS_IGNORED, DIMENSIONS_ADDED, SHAPE_TAKEN_AS_FULL,
        HCF_LCM_MIXED, COMMON_FACTOR_NOT_HIGHEST, COMMON_MULTIPLE_NOT_LOWEST,
        FRAC_DENOMINATORS_DIFFERENT, FRAC_SUBTRACTED_DENOMINATORS, FRAC_WHOLE_TIMES_BOTH,
        FRAC_TIMES_WRONG_PART, FRAC_DENOMINATOR_NOT_MULTIPLIED, FRAC_MIXED_PART_NOT_MULTIPLIED,
        ORDER_NOT_FOLLOWED, FRAC_NOT_INVERTED, FRAC_WRONG_PART_INVERTED,
        CK_K_SWAP, Y_END_SPELLING, Y_SOUND_MIXED, SOFT_C_AS_S, SOFT_C_LETTER_AFTER, DOUBLE_MISSED,
        SUFFIX_NOT_DOUBLED, SUFFIX_KEPT_E, SUFFIX_KEPT_Y, SUFFIX_Y_CHANGED, SUFFIX_S_ES, SUFFIX_EXTRA_DOUBLE,
        SUFFIX_ED_BY_SOUND, HOMOPHONE_MIXED, SILENT_DROPPED, SILENT_LETTER_MIXED, PREFIX_MIXED,
        ARTICLE_A_AN, ARTICLE_BY_LETTER, ARTICLE_THE_MISSED, PLURAL_REGULAR, PLURAL_DOUBLE, PLURAL_F_VES,
        PLURAL_O_ES, PRONOUN_WHO, PRONOUN_NUMBER, PRONOUN_FORM, TENSE_REGULAR_PAST, TENSE_TIME_WORD, TENSE_FORM,
        AGREEMENT_NUMBER, AGREEMENT_NEAREST_WORD);

    private ErrorTags() {
    }
}
