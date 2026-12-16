package org.scholarstride.scholarsprout.content.generator;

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
}
