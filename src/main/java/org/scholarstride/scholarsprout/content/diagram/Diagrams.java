package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Builders for the diagrams generators draw (docs#61): fraction strips, shaded shapes, number lines, block stacks,
 * balances and o'clock clock faces; and for the Grade 2 shapes, patterns, directions and data skills (docs#59) flat
 * shapes, rows of shapes, lines, pictographs and room plans; and for the Grade 5 skills (docs#60) rulers, square
 * grids, fraction walls, bar graphs and scaled pictographs. Each returns a {@link Diagram} with alt text describing exactly what the picture shows, so a child using a
 * screen reader gets the same information; a generator must not rely on a picture to hide what its alt text says.
 * Sizes are in viewBox units; every diagram scales to the screen width. Bad arguments throw
 * {@link IllegalArgumentException}.
 */
public final class Diagrams {

    /** The shapes {@link #shadedShape} can cut into equal parts. */
    public enum Shape { CIRCLE, RECTANGLE }

    /** Which way a balance leans: the heavier side is lower. */
    public enum Tilt { LEFT_DOWN, LEVEL, RIGHT_DOWN }

    /** The flat shapes of the Grade 2 chapters (docs#59): circle, triangle, square and rectangle only. */
    public enum FlatShape {
        CIRCLE, TRIANGLE, SQUARE, RECTANGLE;

        /** The shape's name in lower case, as children say it. */
        public String word() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Which way a triangle's tip points, clockwise from the top (docs#59 turning patterns). */
    public enum Pointing {
        UP, RIGHT, DOWN, LEFT;

        /** The direction in lower case, as children say it. */
        public String word() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The kinds of line in the Grade 2 lines chapter (docs#59): standing, sleeping, slanting or curved. */
    public enum LineKind { VERTICAL, HORIZONTAL, SLANTING, CURVED }

    /** Most shapes in a {@link #shapeRow}: two rows of six. */
    public static final int MAX_SHAPES = 12;

    /** Most shapes in one row of {@link #shapeSteps}. */
    public static final int MAX_ROW_SHAPES = 7;

    /** Most icons in one row of a {@link #pictograph}: the Grade 2 chapter counts to about 15. */
    public static final int MAX_ICONS = 15;

    /** Longest label on a balance pan or under a block stack. */
    public static final int MAX_LABEL = 10;

    /**
     * Widest viewBox a block stack may need. Diagrams are drawn about 340 px wide on a phone, so this keeps them at
     * 70% scale or more; labels that would need more are refused.
     */
    public static final double MAX_WIDTH = 480;

    private Diagrams() {
    }

    /** A strip cut into {@code parts} equal parts (1–12), the first {@code shaded} of them shaded. */
    public static Diagram fractionStrip(int parts, int shaded) {
        checkParts(parts, shaded);
        double x0 = 10;
        double w = 300.0 / parts;
        Svg svg = new Svg(320, 80);
        for (int i = 0; i < parts; i++) {
            svg.rect(x0 + i * w, 20, w, 40, i < shaded ? Fill.SHADE : Fill.PAPER);
        }
        String alt = "A strip cut into " + count(parts, "equal part") + ", with " + shadedPhrase(shaded) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** One strip of a {@link #fractionWall}: cut into {@code parts} equal parts (1–12), the first {@code shaded} shaded. */
    public record Strip(int parts, int shaded) {
    }

    /** Most strips in a {@link #fractionWall}. */
    public static final int MAX_STRIPS = 4;

    /**
     * Strips of the same length (the same whole) one under another, each cut into its own number of equal parts with
     * the first parts shaded, like fraction-kit pieces laid against a whole (chapter NCERT.MM5.C02 O1, O2, O5, O6).
     * 2–{@value #MAX_STRIPS} strips. The alt text gives each strip's parts and shaded parts from the top, which is what
     * the picture shows.
     */
    public static Diagram fractionWall(List<Strip> strips) {
        if (strips == null || strips.size() < 2 || strips.size() > MAX_STRIPS
            || strips.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("a fraction wall has 2–" + MAX_STRIPS + " strips");
        }
        double x0 = 10;
        double height = 40;
        double gap = 12;
        Svg svg = new Svg(320, 20 + strips.size() * height + (strips.size() - 1) * gap);
        List<String> parts = new ArrayList<>();
        for (int r = 0; r < strips.size(); r++) {
            Strip s = strips.get(r);
            checkParts(s.parts(), s.shaded());
            double w = 300.0 / s.parts();
            double y = 10 + r * (height + gap);
            for (int i = 0; i < s.parts(); i++) {
                svg.rect(x0 + i * w, y, w, height, i < s.shaded() ? Fill.SHADE : Fill.PAPER);
            }
            parts.add("strip " + (r + 1) + " is cut into " + count(s.parts(), "equal part") + ", with "
                + shadedPhrase(s.shaded()));
        }
        String alt = strips.size() + " strips of the same length, one under another. From the top, "
            + String.join("; ", parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** A circle or rectangle cut into {@code parts} equal parts (1–12), {@code shaded} of them shaded. */
    public static Diagram shadedShape(Shape shape, int parts, int shaded) {
        checkParts(parts, shaded);
        Svg svg;
        if (shape == Shape.CIRCLE) {
            svg = new Svg(240, 240);
            if (parts == 1) {
                svg.circle(120, 120, 100, shaded == 1 ? Fill.SHADE : Fill.PAPER);
            } else {
                for (int i = 0; i < parts; i++) {
                    svg.sector(120, 120, 100, (double) i / parts, (double) (i + 1) / parts,
                        i < shaded ? Fill.SHADE : Fill.PAPER);
                }
            }
        } else {
            svg = new Svg(320, 180);
            double w = 280.0 / parts;
            for (int i = 0; i < parts; i++) {
                svg.rect(20 + i * w, 20, w, 140, i < shaded ? Fill.SHADE : Fill.PAPER);
            }
        }
        String name = shape == Shape.CIRCLE ? "circle" : "rectangle";
        String alt = "A " + name + " cut into " + count(parts, "equal part") + ", with " + shadedPhrase(shaded) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A number line from {@code from} to {@code to}, each whole step cut into {@code stepsPerUnit} equal steps
     * (at most 20 steps in all). Whole numbers are labelled. {@code dots} are steps (0 = {@code from}) marked with a
     * dot; {@code askAt}, when not null, is a step marked with a question mark.
     */
    public static Diagram numberLine(int from, int to, int stepsPerUnit, List<Integer> dots, Integer askAt) {
        return numberLine(from, to, stepsPerUnit, dots, askAt, 1);
    }

    /**
     * As {@link #numberLine(int, int, int, List, Integer)}, with every whole worth {@code scale} (10, 100, 1,000…):
     * {@code numberLine(45, 46, 10, …, 1000)} runs from 45,000 to 46,000 in steps of 100 (docs#60). Labels use
     * Indian digit grouping. With a scale above 1, each step must be a whole number ({@code scale} divisible by
     * {@code stepsPerUnit}), so the alt text names every marked place as a number.
     */
    public static Diagram numberLine(int from, int to, int stepsPerUnit, List<Integer> dots, Integer askAt,
                                     int scale) {
        if (to <= from || stepsPerUnit < 1 || stepsPerUnit > 12) {
            throw new IllegalArgumentException("a number line needs from < to and 1–12 steps per unit");
        }
        if (scale < 1 || (scale > 1 && scale % stepsPerUnit != 0) || (long) to * scale > 99_999) {
            throw new IllegalArgumentException("a scaled number line needs whole steps and numbers to 99,999");
        }
        long steps = ((long) to - from) * stepsPerUnit;
        if (steps > 20) {
            throw new IllegalArgumentException("a number line has at most 20 steps, not " + steps);
        }
        int n = (int) steps;
        Set<Integer> marked = new TreeSet<>(dots == null ? List.of() : dots);
        for (int d : marked) {
            checkStep(d, n);
        }
        if (askAt != null) {
            checkStep(askAt, n);
        }
        double x0 = 20;
        double w = 300.0 / n;
        double y = 50;
        Svg svg = new Svg(340, 100);
        svg.line(x0 - 10, y, x0 + 310, y, 2);
        // Labels every whole number, or every other one when 1 step = 1 and they would crowd (over 10 steps).
        int labelEvery = stepsPerUnit == 1 && n > 10 ? 2 : 1;
        for (int i = 0; i <= n; i++) {
            double x = x0 + i * w;
            boolean whole = i % stepsPerUnit == 0;
            svg.line(x, y - (whole ? 10 : 6), x, y + (whole ? 10 : 6), 2);
            if (whole && (i / stepsPerUnit) % labelEvery == 0) {
                svg.text(x, y + 36, grouped((from + i / stepsPerUnit) * scale), 20, Anchor.MIDDLE);
            }
        }
        for (int d : marked) {
            svg.circle(x0 + d * w, y, 7, Fill.ACCENT);
        }
        if (askAt != null) {
            svg.text(x0 + askAt * w, y - 18, "?", 24, Anchor.MIDDLE);
        }
        StringBuilder alt = new StringBuilder("A number line from ").append(grouped(from * scale)).append(" to ")
            .append(grouped(to * scale));
        if (scale > 1) {
            alt.append(" in steps of ").append(grouped(scale / stepsPerUnit));
        } else if (stepsPerUnit > 1) {
            alt.append(", with each whole cut into ").append(stepsPerUnit).append(" equal steps");
        }
        alt.append('.');
        if (!marked.isEmpty()) {
            alt.append(marked.size() == 1 ? " A dot is at " : " Dots are at ").append(scale > 1
                ? join(marked.stream().map(s -> grouped(from * scale + s * (scale / stepsPerUnit))).toList())
                : places(marked, from, stepsPerUnit)).append('.');
        }
        if (askAt != null) {
            alt.append(" A question mark is at ").append(scale > 1
                ? grouped(from * scale + askAt * (scale / stepsPerUnit))
                : place(askAt, from, stepsPerUnit)).append('.');
        }
        String text = alt.toString();
        return new Diagram(svg.build(text), text);
    }

    /**
     * Stacks of unit blocks side by side: {@code heights} (1–6 stacks, 0–10 blocks each), with an optional short
     * label under each stack ({@code labels} null, or one per stack).
     */
    public static Diagram blockStack(List<Integer> heights, List<String> labels) {
        if (heights == null || heights.isEmpty() || heights.size() > 6) {
            throw new IllegalArgumentException("a block stack has 1–6 stacks");
        }
        if (labels != null && labels.size() != heights.size()) {
            throw new IllegalArgumentException("one label per stack, or none");
        }
        int max = 0;
        for (int h : heights) {
            if (h < 0 || h > 10) {
                throw new IllegalArgumentException("a stack has 0–10 blocks, not " + h);
            }
            max = Math.max(max, h);
        }
        if (labels != null) {
            labels.forEach(Diagrams::checkLabel);
        }
        double cube = 24;
        double labelSize = 20;
        double floor = 20 + Math.max(max, 1) * cube;
        // Each stack gets a slot wide enough for its blocks and for the longest label, so labels never overlap.
        double slot = cube * 2;
        if (labels != null) {
            for (String label : labels) {
                slot = Math.max(slot, textWidth(label, labelSize));
            }
        }
        double stride = slot + 24;
        double stacks = heights.size() * stride - 24;
        if (stacks + 40 > MAX_WIDTH) {
            throw new IllegalArgumentException("labels too long for " + heights.size()
                + " stacks to stay readable on a phone; use shorter labels or fewer stacks");
        }
        // At least as wide as the other diagrams, so a single stack keeps the same block size on screen.
        double width = Math.max(320, stacks + 40);
        double left = (width - stacks) / 2;
        Svg svg = new Svg(width, floor + (labels == null ? 16 : 40));
        for (int s = 0; s < heights.size(); s++) {
            double centre = left + s * stride + slot / 2;
            for (int b = 0; b < heights.get(s); b++) {
                svg.rect(centre - cube / 2, floor - (b + 1) * cube, cube, cube, Fill.SHADE);
            }
            if (labels != null) {
                svg.text(centre, floor + 30, labels.get(s), labelSize, Anchor.MIDDLE);
            }
        }
        svg.line(10, floor, width - 10, floor, 3);
        StringBuilder alt = new StringBuilder();
        if (heights.size() == 1) {
            alt.append("A stack of ").append(count(heights.get(0), "block"));
            if (labels != null) {
                alt.append(" labelled ").append(labels.get(0));
            }
        } else {
            alt.append(heights.size()).append(" stacks of blocks, from left to right: ");
            List<String> parts = new ArrayList<>();
            for (int s = 0; s < heights.size(); s++) {
                parts.add(count(heights.get(s), "block") + (labels == null ? "" : " (" + labels.get(s) + ")"));
            }
            alt.append(join(parts));
        }
        alt.append('.');
        String text = alt.toString();
        return new Diagram(svg.build(text), text);
    }

    /** A pan balance with a short label on each pan (such as {@code 3 kg} or {@code ?}), leaning as {@code tilt}. */
    public static Diagram balance(String left, String right, Tilt tilt) {
        checkLabel(left);
        checkLabel(right);
        if (tilt == null) {
            throw new IllegalArgumentException("a balance needs a tilt");
        }
        double lean = switch (tilt) {
            case LEFT_DOWN -> 18;
            case LEVEL -> 0;
            case RIGHT_DOWN -> -18;
        };
        // Pans grow to fit their label and move out so they clear the stand (at most 22 wide at pan height, plus 8);
        // the picture widens evenly so both pans stay inside it.
        double half = Math.max(panHalfWidth(left), panHalfWidth(right));
        double arm = Math.max(100, half + 30);
        double width = Math.max(320, 2 * (arm + half) + 12);
        double cx = width / 2;
        double pivot = 70;
        double lx = cx - arm;
        double rx = cx + arm;
        double ly = pivot + lean;
        double ry = pivot - lean;
        Svg svg = new Svg(width, 210);
        svg.polygon(Fill.INK, cx, pivot, cx - 26, 190, cx + 26, 190);
        svg.line(cx - 50, 190, cx + 50, 190, 4);
        svg.line(lx, ly, rx, ry, 5);
        svg.circle(cx, pivot, 6, Fill.PAPER);
        pan(svg, lx, ly, half, left);
        pan(svg, rx, ry, half, right);
        String lean0 = switch (tilt) {
            case LEFT_DOWN -> "The left side is lower.";
            case LEVEL -> "The two sides are level.";
            case RIGHT_DOWN -> "The right side is lower.";
        };
        String alt = "A balance with " + left + " on the left pan and " + right + " on the right pan. " + lean0;
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * An analogue clock face showing {@code hour} o'clock (1–12): the numbers 1 to 12, a short hour hand pointing at
     * the hour and a long minute hand pointing at 12. O'clock only, as the Grade 2 chapter asks (docs#59).
     */
    public static Diagram clock(int hour) {
        if (hour < 1 || hour > 12) {
            throw new IllegalArgumentException("an o'clock time has an hour from 1 to 12, not " + hour);
        }
        double c = 120;
        double r = 100;
        Svg svg = new Svg(240, 240);
        svg.circle(c, c, r, Fill.PAPER);
        for (int i = 1; i <= 12; i++) {
            double a = i / 12.0 * 2 * Math.PI;
            svg.line(c + (r - 10) * Math.sin(a), c - (r - 10) * Math.cos(a), c + r * Math.sin(a),
                c - r * Math.cos(a), 2);
            // Numbers sit on a smaller circle; +7 drops the baseline so a 20-unit number looks centred.
            svg.text(c + (r - 26) * Math.sin(a), c - (r - 26) * Math.cos(a) + 7, Integer.toString(i), 20,
                Anchor.MIDDLE);
        }
        double h = hour / 12.0 * 2 * Math.PI;
        // The minute hand stops just below the 12 so the number stays readable; the hour hand is clearly shorter.
        svg.line(c, c, c + 40 * Math.sin(h), c - 40 * Math.cos(h), 8);
        svg.line(c, c, c, c - 62, 4);
        svg.circle(c, c, 6, Fill.INK);
        String alt = "A clock face with the numbers 1 to 12. The short hour hand points to " + hour
            + " and the long minute hand points to 12.";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * One flat shape, drawn large. The alt text describes its sides and corners without naming it, so a child who
     * cannot see the picture can still answer "which shape is this?".
     */
    public static Diagram flatShape(FlatShape shape) {
        if (shape == null) {
            throw new IllegalArgumentException("a flat shape is needed");
        }
        Svg svg = new Svg(240, 200);
        drawShape(svg, shape, 120, 100, 160);
        String alt = "A flat shape " + description(shape) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * 1–{@value #MAX_SHAPES} small flat shapes in rows of six, read from left to right and top to bottom; a null
     * item is an empty box with a question mark (the next shape in a pattern).
     */
    public static Diagram shapeRow(List<FlatShape> items) {
        if (items == null || items.isEmpty() || items.size() > MAX_SHAPES) {
            throw new IllegalArgumentException("a shape row has 1–" + MAX_SHAPES + " shapes");
        }
        int perRow = 6;
        int rows = (items.size() + perRow - 1) / perRow;
        double cell = 56;
        Svg svg = new Svg(Math.min(items.size(), perRow) * cell + 24, rows * cell + 24);
        List<String> words = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            double cx = 12 + (i % perRow) * cell + cell / 2;
            double cy = 12 + (i / perRow) * cell + cell / 2;
            FlatShape s = items.get(i);
            if (s == null) {
                svg.rect(cx - 20, cy - 20, 40, 40, Fill.PAPER);
                svg.text(cx, cy + 9, "?", 26, Anchor.MIDDLE);
                words.add("a question mark");
            } else {
                drawShape(svg, s, cx, cy, 40);
                words.add(s.word());
            }
        }
        // No digits in this alt text: a question may ask how many of a shape there are.
        String alt = (rows == 1 ? "Shapes from left to right: "
            : "Shapes in two rows, from left to right and top to bottom: ") + join(words) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** 2–4 rows of one shape, a row for each step of a growing pattern, each with 1–{@value #MAX_ROW_SHAPES} shapes. */
    public static Diagram shapeSteps(FlatShape shape, List<Integer> counts) {
        if (shape == null || counts == null || counts.size() < 2 || counts.size() > 4
            || counts.stream().anyMatch(c -> c == null || c < 1 || c > MAX_ROW_SHAPES)) {
            throw new IllegalArgumentException("2–4 rows of 1–" + MAX_ROW_SHAPES + " shapes");
        }
        double cell = 56;
        Svg svg = new Svg(Collections.max(counts) * cell + 24, counts.size() * cell + 24);
        for (int r = 0; r < counts.size(); r++) {
            for (int i = 0; i < counts.get(r); i++) {
                drawShape(svg, shape, 12 + i * cell + cell / 2, 12 + r * cell + cell / 2, 36);
            }
        }
        String alt = "Rows of " + shape.word() + "s from top to bottom. The number in each row: "
            + join(counts.stream().map(String::valueOf).toList()) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * 1–{@value #MAX_SHAPES} narrow triangles in rows of six, each pointing its own way; a null item is an empty box
     * with a question mark.
     */
    public static Diagram turningRow(List<Pointing> items) {
        if (items == null || items.isEmpty() || items.size() > MAX_SHAPES) {
            throw new IllegalArgumentException("a turning row has 1–" + MAX_SHAPES + " triangles");
        }
        int perRow = 6;
        int rows = (items.size() + perRow - 1) / perRow;
        double cell = 56;
        Svg svg = new Svg(Math.min(items.size(), perRow) * cell + 24, rows * cell + 24);
        List<String> words = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            double cx = 12 + (i % perRow) * cell + cell / 2;
            double cy = 12 + (i / perRow) * cell + cell / 2;
            Pointing p = items.get(i);
            if (p == null) {
                svg.rect(cx - 20, cy - 20, 40, 40, Fill.PAPER);
                svg.text(cx, cy + 9, "?", 26, Anchor.MIDDLE);
                words.add("a question mark");
                continue;
            }
            // Much longer than it is wide, so its tip is plain whichever way it points.
            double tip = 21;
            double half = 11;
            switch (p) {
                case UP -> svg.polygon(Fill.SHADE, cx, cy - tip, cx - half, cy + tip, cx + half, cy + tip);
                case RIGHT -> svg.polygon(Fill.SHADE, cx + tip, cy, cx - tip, cy - half, cx - tip, cy + half);
                case DOWN -> svg.polygon(Fill.SHADE, cx, cy + tip, cx - half, cy - tip, cx + half, cy - tip);
                case LEFT -> svg.polygon(Fill.SHADE, cx - tip, cy, cx + tip, cy - half, cx + tip, cy + half);
            }
            words.add(p.word());
        }
        String alt = "Which way each triangle points, from left to right" + (rows == 1 ? ": " : " and top to bottom: ")
            + join(words) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** 1–4 lines; more than one are labelled A, B, C, D from left to right. */
    public static Diagram lines(List<LineKind> kinds) {
        if (kinds == null || kinds.isEmpty() || kinds.size() > 4 || kinds.stream().anyMatch(k -> k == null)) {
            throw new IllegalArgumentException("1–4 lines");
        }
        if (kinds.size() == 1) {
            Svg svg = new Svg(240, 200);
            drawLine(svg, kinds.get(0), 120, 100, 80);
            String alt = capital(lineWords(kinds.get(0))) + ".";
            return new Diagram(svg.build(alt), alt);
        }
        double box = 110;
        Svg svg = new Svg(kinds.size() * box + 10, 170);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            double cx = 5 + i * box + box / 2;
            svg.rect(cx - 50, 10, 100, 110, Fill.PAPER);
            drawLine(svg, kinds.get(i), cx, 65, 40);
            String letter = String.valueOf((char) ('A' + i));
            svg.text(cx, 152, letter, 22, Anchor.MIDDLE);
            parts.add("Line " + letter + " is " + lineWords(kinds.get(i)) + ".");
        }
        String alt = kinds.size() + " lines labelled " + join(letters(kinds.size())) + ". " + String.join(" ", parts);
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A pictograph where one circle stands for one thing (no scaled keys, as the Grade 2 chapter asks): one row per
     * label (1–5 rows), with 0–{@value #MAX_ICONS} circles each, and a key under the rows.
     */
    public static Diagram pictograph(List<String> labels, List<Integer> counts) {
        if (labels == null || counts == null || labels.isEmpty() || labels.size() > 5
            || labels.size() != counts.size()) {
            throw new IllegalArgumentException("a pictograph has 1–5 rows, one count per label");
        }
        labels.forEach(Diagrams::checkLabel);
        for (int c : counts) {
            if (c < 0 || c > MAX_ICONS) {
                throw new IllegalArgumentException("a row has 0–" + MAX_ICONS + " circles, not " + c);
            }
        }
        double labelSize = 18;
        double labelWidth = 0;
        for (String label : labels) {
            labelWidth = Math.max(labelWidth, textWidth(label, labelSize));
        }
        double iconsLeft = 10 + labelWidth + 10;
        double stride = 18;
        double width = Math.max(320, iconsLeft + MAX_ICONS * stride + 10);
        double row = 36;
        Svg svg = new Svg(width, labels.size() * row + 56);
        List<String> parts = new ArrayList<>();
        for (int r = 0; r < labels.size(); r++) {
            double y = 10 + r * row + row / 2;
            svg.text(10, y + 6, labels.get(r), labelSize, Anchor.START);
            for (int i = 0; i < counts.get(r); i++) {
                svg.circle(iconsLeft + i * stride + stride / 2, y, 7, Fill.SHADE);
            }
            parts.add(labels.get(r) + ": " + count(counts.get(r), "circle"));
        }
        double keyY = 10 + labels.size() * row + 26;
        svg.line(10, keyY - 22, width - 10, keyY - 22, 1);
        svg.circle(20, keyY, 7, Fill.SHADE);
        svg.text(36, keyY + 6, "stands for 1", 16, Anchor.START);
        String alt = "A pictograph where each circle stands for 1. " + join(parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** Most icons in one row of a scaled {@link #pictograph(List, List, int, String)}. */
    public static final int MAX_SCALED_ICONS = 12;

    /**
     * A pictograph with a scaled key (chapter NCERT.MM5.C15): each circle stands for {@code scale} (2–10)
     * {@code things}, and a row may end in half a circle when the scale is even. {@code halfIcons} counts each row in
     * half circles, so 7 is 3 and a half circles; 1–6 rows of up to {@value #MAX_SCALED_ICONS} circles.
     */
    public static Diagram pictograph(List<String> labels, List<Integer> halfIcons, int scale, String things) {
        if (labels == null || halfIcons == null || labels.isEmpty() || labels.size() > MAX_ROWS
            || labels.size() != halfIcons.size()) {
            throw new IllegalArgumentException("a pictograph has 1–" + MAX_ROWS + " rows, one count per label");
        }
        labels.forEach(Diagrams::checkLabel);
        checkTitle(things);
        if (scale < 2 || scale > 10) {
            throw new IllegalArgumentException("a circle stands for 2–10, not " + scale);
        }
        for (int h : halfIcons) {
            if (h < 0 || h > 2 * MAX_SCALED_ICONS) {
                throw new IllegalArgumentException("a row has 0–" + MAX_SCALED_ICONS + " circles, not half of " + h);
            }
            if (h % 2 != 0 && scale % 2 != 0) {
                throw new IllegalArgumentException("half circles need an even scale, not " + scale);
            }
        }
        double labelSize = 18;
        double labelWidth = 0;
        for (String label : labels) {
            labelWidth = Math.max(labelWidth, textWidth(label, labelSize));
        }
        int most = (halfIcons.stream().mapToInt(Integer::intValue).max().orElseThrow() + 1) / 2;
        double r = 10;
        double stride = 25;
        double iconsLeft = 10 + labelWidth + 10;
        String key = "stands for " + scale + " " + things;
        double width = Math.max(Math.max(320, iconsLeft + most * stride + 10), 42 + textWidth(key, 18) + 10);
        double row = 36;
        Svg svg = new Svg(width, labels.size() * row + 60);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            double y = 10 + i * row + row / 2;
            svg.text(10, y + 6, labels.get(i), labelSize, Anchor.START);
            int whole = halfIcons.get(i) / 2;
            boolean half = halfIcons.get(i) % 2 != 0;
            for (int k = 0; k < whole; k++) {
                svg.circle(iconsLeft + k * stride + stride / 2, y, r, Fill.SHADE);
            }
            if (half) {
                svg.sector(iconsLeft + whole * stride + stride / 2, y, r, 0.5, 1, Fill.SHADE);
            }
            parts.add(labels.get(i) + ": " + (!half ? count(whole, "circle")
                : whole == 0 ? "half a circle" : whole + " and a half circles"));
        }
        double keyY = 10 + labels.size() * row + 28;
        svg.line(10, keyY - 22, width - 10, keyY - 22, 1);
        svg.circle(22, keyY, r, Fill.SHADE);
        svg.text(42, keyY + 6, key, 18, Anchor.START);
        String alt = "A pictograph where each circle stands for " + scale + " " + things + ". " + join(parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** Most rows of a scaled pictograph and most bars of a {@link #barGraph}: the Grade 5 card's 6 categories. */
    public static final int MAX_ROWS = 6;

    /** Most steps on the axis of a {@link #barGraph}. */
    public static final int MAX_BAR_STEPS = 12;

    /**
     * A vertical bar graph (chapter NCERT.MM5.C15): 1–6 labelled bars, an axis marked from 0 in equal steps of
     * {@code step} with a line across at each, and {@code axisTitle} above it saying what the axis counts. Every
     * value is a whole number of steps, so each bar ends on a line. The axis goes one step past the tallest bar.
     */
    public static Diagram barGraph(String axisTitle, List<String> labels, List<Integer> values, int step) {
        if (labels == null || values == null || labels.isEmpty() || labels.size() > MAX_ROWS
            || labels.size() != values.size()) {
            throw new IllegalArgumentException("a bar graph has 1–" + MAX_ROWS + " bars, one value per label");
        }
        labels.forEach(Diagrams::checkLabel);
        checkTitle(axisTitle);
        if (step < 1) {
            throw new IllegalArgumentException("the axis goes up in steps of 1 or more, not " + step);
        }
        int tallest = 0;
        for (int v : values) {
            if (v < 0 || v % step != 0 || v / step >= MAX_BAR_STEPS) {
                throw new IllegalArgumentException("a bar is 0–" + (MAX_BAR_STEPS - 1) + " steps of " + step
                    + " high, not " + v);
            }
            tallest = Math.max(tallest, v / step);
        }
        int steps = tallest + 1;
        double size = 18;
        double column = 60;
        for (String label : labels) {
            column = Math.max(column, textWidth(label, size) + 8);
        }
        double left = 16 + textWidth(grouped((long) steps * step), size);
        // At least 320 wide, so a graph of few bars is not blown up on a phone.
        column = Math.max(column, (320 - left - 10) / labels.size());
        double width = Math.max(left + labels.size() * column + 10, 20 + textWidth(axisTitle, size));
        if (width > MAX_WIDTH) {
            throw new IllegalArgumentException("the labels are too long for " + labels.size() + " bars");
        }
        double top = 44;
        double stepHeight = 24;
        double bottom = top + steps * stepHeight;
        double right = left + labels.size() * column;
        Svg svg = new Svg(width, bottom + 34);
        svg.text(10, 22, axisTitle, size, Anchor.START);
        for (int i = 0; i <= steps; i++) {
            double y = bottom - i * stepHeight;
            svg.line(left, y, right, y, i == 0 ? 3 : 0.75);
            svg.text(left - 8, y + 6, grouped((long) i * step), size, Anchor.END);
        }
        svg.line(left, top, left, bottom, 3);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            double h = (double) values.get(i) / step * stepHeight;
            double cx = left + i * column + column / 2;
            if (h > 0) {
                svg.rect(cx - 18, bottom - h, 36, h, Fill.SHADE);
            }
            svg.text(cx, bottom + 24, labels.get(i), size, Anchor.MIDDLE);
            parts.add(labels.get(i) + ": " + grouped(values.get(i)));
        }
        String alt = "A bar graph. The axis is labelled " + axisTitle + " and goes up in steps of " + step + ", from 0 to "
            + grouped((long) steps * step) + ". " + join(parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A plan of a room seen from above: a 3 by 3 grid of short labels (row by row from the top; null or blank for
     * an empty square), with N at the top, S at the bottom, W on the left and E on the right.
     */
    public static Diagram plan(List<String> cells) {
        if (cells == null || cells.size() != 9) {
            throw new IllegalArgumentException("a plan has 9 squares, 3 by 3");
        }
        // Squares fit the generator's longest label ("water pot") at full size, so the plan stays readable at phone width.
        double cw = 104;
        double ch = 64;
        double left = 30;
        double top = 34;
        Svg svg = new Svg(left * 2 + 3 * cw, top * 2 + 3 * ch);
        List<String> rows = new ArrayList<>();
        List<String> names = List.of("Top row: ", "Middle row: ", "Bottom row: ");
        for (int r = 0; r < 3; r++) {
            List<String> row = new ArrayList<>();
            for (int c = 0; c < 3; c++) {
                String label = cells.get(r * 3 + c);
                double x = left + c * cw;
                double y = top + r * ch;
                svg.rect(x, y, cw, ch, Fill.PAPER);
                if (label == null || label.isBlank()) {
                    row.add("empty");
                } else {
                    checkLabel(label);
                    // Long labels shrink to fit their square, with 6 units to spare each side.
                    double size = Math.min(PLAN_LABEL_SIZE, (cw - 12) / textWidth(label, 1));
                    svg.text(x + cw / 2, y + ch / 2 + 6, label, size, Anchor.MIDDLE);
                    row.add(label);
                }
            }
            rows.add(names.get(r) + String.join(", ", row) + ".");
        }
        double midX = left + 1.5 * cw;
        double midY = top + 1.5 * ch;
        svg.text(midX, 24, "N", 22, Anchor.MIDDLE);
        svg.text(midX, top + 3 * ch + 28, "S", 22, Anchor.MIDDLE);
        svg.text(left / 2, midY + 8, "W", 22, Anchor.MIDDLE);
        svg.text(left + 3 * cw + left / 2, midY + 8, "E", 22, Anchor.MIDDLE);
        String alt = "A plan of a room seen from above, with north at the top, south at the bottom, west on the left "
            + "and east on the right. " + String.join(" ", rows);
        return new Diagram(svg.build(alt), alt);
    }

    /** Longest ruler drawn: 15 cm with centimetre marks only, 10 cm with millimetre marks (docs#60). */
    public static final int MAX_RULER_CM = 15;
    public static final int MAX_RULER_CM_WITH_MM = 10;

    /**
     * A ruler from 0 to {@code cm} centimetres, numbered at every centimetre, with millimetre marks when {@code mm}
     * is true, and a strip lying along it from {@code startMm} to {@code endMm} (millimetres from 0). Without
     * millimetre marks the strip starts and ends on whole centimetres. For measuring a length (chapter NCERT.MM5.C05
     * O4).
     */
    public static Diagram ruler(int cm, boolean mm, int startMm, int endMm) {
        int max = mm ? MAX_RULER_CM_WITH_MM : MAX_RULER_CM;
        if (cm < 2 || cm > max) {
            throw new IllegalArgumentException("a ruler is 2–" + max + " cm long, not " + cm);
        }
        if (startMm < 0 || endMm <= startMm || endMm > cm * 10) {
            throw new IllegalArgumentException("the strip must lie on the ruler, from " + startMm + " to " + endMm);
        }
        if (!mm && (startMm % 10 != 0 || endMm % 10 != 0)) {
            throw new IllegalArgumentException("without millimetre marks the strip starts and ends on whole cm");
        }
        double left = 24;
        double unit = 420.0 / cm;
        double top = 70;
        Svg svg = new Svg(left * 2 + 420, 150);
        // The strip lies just above the ruler, so its ends line up with the marks.
        svg.rect(left + startMm * unit / 10, 30, (endMm - startMm) * unit / 10, 26, Fill.ACCENT);
        svg.rect(left - 12, top, 420 + 24, 70, Fill.PAPER);
        for (int i = 0; i <= cm * 10; i++) {
            if (!mm && i % 10 != 0) {
                continue;
            }
            double x = left + i * unit / 10;
            double len = i % 10 == 0 ? 22 : i % 5 == 0 ? 15 : 9;
            svg.line(x, top, x, top + len, i % 10 == 0 ? 2 : 1);
            if (i % 10 == 0) {
                svg.text(x, top + 46, Integer.toString(i / 10), 18, Anchor.MIDDLE);
            }
        }
        svg.text(left + 420, top + 64, "cm", 14, Anchor.END);
        String alt = "A ruler marked in centimetres from 0 to " + cm
            + (mm ? ", with 10 small millimetre marks in each centimetre" : "") + ". A strip lies along it from "
            + rulerPlace(startMm) + " to " + rulerPlace(endMm) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** Where a ruler reading is, in words: {@code the 4 cm mark}, or {@code 7 small marks after the 4 cm mark}. */
    private static String rulerPlace(int mm) {
        String mark = "the " + mm / 10 + " cm mark";
        return mm % 10 == 0 ? mark : count(mm % 10, "small mark") + " after " + mark;
    }

    /** A square of a {@link #squareGrid}: empty, shaded, or half shaded (cut corner to corner). */
    public enum Cell { EMPTY, FULL, HALF }

    /** Most squares across or down a {@link #squareGrid}. */
    public static final int MAX_GRID = 12;

    /**
     * A grid of {@code cols} by {@code rows} equal squares (1–{@value #MAX_GRID} each way), {@code cells} given row by
     * row from the top. A half-shaded square is cut corner to corner with its lower-left half shaded. For areas by
     * counting squares (chapter NCERT.MM5.C11 O2, O3). The alt text gives each row's shaded and half-shaded squares,
     * which is what the picture shows.
     */
    public static Diagram squareGrid(int cols, int rows, List<Cell> cells) {
        if (cols < 1 || cols > MAX_GRID || rows < 1 || rows > MAX_GRID) {
            throw new IllegalArgumentException("a grid is 1–" + MAX_GRID + " squares each way");
        }
        if (cells == null || cells.size() != cols * rows || cells.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("a grid needs one cell for each of its " + cols * rows + " squares");
        }
        double size = Math.min(36, 440.0 / cols);
        double margin = 10;
        Svg svg = new Svg(margin * 2 + cols * size, margin * 2 + rows * size);
        List<String> parts = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            int full = 0;
            int half = 0;
            for (int c = 0; c < cols; c++) {
                double x = margin + c * size;
                double y = margin + r * size;
                Cell cell = cells.get(r * cols + c);
                svg.rect(x, y, size, size, cell == Cell.FULL ? Fill.SHADE : Fill.PAPER);
                if (cell == Cell.HALF) {
                    svg.polygon(Fill.SHADE, x, y, x, y + size, x + size, y + size);
                }
                full += cell == Cell.FULL ? 1 : 0;
                half += cell == Cell.HALF ? 1 : 0;
            }
            String row = full == 0 && half == 0 ? "none shaded"
                : full == 0 ? count(half, "half-shaded square")
                : half == 0 ? count(full, "shaded square")
                : count(full, "shaded square") + " and " + count(half, "half-shaded square");
            parts.add("row " + (r + 1) + ": " + row);
        }
        String alt = "A grid of " + cols + " by " + rows + " equal squares. From the top, " + String.join("; ", parts)
            + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** Draws {@code shape} centred on (cx, cy), about {@code size} across. */
    private static void drawShape(Svg svg, FlatShape shape, double cx, double cy, double size) {
        double h = size / 2;
        switch (shape) {
            case CIRCLE -> svg.circle(cx, cy, h, Fill.SHADE);
            case TRIANGLE -> svg.polygon(Fill.SHADE, cx, cy - h, cx - h * 1.1, cy + h, cx + h * 1.1, cy + h);
            case SQUARE -> svg.rect(cx - h, cy - h, size, size, Fill.SHADE);
            // Clearly longer than it is tall, so it is never mistaken for a square.
            case RECTANGLE -> svg.rect(cx - h * 1.35, cy - h * 0.6, size * 1.35, size * 0.6, Fill.SHADE);
        }
    }

    private static String description(FlatShape shape) {
        return switch (shape) {
            case CIRCLE -> "with one curved edge and no corners";
            case TRIANGLE -> "with 3 straight sides and 3 corners";
            case SQUARE -> "with 4 straight sides, all the same length, and 4 corners";
            case RECTANGLE -> "with 4 straight sides, 2 long and 2 short, and 4 corners";
        };
    }

    /** Draws a line of {@code kind} centred on (cx, cy), about {@code half} out from the centre each way. */
    private static void drawLine(Svg svg, LineKind kind, double cx, double cy, double half) {
        switch (kind) {
            case VERTICAL -> svg.line(cx, cy - half, cx, cy + half, 5);
            case HORIZONTAL -> svg.line(cx - half, cy, cx + half, cy, 5);
            case SLANTING -> svg.line(cx - half * 0.7, cy + half * 0.8, cx + half * 0.7, cy - half * 0.8, 5);
            case CURVED -> svg.curve(cx - half, cy + half * 0.5, cx, cy - half * 1.5, cx + half, cy + half * 0.5, 5);
        }
    }

    private static String lineWords(LineKind kind) {
        return switch (kind) {
            case VERTICAL -> "a straight line going straight up and down";
            case HORIZONTAL -> "a straight line lying flat from side to side";
            case SLANTING -> "a straight line that leans to one side";
            case CURVED -> "a line that bends like a bow";
        };
    }

    private static List<String> letters(int n) {
        List<String> letters = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            letters.add(String.valueOf((char) ('A' + i)));
        }
        return letters;
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static final double PAN_LABEL_SIZE = 18;

    /** Label size in a {@link #plan} square, unless the label needs smaller to fit. */
    static final double PLAN_LABEL_SIZE = 16;

    /** Half the width of a pan: 44 at least, more when the label needs it (8 units of padding each side). */
    private static double panHalfWidth(String label) {
        return Math.max(44, textWidth(label, PAN_LABEL_SIZE) / 2 + 8);
    }

    private static void pan(Svg svg, double x, double y, double half, String label) {
        double top = y + 50;
        svg.line(x, y, x - (half - 10), top, 2);
        svg.line(x, y, x + (half - 10), top, 2);
        svg.rect(x - half, top, half * 2, 34, Fill.PAPER);
        svg.text(x, top + 24, label, PAN_LABEL_SIZE, Anchor.MIDDLE);
    }

    /**
     * The drawn width of {@code text} in the bold sans-serif diagrams use, rounded up per character (widths as a
     * share of the font size, from bold Helvetica/Arial and a little over), so space sized from it is never too small.
     */
    static double textWidth(String text, double fontSize) {
        double em = 0;
        for (int i = 0; i < text.length(); i++) {
            em += charWidth(text.charAt(i));
        }
        return em * fontSize;
    }

    private static double charWidth(char c) {
        if ("iljI.,:;'!| ".indexOf(c) >= 0) {
            return 0.32;
        }
        if ("ftr()-/".indexOf(c) >= 0) {
            return 0.42;
        }
        if (c == 'W') {
            return 1.0;
        }
        if (c == 'M' || c == 'm' || c == 'w' || c == '@' || c == '%') {
            return 0.92;
        }
        if (c >= 'A' && c <= 'Z') {
            return 0.8;
        }
        return 0.65;
    }

    private static void checkParts(int parts, int shaded) {
        if (parts < 1 || parts > 12) {
            throw new IllegalArgumentException("1–12 equal parts, not " + parts);
        }
        if (shaded < 0 || shaded > parts) {
            throw new IllegalArgumentException("0–" + parts + " shaded parts, not " + shaded);
        }
    }

    private static void checkStep(int step, int steps) {
        if (step < 0 || step > steps) {
            throw new IllegalArgumentException("step " + step + " is not on a line of " + steps + " steps");
        }
    }

    static void checkLabel(String label) {
        if (label == null || label.isBlank() || label.length() > MAX_LABEL) {
            throw new IllegalArgumentException("a label has 1–" + MAX_LABEL + " characters");
        }
        if (label.chars().anyMatch(c -> c < 0x20 || c == '=')) {
            throw new IllegalArgumentException("a label has no control characters or '='");
        }
    }

    private static void checkTitle(String title) {
        if (title == null || title.isBlank() || title.length() > 30) {
            throw new IllegalArgumentException("a title or key has 1–30 characters");
        }
        if (title.chars().anyMatch(c -> c < 0x20 || c == '=')) {
            throw new IllegalArgumentException("a title or key has no control characters or '='");
        }
    }

    private static String shadedPhrase(int shaded) {
        return shaded == 0 ? "no parts shaded" : shaded == 1 ? "1 part shaded" : shaded + " parts shaded";
    }

    static String count(int n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    /** Where step {@code step} is, in words: a whole number, or "3 steps after 0". */
    private static String place(int step, int from, int stepsPerUnit) {
        int whole = from + step / stepsPerUnit;
        int rest = step % stepsPerUnit;
        if (rest == 0) {
            return Integer.toString(whole);
        }
        return count(rest, "step") + " after " + whole;
    }

    /**
     * A whole number with Indian digit grouping: 4,560, 45,000, 1,20,000. Below 1,000 nothing changes, and below a
     * lakh it is the same as international grouping.
     */
    public static String grouped(long n) {
        String digits = Long.toString(Math.abs(n));
        if (digits.length() <= 3) {
            return Long.toString(n);
        }
        StringBuilder out = new StringBuilder(digits.substring(digits.length() - 3));
        String rest = digits.substring(0, digits.length() - 3);
        while (!rest.isEmpty()) {
            int cut = Math.max(0, rest.length() - 2);
            out.insert(0, rest.substring(cut) + ",");
            rest = rest.substring(0, cut);
        }
        return (n < 0 ? "-" : "") + out;
    }

    private static String places(Set<Integer> steps, int from, int stepsPerUnit) {
        return join(steps.stream().map(s -> place(s, from, stepsPerUnit)).toList());
    }

    static String join(List<String> parts) {
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }
}
