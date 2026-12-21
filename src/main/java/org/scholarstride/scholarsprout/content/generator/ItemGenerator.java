package org.scholarstride.scholarsprout.content.generator;

import java.util.Map;
import java.util.Set;

/**
 * Produces unlimited items for some skills. Rules (design doc, Generator interface):
 * deterministic (randomness only from {@code new SplittableRandom(seed)}, no clock, no locale),
 * every distractor named by a mistake rule whose name is its error tag,
 * and the item records {@code generator {id, version, seed, params}}.
 * A change in output for the same request needs a new {@link #version()}.
 */
public interface ItemGenerator {

    String id();

    int version();

    Set<String> skills();

    GeneratedItem generate(GenRequest request);

    /**
     * Whether items of {@code skill} depend on the child's grade (a skill mapped by chapters in two grades, each with
     * its own limits, docs#60). Only then does the caller look the grade up for {@link #paramsFor}.
     */
    default boolean usesGrade(String skill) {
        return false;
    }

    /**
     * Params to store with an item of {@code skill} for a child in {@code childGrade}, so the item rebuilt for
     * grading is the one served. Empty when the default (lowest) grade's limits apply.
     */
    default Map<String, String> paramsFor(String skill, int childGrade) {
        return Map.of();
    }
}
