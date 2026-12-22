package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.List;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Nets of a cube and solids built from small cubes for chapter NCERT.MM5.C07 (docs#60). A net is written as rows of
 * squares split by {@code /}: 0 no square, 1 a square, a letter a square with that letter on it.
 */
public final class SolidDiagrams {

    private SolidDiagrams() {
    }

    /** One net, drawn large, with the letters on its squares. */
    public static Diagram net(String net) {
        Svg svg = new Svg(280, 220);
        draw(svg, net, 140, 110, 250, 200);
        String alt = "A net of 6 equal squares. " + describe(net);
        return new Diagram(svg.build(alt), alt);
    }

    /** 2–4 patterns of squares labelled A, B, C, D, two to a row. */
    public static Diagram nets(List<String> nets) {
        if (nets.size() < 2 || nets.size() > 4) {
            throw new IllegalArgumentException("2–4 nets");
        }
        double box = 172;
        Svg svg = new Svg(320, (nets.size() + 1) / 2 * box + 6);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < nets.size(); i++) {
            String label = String.valueOf((char) ('A' + i));
            double cx = 80 + i % 2 * 160;
            double top = i / 2 * box;
            svg.text(cx, top + 24, label, 20, Anchor.MIDDLE);
            draw(svg, nets.get(i), cx, top + 102, 140, 132);
            parts.add("Pattern " + label + ". " + describe(nets.get(i)));
        }
        String alt = "Patterns of 6 equal squares. " + String.join(" ", parts);
        return new Diagram(svg.build(alt), alt);
    }

    private static void draw(Svg svg, String net, double cx, double cy, double w, double h) {
        String[] rows = net.split("/");
        int cols = rows[0].length();
        if (net.chars().filter(c -> c == '1' || Character.isUpperCase(c)).count() != 6
            || !net.matches("[01A-Z]+(/[01A-Z]+)*") || List.of(rows).stream().anyMatch(r -> r.length() != cols)) {
            throw new IllegalArgumentException("not 6 squares in even rows: " + net);
        }
        double cell = Math.min(52, Math.min(w / cols, h / rows.length));
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < cols; c++) {
                char sq = rows[r].charAt(c);
                if (sq == '0') {
                    continue;
                }
                double x = cx + (c - cols / 2.0) * cell;
                double y = cy + (r - rows.length / 2.0) * cell;
                svg.rect(x, y, cell, cell, sq == '1' ? Fill.SHADE : Fill.PAPER);
                if (sq != '1') {
                    svg.text(x + cell / 2, y + cell / 2 + 8, String.valueOf(sq), 22, Anchor.MIDDLE);
                }
            }
        }
    }

    private static String describe(String net) {
        String[] rows = net.split("/");
        List<String> parts = new ArrayList<>();
        for (int r = 0; r < rows.length; r++) {
            List<String> squares = new ArrayList<>();
            for (int c = 0; c < rows[r].length(); c++) {
                char sq = rows[r].charAt(c);
                if (sq != '0') {
                    squares.add((sq == '1' ? "" : sq + " in ") + "column " + (c + 1));
                }
            }
            parts.add("Row " + (r + 1) + ": " + Diagrams.join(squares) + ".");
        }
        return String.join(" ", parts);
    }

    /**
     * Piles of small cubes on a table, seen from above one corner. {@code heights} are the piles row by row from the
     * back; no pile may be taller than one behind it or to its left, so the top of every pile can be seen.
     */
    public static Diagram cubes(int[][] heights) {
        return cubes(heights, false);
    }

    /** A 3 by 3 by 3 cube of small cubes with paint on the whole outside, so its top is coloured too. */
    public static Diagram paintedCube() {
        return cubes(new int[][] {{3, 3, 3}, {3, 3, 3}, {3, 3, 3}}, true);
    }

    private static Diagram cubes(int[][] heights, boolean painted) {
        int rows = heights.length;
        int cols = rows == 0 ? 0 : heights[0].length;
        if (rows < 1 || rows > 5 || cols < 1 || cols > 5 || heights[0][0] < 1 || heights[0][0] > 5) {
            throw new IllegalArgumentException("1–5 rows, columns and cubes high");
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (heights[r].length != cols || heights[r][c] < 0 || r > 0 && heights[r][c] > heights[r - 1][c]
                    || c > 0 && heights[r][c] > heights[r][c - 1]) {
                    throw new IllegalArgumentException("a pile would be hidden");
                }
            }
        }
        int high = heights[0][0];
        double u = Math.min(46, Math.min(220 / ((rows + cols) / 2.0 + high), 280 / ((rows + cols) * 0.866)));
        double dx = u * 0.866;
        double width = 300;
        double x0 = width / 2 + (rows - cols) * dx / 2;
        double y0 = 10 + high * u;
        Svg svg = new Svg(width, y0 + (rows + cols) * u / 2 + 10);
        List<String> parts = new ArrayList<>();
        // From the back corner to the front, bottom to top, so nearer cubes cover farther ones.
        for (int sum = 0; sum <= rows + cols - 2; sum++) {
            for (int r = Math.max(0, sum - cols + 1); r <= Math.min(rows - 1, sum); r++) {
                int c = sum - r;
                for (int z = 0; z < heights[r][c]; z++) {
                    double x = x0 + (c - r) * dx;
                    double y = y0 + (c + r) * u / 2 - (z + 1) * u;
                    svg.polygon(painted ? Fill.SHADE : Fill.PAPER, x, y, x + dx, y + u / 2, x, y + u, x - dx, y + u / 2);
                    svg.polygon(Fill.SHADE, x - dx, y + u / 2, x, y + u, x, y + 2 * u, x - dx, y + 1.5 * u);
                    svg.polygon(Fill.ACCENT, x + dx, y + u / 2, x, y + u, x, y + 2 * u, x + dx, y + 1.5 * u);
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            List<String> piles = new ArrayList<>();
            for (int h : heights[r]) {
                piles.add(Integer.toString(h));
            }
            parts.add("Row " + (r + 1) + ": " + String.join(", ", piles) + ".");
        }
        String alt = "Small equal cubes in piles on a table, seen from above one corner. The number of cubes in each pile, "
            + "row by row from the back: " + String.join(" ", parts) + (painted ? " The whole outside is painted." : "");
        return new Diagram(svg.build(alt), alt);
    }
}
