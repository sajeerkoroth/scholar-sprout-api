package org.scholarstride.scholarsprout.practice;

import java.util.Map;
import java.util.UUID;

/**
 * Which item a session slot serves, by stable codes only: a static item by {@code id} + {@code version}, a generated
 * item by {@code generator} + {@code generatorVersion} + {@code seed} + {@code params}. Enough to rebuild the item
 * (generated items are never stored). Stored as JSON in {@code practice_session.current_item}.
 *
 * @param seed for a static item, only the display order of its options
 */
record ItemRef(String kind, UUID id, Integer version, String generator, Integer generatorVersion, long seed,
               Map<String, String> params, int difficulty) {

    static final String STATIC = "STATIC";
    static final String GENERATED = "GENERATED";

    static ItemRef ofStatic(UUID id, int version, long seed, int difficulty) {
        return new ItemRef(STATIC, id, version, null, null, seed, Map.of(), difficulty);
    }

    static ItemRef ofGenerated(String generator, int generatorVersion, long seed, Map<String, String> params,
                               int difficulty) {
        return new ItemRef(GENERATED, null, null, generator, generatorVersion, seed, params, difficulty);
    }

    boolean isStatic() {
        return STATIC.equals(kind);
    }
}
