package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Letters, digits and square designs for chapter NCERT.MM5.C10 (docs#60). Letters and digits are drawn from strokes,
 * not a font: in a font the two halves of B, S or X differ a little, so a question about symmetry could be wrong.
 */
public final class SymmetryDiagrams {

    /** Every letter and digit is drawn in a box this wide and high; mirror lines and turns go through its centre. */
    static final double W = 10;
    static final double H = 14;

    /** Strokes: 4 numbers are a straight line x1, y1, x2, y2; 6 are a curve x1, y1, bend x, bend y, x2, y2. */
    static final Map<Character, double[][]> GLYPHS = Map.ofEntries(
        Map.entry('A', new double[][] {{0, 14, 5, 0}, {10, 14, 5, 0}, {2, 8.4, 8, 8.4}}),
        Map.entry('B', new double[][] {{0, 0, 0, 14}, {0, 0, 5, 0}, {0, 7, 5, 7}, {0, 14, 5, 14},
            {5, 0, 9, 0, 9, 3.5}, {9, 3.5, 9, 7, 5, 7}, {5, 7, 9, 7, 9, 10.5}, {9, 10.5, 9, 14, 5, 14}}),
        Map.entry('C', new double[][] {{10, 3, 9, 0, 5, 0}, {5, 0, 0, 0, 0, 7}, {0, 7, 0, 14, 5, 14},
            {5, 14, 9, 14, 10, 11}}),
        Map.entry('D', new double[][] {{0, 0, 0, 14}, {0, 0, 4, 0}, {0, 14, 4, 14}, {4, 0, 10, 0, 10, 7},
            {10, 7, 10, 14, 4, 14}}),
        Map.entry('E', new double[][] {{0, 0, 0, 14}, {0, 0, 9, 0}, {0, 7, 9, 7}, {0, 14, 9, 14}}),
        Map.entry('F', new double[][] {{0, 0, 0, 14}, {0, 0, 9, 0}, {0, 7, 7, 7}}),
        Map.entry('H', new double[][] {{0, 0, 0, 14}, {10, 0, 10, 14}, {0, 7, 10, 7}}),
        Map.entry('J', new double[][] {{8, 0, 8, 10}, {8, 10, 8, 14, 4, 14}, {4, 14, 0, 14, 0, 10}}),
        Map.entry('K', new double[][] {{0, 0, 0, 14}, {9, 0, 0, 7}, {0, 7, 9, 14}}),
        Map.entry('L', new double[][] {{0, 0, 0, 14}, {0, 14, 9, 14}}),
        Map.entry('M', new double[][] {{0, 14, 0, 0}, {0, 0, 5, 8}, {5, 8, 10, 0}, {10, 0, 10, 14}}),
        Map.entry('N', new double[][] {{0, 14, 0, 0}, {0, 0, 10, 14}, {10, 14, 10, 0}}),
        Map.entry('O', loop(0, 0, 10, 14)),
        Map.entry('P', new double[][] {{0, 0, 0, 14}, {0, 0, 5, 0}, {0, 7, 5, 7}, {5, 0, 9, 0, 9, 3.5},
            {9, 3.5, 9, 7, 5, 7}}),
        Map.entry('R', new double[][] {{0, 0, 0, 14}, {0, 0, 5, 0}, {0, 7, 5, 7}, {5, 0, 9, 0, 9, 3.5},
            {9, 3.5, 9, 7, 5, 7}, {4, 7, 9, 14}}),
        Map.entry('S', new double[][] {{10, 3, 9, 0, 5, 0}, {5, 0, 0, 0, 0, 3.5}, {0, 3.5, 0, 7, 5, 7},
            {5, 7, 10, 7, 10, 10.5}, {10, 10.5, 10, 14, 5, 14}, {5, 14, 1, 14, 0, 11}}),
        Map.entry('T', new double[][] {{0, 0, 10, 0}, {5, 0, 5, 14}}),
        Map.entry('U', new double[][] {{0, 0, 0, 9}, {10, 0, 10, 9}, {0, 9, 0, 14, 5, 14}, {10, 9, 10, 14, 5, 14}}),
        Map.entry('V', new double[][] {{0, 0, 5, 14}, {10, 0, 5, 14}}),
        Map.entry('W', new double[][] {{0, 0, 2.5, 14}, {2.5, 14, 5, 5}, {5, 5, 7.5, 14}, {7.5, 14, 10, 0}}),
        Map.entry('X', new double[][] {{0, 0, 10, 14}, {10, 0, 0, 14}}),
        Map.entry('Y', new double[][] {{0, 0, 5, 7}, {10, 0, 5, 7}, {5, 7, 5, 14}}),
        Map.entry('Z', new double[][] {{0, 0, 10, 0}, {10, 0, 0, 14}, {0, 14, 10, 14}}),
        Map.entry('0', loop(1, 0, 9, 14)),
        Map.entry('1', new double[][] {{5, 0, 5, 14}}),
        Map.entry('3', new double[][] {{0, 2, 1, 0, 5, 0}, {5, 0, 9, 0, 9, 3.5}, {9, 3.5, 9, 7, 4, 7},
            {4, 7, 9, 7, 9, 10.5}, {9, 10.5, 9, 14, 5, 14}, {5, 14, 1, 14, 0, 12}}),
        Map.entry('4', new double[][] {{7, 0, 0, 9}, {0, 9, 10, 9}, {7, 0, 7, 14}}),
        Map.entry('6', with(loop(1, 6, 9, 14), new double[] {1, 10, 1, 1, 8, 0})),
        Map.entry('7', new double[][] {{0, 0, 10, 0}, {10, 0, 3, 14}}),
        Map.entry('8', with(loop(1, 0, 9, 7), loop(1, 7, 9, 14))),
        Map.entry('9', with(loop(1, 0, 9, 8), new double[] {9, 4, 9, 13, 2, 14})));

    private SymmetryDiagrams() {
    }

    /** 1–4 letters, digits or numbers of up to 3 digits, drawn large from left to right (two to a row for numbers). */
    public static Diagram glyphs(List<String> words) {
        if (words == null || words.isEmpty() || words.size() > 4) {
            throw new IllegalArgumentException("1–4 letters or numbers");
        }
        int longest = 0;
        for (String w : words) {
            if (w.isEmpty() || w.length() > 3 || w.length() > 1 && !w.chars().allMatch(Character::isDigit)
                || !w.chars().allMatch(c -> GLYPHS.containsKey((char) c))) {
                throw new IllegalArgumentException("cannot draw " + w);
            }
            longest = Math.max(longest, w.length());
        }
        int perRow = longest > 1 ? 2 : 4;
        double scale = longest > 1 ? 3.5 : 4.5;
        double letter = W * scale;
        double gap = 12;
        double box = Math.max(76, longest * letter + (longest - 1) * gap + 28);
        double height = H * scale + 32;
        int cols = Math.min(perRow, words.size());
        int rows = (words.size() + perRow - 1) / perRow;
        double width = Math.max(320, cols * box + 16);
        double left = (width - cols * box) / 2;
        Svg svg = new Svg(width, rows * height + 16);
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            double x0 = left + i % perRow * box;
            double y0 = 8 + i / perRow * height;
            svg.rect(x0 + 3, y0 + 3, box - 6, height - 6, Fill.PAPER);
            double x = x0 + (box - w.length() * letter - (w.length() - 1) * gap) / 2;
            for (char c : w.toCharArray()) {
                for (double[] s : GLYPHS.get(c)) {
                    stroke(svg, s, x, y0 + 16, scale);
                }
                x += letter + gap;
            }
        }
        String alt = (words.size() == 1 ? "Drawn large: " : "Drawn large, in order: ") + Diagrams.join(words) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * 1–5 designs on squares of 3 by 3 or 4 by 4, two to a row, each under its label (null labels for one design
     * alone). A design is its squares row by row from the top: 1 shaded, 0 white, and a letter for a white square with
     * that letter in it.
     */
    public static Diagram designs(List<String> labels, List<String> designs) {
        if (designs == null || designs.isEmpty() || designs.size() > 5
            || labels == null && designs.size() > 1 || labels != null && labels.size() != designs.size()) {
            throw new IllegalArgumentException("1–5 designs, with one label each when there are more than one");
        }
        boolean single = designs.size() == 1;
        int perRow = single ? 1 : 2;
        int rows = (designs.size() + perRow - 1) / perRow;
        double size = single ? 176 : 108;
        double head = labels == null ? 0 : 28;
        double box = size + head + 14;
        Svg svg = new Svg(320, rows * box + 12);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < designs.size(); i++) {
            String d = designs.get(i);
            int n = d.length() == 9 ? 3 : 4;
            if (d.length() != n * n || !d.matches("[01A-D]+")) {
                throw new IllegalArgumentException("not a 3 by 3 or 4 by 4 design: " + d);
            }
            double x0 = (320.0 / perRow - size) / 2 + i % perRow * (320.0 / perRow);
            double y0 = 8 + i / perRow * box + head;
            if (labels != null) {
                Diagrams.checkLabel(labels.get(i));
                svg.text(x0 + size / 2, y0 - 8, labels.get(i), 20, Anchor.MIDDLE);
            }
            double cell = size / n;
            List<String> lines = new ArrayList<>();
            for (int r = 0; r < n; r++) {
                List<String> squares = new ArrayList<>();
                for (int c = 0; c < n; c++) {
                    char sq = d.charAt(r * n + c);
                    svg.rect(x0 + c * cell, y0 + r * cell, cell, cell, sq == '1' ? Fill.SHADE : Fill.PAPER);
                    if (sq > '1') {
                        svg.text(x0 + (c + 0.5) * cell, y0 + (r + 0.5) * cell + 7, String.valueOf(sq), 20,
                            Anchor.MIDDLE);
                    }
                    squares.add(sq == '1' ? "shaded" : sq == '0' ? "white" : "white with letter " + sq);
                }
                lines.add(String.join(", ", squares));
            }
            parts.add((labels == null ? "A design of " : labels.get(i) + ", ") + n + " by " + n
                + " squares, row by row from the top: " + String.join("; ", lines) + ".");
        }
        String alt = String.join(" ", parts);
        return new Diagram(svg.build(alt), alt);
    }

    private static void stroke(Svg svg, double[] s, double x, double y, double k) {
        if (s.length == 4) {
            svg.line(x + s[0] * k, y + s[1] * k, x + s[2] * k, y + s[3] * k, 6);
        } else {
            svg.curve(x + s[0] * k, y + s[1] * k, x + s[2] * k, y + s[3] * k, x + s[4] * k, y + s[5] * k, 6);
        }
    }

    private static double[][] loop(double x0, double y0, double x1, double y1) {
        double cx = (x0 + x1) / 2;
        double cy = (y0 + y1) / 2;
        return new double[][] {{cx, y0, x1, y0, x1, cy}, {x1, cy, x1, y1, cx, y1}, {cx, y1, x0, y1, x0, cy},
            {x0, cy, x0, y0, cx, y0}};
    }

    private static double[][] with(double[][] strokes, double[]... more) {
        List<double[]> all = new ArrayList<>(List.of(strokes));
        all.addAll(List.of(more));
        return all.toArray(double[][]::new);
    }
}
