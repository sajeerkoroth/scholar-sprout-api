package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.List;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Pictures of turns and angles for chapter NCERT.MM5.C03 (docs#60). No degrees are ever shown. The alt texts say what
 * the picture shows without the word a question asks for: never "clockwise", "quarter turn" or "acute angle".
 */
public final class TurnDiagrams {

    /** The kinds of angle in the chapter. */
    public enum AngleKind { ACUTE, RIGHT, OBTUSE, STRAIGHT }

    /** A corner of a shape; x to the right, y down. */
    public record Point(double x, double y) {
    }

    private TurnDiagrams() {
    }

    /**
     * A circle marked into {@code parts} equal parts (4, 6, 8 or 12), with a thin line at the top where an arrow
     * started and a thick arrow where it is after turning through {@code moved} parts (1 to all of them).
     */
    public static Diagram turn(int parts, int moved, boolean clockwise) {
        if (parts != 4 && parts != 6 && parts != 8 && parts != 12) {
            throw new IllegalArgumentException("a turn is cut into 4, 6, 8 or 12 parts, not " + parts);
        }
        if (moved < 1 || moved > parts) {
            throw new IllegalArgumentException("the arrow turns through 1–" + parts + " parts, not " + moved);
        }
        double c = 120;
        double r = 100;
        Svg svg = new Svg(240, 240);
        svg.circle(c, c, r, Fill.PAPER);
        for (int i = 0; i < parts; i++) {
            double a = 2 * Math.PI * i / parts;
            svg.line(c, c, c + r * Math.sin(a), c - r * Math.cos(a), 1);
        }
        svg.line(c, c, c, c - r, 3);
        double sign = clockwise ? 1 : -1;
        arc(svg, c, c, 44, 0, sign * moved / parts);
        hand(svg, c, c, 88, sign * moved / parts);
        String alt = "A circle marked into " + parts + " equal parts, with an arrow that started at the top. It moved off "
            + "towards the " + (clockwise ? "right" : "left") + " and went through " + moved + " of the parts.";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * A clock face with only the minute hand, which moved forward from the number {@code from} (thin line) to
     * {@code to} (thick hand); the same number means all the way round.
     */
    public static Diagram clockTurn(int from, int to) {
        if (from < 1 || from > 12 || to < 1 || to > 12) {
            throw new IllegalArgumentException("clock numbers are 1 to 12");
        }
        double c = 120;
        double r = 100;
        Svg svg = new Svg(240, 240);
        svg.circle(c, c, r, Fill.PAPER);
        for (int i = 1; i <= 12; i++) {
            double a = 2 * Math.PI * i / 12;
            svg.line(c + (r - 10) * Math.sin(a), c - (r - 10) * Math.cos(a), c + r * Math.sin(a),
                c - r * Math.cos(a), 2);
            svg.text(c + (r - 26) * Math.sin(a), c - (r - 26) * Math.cos(a) + 7, Integer.toString(i), 20,
                Anchor.MIDDLE);
        }
        double start = from / 12.0;
        svg.line(c, c, c + 60 * Math.sin(2 * Math.PI * start), c - 60 * Math.cos(2 * Math.PI * start), 2);
        int hours = to > from ? to - from : to - from + 12;
        arc(svg, c, c, 32, start, start + hours / 12.0);
        hand(svg, c, c, 60, to / 12.0);
        String alt = "A clock face with only the minute hand. It started at " + from + " and moved forward"
            + (from == to ? ", all the way round, back to " : " to ") + to + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * Two straws joined at one end, {@code degrees} apart (15 to 180, for drawing only; never shown), the first
     * pointing {@code facing} degrees round from the top. Openings too close to a right angle or a straight line to
     * tell by eye are refused.
     */
    public static Diagram angle(int degrees, int facing) {
        boolean clear = degrees >= 15 && degrees <= 75 || degrees == 90 || degrees >= 105 && degrees <= 160
            || degrees == 180;
        if (!clear) {
            throw new IllegalArgumentException("an opening of " + degrees + " is not clear by eye");
        }
        AngleKind kind = degrees < 90 ? AngleKind.ACUTE : degrees == 90 ? AngleKind.RIGHT
            : degrees < 180 ? AngleKind.OBTUSE : AngleKind.STRAIGHT;
        double c = 110;
        double a = facing / 360.0;
        double b = a + degrees / 360.0;
        Svg svg = new Svg(220, 220);
        for (double t : new double[] {a, b}) {
            svg.line(c, c, c + 95 * Math.sin(2 * Math.PI * t), c - 95 * Math.cos(2 * Math.PI * t), 7, Fill.SHADE);
        }
        curve(svg, c, c, 30, a, b);
        svg.circle(c, c, 6, Fill.INK);
        String alt = "Two straws joined at one end. " + switch (kind) {
            case ACUTE -> "The opening between them is narrower than a square corner.";
            case RIGHT -> "The opening between them is exactly a square corner.";
            case OBTUSE -> "The opening between them is wider than a square corner, but they do not make a line.";
            case STRAIGHT -> "They point opposite ways and make one line.";
        };
        return new Diagram(svg.build(alt), alt);
    }

    /** The kind of angle inside corner {@code i} of a shape whose corners all point outwards. */
    public static AngleKind kindAt(List<Point> corners, int i) {
        Point p = corners.get(i);
        Point a = corners.get((i + corners.size() - 1) % corners.size());
        Point b = corners.get((i + 1) % corners.size());
        double ax = a.x() - p.x();
        double ay = a.y() - p.y();
        double bx = b.x() - p.x();
        double by = b.y() - p.y();
        double cos = (ax * bx + ay * by) / (Math.hypot(ax, ay) * Math.hypot(bx, by));
        if (Math.abs(cos) < 1e-9) {
            return AngleKind.RIGHT;
        }
        if (Math.abs(cos) < 0.25) {
            throw new IllegalArgumentException("corner " + i + " is too close to a square corner to tell by eye");
        }
        return cos > 0 ? AngleKind.ACUTE : AngleKind.OBTUSE;
    }

    /** A shape with 3–6 corners, all pointing outwards, labelled A, B, C… in the order given. */
    public static Diagram cornerShape(List<Point> corners) {
        if (corners == null || corners.size() < 3 || corners.size() > 6) {
            throw new IllegalArgumentException("a shape has 3–6 corners");
        }
        double minX = corners.stream().mapToDouble(Point::x).min().orElseThrow();
        double maxX = corners.stream().mapToDouble(Point::x).max().orElseThrow();
        double minY = corners.stream().mapToDouble(Point::y).min().orElseThrow();
        double maxY = corners.stream().mapToDouble(Point::y).max().orElseThrow();
        double scale = Math.min(200 / (maxX - minX), 160 / (maxY - minY));
        double w = (maxX - minX) * scale;
        double h = (maxY - minY) * scale;
        double left = (280 - w) / 2;
        Svg svg = new Svg(280, h + 80);
        double[] xy = new double[corners.size() * 2];
        double cx = 0;
        double cy = 0;
        for (int i = 0; i < corners.size(); i++) {
            xy[2 * i] = left + (corners.get(i).x() - minX) * scale;
            xy[2 * i + 1] = 40 + (corners.get(i).y() - minY) * scale;
            cx += xy[2 * i] / corners.size();
            cy += xy[2 * i + 1] / corners.size();
        }
        svg.polygon(Fill.SHADE, xy);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < corners.size(); i++) {
            String letter = String.valueOf((char) ('A' + i));
            double dx = xy[2 * i] - cx;
            double dy = xy[2 * i + 1] - cy;
            double len = Math.hypot(dx, dy);
            svg.text(xy[2 * i] + dx / len * 20, xy[2 * i + 1] + dy / len * 20 + 7, letter, 20, Anchor.MIDDLE);
            parts.add(letter + " is " + switch (kindAt(corners, i)) {
                case ACUTE -> "narrower than a square corner";
                case RIGHT -> "exactly a square corner";
                default -> "wider than a square corner";
            });
        }
        String alt = "A flat shape with " + corners.size() + " straight sides and lettered corners. "
            + String.join("; ", parts) + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /** A thick hand of length {@code r} pointing {@code turn} of a turn clockwise from the top, with an arrowhead. */
    private static void hand(Svg svg, double cx, double cy, double r, double turn) {
        double a = 2 * Math.PI * turn;
        double sin = Math.sin(a);
        double cos = Math.cos(a);
        svg.line(cx, cy, cx + (r - 14) * sin, cy - (r - 14) * cos, 6, Fill.SHADE);
        double bx = cx + (r - 16) * sin;
        double by = cy - (r - 16) * cos;
        svg.polygon(Fill.SHADE, cx + r * sin, cy - r * cos, bx + 8 * cos, by + 8 * sin, bx - 8 * cos, by - 8 * sin);
        svg.circle(cx, cy, 5, Fill.INK);
    }

    /** A curved arrow from {@code from} to {@code to} (turns, clockwise from the top), its head at the end. */
    private static void arc(Svg svg, double cx, double cy, double r, double from, double to) {
        double sign = Math.signum(to - from);
        double back = to - sign * 12 / (2 * Math.PI * r);
        curve(svg, cx, cy, r, from, back);
        double a = 2 * Math.PI * back;
        double tip = 2 * Math.PI * to;
        svg.polygon(Fill.ACCENT, cx + r * Math.sin(tip), cy - r * Math.cos(tip),
            cx + (r + 7) * Math.sin(a), cy - (r + 7) * Math.cos(a), cx + (r - 7) * Math.sin(a), cy - (r - 7) * Math.cos(a));
    }

    private static void curve(Svg svg, double cx, double cy, double r, double from, double to) {
        int pieces = (int) Math.max(1, Math.ceil(Math.abs(to - from) * 12));
        double step = 2 * Math.PI * (to - from) / pieces;
        double bend = r / Math.cos(step / 2);
        for (int i = 0; i < pieces; i++) {
            double a = 2 * Math.PI * from + i * step;
            double m = a + step / 2;
            double b = a + step;
            svg.curve(cx + r * Math.sin(a), cy - r * Math.cos(a), cx + bend * Math.sin(m), cy - bend * Math.cos(m),
                cx + r * Math.sin(b), cy - r * Math.cos(b), 3);
        }
    }
}
