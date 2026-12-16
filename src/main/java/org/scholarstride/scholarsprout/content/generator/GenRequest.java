package org.scholarstride.scholarsprout.content.generator;

import java.util.Map;

/**
 * What to generate. The same request always gives the same item.
 *
 * @param seed       the only source of randomness (later: hash of child, session and slot)
 * @param skill      skill code the item must practise
 * @param difficulty 1-5, see the design doc's Difficulty scale
 * @param params     optional, e.g. {@code atom=7x8} to ask for one fact
 */
public record GenRequest(long seed, String skill, int difficulty, Map<String, String> params) {

    public GenRequest {
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("difficulty must be 1-5, was " + difficulty);
        }
        params = params == null ? Map.of() : Map.copyOf(params);
    }

    public GenRequest(long seed, String skill, int difficulty) {
        this(seed, skill, difficulty, Map.of());
    }
}
