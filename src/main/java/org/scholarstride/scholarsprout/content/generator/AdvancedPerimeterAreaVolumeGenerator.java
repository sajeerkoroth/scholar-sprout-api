package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Advanced questions for Perimeter, Area and Volume (chapter CORDOVA.MME5.C12, docs#131): several steps or a reason to
 * find, not only bigger numbers. The ten kinds are the samples the owner approved in specs/131-advanced-level.md. Scope:
 * the chapter's, so sides up to 50, areas up to 4 digits, 1 cm cubes, no litres. Every kind is one difficulty, so the
 * requested one only picks the format. Served only by an advanced practice ({@link GeneratorRegistry#ADVANCED}).
 */
final class AdvancedPerimeterAreaVolumeGenerator extends ChapterGenerator {

    static final String PERIM = AreaPerimeterGenerator.PERIM;
    static final String AREA = AreaPerimeterGenerator.AREA;
    static final String VOLUME = VolumeGenerator.SKILL;
    private static final int MAX_ANSWER = 99_999;

    private static final List<String> NAMES = List.of("Asha", "Kabir", "Meera", "Rohan", "Zoya", "Arjun");
    private static final List<String> PLACES = List.of("garden", "park", "pool", "lawn", "playground");
    private static final List<String> SQUARES = List.of("rug", "tile", "photo", "garden", "board", "field");
    private static final List<String> TIMES = List.of("twice", "3 times", "4 times", "5 times");

    AdvancedPerimeterAreaVolumeGenerator() {
        super("advanced-perimeter-area-volume", Map.of(
            PERIM, List.of("fence-with-gate", "corner-cut-out"),
            AREA, List.of("path-around", "wire-reshaped", "sides-scaled", "largest-pen", "same-measure-claim",
                "panels-on-a-wall"),
            VOLUME, List.of("painted-block", "rest-of-the-box")), Map.of(
                "fence-with-gate", "the cost of a fence",
                "corner-cut-out", "the perimeter after a cut",
                "path-around", "the area of a path",
                "wire-reshaped", "one wire, two shapes",
                "sides-scaled", "area when sides grow",
                "largest-pen", "the largest area for a fence",
                "same-measure-claim", "same perimeter or same area",
                "panels-on-a-wall", "covering a wall",
                "painted-block", "cubes hidden inside a block",
                "rest-of-the-box", "filling the rest of a box"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "fence-with-gate" -> fence(rng);
            case "corner-cut-out" -> corner(rng);
            case "path-around" -> path(rng);
            case "wire-reshaped" -> wire(rng);
            case "sides-scaled" -> scaled(rng);
            case "largest-pen" -> pen(rng);
            case "same-measure-claim" -> claim(rng);
            case "panels-on-a-wall" -> panels(rng);
            case "painted-block" -> painted(rng);
            default -> restOfBox(rng);
        };
    }

    private static Question path(SplittableRandom rng) {
        int w = between(rng, 1, 3);
        int l = between(rng, 10, 40);
        int b = between(rng, 6, l - 2);
        int outerL = l + 2 * w;
        int outerB = b + 2 * w;
        int outer = outerL * outerB;
        int answer = outer - l * b;
        String place = pick(rng, PLACES);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add((l + w) * (b + w) - l * b, ErrorTags.SIDES_NOT_DOUBLED)
            .add(2 * (l + b) * w, ErrorTags.PART_LEFT_OUT).add(outer, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(l * b, ErrorTags.PART_LEFT_OUT);
        return Question.number("path-around", "A " + place + " is " + l + " m long and " + b + " m wide. A path " + w
                + " m wide goes all the way round the outside. What is the area of the path, in square m?", answer, m,
            "Draw it. The path makes the " + place + " longer at both ends and wider on both sides.",
            "With the path it is " + outerL + " m by " + outerB + " m: " + outerL + " × " + outerB + " = " + n(outer)
                + ". The " + place + " is " + l + " × " + b + " = " + n(l * b) + ". The path is " + n(outer) + " − "
                + n(l * b) + " = " + n(answer) + " square m.");
    }

    private static Question wire(SplittableRandom rng) {
        int half = between(rng, 1, 6); // how far each side is from the square's
        int s = between(rng, half + 3, 20);
        int l = s + half;
        int b = s - half;
        int p = 4 * s;
        int answer = s * s - l * b;
        Mistakes m = new Mistakes(answer, 0, MAX_ANSWER).add(0, ErrorTags.AREA_PERIMETER_MIXED)
            .add(s * s, ErrorTags.WHOLE_NOT_DIFFERENCE).add(l * b, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(l - b, ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("wire-reshaped", "A wire is bent into a rectangle " + l + " cm by " + b
                + " cm. The same wire is then bent into a square. How many square cm larger is the area of the square?",
            answer, m, "The wire keeps its length, so both shapes have the same perimeter. Find the side of the square first.",
            "The wire is 2 × " + (l + b) + " = " + p + " cm. Each side of the square is " + p + " ÷ 4 = " + s
                + " cm. The areas are " + s + " × " + s + " = " + n(s * s) + " and " + l + " × " + b + " = " + n(l * b)
                + ". " + n(s * s) + " − " + n(l * b) + " = " + answer + " square cm.");
    }

    private static Question fence(SplittableRandom rng) {
        int l = between(rng, 12, 50);
        int b = between(rng, 8, l - 1);
        int gate = between(rng, 2, 5);
        int cost = 5 * between(rng, 4, 19);
        int area = l * b;
        int round = 2 * (l + b);
        int fence = round - gate;
        int answer = fence * cost;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(round * cost, ErrorTags.PART_LEFT_OUT)
            .add((l + b - gate) * cost, ErrorTags.SIDES_NOT_DOUBLED).add((round + gate) * cost, ErrorTags.OPPOSITE_OPERATION)
            .add((area - gate) * cost, ErrorTags.AREA_PERIMETER_MIXED).add(fence, ErrorTags.PART_LEFT_OUT);
        return Question.number("fence-with-gate", "A rectangular field has an area of " + n(area) + " square m and is " + l
                + " m long. A fence goes round it, except for a gate " + gate + " m wide. The fence costs ₹" + cost
                + " for 1 m. How many rupees does it cost?", answer, m,
            "Find the width from the area. Then find the distance round, and leave out the gate.",
            "The width is " + n(area) + " ÷ " + l + " = " + b + " m. The distance round is 2 × " + (l + b) + " = " + round
                + " m. Without the gate it is " + round + " − " + gate + " = " + fence + " m. " + fence + " × " + cost
                + " = " + n(answer) + " rupees.");
    }

    private static Question scaled(SplittableRandom rng) {
        int k = between(rng, 2, 5);
        String times = TIMES.get(k - 2);
        boolean square = rng.nextBoolean();
        String shape = square ? "square " + pick(rng, SQUARES) : "rectangular " + pick(rng, SQUARES);
        int answer = k * k;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(k, ErrorTags.PART_LEFT_OUT)
            .add(2 * k, ErrorTags.ADD_NOT_MULTIPLY).add(4 * k, ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("sides-scaled", "All the sides of a " + shape + " are made " + times
                + " as long. How many times as large is its area now?", answer, m,
            "Try it with a small " + (square ? "square" : "rectangle") + " on squared paper. Both the length and the width grow.",
            "The length is " + times + " as long and the width is " + times + " as long, so the area is " + k + " × " + k
                + " = " + answer + " times as large.");
    }

    private static Question corner(SplittableRandom rng) {
        int l = between(rng, 9, 40);
        int b = between(rng, 7, l - 1);
        int x = between(rng, 2, l / 2);
        int y = between(rng, 2, b / 2);
        if (x == y) { // the piece is called a rectangle
            x++;
        }
        int answer = 2 * (l + b);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(answer - x - y, ErrorTags.PART_LEFT_OUT)
            .add(answer - 2 * (x + y), ErrorTags.OPPOSITE_OPERATION).add(answer + x + y, ErrorTags.OPPOSITE_OPERATION)
            .add(l * b - x * y, ErrorTags.AREA_PERIMETER_MIXED).add(l + b, ErrorTags.SIDES_NOT_DOUBLED);
        return Question.number("corner-cut-out", "A card is " + l + " cm long and " + b + " cm wide. A rectangle " + x
                + " cm by " + y + " cm is cut out of one corner. What is the perimeter of the card now, in cm?", answer, m,
            "Draw the card and go round it with your finger. Which new sides did the cut make?",
            "The cut takes away " + x + " cm and " + y + " cm of the border and makes two new sides of " + x + " cm and " + y
                + " cm, so the perimeter stays the same: 2 × " + (l + b) + " = " + answer + " cm.");
    }

    private static Question pen(SplittableRandom rng) {
        int half = between(rng, 6, 30);
        int fence = 2 * half;
        int a = half / 2;
        int b = half - a;
        int answer = a * b;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add((a - 1) * (b + 1), ErrorTags.NOT_COMPARED_ALL)
            .add(half - 1, ErrorTags.NOT_COMPARED_ALL).add(half * half, ErrorTags.SIDES_NOT_DOUBLED)
            .add(fence, ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("largest-pen", pick(rng, NAMES) + " has " + fence + " m of fence for a rectangular pen and uses "
                + "all of it. Every side is a whole number of metres. What is the largest area the pen can have, in square m?",
            answer, m, "The length and the width together are half of the fence. Try different pairs and compare the areas.",
            "Length and width together are " + fence + " ÷ 2 = " + half + " m. The area is largest when they are "
                + (a == b ? "equal" : "as close as they can be") + ": " + b + " × " + a + " = " + answer + " square m."
                + (a == b ? " A square is a rectangle too." : ""));
    }

    private static Question painted(SplittableRandom rng) {
        int l = between(rng, 4, 7);
        int w = between(rng, 3, Math.min(l, 5));
        int h = between(rng, 3, 5);
        int all = l * w * h;
        int layer = (l - 2) * (w - 2);
        int answer = layer * (h - 2);
        Mistakes m = new Mistakes(answer, 0, MAX_ANSWER).add((l - 1) * (w - 1) * (h - 1), ErrorTags.SIDES_NOT_DOUBLED)
            .add(all - answer, ErrorTags.PAINTED_FACES_MIXED).add(all, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(layer, ErrorTags.LAYERS_IGNORED).add(0, ErrorTags.HIDDEN_CUBES_MISSED);
        return Question.number("painted-block", "A solid block is " + l + " small cubes long, " + w + " wide and " + h
                + " high. All its outside is painted, the bottom too. How many small cubes have no paint on them?", answer, m,
            "Only cubes hidden inside have no paint. Take away the outer cubes at both ends of each direction.",
            "Inside, the block is " + (l - 2) + " long, " + (w - 2) + " wide and " + (h - 2) + " high. One layer has "
                + (l - 2) + " × " + (w - 2) + " = " + count(layer, "cube", "cubes") + ", and " + layer + " × " + (h - 2)
                + " = " + answer + ".");
    }

    private static Question restOfBox(SplittableRandom rng) {
        int l = between(rng, 4, 12);
        int b = between(rng, 3, Math.min(l, 9));
        int h = between(rng, 5, 10);
        int full;
        do {
            full = between(rng, 2, h - 2);
        } while (2 * full == h); // then the cubes already in the box would be the right answer too
        int layer = l * b;
        int left = h - full;
        int answer = layer * left;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(layer * full, ErrorTags.OPPOSITE_OPERATION)
            .add(layer * h, ErrorTags.WHOLE_NOT_DIFFERENCE).add(layer * h - full, ErrorTags.GROUPS_FOR_SIZE)
            .add(layer, ErrorTags.LAYERS_IGNORED);
        return Question.number("rest-of-the-box", "A box is " + l + " cm long, " + b + " cm wide and " + h
                + " cm high inside. " + full + " full layers of 1 cm cubes are in it. How many more cubes fill it?", answer, m,
            "How many cubes make one layer? How many layers are still missing?",
            "One layer has " + l + " × " + b + " = " + layer + " cubes. " + h + " − " + full + " = " + left
                + " layers are missing. " + layer + " × " + left + " = " + answer + " cubes.");
    }

    private static Question panels(SplittableRandom rng) {
        int side = between(rng, 2, 5);
        int across = between(rng, 4, Math.min(10, 50 / side));
        int up = between(rng, 2, across - 1);
        int l = side * across;
        int h = side * up;
        int answer = across * up;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(l * h, ErrorTags.PART_NOT_DIVIDED)
            .add(l * h / side, ErrorTags.PART_NOT_DIVIDED).add(across + up, ErrorTags.ADD_NOT_MULTIPLY)
            .add(l * h / (4 * side), ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("panels-on-a-wall", "A wall is " + l + " m long and " + h + " m high. Square panels with sides of "
                + side + " m cover it with no gaps. How many panels are needed?", answer, m,
            "How many panels fit along the wall? How many rows of panels fit from the floor to the top?",
            "Along the wall: " + l + " ÷ " + side + " = " + across + ". Up the wall: " + h + " ÷ " + side + " = " + up + ". "
                + across + " × " + up + " = " + answer + " panels.");
    }

    /** Someone claims that rectangles alike in one measure are alike in the other; one pair shows that this is wrong. */
    private static Question claim(SplittableRandom rng) {
        boolean samePerimeter = rng.nextBoolean();
        List<int[]> alikeRound = new ArrayList<>(); // l1, b1, l2, b2: same perimeter, another area
        List<int[]> alikeArea = new ArrayList<>();
        List<int[]> neither = new ArrayList<>();
        for (int a = 2; a <= 12; a++) {
            for (int b = 1; b < a; b++) {
                for (int c = 2; c < a; c++) {
                    for (int d = 1; d < c; d++) {
                        boolean round = a + b == c + d;
                        boolean area = a * b == c * d;
                        (round ? alikeRound : area ? alikeArea : neither).add(new int[] {a, b, c, d});
                    }
                }
            }
        }
        int[] right = pick(rng, samePerimeter ? alikeRound : alikeArea);
        int[] other = pick(rng, samePerimeter ? alikeArea : alikeRound);
        int[] none = pick(rng, neither);
        int x = between(rng, 5, 12);
        int y = between(rng, 2, x - 1);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(pair(other), ErrorTags.AREA_PERIMETER_MIXED);
        wrong.put(pair(none), ErrorTags.NOT_ALL_CLUES);
        wrong.put(pair(new int[] {x, y, y, x}), ErrorTags.NOT_ALL_CLUES);
        String same = samePerimeter ? "perimeter" : "area";
        String differs = samePerimeter ? "area" : "perimeter";
        String rounds = "The perimeters are 2 × " + (right[0] + right[1]) + " = " + 2 * (right[0] + right[1]) + " cm and 2 × "
            + (right[2] + right[3]) + " = " + 2 * (right[2] + right[3]) + " cm.";
        String areas = "The areas are " + right[0] + " × " + right[1] + " = " + right[0] * right[1] + " and " + right[2] + " × "
            + right[3] + " = " + right[2] * right[3] + " square cm.";
        String name = pick(rng, NAMES);
        return Question.choice("same-measure-claim", name + " says: \"Rectangles with the same " + same
                + " always have the same " + differs + ".\" Which pair shows that this is wrong? The sides are in cm.",
            pair(right), wrong,
            "Look for two rectangles with the same " + same + " but a different " + differs + ". Work out both for each pair.",
            pair(right) + " have the same " + same + " but a different " + differs + ". " + (samePerimeter
                ? rounds + " " + areas : areas + " " + rounds));
    }

    private static String pair(int[] p) {
        return p[0] + " by " + p[1] + " and " + p[2] + " by " + p[3];
    }
}
