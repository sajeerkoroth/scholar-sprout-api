package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Cell;

/**
 * {@code M.MEAS.PERIM} and {@code M.MEAS.AREA} (chapter NCERT.MM5.C11, docs#60). Scope: cm and m, areas in square cm
 * and square m; rectangles, squares and shapes made of them; sides up to 50, areas up to 4 digits; no triangle or
 * circle formulas, no unit conversion of area.
 * <ul>
 *   <li>Perimeter: {@code add-sides} (3–5 sides), {@code rectangle-formula} (2 × length + 2 × breadth),
 *       {@code square-formula} (4 × side), {@code given-perimeter} (a side from the perimeter).</li>
 *   <li>Area: {@code count-squares} and {@code approximate-area} (shaded and half-shaded squares on a drawn grid),
 *       {@code length-times-breadth}, {@code missing-side}, {@code composite-shape} (two rectangles joined, or one
 *       cut out of another), {@code same-area-different-perimeter} (a choice of rectangles).</li>
 * </ul>
 */
final class AreaPerimeterGenerator extends ChapterGenerator {

    static final String PERIM = "M.MEAS.PERIM";
    static final String AREA = "M.MEAS.AREA";
    static final int MAX_SIDE = 50;
    static final int MAX_AREA = 9999;

    private static final List<String> PLACES = List.of("garden", "playground", "field", "pond", "farm", "park");
    private static final List<String> THINGS = List.of("table top", "rug", "notebook cover", "photo frame", "tile",
        "quilt", "board");

