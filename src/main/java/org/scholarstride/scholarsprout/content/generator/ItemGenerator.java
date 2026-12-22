package org.scholarstride.scholarsprout.content.generator;

import java.util.Collection;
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

    /** Param: comma-separated codes of the chapters whose scope, taken together, the item stays in (docs#102). */
    String CHAPTERS = "chapters";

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

    /**
     * As {@link #paramsFor(String, int)}, and also inside the scope of {@code chapters}, the chosen chapters that map
     * {@code skill} (docs#102). Without limits per chapter, or with a chapter this generator has no decision for,
     * the same as without chapters.
     */
    default Map<String, String> paramsFor(String skill, int childGrade, Collection<String> chapters) {
        return paramsFor(skill, childGrade);
    }

    /** Whether {@code atom} is in the scope of one of {@code chapters}; true when there are no limits for them. */
    default boolean inScope(String skill, String atom, Collection<String> chapters) {
        return true;
    }
}
