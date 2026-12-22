package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/** Maps and numbered grids for chapter NCERT.MM5.C14 (docs#60). Four main directions only; no scale but grid squares. */
public final class MapDiagrams {

    /** Something at column {@code x}, row {@code y}, both counted from the bottom left corner. */
    public record Place(String name, int x, int y) {
    }

    /** The marks of a {@link #keyMap}. */
    public enum Mark {
        CIRCLE, TRIANGLE, SQUARE, CROSS;

        public String word() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Crossings across and up a {@link #streetMap}. */
    public static final int STREETS_ACROSS = 5;
    public static final int STREETS_UP = 4;

    /** Squares across and down a {@link #keyMap}. */
    public static final int KEY_MAP_SIZE = 4;

    /** The sides of a map, clockwise from the top. */
    private static final List<String> SIDES = List.of("top", "right", "bottom", "left");

    /** The colours of the lines on a {@link #metroMap}, in the order they are given. */
    public static final List<String> LINE_COLOURS = List.of("green", "orange", "black");
    private static final List<Fill> LINE_FILLS = List.of(Fill.SHADE, Fill.ACCENT, Fill.INK);

    private MapDiagrams() {
    }

    /**
     * Streets that cross in {@value #STREETS_ACROSS} columns and {@value #STREETS_UP} rows, with name signs on some
     * crossings, a direction arrow and, when {@code route} is not empty, a thick route through the given corners.
     *
     * @param north the side north is on, clockwise from the top (0 top, 1 right, 2 bottom, 3 left)
     */
    public static Diagram streetMap(List<Place> places, List<Place> route, int north) {
        if (places == null || places.isEmpty() || north < 0 || north > 3) {
            throw new IllegalArgumentException("a street map needs places and a north side");
        }
        Set<Integer> used = new HashSet<>();
        for (Place p : places) {
            Diagrams.checkLabel(p.name());
            checkInside(p, STREETS_ACROSS - 1, STREETS_UP - 1);
            if (Diagrams.textWidth(p.name(), 16) > 76 || !used.add(p.x() * 10 + p.y())) {
                throw new IllegalArgumentException("the sign " + p.name() + " does not fit");
            }
        }
        double cw = 84;
        double ch = 56;
        double left = 46;
        double bottom = 84 + (STREETS_UP - 1) * ch;
        Svg svg = new Svg(left * 2 + (STREETS_ACROSS - 1) * cw, bottom + 26);
        for (int i = 0; i < STREETS_ACROSS; i++) {
            svg.line(left + i * cw, bottom, left + i * cw, bottom - (STREETS_UP - 1) * ch, 2);
        }
        for (int j = 0; j < STREETS_UP; j++) {
            svg.line(left, bottom - j * ch, left + (STREETS_ACROSS - 1) * cw, bottom - j * ch, 2);
        }
        for (int i = 1; i < route.size(); i++) {
            Place a = route.get(i - 1);
            Place b = route.get(i);
            checkInside(a, STREETS_ACROSS - 1, STREETS_UP - 1);
            checkInside(b, STREETS_ACROSS - 1, STREETS_UP - 1);
            if ((a.x() == b.x()) == (a.y() == b.y())) {
                throw new IllegalArgumentException("a route goes along the streets");
            }
            svg.line(left + a.x() * cw, bottom - a.y() * ch, left + b.x() * cw, bottom - b.y() * ch, 9, Fill.ACCENT);
        }
        for (Place p : places) {
            sign(svg, left + p.x() * cw, bottom - p.y() * ch, p.name());
        }
        northArrow(svg, left + (STREETS_ACROSS - 1) * cw, 32, north);
        List<String> at = places.stream().map(p -> p.name() + " at column " + (p.x() + 1) + ", row " + (p.y() + 1)).toList();
        StringBuilder alt = new StringBuilder("A street map. The direction arrow shows that north is at the ")
            .append(SIDES.get(north)).append(". Streets cross in ").append(STREETS_ACROSS)
            .append(" columns, counted from the left, and ").append(STREETS_UP)
            .append(" rows, counted from the bottom. Places: ").append(String.join("; ", at)).append('.');
        if (route.size() > 1) {
            alt.append(" A thick route goes from ").append(String.join(" to ", route.stream()
                .map(p -> "column " + (p.x() + 1) + ", row " + (p.y() + 1)).toList())).append('.');
        }
        String text = alt.toString();
        return new Diagram(svg.build(text), text);
    }

    /**
     * A map of {@value #KEY_MAP_SIZE} by {@value #KEY_MAP_SIZE} squares, row by row from the top (null for an empty
     * square), with north at the top and a key that says what each mark stands for.
     *
     * @param key one name for each {@link Mark}, in their order
     */
    public static Diagram keyMap(List<Mark> squares, List<String> key) {
        if (squares == null || squares.size() != KEY_MAP_SIZE * KEY_MAP_SIZE || key == null
            || key.size() != Mark.values().length) {
            throw new IllegalArgumentException("a key map has 16 squares and a name for every mark");
        }
        key.forEach(Diagrams::checkLabel);
        double cell = 50;
        double left = 60;
        double top = 34;
        Svg svg = new Svg(320, top + KEY_MAP_SIZE * cell + 92);
        List<String> rows = new ArrayList<>();
        for (int r = 0; r < KEY_MAP_SIZE; r++) {
            List<String> row = new ArrayList<>();
            for (int c = 0; c < KEY_MAP_SIZE; c++) {
                svg.rect(left + c * cell, top + r * cell, cell, cell, Fill.PAPER);
                Mark m = squares.get(r * KEY_MAP_SIZE + c);
                if (m != null) {
                    mark(svg, m, left + (c + 0.5) * cell, top + (r + 0.5) * cell);
                }
                row.add(m == null ? "empty" : m.word());
            }
            rows.add("row " + (r + 1) + ": " + String.join(", ", row));
        }
        northArrow(svg, 290, 60, 0);
        List<String> parts = new ArrayList<>();
        for (Mark m : Mark.values()) {
            int i = m.ordinal();
            double x = 30 + i % 2 * 150;
            double y = top + KEY_MAP_SIZE * cell + 28 + i / 2 * 38;
            mark(svg, m, x, y);
            svg.text(x + 20, y + 6, key.get(i), 18, Anchor.START);
            parts.add("a " + m.word() + " stands for a " + key.get(i));
        }
        String alt = "A map of 4 by 4 squares with north at the top. The key says that " + Diagrams.join(parts)
            + ". From the top, " + String.join("; ", rows) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A metro map: three lines ({@link #LINE_COLOURS}) that all run from the station {@code from} to the station
     * {@code change}, with {@code between} (1–5 each) stations in between; line {@code tail} goes on from there for
     * {@code more} (1–3) stations and ends at {@code end}. The small stations have no names.
     */
    public static Diagram metroMap(String from, String change, String end, List<Integer> between, int tail, int more) {
        if (between == null || between.size() != 3 || between.stream().anyMatch(b -> b < 1 || b > 5) || tail < 0
            || tail > 2 || more < 1 || more > 3) {
            throw new IllegalArgumentException("three lines with 1–5 stations between, and 1–3 stations after");
        }
        for (String name : List.of(from, change, end)) {
            Diagrams.checkLabel(name);
            if (Diagrams.textWidth(name, 18) > 84) {
                throw new IllegalArgumentException("the station name " + name + " is too long");
            }
        }
        double x0 = 96;
        double x1 = 296;
        double x2 = 420;
        double y = 90;
        Svg svg = new Svg(474, 226);
        // The line that goes on is the straight one in the middle; the others bend over and under it.
        double bend = -56;
        for (int i = 0; i < 3; i++) {
            Fill colour = LINE_FILLS.get(i);
            int n = between.get(i);
            if (i == tail) {
                svg.line(x0, y, x2, y, 6, colour);
                for (int s = 1; s <= n; s++) {
                    svg.circle(x0 + (x1 - x0) * s / (n + 1), y, 6, Fill.PAPER);
                }
                for (int s = 1; s < more; s++) {
                    svg.circle(x1 + (x2 - x1) * s / more, y, 6, Fill.PAPER);
                }
            } else {
                svg.line(x0, y, x0 + 36, y + bend, 6, colour);
                svg.line(x0 + 36, y + bend, x1 - 36, y + bend, 6, colour);
                svg.line(x1 - 36, y + bend, x1, y, 6, colour);
                for (int s = 1; s <= n; s++) {
                    svg.circle(x0 + 36 + (x1 - x0 - 72) * (s - 0.5) / n, y + bend, 6, Fill.PAPER);
                }
                bend = -bend;
            }
        }
        for (double x : new double[] {x0, x1, x2}) {
            svg.circle(x, y, 10, Fill.PAPER);
        }
        svg.text(x0 - 14, y + 6, from, 18, Anchor.END);
        svg.text(x1 + 8, y - 18, change, 18, Anchor.START);
        svg.text(x2, y + 32, end, 18, Anchor.MIDDLE);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            double kx = 14 + i * 156;
            svg.line(kx, 200, kx + 30, 200, 6, LINE_FILLS.get(i));
            svg.text(kx + 38, 206, LINE_COLOURS.get(i) + " line", 18, Anchor.START);
            parts.add("the " + LINE_COLOURS.get(i) + " line has " + Diagrams.count(between.get(i), "station")
                + " in between");
        }
        String alt = "A metro map with three lines from " + from + " to " + change + ": " + Diagrams.join(parts)
            + ". Only the " + LINE_COLOURS.get(tail) + " line goes on after " + change + ", " + (more == 1
            ? "straight to " + end : "with " + Diagrams.count(more - 1, "station") + " in between, to " + end) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A grid of lines numbered 0 to {@code size} (5–12) across the bottom and up the side, with a dot and a name sign
     * at each place. No two places share a row, so signs never cover each other.
     */
    public static Diagram numberedGrid(int size, List<Place> places) {
        if (size < 5 || size > 12 || places == null || places.isEmpty()) {
            throw new IllegalArgumentException("a numbered grid goes to 5–12 and shows at least one place");
        }
        double cell = Math.max(32, 280.0 / size);
        double left = 36;
        double top = 20;
        double bottom = top + size * cell;
        double right = left + size * cell;
        Svg svg = new Svg(right + 20, bottom + 34);
        for (int i = 0; i <= size; i++) {
            svg.line(left + i * cell, top, left + i * cell, bottom, i == 0 ? 3 : 1);
            svg.line(left, bottom - i * cell, right, bottom - i * cell, i == 0 ? 3 : 1);
            svg.text(left + i * cell, bottom + 24, Integer.toString(i), 17, Anchor.MIDDLE);
            svg.text(left - 10, bottom - i * cell + 6, Integer.toString(i), 17, Anchor.END);
        }
        Set<Integer> rows = new HashSet<>();
        List<String> parts = new ArrayList<>();
        for (Place p : places) {
            Diagrams.checkLabel(p.name());
            checkInside(p, size, size);
            if (!rows.add(p.y())) {
                throw new IllegalArgumentException("two places in row " + p.y());
            }
            double x = left + p.x() * cell;
            double y = bottom - p.y() * cell;
            double w = Diagrams.textWidth(p.name(), 16) + 8;
            double sx = x + 10 + w <= right + 18 ? x + 10 : x - 10 - w;
            svg.rect(sx, y - 12, w, 24, Fill.PAPER);
            svg.text(sx + w / 2, y + 6, p.name(), 16, Anchor.MIDDLE);
            svg.circle(x, y, 6, Fill.ACCENT);
            parts.add(p.name() + " at column " + p.x() + ", row " + p.y());
        }
        String alt = "A grid with columns numbered 0 to " + size + " along the bottom and rows numbered 0 to " + size
            + " up the side. " + String.join("; ", parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    private static void checkInside(Place p, int maxX, int maxY) {
        if (p.x() < 0 || p.x() > maxX || p.y() < 0 || p.y() > maxY) {
            throw new IllegalArgumentException(p + " is off the map");
        }
    }

    private static void sign(Svg svg, double x, double y, String name) {
        double w = Diagrams.textWidth(name, 16) + 6;
        svg.rect(x - w / 2, y - 13, w, 26, Fill.PAPER);
        svg.text(x, y + 6, name, 16, Anchor.MIDDLE);
    }

    /** An arrow pointing to the north side, with N at its tip. */
    private static void northArrow(Svg svg, double x, double y, int side) {
        double dx = side == 1 ? 1 : side == 3 ? -1 : 0;
        double dy = side == 0 ? -1 : side == 2 ? 1 : 0;
        // The arrow is 24 long, with the letter beyond its tip; both stay within 32 of (x, y).
        svg.line(x - 14 * dx, y - 14 * dy, x + 2 * dx, y + 2 * dy, 4);
        svg.polygon(Fill.INK, x + 10 * dx, y + 10 * dy, x - 7 * dy, y - 7 * dx, x + 7 * dy, y + 7 * dx);
        svg.text(x + 21 * dx, y + 21 * dy + 6, "N", 18, Anchor.MIDDLE);
    }

    private static void mark(Svg svg, Mark mark, double x, double y) {
        switch (mark) {
            case CIRCLE -> svg.circle(x, y, 13, Fill.SHADE);
            case TRIANGLE -> svg.polygon(Fill.ACCENT, x, y - 14, x - 14, y + 11, x + 14, y + 11);
            case SQUARE -> svg.rect(x - 11, y - 11, 22, 22, Fill.INK);
            case CROSS -> {
                svg.line(x - 11, y - 11, x + 11, y + 11, 5);
                svg.line(x - 11, y + 11, x + 11, y - 11, 5);
            }
        }
    }
}
