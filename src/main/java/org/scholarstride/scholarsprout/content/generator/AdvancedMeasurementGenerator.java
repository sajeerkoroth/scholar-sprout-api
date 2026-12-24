package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Advanced questions for Measurement (chapter CORDOVA.MME5.C09, docs#131), the six kinds the owner approved in
 * specs/131-advanced-level.md. Scope: the chapter's, so metric lengths, weights and capacities in whole numbers.
 * Served only by an advanced practice ({@link GeneratorRegistry#ADVANCED}).
 */
final class AdvancedMeasurementGenerator extends ChapterGenerator {

    static final String LENGTH = LengthGenerator.SKILL;
    static final String WEIGHT = WeightCapacityGenerator.WEIGHT;
    static final String CAPACITY = WeightCapacityGenerator.CAPACITY;
    private static final int MAX_ANSWER = 99_999;

    private static final List<String> POSTS = List.of("poles", "trees", "lamp posts", "flags");
    private static final List<String> FOODS = List.of("honey", "jam", "ghee", "pickle");

    AdvancedMeasurementGenerator() {
        super("advanced-measurement", Map.of(
            LENGTH, List.of("poles-in-a-row", "ribbon-left-over"),
            WEIGHT, List.of("half-full-jar", "boxes-on-a-balance"),
            CAPACITY, List.of("tank-with-a-leak", "bottles-from-a-can")), Map.of(
                "poles-in-a-row", "gaps between poles",
                "ribbon-left-over", "what is left after cutting",
                "half-full-jar", "the weight of an empty jar",
                "boxes-on-a-balance", "finding a weight with a balance",
                "tank-with-a-leak", "filling a tank that leaks",
                "bottles-from-a-can", "sharing what is left into bottles"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "poles-in-a-row" -> poles(rng);
            case "ribbon-left-over" -> ribbon(rng);
            case "half-full-jar" -> jar(rng);
            case "boxes-on-a-balance" -> boxes(rng);
            case "tank-with-a-leak" -> tank(rng);
            default -> bottles(rng);
        };
    }

    private static Question poles(SplittableRandom rng) {
        int poles = between(rng, 6, 15);
        int gap = between(rng, 5, 40);
        int gaps = poles - 1;
        int answer = gaps * gap;
        String what = pick(rng, POSTS);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(poles * gap, ErrorTags.COUNTED_BOTH_ENDS)
            .add((poles - 2) * gap, ErrorTags.OFF_BY_ONE_GROUP).add(poles + gap, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("poles-in-a-row", poles + " " + what + " stand in a straight row. Each is " + gap
                + " m from the next. How many metres is it from the first to the last?", answer, m,
            "Draw a short row and count the gaps between the " + what + ".",
            "Between " + poles + " " + what + " there are " + poles + " − 1 = " + gaps + " gaps. " + gaps + " × " + gap
                + " = " + answer + " m.");
    }

    private static Question ribbon(SplittableRandom rng) {
        int metres;
        int piece;
        int pieces;
        int answer;
        do {
            metres = between(rng, 3, 9);
            piece = 5 * between(rng, 5, 19);
            pieces = 100 * metres / piece;
            answer = 100 * metres % piece;
        } while (answer == 0 || answer == pieces); // then the number of pieces would be the right answer too
        int all = 100 * metres;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(pieces, ErrorTags.QUOTIENT_FOR_REMAINDER)
            .add(all - piece, ErrorTags.PART_LEFT_OUT).add(pieces * piece, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(10 * metres % piece, ErrorTags.CONVERSION_FACTOR_WRONG);
        return Question.number("ribbon-left-over", "A " + metres + " m ribbon is cut into as many " + piece
                + " cm pieces as possible. How many cm of ribbon are left over?", answer, m,
            "Change the metres to centimetres first. How much ribbon do all the full pieces use?",
            metres + " m is " + all + " cm. That makes " + pieces + " pieces, which use " + pieces + " × " + piece + " = "
                + pieces * piece + " cm. " + all + " − " + pieces * piece + " = " + answer + " cm are left over.");
    }

    private static Question jar(SplittableRandom rng) {
        int jar;
        int half;
        do {
            jar = 50 * between(rng, 2, 8);
            half = 50 * between(rng, 3, 10);
        } while (jar == half || jar == 2 * half); // then a mistake would give the right answer
        int full = jar + 2 * half;
        int halfFull = jar + half;
        String food = pick(rng, FOODS);
        Mistakes m = new Mistakes(jar, 1, MAX_ANSWER).add(half, ErrorTags.PART_LEFT_OUT)
            .add(2 * half, ErrorTags.WHOLE_NOT_DIFFERENCE).add(full / 2, ErrorTags.HALVED_BOTH);
        return Question.number("half-full-jar", "A full jar of " + food + " weighs " + n(full)
                + " g. The same jar weighs " + n(halfFull) + " g when it is half full. What does the empty jar weigh, in g?",
            jar, m, "The jar itself weighs the same both times. What does half of the " + food + " weigh?",
            n(full) + " − " + n(halfFull) + " = " + half + " g is half of the " + food + ". Take that away from the half full jar: "
                + n(halfFull) + " − " + half + " = " + jar + " g.");
    }

    private static Question boxes(SplittableRandom rng) {
        int boxes;
        int weight;
        int kg;
        do {
            boxes = between(rng, 2, 6);
            weight = pick(rng, List.of(100, 200, 500));
            kg = between(rng, 1, 5);
        } while ((1000 * kg - weight) % boxes != 0);
        int all = 1000 * kg;
        int rest = all - weight;
        int answer = rest / boxes;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(rest, ErrorTags.PART_NOT_DIVIDED)
            .add(rest - boxes, ErrorTags.SUBTRACTED_NOT_SHARED);
        if (all % boxes == 0) {
            m.add(all / boxes, ErrorTags.PART_LEFT_OUT);
        }
        if ((all + weight) % boxes == 0) {
            m.add((all + weight) / boxes, ErrorTags.OPPOSITE_OPERATION);
        }
        return Question.number("boxes-on-a-balance", boxes + " equal boxes and a " + weight
                + " g weight on one side of a balance are as heavy as " + kg
                + " kg on the other side. What does one box weigh, in g?", answer, m,
            "Change the kilograms to grams. Take the small weight off both sides, then share what is left.",
            kg + " kg is " + n(all) + " g. The boxes weigh " + n(all) + " − " + weight + " = " + n(rest) + " g together. "
                + n(rest) + " ÷ " + boxes + " = " + n(answer) + " g.");
    }

    private static Question tank(SplittableRandom rng) {
        int tap;
        int leak;
        int answer;
        int ml;
        do {
            tap = between(rng, 2, 6);
            leak = pick(rng, List.of(200, 250, 400, 500));
            answer = between(rng, 4, 15);
            ml = (1000 * tap - leak) * answer;
        } while (ml % 1000 != 0 || ml < 10_000 || ml > 60_000);
        int litres = ml / 1000;
        int gain = 1000 * tap - leak;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(litres / tap, ErrorTags.PART_LEFT_OUT)
            .add(gain, ErrorTags.STOPPED_AT_UNIT_RATE).add(litres, ErrorTags.PART_NOT_DIVIDED);
        if (ml % (1000 * tap + leak) == 0) {
            m.add(ml / (1000 * tap + leak), ErrorTags.OPPOSITE_OPERATION);
        }
        return Question.number("tank-with-a-leak", "A tap pours " + tap + " l of water a minute into an empty " + litres
                + " l tank. The tank leaks " + leak + " ml a minute. After how many minutes is the tank full?", answer, m,
            "How much more water is in the tank after each minute? Work in millilitres.",
            "Each minute the tank gains " + n(1000 * tap) + " − " + leak + " = " + n(gain) + " ml. " + litres + " l is "
                + n(ml) + " ml. " + n(ml) + " ÷ " + n(gain) + " = " + answer + " minutes.");
    }

    private static Question bottles(SplittableRandom rng) {
        int can;
        int used;
        int bottle;
        int rest;
        do {
            can = between(rng, 5, 20);
            used = 250 * between(rng, 5, 15);
            bottle = pick(rng, List.of(200, 250, 500, 750));
            rest = 1000 * can - used;
        } while (used % 1000 == 0 || rest % bottle != 0);
        int all = 1000 * can;
        int answer = rest / bottle;
        String amount = used / 1000 + " l " + used % 1000 + " ml";
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(all / bottle, ErrorTags.PART_LEFT_OUT)
            .add(rest, ErrorTags.PART_NOT_DIVIDED).add((all - used / 1000 * 1000) / bottle, ErrorTags.SMALL_PART_MISPLACED);
        return Question.number("bottles-from-a-can", "A can holds " + can + " l of milk. " + amount
                + " is used. How many " + bottle + " ml bottles does the rest fill?", answer, m,
            "Work in millilitres. How much milk is still in the can?",
            can + " l is " + n(all) + " ml and " + amount + " is " + n(used) + " ml. " + n(all) + " − " + n(used) + " = "
                + n(rest) + " ml. " + n(rest) + " ÷ " + bottle + " = " + answer + " bottles.");
    }
}
