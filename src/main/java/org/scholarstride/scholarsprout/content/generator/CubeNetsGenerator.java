package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.SolidDiagrams;

/**
 * Nets of a cube and solids built from small cubes for Grade 5 (chapter NCERT.MM5.C07 O7, docs#60). Scope from the card:
 * cube nets and views, cuboids and piles of small cubes, and a painted 3 by 3 by 3 cube. Atoms: {@code cube-net} (which
 * pattern folds into a cube), {@code opposite-face}, {@code cube-view} (which two faces are never seen together),
 * {@code count-cubes} and {@code painted-cube}. Difficulty: 1 nets and cuboids of cubes; 2 adds opposite faces and
 * stepped piles; 3 and up adds cube views and the painted cube.
 */
final class CubeNetsGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.NETS";

    /** The 11 nets of a cube, one way round each. */
    static final List<String> NETS = List.of("1000/1111/1000", "1000/1111/0100", "1000/1111/0010", "1000/1111/0001",
        "0100/1111/0100", "0100/1111/0010", "1100/0111/0100", "1100/0111/0010", "1100/0111/0001", "1100/0110/0011",
        "11100/00111");
    /** Patterns of 6 squares that overlap when folded. */
    static final List<String> NOT_NETS = List.of("111/111", "11111/10000", "11111/01000", "11111/00100", "1111/1100",
        "1111/0110", "1111/1001", "1111/1010", "110/111/010", "111/110/100", "111111");
    private static final List<String> LETTERS = List.of("P", "Q", "R", "S", "T", "U");
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");

    CubeNetsGenerator() {
        super("cube-nets-grade5", Map.of(SKILL, List.of("cube-net", "opposite-face", "cube-view", "count-cubes",
            "painted-cube")), Map.of("cube-net", "nets of a cube", "opposite-face", "opposite faces on a net",
            "cube-view", "matching views of a cube to its net", "count-cubes", "counting cubes in a solid",
            "painted-cube", "the painted cube puzzle"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("cube-net", "count-cubes") : d == 2
            ? List.of("cube-net", "count-cubes", "opposite-face") : atoms(SKILL));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "cube-net" -> cubeNet(d, rng);
            case "opposite-face" -> opposite(rng);
            case "cube-view" -> view(rng);
            case "count-cubes" -> countCubes(d, rng);
            default -> painted(rng);
        };
    }

    // Folding

    /**
     * Rolls a cube over the pattern: each square gets the face that lands on it, 0–5 with opposite faces adding to 5.
     * Six different faces mean the pattern folds into a cube.
     */
    static Map<List<Integer>, Integer> fold(String net) {
        String[] rows = net.split("/");
        Map<List<Integer>, Integer> faces = new HashMap<>();
        Deque<int[]> todo = new ArrayDeque<>();
        for (int c = 0; c < rows[0].length() && todo.isEmpty(); c++) {
            if (rows[0].charAt(c) != '0') {
                todo.add(new int[] {0, c, 0, 1, 2});
            }
        }
        while (!todo.isEmpty()) {
            int[] at = todo.remove();
            int r = at[0];
            int c = at[1];
            if (r < 0 || r >= rows.length || c < 0 || c >= rows[r].length() || rows[r].charAt(c) == '0'
                || faces.containsKey(List.of(r, c))) {
                continue;
            }
            int down = at[2];
            int north = at[3];
            int east = at[4];
            faces.put(List.of(r, c), down);
            todo.add(new int[] {r, c + 1, east, north, 5 - down});
            todo.add(new int[] {r, c - 1, 5 - east, north, down});
            todo.add(new int[] {r - 1, c, north, 5 - down, east});
            todo.add(new int[] {r + 1, c, 5 - north, down, east});
        }
        return faces;
    }

    static boolean folds(String net) {
        return new HashSet<>(fold(net).values()).size() == 6;
    }

    /** The pattern turned and flipped at random. */
    private static String anyWayRound(String net, SplittableRandom rng) {
        String now = net;
        for (int i = rng.nextInt(4); i > 0; i--) {
            String[] rows = now.split("/");
            List<String> turned = new ArrayList<>();
            for (int c = 0; c < rows[0].length(); c++) {
                StringBuilder row = new StringBuilder();
                for (int r = rows.length - 1; r >= 0; r--) {
                    row.append(rows[r].charAt(c));
                }
                turned.add(row.toString());
            }
            now = String.join("/", turned);
        }
        if (rng.nextBoolean()) {
            now = String.join("/", List.of(now.split("/")).stream().map(r -> new StringBuilder(r).reverse().toString())
                .toList());
        }
        return now;
    }

    private static Question cubeNet(int d, SplittableRandom rng) {
        boolean oddOne = d >= 3 && rng.nextBoolean();
        List<String> many = new ArrayList<>(oddOne ? NETS : NOT_NETS);
        MulFacts69Generator.shuffle(many, rng);
        int count = d == 1 ? 3 : 4;
        List<String> shown = new ArrayList<>(many.subList(0, count - 1));
        int at = rng.nextInt(count);
        shown.add(at, pick(rng, oddOne ? NOT_NETS : NETS));
        shown.replaceAll(n -> anyWayRound(n, rng));
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            if (i != at) {
                wrong.put("pattern " + (char) ('A' + i), ErrorTags.NET_FACES_OVERLAP);
            }
        }
        String answer = "pattern " + (char) ('A' + at);
        return Question.choice("cube-net", pick(rng, NAMES) + " cuts out these patterns and folds along the lines. "
                + (oddOne ? "Which one does not make a closed cube?" : "Which one makes a closed cube?"), answer, wrong,
            "Choose one square as the bottom and fold the others up in your mind. Do any two land in the same place?",
            oddOne ? "In " + answer + " two squares land on the same face, so one face of the cube stays open."
                : "In " + answer + " every square lands on a different face. In the others, two squares overlap.")
            .withDiagram(SolidDiagrams.nets(shown));
    }

    /** A net with letters on its squares, and for every letter the letter of the opposite face. */
    private record Lettered(String net, Map<String, String> opposite) {
    }

    private static Lettered lettered(SplittableRandom rng) {
        String net = anyWayRound(pick(rng, NETS), rng);
        List<String> letters = new ArrayList<>(LETTERS);
        MulFacts69Generator.shuffle(letters, rng);
        Map<List<Integer>, Integer> faces = fold(net);
        String[] onFace = new String[6];
        StringBuilder text = new StringBuilder();
        String[] rows = net.split("/");
        int next = 0;
        for (int r = 0; r < rows.length; r++) {
            text.append(r == 0 ? "" : "/");
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == '0') {
                    text.append('0');
                } else {
                    String letter = letters.get(next++);
                    onFace[faces.get(List.of(r, c))] = letter;
                    text.append(letter);
                }
            }
        }
        Map<String, String> opposite = new HashMap<>();
        for (int f = 0; f < 6; f++) {
            opposite.put(onFace[f], onFace[5 - f]);
        }
        return new Lettered(text.toString(), opposite);
    }

    private static Question opposite(SplittableRandom rng) {
        Lettered net = lettered(rng);
        String from = pick(rng, LETTERS);
        String answer = net.opposite().get(from);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String l : LETTERS) {
            if (!l.equals(from)) {
                wrong.put(l, ErrorTags.NET_NEIGHBOUR_NOT_OPPOSITE);
            }
        }
        return Question.choice("opposite-face", pick(rng, NAMES) + " folds this net into a cube. Which letter is on the face "
                + "opposite " + from + "?", answer, wrong,
            "Squares that touch on the net are never opposite. In a straight row, skip one square.",
            "When the net is folded, " + answer + " ends up facing " + from + " on the other side of the cube.")
            .withDiagram(SolidDiagrams.net(net.net()));
    }

    private static String pair(String a, String b) {
        return a.compareTo(b) < 0 ? a + " and " + b : b + " and " + a;
    }

    private static Question view(SplittableRandom rng) {
        Lettered net = lettered(rng);
        String from = pick(rng, LETTERS);
        String answer = pair(from, net.opposite().get(from));
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String a : LETTERS) {
            for (String b : LETTERS) {
                if (a.compareTo(b) < 0 && !net.opposite().get(a).equals(b)) {
                    wrong.put(pair(a, b), ErrorTags.NET_NEIGHBOUR_NOT_OPPOSITE);
                }
            }
        }
        return Question.choice("cube-view", pick(rng, NAMES) + " folds this net into a cube and turns it to look at it from "
                + "every corner. Which two letters can never be seen at the same time?", answer, wrong,
            "From a corner you see three faces that touch each other. You never see two opposite faces.",
            "The faces " + answer + " are opposite each other, so they can never be seen together.")
            .withDiagram(SolidDiagrams.net(net.net()));
    }

    // Small cubes

    private static Question countCubes(int d, SplittableRandom rng) {
        boolean cuboid = d == 1 || rng.nextInt(3) == 0;
        int rows = between(rng, 2, d <= 2 ? 3 : 4);
        int cols = between(rng, 2, d <= 2 ? 3 : 4);
        int high = between(rng, 2, d <= 2 ? 3 : 4);
        int[][] heights = new int[rows][cols];
        int answer = 0;
        do {
            answer = 0;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int limit = Math.min(r == 0 ? high : heights[r - 1][c], c == 0 ? high : heights[r][c - 1]);
                    heights[r][c] = cuboid || r + c == 0 ? high : between(rng, Math.max(0, limit - 2), limit);
                    answer += heights[r][c];
                }
            }
        } while (!cuboid && answer == rows * cols * high);
        int piles = 0;
        int seen = 0;
        List<String> rowSums = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            int sum = 0;
            for (int c = 0; c < cols; c++) {
                int h = heights[r][c];
                sum += h;
                piles += h > 0 ? 1 : 0;
                int inFront = r + 1 < rows ? heights[r + 1][c] : 0;
                int beside = c + 1 < cols ? heights[r][c + 1] : 0;
                // A cube can be seen when its top, its front or its right side is not covered.
                for (int z = 0; z < h; z++) {
                    seen += z == h - 1 || z >= inFront || z >= beside ? 1 : 0;
                }
            }
            rowSums.add(Integer.toString(sum));
        }
        Mistakes m = new Mistakes(answer, 1, 99).add(seen, ErrorTags.HIDDEN_CUBES_MISSED)
            .add(piles, ErrorTags.HIDDEN_CUBES_MISSED).add(answer - 1, ErrorTags.HIDDEN_CUBES_MISSED);
        String stem = pick(rng, NAMES) + (cuboid ? " builds a solid block from small cubes, with no gaps inside."
            : " piles up small cubes. Every cube sits on the table or right on top of another cube.")
            + " How many small cubes are there altogether?";
        String why = cuboid ? "Each layer has " + rows + " × " + cols + " = " + rows * cols + " cubes, and there are " + high
                + " layers: " + rows * cols + " × " + high + " = " + answer + "."
            : "Add the piles row by row from the back: " + String.join(" + ", rowSums) + " = " + answer + ".";
        return Question.number("count-cubes", stem, answer, m,
            cuboid ? "Count one layer first. Then think how many layers there are."
                : "Count how high each pile is, and remember the cubes hidden under others.", why)
            .withDiagram(SolidDiagrams.cubes(heights));
    }

    private record Paint(String ask, int answer, String why) {
    }

    private static final List<Paint> PAINT = List.of(
        new Paint("How many of the small cubes have paint on exactly 3 faces?", 8,
            "Only the corner cubes have 3 painted faces, and a cube has 8 corners."),
        new Paint("How many of the small cubes have paint on exactly 2 faces?", 12,
            "They are in the middle of each edge, and a cube has 12 edges."),
        new Paint("How many of the small cubes have paint on exactly 1 face?", 6,
            "There is one in the middle of each face, and a cube has 6 faces."),
        new Paint("How many of the small cubes have no paint at all?", 1,
            "Only the cube right in the centre is hidden from the paint: 1 cube."),
        new Paint("How many of the small cubes have some paint on them?", 26,
            "There are 27 small cubes and only the centre one has no paint: 27 − 1 = 26."),
        new Paint("How many small squares are painted altogether?", 54,
            "Each big face shows 9 small squares, and there are 6 faces: 9 × 6 = 54."));

    private static Question painted(SplittableRandom rng) {
        Paint p = pick(rng, PAINT);
        Mistakes m = new Mistakes(p.answer(), 0, 60);
        for (int other : List.of(8, 12, 6, 1, 27)) {
            m.add(other, ErrorTags.PAINTED_FACES_MIXED);
        }
        m.add(19, ErrorTags.HIDDEN_CUBES_MISSED);
        return Question.number("painted-cube", pick(rng, NAMES) + " builds a large cube, 3 small cubes long, 3 wide and 3 high, "
                + "and paints the whole outside. Then it is taken apart. " + p.ask(), p.answer(), m,
            "Think about where a small cube sits: at a corner, along an edge, in the middle of a face or deep inside.",
            p.why())
            .withDiagram(SolidDiagrams.paintedCube());
    }
}
