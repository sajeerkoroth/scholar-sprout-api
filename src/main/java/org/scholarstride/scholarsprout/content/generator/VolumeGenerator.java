package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.diagram.SolidDiagrams;

/**
 * {@code M.MEAS.VOLUME}, volume by counting 1 cm cubes for Grade 5 (chapter CORDOVA.MME5.C12 O3). Scope: solids built
 * from 1 cm cubes and boxes filled with them, whole centimetres, no formula by name, no litres. Atoms:
 * {@code count-block} (a full block, pictured), {@code count-steps} (piles of different heights, pictured, from
 * difficulty 2), {@code cubes-in-layers} (from 4 also how many layers), {@code fill-a-box} (from 3) and
 * {@code compare-volumes}.
 */
final class VolumeGenerator extends ChapterGenerator {

    static final String SKILL = "M.MEAS.VOLUME";
    private static final String CUBE = "Each small cube is 1 cubic centimetre. ";

    VolumeGenerator() {
        super("volume-cubes", Map.of(SKILL,
            List.of("count-block", "cubes-in-layers", "count-steps", "compare-volumes", "fill-a-box")), Map.of(
                "count-block", "the volume of a block of cubes",
                "cubes-in-layers", "layers of cubes",
                "count-steps", "the volume of stepped shapes",
                "compare-volumes", "comparing volumes",
                "fill-a-box", "filling a box with cubes"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill).subList(0, d == 1 ? 2 : d == 2 ? 4 : 5));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "count-block" -> block(d, rng);
            case "count-steps" -> steps(d, rng);
            case "cubes-in-layers" -> layers(d, rng);
            case "fill-a-box" -> box(d, rng);
            default -> compare(d, rng);
        };
    }

    private static Question block(int d, SplittableRandom rng) {
        int most = d <= 2 ? 3 : d == 3 ? 4 : 5;
        int rows = between(rng, 2, most);
        int cols = between(rng, 2, most);
        int high = between(rng, 2, most);
        int[][] heights = new int[rows][cols];
        for (int[] row : heights) {
            Arrays.fill(row, high);
        }
        int layer = rows * cols;
        int answer = layer * high;
        int faces = layer + rows * high + cols * high;
        Mistakes m = new Mistakes(answer, 1, 999).add(layer, ErrorTags.LAYERS_IGNORED)
            .add(faces, ErrorTags.HIDDEN_CUBES_MISSED).add(rows + cols + high, ErrorTags.DIMENSIONS_ADDED);
        return Question.number("count-block", CUBE + "The block has no gaps inside. What is its volume in cubic centimetres?",
            answer, m, "Count the cubes in the top layer. Then count how many layers there are.",
            "Each layer has " + rows + " × " + cols + " = " + layer + " cubes. There are " + high + " layers: " + layer
                + " × " + high + " = " + answer + ", so the volume is " + answer + " cubic centimetres.")
            .withDiagram(SolidDiagrams.cubes(heights));
    }

    /** Stairs: piles that get lower to the right, the same in every row, or lower towards the front too from 4. */
    private static Question steps(int d, SplittableRandom rng) {
        int cols = between(rng, 2, d <= 2 ? 3 : 4);
        int rows = between(rng, d <= 2 ? 1 : 2, 3);
        int[][] heights = new int[rows][cols];
        int high = between(rng, 2, d <= 2 ? 3 : 4);
        List<String> sums = new ArrayList<>();
        int answer = 0;
        int piles = 0;
        for (int r = 0; r < rows; r++) {
            int sum = 0;
            for (int c = 0; c < cols; c++) {
                int back = r == 0 ? high : heights[r - 1][c];
                int beside = c == 0 ? high : heights[r][c - 1];
                heights[r][c] = r + c == 0 ? high : r == 0 ? Math.max(1, beside - (c == cols - 1 && beside == high ? 1 : rng.nextInt(2)))
                    : d <= 3 ? back : Math.max(1, Math.min(back, beside) - rng.nextInt(2));
                sum += heights[r][c];
                piles++;
            }
            sums.add(Integer.toString(sum));
            answer += sum;
        }
        Mistakes m = new Mistakes(answer, 1, 999).add(piles, ErrorTags.LAYERS_IGNORED)
            .add(rows * cols * high, ErrorTags.SHAPE_TAKEN_AS_FULL).add(answer - 1, ErrorTags.HIDDEN_CUBES_MISSED);
        return Question.number("count-steps", CUBE + "Every cube sits on the table or on another cube. "
                + "What is the volume of this shape in cubic centimetres?", answer, m,
            "Count how many cubes high each pile is, and add the piles.",
            (rows == 1 ? "Pile by pile: " + Arrays.stream(heights[0]).mapToObj(Integer::toString).collect(Collectors.joining(" + "))
                    + " = " + answer
                : "Row by row from the back: " + String.join(" + ", sums) + " = " + answer)
                + ", so the volume is " + answer + " cubic centimetres.").withDiagram(SolidDiagrams.cubes(heights));
    }

    private static Question layers(int d, SplittableRandom rng) {
        int layer = between(rng, 4, d <= 2 ? 10 : 25);
        int high = between(rng, 2, d <= 2 ? 5 : 9);
        int volume = layer * high;
        if (d >= 4 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(high, 1, 999).add(volume - layer, ErrorTags.SUBTRACTED_NOT_SHARED)
                .add(layer, ErrorTags.GROUPS_FOR_SIZE);
            return Question.number("cubes-in-layers", CUBE + "A block has a volume of " + volume
                    + " cubic centimetres. Every layer has " + layer + " cubes. How many layers are there?", high, m,
                "How many times does one layer fit into the whole block?",
                volume + " ÷ " + layer + " = " + high + ", so there are " + high + " layers.");
        }
        Mistakes m = new Mistakes(volume, 1, 999).add(layer + high, ErrorTags.ADD_NOT_MULTIPLY)
            .add(volume - layer, ErrorTags.OFF_BY_ONE_GROUP).add(layer, ErrorTags.LAYERS_IGNORED);
        return Question.number("cubes-in-layers", CUBE + "A block has " + high + " layers with " + layer
                + " cubes in each layer. What is its volume in cubic centimetres?", volume, m,
            "Every layer has the same number of cubes.",
            layer + " × " + high + " = " + volume + ", so the volume is " + volume + " cubic centimetres.");
    }

    private static Question box(int d, SplittableRandom rng) {
        int most = d <= 2 ? 5 : d == 3 ? 6 : d == 4 ? 8 : 10;
        int l = between(rng, 3, most);
        int b = between(rng, 2, l);
        int h = between(rng, 2, most);
        int layer = l * b;
        int answer = layer * h;
        Mistakes m = new Mistakes(answer, 1, 9999).add(layer, ErrorTags.LAYERS_IGNORED)
            .add(l + b + h, ErrorTags.DIMENSIONS_ADDED).add(layer + h, ErrorTags.DIMENSIONS_ADDED);
        return Question.number("fill-a-box", "A box is " + l + " cm long, " + b + " cm wide and " + h
                + " cm high inside. How many 1 cm cubes fill it?", answer, m,
            "First think how many cubes cover the bottom. Then think how many layers fit.",
            "The bottom layer has " + l + " × " + b + " = " + layer + " cubes. There are " + count(h, "layer", "layers") + ": " + layer
                + " × " + h + " = " + answer + " cubes.");
    }

    private static Question compare(int d, SplittableRandom rng) {
        int most = d <= 2 ? 6 : 12;
        int[] a;
        int[] b;
        boolean same = rng.nextInt(4) == 0;
        do {
            a = new int[] {between(rng, 2, 6), between(rng, 3, most)};
            b = new int[] {between(rng, 2, 6), between(rng, 3, most)};
        } while (a[0] == b[0] || a[1] == b[1] || a[0] * a[1] == b[0] * b[1] != same);
        int va = a[0] * a[1];
        int vb = b[0] * b[1];
        String equal = "They have the same volume";
        String answer = same ? equal : va > vb ? "Block A" : "Block B";
        Map<String, String> wrong = new LinkedHashMap<>();
        // A block with more layers, or more cubes in a layer, looks bigger when only that number is compared.
        wrong.put("Block A", ErrorTags.NOT_COMPARED_ALL);
        wrong.put("Block B", ErrorTags.NOT_COMPARED_ALL);
        wrong.put(equal, ErrorTags.NOT_COMPARED_ALL);
        return Question.choice("compare-volumes", "Two blocks are made of the same small cubes. Block A has " + a[0] + " layers of "
                + a[1] + " cubes. Block B has " + b[0] + " layers of " + b[1] + " cubes. Which has the greater volume?", answer, wrong,
            "Work out how many cubes are in each whole block, not just in one layer.",
            "Block A has " + a[0] + " × " + a[1] + " = " + va + " cubes. Block B has " + b[0] + " × " + b[1] + " = " + vb
                + " cubes. " + (same ? equal + "." : answer + " has the greater volume.")).offeringAll();
    }
}