    AreaPerimeterGenerator() {
        super("area-perimeter", Map.of(
            PERIM, List.of("add-sides", "rectangle-formula", "square-formula", "given-perimeter"),
            AREA, List.of("count-squares", "approximate-area", "length-times-breadth", "missing-side",
                "composite-shape", "same-area-different-perimeter")), Map.of(
            "add-sides", "adding the sides",
            "rectangle-formula", "the perimeter of a rectangle",
            "square-formula", "the perimeter of a square",
            "given-perimeter", "finding a side from the perimeter",
            "count-squares", "counting squares",
            "approximate-area", "counting whole and half squares",
            "length-times-breadth", "length times breadth",
            "missing-side", "finding a side from the area",
            "composite-shape", "areas of shapes made of rectangles",
            "same-area-different-perimeter", "same area, different perimeter"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(PERIM)) {
            return switch (d) {
                case 1 -> "add-sides";
                case 2 -> pick(rng, List.of("add-sides", "rectangle-formula", "square-formula"));
                case 3 -> pick(rng, List.of("rectangle-formula", "square-formula"));
                default -> pick(rng, List.of("rectangle-formula", "square-formula", "given-perimeter"));
            };
        }
        return switch (d) {
            case 1 -> "count-squares";
            case 2 -> pick(rng, List.of("count-squares", "approximate-area", "length-times-breadth"));
            case 3 -> pick(rng, List.of("approximate-area", "length-times-breadth", "missing-side"));
            case 4 -> pick(rng, List.of("length-times-breadth", "missing-side", "composite-shape",
                "same-area-different-perimeter"));
            default -> pick(rng, List.of("missing-side", "composite-shape", "same-area-different-perimeter"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "add-sides" -> addSides(d, rng);
            case "rectangle-formula" -> rectanglePerimeter(d, rng);
            case "square-formula" -> squarePerimeter(d, rng);
            case "given-perimeter" -> givenPerimeter(rng);
            case "count-squares" -> countSquares(d, rng);
            case "approximate-area" -> approximate(d, rng);
            case "length-times-breadth" -> lengthTimesBreadth(d, rng);
            case "missing-side" -> missingSide(d, rng);
            case "composite-shape" -> composite(rng);
            default -> sameArea(rng);
        };
    }

    /** Most for a side at this difficulty. */
    private static int side(int d) {
        return d <= 2 ? 20 : MAX_SIDE;
    }

    /** Something measured in {@code unit}: a place in metres, a thing you can hold in centimetres. */
    private static String thing(String unit, SplittableRandom rng) {
        return pick(rng, unit.equals("m") ? PLACES : THINGS);
    }

    private static String unit(SplittableRandom rng) {
        return rng.nextBoolean() ? "cm" : "m";
    }

    private static Question addSides(int d, SplittableRandom rng) {
        int count = d == 1 ? 3 : between(rng, 3, 5);
        String unit = "m";
        List<Integer> sides = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            sides.add(between(rng, 3, side(d)));
        }
        int total = sides.stream().mapToInt(Integer::intValue).sum();
        Mistakes m = new Mistakes(total, 1, MAX_AREA);
        for (int s : sides) {
            m.add(total - s, ErrorTags.PART_LEFT_OUT);
        }
        List<String> parts = sides.stream().map(s -> s + " " + unit).toList();
        String place = pick(rng, PLACES);
        return Question.number("add-sides", "A " + place + " has " + count + " sides of " + list(parts)
                + ". What is its perimeter, in metres?", total, m,
            "The perimeter is the length all the way round the border. Add every side.",
            String.join(" + ", sides.stream().map(String::valueOf).toList()) + " = " + total + " m.");
    }

    private static Question rectanglePerimeter(int d, SplittableRandom rng) {
        int l = between(rng, 3, side(d));
        int b;
        do {
            b = between(rng, 2, side(d));
        } while (b == l);
        int length = Math.max(l, b);
        int breadth = Math.min(l, b);
        String u = unit(rng);
        int answer = 2 * (length + breadth);
        Mistakes m = new Mistakes(answer, 1, MAX_AREA).add(length + breadth, ErrorTags.SIDES_NOT_DOUBLED)
            .add(length * breadth, ErrorTags.AREA_PERIMETER_MIXED).add(2 * length + breadth, ErrorTags.PART_LEFT_OUT);
        return Question.number("rectangle-formula", "A " + thing(u, rng) + " is a rectangle " + length + " " + u
                + " long and " + breadth + " " + u + " wide. What is its perimeter, in " + Units.name(u) + "?",
            answer, m, "A rectangle has two long sides and two short sides. Add all four.",
            "2 × " + length + " + 2 × " + breadth + " = " + 2 * length + " + " + 2 * breadth + " = " + answer + " "
                + u + ".");
    }

    private static Question squarePerimeter(int d, SplittableRandom rng) {
        int s = between(rng, 3, side(d));
        String u = unit(rng);
        int answer = 4 * s;
        Mistakes m = new Mistakes(answer, 1, MAX_AREA).add(2 * s, ErrorTags.SIDES_NOT_DOUBLED)
            .add(s * s, ErrorTags.AREA_PERIMETER_MIXED).add(3 * s, ErrorTags.PART_LEFT_OUT);
        return Question.number("square-formula", "A square " + thing(u, rng) + " has sides of " + s + " " + u
                + ". What is its perimeter, in " + Units.name(u) + "?", answer, m,
            "A square has four sides, all the same length.",
            "4 × " + s + " = " + answer + " " + u + ".");
    }

    private static Question givenPerimeter(SplittableRandom rng) {
        String u = unit(rng);
        if (rng.nextInt(3) == 0) {
            int s = between(rng, 3, MAX_SIDE);
            int p = 4 * s;
            Mistakes m = new Mistakes(s, 1, MAX_AREA).add(p / 2, ErrorTags.SIDES_NOT_DOUBLED)
                .add(p - s, ErrorTags.OPPOSITE_OPERATION);
            return Question.number("given-perimeter", "A square has a perimeter of " + p + " " + u
                    + ". How long is each side, in " + Units.name(u) + "?", s, m,
                "All four sides of a square are the same length, and together they make the perimeter.",
                p + " ÷ 4 = " + s + " " + u + ".");
        }
        int length = between(rng, 6, MAX_SIDE);
        int breadth = between(rng, 2, length - 1);
        int p = 2 * (length + breadth);
        Mistakes m = new Mistakes(breadth, 1, MAX_AREA).add(p - length, ErrorTags.SIDES_NOT_DOUBLED)
            .add(p - 2 * length, ErrorTags.SIDES_NOT_DOUBLED);
        return Question.number("given-perimeter", "A rectangle has a perimeter of " + p + " " + u + ". It is "
                + length + " " + u + " long. How wide is it, in " + Units.name(u) + "?", breadth, m,
            "The perimeter goes round two lengths and two breadths. Take away both lengths, then share what is left "
                + "between the two breadths.",
            p + " − 2 × " + length + " = " + (p - 2 * length) + ", and " + (p - 2 * length) + " ÷ 2 = " + breadth
                + " " + u + ".");
    }

    /** One to three rectangles of shaded squares on a grid, overlapping or not. */
    private static boolean[] blob(int cols, int rows, int blocks, SplittableRandom rng) {
        boolean[] on = new boolean[cols * rows];
        for (int k = 0; k < blocks; k++) {
            int w = between(rng, 1, Math.max(1, cols - 2));
            int h = between(rng, 1, Math.max(1, rows - 1));
            int x = between(rng, 0, cols - w);
            int y = between(rng, 0, rows - h);
            for (int r = y; r < y + h; r++) {
                for (int c = x; c < x + w; c++) {
                    on[r * cols + c] = true;
                }
            }
        }
        return on;
    }

    /** The length of the border round the shaded squares, in sides of a square. */
    static int border(boolean[] on, int cols, int rows) {
        int edges = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!on[r * cols + c]) {
                    continue;
                }
                edges += (r == 0 || !on[(r - 1) * cols + c]) ? 1 : 0;
                edges += (r == rows - 1 || !on[(r + 1) * cols + c]) ? 1 : 0;
                edges += (c == 0 || !on[r * cols + c - 1]) ? 1 : 0;
                edges += (c == cols - 1 || !on[r * cols + c + 1]) ? 1 : 0;
            }
        }
        return edges;
    }

    private static Question countSquares(int d, SplittableRandom rng) {
        int cols = d == 1 ? 5 : between(rng, 6, Diagrams.MAX_GRID);
        int rows = d == 1 ? 4 : between(rng, 5, 8);
        boolean[] on;
        int area;
        do {
            on = blob(cols, rows, d == 1 ? 1 : between(rng, 2, 3), rng);
            area = count(on);
        } while (area < 4 || area > (d == 1 ? 12 : 40));
        int perimeter = border(on, cols, rows);
        List<Cell> cells = new ArrayList<>();
        for (boolean b : on) {
            cells.add(b ? Cell.FULL : Cell.EMPTY);
        }
        String u = unit(rng);
        Mistakes m = new Mistakes(area, 1, MAX_AREA).add(perimeter, ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("count-squares", "Each square of the grid is 1 square " + u + ". What is the area of "
                + "the shaded shape, in square " + u + "?", area, m,
            "Count the shaded squares, row by row, so you do not miss one or count one twice.",
            "There are " + area + " shaded squares, so the area is " + area + " square " + u + ".")
            .withDiagram(Diagrams.squareGrid(cols, rows, cells));
    }

    private static int count(boolean[] on) {
        int n = 0;
        for (boolean b : on) {
            n += b ? 1 : 0;
        }
        return n;
    }

    private static Question approximate(int d, SplittableRandom rng) {
        int cols = between(rng, 6, d <= 3 ? 8 : Diagrams.MAX_GRID);
        int rows = between(rng, 5, 8);
        boolean[] on;
        do {
            on = blob(cols, rows, between(rng, 1, 2), rng);
        } while (count(on) < 3 || count(on) > 30);
        List<Integer> edge = new ArrayList<>();
        for (int i = 0; i < on.length; i++) {
            int r = i / cols;
            int c = i % cols;
            boolean next = (r > 0 && on[i - cols]) || (r < rows - 1 && on[i + cols]) || (c > 0 && on[i - 1])
                || (c < cols - 1 && on[i + 1]);
            if (!on[i] && next) {
                edge.add(i);
            }
        }
        MulFacts69Generator.shuffle(edge, rng);
        int halves = Math.min(edge.size() / 2 * 2, 2 * between(rng, 1, d <= 3 ? 3 : 5));
        if (halves == 0) {
            return approximate(d, rng);
        }
        List<Cell> cells = new ArrayList<>(Collections.nCopies(on.length, Cell.EMPTY));
        for (int i = 0; i < on.length; i++) {
            if (on[i]) {
                cells.set(i, Cell.FULL);
            }
        }
        for (int i : edge.subList(0, halves)) {
            cells.set(i, Cell.HALF);
        }
        int full = count(on);
        int area = full + halves / 2;
        Mistakes m = new Mistakes(area, 1, MAX_AREA).add(full + halves, ErrorTags.HALF_SQUARES_MISCOUNTED)
            .add(full, ErrorTags.HALF_SQUARES_MISCOUNTED);
        return Question.number("approximate-area", "Each square of the grid is 1 square cm. Two half squares make "
                + "one whole square. What is the area of the shaded shape, in square cm?", area, m,
            "Count the whole squares first. Then count the half squares and put them together in twos.",
            full + " whole squares and " + halves + " half squares: " + full + " + " + halves + " ÷ 2 = " + area
                + " square cm.")
            .withDiagram(Diagrams.squareGrid(cols, rows, cells));
    }

    private static Question lengthTimesBreadth(int d, SplittableRandom rng) {
        String u = unit(rng);
        boolean square = rng.nextInt(3) == 0;
        int length = between(rng, 3, d <= 2 ? 12 : MAX_SIDE);
        int breadth = square ? length : between(rng, 2, d <= 2 ? 10 : MAX_SIDE);
        if (!square && breadth == length) {
            breadth--;
        }
        int area = length * breadth;
        Mistakes m = new Mistakes(area, 1, MAX_AREA).add(2 * (length + breadth), ErrorTags.AREA_PERIMETER_MIXED)
            .add(length + breadth, ErrorTags.ADD_NOT_MULTIPLY);
        String stem = square
            ? "A square " + thing(u, rng) + " has sides of " + length + " " + u + ". What is its area, in square "
                + u + "?"
            : "A rectangular " + thing(u, rng) + " is " + length + " " + u + " long and " + breadth + " " + u
                + " wide. What is its area, in square " + u + "?";
        return Question.number("length-times-breadth", stem, area, m,
            square ? "The area of a square is side × side." : "The area of a rectangle is length × breadth.",
            length + " × " + breadth + " = " + n(area) + " square " + u + ".");
    }

    private static Question missingSide(int d, SplittableRandom rng) {
        String u = unit(rng);
        int length = between(rng, 3, d <= 3 ? 12 : MAX_SIDE);
        int breadth = between(rng, 2, d <= 3 ? 12 : MAX_SIDE);
        int area = length * breadth;
        Mistakes m = new Mistakes(breadth, 1, MAX_AREA).add(area - length, ErrorTags.OPPOSITE_OPERATION)
            .add(area / 2 - length, ErrorTags.AREA_PERIMETER_MIXED);
        return Question.number("missing-side", "A rectangle has an area of " + n(area) + " square " + u + ". It is "
                + length + " " + u + " long. How wide is it, in " + Units.name(u) + "?", breadth, m,
            "Area = length × breadth. Which number times the length gives the area?",
            n(area) + " ÷ " + length + " = " + breadth + ", because " + length + " × " + breadth + " = " + n(area)
                + ".");
    }

    private static Question composite(SplittableRandom rng) {
        if (rng.nextBoolean()) {
            int l1 = between(rng, 5, 30);
            int b1 = between(rng, 3, 20);
            int l2 = between(rng, 2, 20);
            int b2 = between(rng, 2, 15);
            int answer = l1 * b1 + l2 * b2;
            Mistakes m = new Mistakes(answer, 1, MAX_AREA).add(l1 * b1, ErrorTags.PART_LEFT_OUT)
                .add(l2 * b2, ErrorTags.PART_LEFT_OUT).add(l1 + b1 + l2 + b2, ErrorTags.ADD_NOT_MULTIPLY);
            return Question.number("composite-shape", "A floor is made of two rectangles side by side: one is "
                    + l1 + " m by " + b1 + " m and the other is " + l2 + " m by " + b2 + " m. What is the area of the "
                    + "whole floor, in square m?", answer, m,
                "Find the area of each rectangle, then put them together.",
                l1 + " × " + b1 + " = " + n(l1 * b1) + " and " + l2 + " × " + b2 + " = " + n(l2 * b2) + ". "
                    + n(l1 * b1) + " + " + n(l2 * b2) + " = " + n(answer) + " square m.");
        }
        int l1 = between(rng, 8, MAX_SIDE);
        int b1 = between(rng, 6, 40);
        int l2 = between(rng, 2, l1 - 3);
        int b2 = between(rng, 2, b1 - 3);
        int answer = l1 * b1 - l2 * b2;
        Mistakes m = new Mistakes(answer, 1, MAX_AREA).add(l1 * b1 + l2 * b2, ErrorTags.OPPOSITE_OPERATION)
            .add(l1 * b1, ErrorTags.PART_LEFT_OUT);
        return Question.number("composite-shape", "A garden is " + l1 + " m long and " + b1 + " m wide. A pond "
                + l2 + " m by " + b2 + " m is dug in it. What is the area of the garden without the pond, in square m?",
            answer, m, "Find the area of the whole garden, then take away the area of the pond.",
            l1 + " × " + b1 + " = " + n(l1 * b1) + " and " + l2 + " × " + b2 + " = " + n(l2 * b2) + ". "
                + n(l1 * b1) + " − " + n(l2 * b2) + " = " + n(answer) + " square m.");
    }

    private static String rect(int a, int b) {
        return Math.max(a, b) + " cm by " + Math.min(a, b) + " cm";
    }

    /**
     * Which rectangle has the same area as the one given but a different perimeter, or the same perimeter but a
     * different area. Exactly one option fits; the others have the other property kept instead, or one row more or
     * less.
     */
    private static Question sameArea(SplittableRandom rng) {
        boolean keepArea = rng.nextBoolean();
        while (true) {
            int l = between(rng, 3, 12);
            int b = between(rng, 2, l);
            int area = l * b;
            int half = l + b;
            List<int[]> sameArea = new ArrayList<>();
            List<int[]> samePerim = new ArrayList<>();
            for (int x = 1; x <= 24; x++) {
                for (int y = 1; y <= x; y++) {
                    boolean original = x == l && y == b;
                    if (original) {
                        continue;
                    }
                    if (x * y == area && x + y != half) {
                        sameArea.add(new int[] {x, y});
                    }
                    if (x + y == half && x * y != area) {
                        samePerim.add(new int[] {x, y});
                    }
                }
            }
            List<int[]> right = keepArea ? sameArea : samePerim;
            List<int[]> trap = keepArea ? samePerim : sameArea;
            if (right.isEmpty() || trap.isEmpty()) {
                continue;
            }
            int[] answer = pick(rng, right);
            String answerText = rect(answer[0], answer[1]);
            Map<String, String> wrong = new LinkedHashMap<>();
            int[] t = pick(rng, trap);
            wrong.put(rect(t[0], t[1]), ErrorTags.AREA_PERIMETER_MIXED);
            for (int[] o : List.of(new int[] {l + 1, b}, new int[] {l, b + 1}, new int[] {l - 1, b})) {
                boolean fits = keepArea ? o[0] * o[1] == area && o[0] + o[1] != half
                    : o[0] + o[1] == half && o[0] * o[1] != area;
                boolean otherFits = keepArea ? o[0] + o[1] == half && o[0] * o[1] != area
                    : o[0] * o[1] == area && o[0] + o[1] != half;
                if (o[0] >= 1 && o[1] >= 1 && !fits && !otherFits && !(o[0] == l && o[1] == b)) {
                    wrong.putIfAbsent(rect(o[0], o[1]), ErrorTags.OFF_BY_ONE_GROUP);
                }
            }
            wrong.remove(answerText);
            if (wrong.size() < 2) {
                continue;
            }
            String given = rect(l, b);
            String stem = "Which rectangle has the same " + (keepArea ? "area" : "perimeter") + " as a " + given
                + " rectangle, but a different " + (keepArea ? "perimeter" : "area") + "?";
            return Question.choice("same-area-different-perimeter", stem, rect(answer[0], answer[1]), wrong,
                "Work out the area (length × breadth) and the perimeter (2 × length + 2 × breadth) of each one.",
                "A " + given + " rectangle has area " + area + " square cm and perimeter " + 2 * half + " cm. A "
                    + rect(answer[0], answer[1]) + " rectangle has area " + answer[0] * answer[1]
                    + " square cm and perimeter " + 2 * (answer[0] + answer[1]) + " cm.");
        }
    }

    private static String list(List<String> parts) {
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }
}
