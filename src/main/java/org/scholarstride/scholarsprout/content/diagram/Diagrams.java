package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Builders for the diagrams generators draw (docs#61): fraction strips, shaded shapes, number lines, block stacks,
 * balances and o'clock clock faces. Each returns a {@link Diagram} with alt text describing exactly what the picture shows, so a child using a
 * screen reader gets the same information; a generator must not rely on a picture to hide what its alt text says.
 * Sizes are in viewBox units; every diagram scales to the screen width. Bad arguments throw
 * {@link IllegalArgumentException}.
 */
public final class Diagrams {

    /** The shapes {@link #shadedShape} can cut into equal parts. */
    public enum Shape { CIRCLE, RECTANGLE }

    /** Which way a balance leans: the heavier side is lower. */
    public enum Tilt { LEFT_DOWN, LEVEL, RIGHT_DOWN }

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
        if (to <= from || stepsPerUnit < 1 || stepsPerUnit > 12) {
            throw new IllegalArgumentException("a number line needs from < to and 1–12 steps per unit");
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
                svg.text(x, y + 36, Integer.toString(from + i / stepsPerUnit), 20, Anchor.MIDDLE);
            }
        }
        for (int d : marked) {
            svg.circle(x0 + d * w, y, 7, Fill.ACCENT);
        }
        if (askAt != null) {
            svg.text(x0 + askAt * w, y - 18, "?", 24, Anchor.MIDDLE);
        }
        StringBuilder alt = new StringBuilder("A number line from ").append(from).append(" to ").append(to);
        if (stepsPerUnit > 1) {
            alt.append(", with each whole cut into ").append(stepsPerUnit).append(" equal steps");
        }
        alt.append('.');
        if (!marked.isEmpty()) {
            alt.append(marked.size() == 1 ? " A dot is at " : " Dots are at ").append(places(marked, from,
                stepsPerUnit)).append('.');
        }
        if (askAt != null) {
            alt.append(" A question mark is at ").append(place(askAt, from, stepsPerUnit)).append('.');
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

    private static final double PAN_LABEL_SIZE = 18;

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

    private static void checkLabel(String label) {
        if (label == null || label.isBlank() || label.length() > MAX_LABEL) {
            throw new IllegalArgumentException("a label has 1–" + MAX_LABEL + " characters");
        }
        if (label.chars().anyMatch(c -> c < 0x20 || c == '=')) {
            throw new IllegalArgumentException("a label has no control characters or '='");
        }
    }

    private static String shadedPhrase(int shaded) {
        return shaded == 0 ? "no parts shaded" : shaded == 1 ? "1 part shaded" : shaded + " parts shaded";
    }

    private static String count(int n, String noun) {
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

    private static String places(Set<Integer> steps, int from, int stepsPerUnit) {
        return join(steps.stream().map(s -> place(s, from, stepsPerUnit)).toList());
    }

    private static String join(List<String> parts) {
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }
}
