package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.NUM.ORDINAL}, positions first to tenth (chapter NCERT.JM2.C01, a boat race). Scope: first to tenth.
 * Atoms by difficulty:
 * <ol>
 *   <li>{@code position-word}: boats finish in this order (5 boats); which came third?</li>
 *   <li>{@code name-position}: in which place did the green boat finish? (5 boats)</li>
 *   <li>{@code position-word} with 8–10 boats</li>
 *   <li>{@code name-position} with 8–10 boats</li>
 *   <li>{@code after-position}: which place comes just after sixth?</li>
 * </ol>
 * Wrong options: one place either side, and the place counted from the other end.
 */
final class OrdinalGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.ORDINAL";
    static final List<String> ATOMS = List.of("position-word", "name-position", "after-position");
    static final List<String> ORDINALS = List.of("first", "second", "third", "fourth", "fifth", "sixth", "seventh",
        "eighth", "ninth", "tenth");
    static final List<String> COLOURS = List.of("red", "blue", "green", "yellow", "pink", "orange", "purple",
        "white", "black", "brown");

    OrdinalGenerator() {
        super("ordinal-10", Map.of(SKILL, ATOMS), Map.of(
            "position-word", "finding who is in each place",
            "name-position", "naming places in a line",
            "after-position", "the order of places"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1, 3 -> "position-word";
            case 2, 4 -> "name-position";
            default -> "after-position";
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        if (atom.equals("after-position")) {
            return after(rng);
        }
        int size = d <= 2 ? 5 : between(rng, 8, 10);
        List<String> boats = new ArrayList<>(COLOURS);
        MulFacts69Generator.shuffle(boats, rng);
        boats = boats.subList(0, size);
        // Not the middle of an odd line, where counting from the end gives the same boat.
        int p;
        do {
            p = rng.nextInt(size);
        } while (size - 1 - p == p);
        int fromEnd = size - 1 - p;
        String race = "Boats finish a race in this order: " + String.join(", ", boats) + ". ";
        String explanation = "Count from the front of the list: the " + boats.get(p) + " boat came " + ORDINALS.get(p) + ".";
        Map<String, String> wrong = new LinkedHashMap<>();
        if (atom.equals("position-word")) {
            wrong.put(boats.get(fromEnd), ErrorTags.COUNTED_FROM_END);
            putIf(wrong, boats, p + 1, ErrorTags.OFF_BY_ONE);
            putIf(wrong, boats, p - 1, ErrorTags.OFF_BY_ONE);
            return Question.choice("position-word", race + "Which boat came " + ORDINALS.get(p) + "?",
                boats.get(p), wrong, "Start counting from the front of the list.", explanation);
        }
        wrong.put(ORDINALS.get(fromEnd), ErrorTags.COUNTED_FROM_END);
        putIf(wrong, ORDINALS.subList(0, size), p + 1, ErrorTags.OFF_BY_ONE);
        putIf(wrong, ORDINALS.subList(0, size), p - 1, ErrorTags.OFF_BY_ONE);
        return Question.choice("name-position", race + "In which place did the " + boats.get(p) + " boat finish?",
            ORDINALS.get(p), wrong, "Start counting from the front of the list.", explanation);
    }

    private static Question after(SplittableRandom rng) {
        int p = between(rng, 1, 8);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(ORDINALS.get(p - 1), ErrorTags.WRONG_DIRECTION);
        wrong.put(ORDINALS.get(p), ErrorTags.OFF_BY_ONE);
        if (p + 2 <= 9) {
            wrong.put(ORDINALS.get(p + 2), ErrorTags.OFF_BY_ONE);
        }
        return Question.choice("after-position", "Which place comes just after " + ORDINALS.get(p) + "?",
            ORDINALS.get(p + 1), wrong, "Say the places in order: first, second, and keep going.",
            ORDINALS.get(p + 1) + " comes just after " + ORDINALS.get(p) + ".");
    }

    private static void putIf(Map<String, String> wrong, List<String> list, int i, String tag) {
        if (i >= 0 && i < list.size()) {
            wrong.putIfAbsent(list.get(i), tag);
        }
    }
}
