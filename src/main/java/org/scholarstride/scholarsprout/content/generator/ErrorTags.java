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

    public static final Set<String> ALL = Set.of(NEIGHBOUR_FACT, ADD_NOT_MULTIPLY, SWAPPED_DIGITS,
        OFF_BY_ONE_GROUP, AI_AY_SWAP, LONG_A_A_E, VOWEL_DROPPED, VOWEL_TEAM_SWAP, MAGIC_E_FOR_TEAM);

    private ErrorTags() {
    }
}
