package org.scholarstride.scholarsprout.content.diagram;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.Point;

/**
 * Triangles, quadrilaterals, tilings, shapes made of pieces, circles and weaving designs for chapter NCERT.MM5.C07
 * (docs#60). Every shape is worked out from its sides and corners, so equal sides are drawn equal. Alt texts say what
 * the picture shows without naming the shape a question asks for.
 */
public final class ShapeDiagrams {

    private static final double H = Math.sqrt(3);

    private ShapeDiagrams() {
    }

    // Triangles and quadrilaterals

    /**
     * Triangle PQR drawn from its side lengths in cm (1–12), each written beside its side; {@code letters} shows the
     * corner names. Triangles too flat to see, or too thin for their letters, are refused.
     */
    public static Diagram triangle(int pq, int qr, int rp, boolean letters, int turn) {
        int longest = Math.max(pq, Math.max(qr, rp));
        int others = pq + qr + rp - longest;
        int shortest = Math.min(pq, Math.min(qr, rp));
        if (shortest < 1 || longest > 12 || longest > 0.9 * others || letters && longest > 2 * shortest) {
            throw new IllegalArgumentException("not a clear triangle: " + pq + ", " + qr + ", " + rp);
        }
        double x = (pq * pq + rp * rp - qr * qr) / (2.0 * pq);
        List<Point> at = fit(List.of(turned(List.of(new Point(0, 0), new Point(pq, 0),
            new Point(x, Math.sqrt(rp * rp - x * x))), turn)), 180, 140, 160, 125).get(0);
        Svg svg = new Svg(320, 250);
        svg.polygon(Fill.SHADE, xy(at));
        int[] sides = {pq, qr, rp};
        Point c = centre(at);
        for (int i = 0; i < 3; i++) {
            Point a = at.get(i);
            Point b = at.get((i + 1) % 3);
            Point n = outward(a, b, c);
            double mx = (a.x() + b.x()) / 2 + n.x() * 8;
            Anchor anchor = n.x() > 0.4 ? Anchor.START : n.x() < -0.4 ? Anchor.END : Anchor.MIDDLE;
            svg.text(mx, (a.y() + b.y()) / 2 + n.y() * 16 + 7, sides[i] + " cm", 19, anchor);
            if (letters) {
                double len = Math.hypot(a.x() - c.x(), a.y() - c.y());
                svg.text(a.x() + (a.x() - c.x()) / len * 18, a.y() + (a.y() - c.y()) / len * 18 + 7,
                    String.valueOf("PQR".charAt(i)), 20, Anchor.MIDDLE);
            }
        }
        String alt = letters ? "Triangle PQR. PQ is " + pq + " cm, QR is " + qr + " cm and RP is " + rp + " cm."
            : "A triangle with sides of " + pq + " cm, " + qr + " cm and " + rp + " cm.";
        return new Diagram(svg.build(alt), alt);
    }

    /** The quadrilaterals of the chapter; each is drawn so that no more special name fits it. */
    public enum Quad { KITE, PARALLELOGRAM, RECTANGLE, RHOMBUS, SQUARE }

    /** The corners of {@code quad} in order; {@code form} 0–2 changes how long or wide it is. */
    static List<Point> corners(Quad quad, int form) {
        double v = 0.3 * form;
        return switch (quad) {
            case KITE -> List.of(new Point(0, -0.7), new Point(1, 0), new Point(0, 1.9 + v), new Point(-1, 0));
            case PARALLELOGRAM -> List.of(new Point(0, 0), new Point(1.7 + v, 0), new Point(2.3 + v, 1), new Point(0.6, 1));
            case RECTANGLE -> List.of(new Point(0, 0), new Point(1.5 + v, 0), new Point(1.5 + v, 1), new Point(0, 1));
            case RHOMBUS -> List.of(new Point(0, -1), new Point(1.5 + v, 0), new Point(0, 1), new Point(-1.5 - v, 0));
            case SQUARE -> List.of(new Point(0, 0), new Point(1, 0), new Point(1, 1), new Point(0, 1));
        };
    }

    /** A quadrilateral with small lines on its sides (the same number on equal sides) and its right angles marked. */
    public static Diagram quadrilateral(Quad quad, int form, int turn) {
        if (form < 0 || form > 2) {
            throw new IllegalArgumentException("form is 0–2");
        }
        List<Point> at = fit(List.of(turned(corners(quad, form), turn)), 230, 170, 140, 110).get(0);
        Svg svg = new Svg(280, 220);
        svg.polygon(Fill.SHADE, xy(at));
        double first = distance(at.get(0), at.get(1));
        for (int i = 0; i < 4; i++) {
            Point a = at.get(i);
            Point b = at.get((i + 1) % 4);
            Point p = at.get((i + 3) % 4);
            double len = distance(a, b);
            double ux = (b.x() - a.x()) / len;
            double uy = (b.y() - a.y()) / len;
            int ticks = Math.abs(len - first) < 0.01 * first ? 1 : 2;
            for (int t = 0; t < ticks; t++) {
                double at0 = len / 2 + (t - (ticks - 1) / 2.0) * 8;
                double mx = a.x() + ux * at0;
                double my = a.y() + uy * at0;
                svg.line(mx - uy * 9, my + ux * 9, mx + uy * 9, my - ux * 9, 3);
            }
            double back = distance(a, p);
            double wx = (p.x() - a.x()) / back;
            double wy = (p.y() - a.y()) / back;
            if (Math.abs(ux * wx + uy * wy) < 1e-9) {
                double m = 15;
                svg.polygon(Fill.PAPER, a.x(), a.y(), a.x() + ux * m, a.y() + uy * m, a.x() + (ux + wx) * m,
                    a.y() + (uy + wy) * m, a.x() + wx * m, a.y() + wy * m);
            }
        }
        String alt = "A flat shape with 4 straight sides. " + switch (quad) {
            case KITE -> "Two sides next to each other are equal, and the other two sides are equal, but the two pairs "
                + "have different lengths. No corner is a right angle.";
            case PARALLELOGRAM -> "Sides facing each other are equal, but sides next to each other are not. No corner is a "
                + "right angle.";
            case RECTANGLE -> "Sides facing each other are equal, but sides next to each other are not. Every corner is a "
                + "right angle.";
            case RHOMBUS -> "All the sides are equal. No corner is a right angle.";
            case SQUARE -> "All the sides are equal. Every corner is a right angle.";
        };
        return new Diagram(svg.build(alt), alt);
    }

    // Tilings

    /** A regular shape's name by its number of sides (3–8, not 7). */
    public static String regularName(int sides) {
        return switch (sides) {
            case 3 -> "triangle";
            case 4 -> "square";
            case 5 -> "pentagon";
            case 6 -> "hexagon";
            case 8 -> "octagon";
            default -> throw new IllegalArgumentException("no tile with " + sides + " sides");
        };
    }

    /** The angle at a corner of a regular shape, in degrees; for drawing only, never shown. */
    static double cornerAngle(int sides) {
        return 180.0 - 360.0 / sides;
    }

    /** Regular tiles, each given by its number of sides, side by side round one point, with a gap left over. */
    public static Diagram aroundPoint(List<Integer> tiles, int turn) {
        double used = tiles.stream().mapToDouble(ShapeDiagrams::cornerAngle).sum();
        if (tiles.isEmpty() || used > 330) {
            throw new IllegalArgumentException("tiles round a point must leave a clear gap: " + tiles);
        }
        int most = tiles.stream().mapToInt(i -> i).max().orElseThrow();
        double side = 135 * Math.sin(Math.PI / most);
        double c = 145;
        Svg svg = new Svg(290, 290);
        double facing = turn;
        for (int n : tiles) {
            svg.polygon(n == most ? Fill.SHADE : Fill.ACCENT, xy(regular(c, c, side, n, facing)));
            facing += cornerAngle(n);
        }
        svg.circle(c, c, 6, Fill.INK);
        List<String> words = new ArrayList<>();
        tiles.stream().distinct().forEach(n ->
            words.add(Diagrams.count((int) tiles.stream().filter(t -> t.equals(n)).count(), regularName(n))));
        String alt = "Regular tiles with equal sides, placed side by side round one point: " + Diagrams.join(words)
            + ". There is still a gap.";
        return new Diagram(svg.build(alt), alt);
    }

    /** A regular shape with one corner at (x, y), its first side pointing {@code facing} degrees round. */
    private static List<Point> regular(double x, double y, double side, int n, double facing) {
        List<Point> at = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            at.add(new Point(x, y));
            double a = Math.toRadians(facing + i * 360.0 / n);
            x += side * Math.cos(a);
            y += side * Math.sin(a);
        }
        return at;
    }

    /** Tilings of two regular shapes where the same tiles meet at every point. */
    public enum Tiling {
        OCTAGONS_SQUARES(8, 4), HEXAGONS_TRIANGLES(6, 3), SQUARES_TRIANGLES(4, 3);

        public final int big;
        public final int small;

        Tiling(int big, int small) {
            this.big = big;
            this.small = small;
        }

        /** A patch of the tiling, sides 1 long. */
        List<List<Point>> patch() {
            List<List<Point>> tiles = new ArrayList<>();
            switch (this) {
                case OCTAGONS_SQUARES -> {
                    double d = 1 + Math.sqrt(2);
                    double q = Math.sqrt(0.5);
                    for (int i = 0; i < 3; i++) {
                        for (int j = 0; j < 3; j++) {
                            tiles.add(regular(i * d - 0.5, j * d - d / 2, 1, 8, 0));
                            if (i < 2 && j < 2) {
                                double x = (i + 0.5) * d;
                                double y = (j + 0.5) * d;
                                tiles.add(List.of(new Point(x, y - q), new Point(x + q, y), new Point(x, y + q),
                                    new Point(x - q, y)));
                            }
                        }
                    }
                }
                case HEXAGONS_TRIANGLES -> {
                    for (int j = 0; j < 3; j++) {
                        for (int i = 0; i < 3; i++) {
                            double x = 2 * i + j % 2;
                            double y = j * H;
                            List<Point> hexagon = new ArrayList<>();
                            for (int k = 0; k < 6; k++) {
                                hexagon.add(new Point(x + Math.cos(k * Math.PI / 3), y + Math.sin(k * Math.PI / 3)));
                            }
                            tiles.add(hexagon);
                            if (i < 2 && j < 2) {
                                tiles.add(List.of(new Point(x + 1, y), new Point(x + 1.5, y + H / 2),
                                    new Point(x + 0.5, y + H / 2)));
                            }
                            if (i < 2 && j > 0) {
                                tiles.add(List.of(new Point(x + 1, y), new Point(x + 1.5, y - H / 2),
                                    new Point(x + 0.5, y - H / 2)));
                            }
                        }
                    }
                }
                case SQUARES_TRIANGLES -> {
                    double y = 0;
                    for (int row = 0; row < 3; row++) {
                        double x = row * 0.5;
                        for (int i = 0; i < 4; i++) {
                            tiles.add(List.of(new Point(x + i, y), new Point(x + i + 1, y), new Point(x + i + 1, y + 1),
                                new Point(x + i, y + 1)));
                            if (row < 2) {
                                tiles.add(List.of(new Point(x + i, y + 1), new Point(x + i + 1, y + 1),
                                    new Point(x + i + 0.5, y + 1 + H / 2)));
                                tiles.add(List.of(new Point(x + i + 1, y + 1), new Point(x + i + 1.5, y + 1 + H / 2),
                                    new Point(x + i + 0.5, y + 1 + H / 2)));
                            }
                        }
                        y += 1 + H / 2;
                    }
                }
            }
            return tiles;
        }
    }

    /**
     * A patch of a tiling with one point marked where tiles meet all the way round. {@code hidden} is the number of sides
     * of the tile at that point to replace with a question mark, or 0 to show every tile; {@code place} picks the point.
     */
    public static Diagram tiling(Tiling kind, int hidden, int place) {
        if (hidden != 0 && hidden != kind.big && hidden != kind.small || place < 0) {
            throw new IllegalArgumentException(kind + " has no tile with " + hidden + " sides");
        }
        List<List<Point>> tiles = fit(kind.patch(), 300, 280, 160, 150);
        List<Point> full = new ArrayList<>();
        for (List<Point> tile : tiles) {
            for (Point p : tile) {
                double round = tiles.stream().filter(t -> touches(t, p)).mapToDouble(t -> cornerAngle(t.size())).sum();
                if (Math.abs(round - 360) < 1e-6 && full.stream().noneMatch(q -> distance(p, q) < 1)) {
                    full.add(p);
                }
            }
        }
        Point mark = full.get(place % full.size());
        List<List<Point>> meeting = new ArrayList<>(tiles.stream().filter(t -> touches(t, mark)).toList());
        meeting.sort(Comparator.comparingDouble(t -> Math.atan2(centre(t).y() - mark.y(), centre(t).x() - mark.x())));
        List<Point> gone = meeting.stream().filter(t -> t.size() == hidden).findFirst().orElse(null);
        Svg svg = new Svg(320, 300);
        for (List<Point> t : tiles) {
            svg.polygon(t == gone ? Fill.PAPER : t.size() == kind.big ? Fill.SHADE : Fill.ACCENT, xy(t));
        }
        if (gone != null) {
            Point c = centre(gone);
            svg.text(c.x(), c.y() + 8, "?", 24, Anchor.MIDDLE);
        }
        svg.circle(mark.x(), mark.y(), 6, Fill.INK);
        String alt = "A tiling of regular " + regularName(kind.big) + "s and " + regularName(kind.small)
            + "s. The same tiles meet at every point. Round most points there are "
            + Diagrams.join(meeting.stream().map(t -> "a " + regularName(t.size())).toList()).replace("a o", "an o")
            + ". Round the marked point there are "
            + Diagrams.join(meeting.stream().map(t -> t == gone ? "a tile with a question mark"
                : "a " + regularName(t.size())).toList()).replace("a o", "an o") + ".";
        return new Diagram(svg.build(alt), alt);
    }

    private static boolean touches(List<Point> tile, Point p) {
        return tile.stream().anyMatch(q -> distance(p, q) < 1e-6);
    }

    // Shapes made of pieces

    /**
     * Shapes joined from triangles (and, for Grade 2, squares and rectangles). {@code word} is the best name of the
     * joined shape, null when the chapter does not name it; {@code sides} counts the sides of its outline.
     * {@code ShapeDiagramsTest} works both out again from the pieces.
     */
    public enum Joined {
        RHOMBUS("rhombus", 4, "Two equal triangles, each with 3 equal sides, joined along one whole side", equal(2)),
        THREE_STRIP(null, 4, "Three equal triangles, each with 3 equal sides, joined in a row", equal(3)),
        PARALLELOGRAM_FROM_FOUR("parallelogram", 4,
            "Four equal triangles, each with 3 equal sides, joined in a straight row", equal(4)),
        BIG_TRIANGLE("triangle", 3, "Four equal triangles, each with 3 equal sides: one upside down in the middle "
            + "and one joined to each of its sides", List.of(t(0, 0, 2, 0, 1, H), t(2, 0, 4, 0, 3, H),
                t(2, 0, 3, H, 1, H), t(1, H, 3, H, 2, 2 * H))),
        PENTAGON(null, 5, "Six equal triangles, each with 3 equal sides, all the way round a point, and one more joined "
            + "on the outside", sevenRound()),
        SQUARE_FROM_TWO("square", 4, "Two equal triangles, each with a right angle and 2 equal sides, joined along "
            + "their longest sides", List.of(t(0, 0, 2, 0, 0, 2), t(2, 0, 2, 2, 0, 2))),
        TRIANGLE_FROM_TWO("triangle", 3, "Two equal triangles, each with a right angle and 2 equal sides, joined along a "
            + "shorter side with their right angles together", List.of(t(0, 0, 2, 0, 0, 2), t(0, 0, 0, 2, -2, 0))),
        PARALLELOGRAM_FROM_TWO("parallelogram", 4, "Two equal triangles, each with a right angle and 2 equal sides, "
            + "joined along a shorter side with their right angles at opposite ends",
            List.of(t(0, 0, 2, 0, 0, 2), t(0, 0, 0, 2, -2, 2))),
        RECTANGLE("rectangle", 4, "Two equal triangles, each with a right angle and 3 different sides, joined along their "
            + "longest sides, one turned half way round", List.of(t(0, 0, 3, 0, 0, 1.8), t(3, 0, 3, 1.8, 0, 1.8))),
        KITE("kite", 4, "Two equal triangles, each with a right angle and 3 different sides, joined along their longest "
            + "sides, one flipped over like a mirror picture", List.of(t(0, 0, 3, 0, 0, 1.8),
                t(3, 0, 2 * 5.4 * 1.8 / 12.24, 2 * 5.4 * 3 / 12.24, 0, 1.8))),
        RHOMBUS_FROM_FOUR("rhombus", 4, "Four equal triangles, each with a right angle and 3 different sides, with "
            + "their right angles together at one point, each a mirror picture of the next",
            List.of(t(0, 0, 2, 0, 0, 1.2), t(0, 0, 0, 1.2, -2, 0), t(0, 0, -2, 0, 0, -1.2), t(0, 0, 0, -1.2, 2, 0))),
        SQUARE_FROM_FOUR("square", 4, "Four equal triangles, each with a right angle and 2 equal sides, with their right "
            + "angles together at one point", List.of(t(0, 0, 2, 0, 0, 2), t(0, 0, 0, 2, -2, 0), t(0, 0, -2, 0, 0, -2),
                t(0, 0, 0, -2, 2, 0))),
        HOUSE(null, 5, "Two equal triangles make a square, and a smaller triangle sits on top like a roof",
            List.of(t(0, 0, 2, 0, 0, 2), t(2, 0, 2, 2, 0, 2), t(0, 0, 1, -1, 2, 0))),
        RECTANGLE_FROM_SQUARES("rectangle", 4, "Two equal squares side by side",
            List.of(t(0, 0, 2, 0, 2, 2, 0, 2), t(2, 0, 4, 0, 4, 2, 2, 2))),
        SQUARE_FROM_RECTANGLES("square", 4, "Two equal rectangles, each twice as long as it is wide, joined along their "
            + "long sides", List.of(t(0, 0, 4, 0, 4, 2, 0, 2), t(0, 2, 4, 2, 4, 4, 0, 4)));

        public final String word;
        public final int sides;
        final String made;
        final List<List<Point>> pieces;

        Joined(String word, int sides, String made, List<List<Point>> pieces) {
            this.word = word;
            this.sides = sides;
            this.made = made;
            this.pieces = pieces;
        }

        public int pieceCount() {
            return pieces.size();
        }

        private static List<Point> t(double... xy) {
            List<Point> at = new ArrayList<>();
            for (int i = 0; i < xy.length; i += 2) {
                at.add(new Point(xy[i], xy[i + 1]));
            }
            return at;
        }

        private static List<List<Point>> equal(int count) {
            List<List<Point>> all = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                all.add(i % 2 == 0 ? t(i, 0, i + 2, 0, i + 1, Math.sqrt(3))
                    : t(i + 1, 0, i + 2, Math.sqrt(3), i, Math.sqrt(3)));
            }
            return all;
        }

        private static List<List<Point>> sevenRound() {
            List<List<Point>> all = new ArrayList<>();
            double[] x = new double[7];
            double[] y = new double[7];
            for (int i = 0; i < 7; i++) {
                x[i] = Math.cos(i * Math.PI / 3);
                y[i] = Math.sin(i * Math.PI / 3);
            }
            for (int i = 0; i < 6; i++) {
                all.add(t(0, 0, x[i], y[i], x[i + 1], y[i + 1]));
            }
            all.add(t(x[4], y[4], x[4] + x[5], y[4] + y[5], x[5], y[5]));
            return all;
        }
    }

    /** The pieces of a joined shape, touching, or moved a little {@code apart} so the child joins them in the mind. */
    public static Diagram pieces(Joined joined, boolean apart, int turn) {
        List<List<Point>> at = joined.pieces.stream().map(p -> turned(p, turn)).toList();
        if (apart) {
            Point c = centre(at.stream().map(ShapeDiagrams::centre).toList());
            at = at.stream().map(p -> {
                Point m = centre(p);
                double len = Math.hypot(m.x() - c.x(), m.y() - c.y());
                double k = len < 1e-9 ? 0 : 0.25 / len;
                return p.stream().map(q -> new Point(q.x() + (m.x() - c.x()) * k, q.y() + (m.y() - c.y()) * k)).toList();
            }).toList();
        }
        Svg svg = new Svg(280, 220);
        for (List<Point> p : fit(at, 240, 190, 140, 110)) {
            svg.polygon(Fill.SHADE, xy(p));
        }
        String alt = joined.made + (apart ? ", drawn a little apart." : ".");
        return new Diagram(svg.build(alt), alt);
    }

    /** A rectangle (or square) cut into rows of equal squares, each cut into 2 triangles when {@code corners}. */
    public static Diagram cutRectangle(int cols, int rows, boolean corners) {
        if (cols < 1 || cols > 6 || rows < 1 || rows > 3 || cols * rows < 2 && !corners) {
            throw new IllegalArgumentException("1–6 columns and 1–3 rows, with something cut");
        }
        double cell = Math.min(80, 260.0 / cols);
        Svg svg = new Svg(cols * cell + 20, rows * cell + 20);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double x = 10 + c * cell;
                double y = 10 + r * cell;
                svg.rect(x, y, cell, cell, Fill.SHADE);
                if (corners) {
                    svg.line(x, y + cell, x + cell, y, 2);
                }
            }
        }
        String alt = "A shape cut into " + Diagrams.count(rows, "row") + " of " + Diagrams.count(cols, "equal square")
            + (corners ? ". Every square is cut from corner to corner into two triangles." : ".");
        return new Diagram(svg.build(alt), alt);
    }

    /** A triangle with sides {@code n} small sides long, beside one small triangle; {@code cuts} draws the pieces. */
    public static Diagram bigTriangle(int n, boolean cuts) {
        return filled(n, n, true, cuts, "A large triangle beside one small triangle. All the sides of both triangles are "
            + "equal. Each side of the large one is as long as " + n + " small sides");
    }

    /** A parallelogram {@code across} by {@code up} small sides, beside one small triangle. */
    public static Diagram bigParallelogram(int across, int up, boolean cuts) {
        return filled(across, up, false, cuts, "A parallelogram beside one small triangle with equal sides. Two sides of "
            + "the parallelogram are as long as " + across + " small sides, and the other two are as long as " + up);
    }

    private static Diagram filled(int across, int up, boolean triangle, boolean cuts, String alt) {
        if (across < 1 || across > 5 || up < 1 || up > 5) {
            throw new IllegalArgumentException("1–5 small sides");
        }
        List<List<Point>> tiles = new ArrayList<>();
        // Rows from the bottom; row r starts r half-sides in, so the left edge slants to the right.
        for (int r = 0; r < up; r++) {
            int upright = triangle ? across - r : across;
            for (int i = 0; i < upright; i++) {
                double x = i + r / 2.0;
                double y = -r * H / 2;
                tiles.add(List.of(new Point(x, y), new Point(x + 1, y), new Point(x + 0.5, y - H / 2)));
                if (!triangle || i < upright - 1) {
                    tiles.add(List.of(new Point(x + 1, y), new Point(x + 1.5, y - H / 2), new Point(x + 0.5, y - H / 2)));
                }
            }
        }
        double top = -up * H / 2;
        List<Point> outline = triangle
            ? List.of(new Point(0, 0), new Point(across, 0), new Point(across / 2.0, top))
            : List.of(new Point(0, 0), new Point(across, 0), new Point(across + up / 2.0, top), new Point(up / 2.0, top));
        double wide = triangle ? across : across + up / 2.0;
        List<Point> small = List.of(new Point(wide + 0.4, 0), new Point(wide + 1.4, 0), new Point(wide + 0.9, -H / 2));
        List<List<Point>> all = new ArrayList<>(tiles);
        all.add(outline);
        all.add(small);
        List<List<Point>> at = fit(all, 296, 200, 160, 110);
        Svg svg = new Svg(320, 220);
        svg.polygon(Fill.SHADE, xy(at.get(tiles.size())));
        for (List<Point> t : at.subList(0, tiles.size())) {
            if (cuts) {
                svg.polygon(Fill.SHADE, xy(t));
            }
        }
        if (!cuts) {
            List<Point> o = at.get(tiles.size());
            for (int i = 0; i < o.size(); i++) {
                Point a = o.get(i);
                Point b = o.get((i + 1) % o.size());
                int parts = triangle || i % 2 == 0 ? across : up;
                for (int k = 0; k < parts; k++) {
                    svg.circle(a.x() + (b.x() - a.x()) * k / parts, a.y() + (b.y() - a.y()) * k / parts, 4, Fill.INK);
                }
            }
        }
        svg.polygon(Fill.ACCENT, xy(at.get(tiles.size() + 1)));
        String text = alt + (cuts ? ". It is cut into pieces the size of the small triangle."
            : ". Dots along its sides mark each small side.");
        return new Diagram(svg.build(text), text);
    }

    /** The seven tangram pieces in their square, turned {@code quarters} quarter turns. */
    public static Diagram tangram(int quarters) {
        List<List<Point>> pieces = List.of(
            Joined.t(0, 0, 4, 0, 2, 2), Joined.t(0, 0, 2, 2, 0, 4), Joined.t(2, 4, 4, 4, 4, 2),
            Joined.t(4, 0, 4, 2, 3, 1), Joined.t(2, 2, 3, 3, 1, 3), Joined.t(3, 1, 4, 2, 3, 3, 2, 2),
            Joined.t(0, 4, 1, 3, 3, 3, 2, 4));
        Svg svg = new Svg(260, 260);
        List<List<Point>> at = fit(pieces.stream().map(p -> turned(p, 90 * quarters)).toList(), 240, 240, 130, 130);
        for (int i = 0; i < at.size(); i++) {
            svg.polygon(i == 3 || i == 4 ? Fill.ACCENT : i == 5 ? Fill.PAPER : Fill.SHADE, xy(at.get(i)));
        }
        String alt = "A square tangram cut into 7 pieces: 2 large triangles, 1 medium triangle, 2 small triangles, 1 square "
            + "and 1 parallelogram.";
        return new Diagram(svg.build(alt), alt);
    }

    // Circles

    /** A line in a circle: right across through the centre, from the centre to the edge, or edge to edge beside it. */
    public enum CircleLine { ACROSS, FROM_CENTRE, SIDE, SHORT_SIDE }

    /** A circle with its centre marked and 3–4 different lines, lettered A, B, C, D in the order given. */
    public static Diagram circleLines(List<CircleLine> lines, int turn) {
        if (lines.size() < 3 || lines.size() > 4 || lines.stream().distinct().count() != lines.size()) {
            throw new IllegalArgumentException("3–4 different lines");
        }
        double c = 140;
        double r = 105;
        Svg svg = new Svg(280, 280);
        svg.circle(c, c, r, Fill.PAPER);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            // Each line's two ends in degrees round the circle; the letter goes at the first.
            int[] ends = switch (lines.get(i)) {
                case ACROSS -> new int[] {0, 180};
                case FROM_CENTRE -> new int[] {60, 60};
                case SIDE -> new int[] {320, 200};
                case SHORT_SIDE -> new int[] {155, 80};
            };
            double a = Math.toRadians(ends[0] + turn);
            double b = Math.toRadians(ends[1] + turn);
            boolean centre = lines.get(i) == CircleLine.FROM_CENTRE;
            svg.line(c + r * Math.cos(a), c - r * Math.sin(a), centre ? c : c + r * Math.cos(b),
                centre ? c : c - r * Math.sin(b), 5, Fill.SHADE);
            String letter = String.valueOf((char) ('A' + i));
            svg.text(c + (r + 18) * Math.cos(a), c - (r + 18) * Math.sin(a) + 7, letter, 20, Anchor.MIDDLE);
            parts.add("Line " + letter + switch (lines.get(i)) {
                case ACROSS -> " goes from edge to edge through the centre.";
                case FROM_CENTRE -> " goes from the centre to the edge.";
                case SIDE -> " goes from edge to edge but misses the centre.";
                case SHORT_SIDE -> " goes from edge to edge, far from the centre.";
            });
        }
        svg.circle(c, c, 5, Fill.INK);
        String alt = "A circle with a dot at its centre. " + String.join(" ", parts);
        return new Diagram(svg.build(alt), alt);
    }

    /** A circle with {@code count} (8 or 12) equally spaced points, numbered clockwise from the top, and lines between. */
    public static Diagram circlePoints(int count, List<List<Integer>> lines) {
        if (count != 8 && count != 12) {
            throw new IllegalArgumentException("8 or 12 points");
        }
        double c = 140;
        double r = 105;
        Svg svg = new Svg(280, 280);
        svg.circle(c, c, r, Fill.PAPER);
        List<String> drawn = new ArrayList<>();
        for (List<Integer> l : lines) {
            double[] at = new double[4];
            for (int e = 0; e < 2; e++) {
                int p = l.get(e);
                if (p < 1 || p > count) {
                    throw new IllegalArgumentException("no point " + p);
                }
                at[2 * e] = c + r * Math.sin(2 * Math.PI * (p - 1) / count);
                at[2 * e + 1] = c - r * Math.cos(2 * Math.PI * (p - 1) / count);
            }
            svg.line(at[0], at[1], at[2], at[3], 4, Fill.SHADE);
            drawn.add("from " + l.get(0) + " to " + l.get(1));
        }
        for (int p = 1; p <= count; p++) {
            double a = 2 * Math.PI * (p - 1) / count;
            svg.circle(c + r * Math.sin(a), c - r * Math.cos(a), 5, Fill.INK);
            svg.text(c + (r + 19) * Math.sin(a), c - (r + 19) * Math.cos(a) + 6, Integer.toString(p), 18, Anchor.MIDDLE);
        }
        svg.circle(c, c, 4, Fill.INK);
        String alt = "A circle with its centre marked and " + count + " equally spaced points, numbered 1 to " + count
            + " clockwise." + (drawn.isEmpty() ? "" : " Straight lines go " + Diagrams.join(drawn) + ".");
        return new Diagram(svg.build(alt), alt);
    }

    // Weaving

    /** A weaving design, 1–6 rows of 4–12 squares: 1 the strip goes over (shaded), 0 under (white), ? to be found. */
    public static Diagram weave(List<String> rows) {
        int cols = rows.isEmpty() ? 0 : rows.get(0).length();
        if (rows.isEmpty() || rows.size() > 6 || cols < 4 || cols > 12
            || rows.stream().anyMatch(r -> r.length() != cols || !r.matches("[01?]+"))) {
            throw new IllegalArgumentException("not a weaving design: " + rows);
        }
        double cell = Math.min(36, 250.0 / cols);
        double left = 66;
        Svg svg = new Svg(left + cols * cell + 6, rows.size() * cell + 12);
        List<String> parts = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            double y = 6 + r * cell;
            svg.text(left - 8, y + cell / 2 + 6, "Row " + (r + 1), 17, Anchor.END);
            List<String> words = new ArrayList<>();
            for (int c = 0; c < cols; c++) {
                char sq = rows.get(r).charAt(c);
                svg.rect(left + c * cell, y, cell, cell, sq == '1' ? Fill.SHADE : Fill.PAPER);
                if (sq == '?') {
                    svg.text(left + (c + 0.5) * cell, y + cell / 2 + 7, "?", 19, Anchor.MIDDLE);
                }
                words.add(sq == '1' ? "over" : sq == '0' ? "under" : "question mark");
            }
            parts.add("Row " + (r + 1) + ": " + String.join(", ", words) + ".");
        }
        String alt = "A weaving design. Shaded squares are over and white squares are under. " + String.join(" ", parts);
        return new Diagram(svg.build(alt), alt);
    }

    // Geometry

    static List<Point> turned(List<Point> shape, int degrees) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        return shape.stream().map(p -> new Point(p.x() * cos - p.y() * sin, p.x() * sin + p.y() * cos)).toList();
    }

    /** All the shapes scaled together to fit {@code w} by {@code h}, centred on (cx, cy). */
    static List<List<Point>> fit(List<List<Point>> shapes, double w, double h, double cx, double cy) {
        double[] x = shapes.stream().flatMap(List::stream).mapToDouble(Point::x).sorted().toArray();
        double[] y = shapes.stream().flatMap(List::stream).mapToDouble(Point::y).sorted().toArray();
        double wide = x[x.length - 1] - x[0];
        double high = y[y.length - 1] - y[0];
        double k = Math.min(w / wide, h / high);
        double mx = (x[0] + x[x.length - 1]) / 2;
        double my = (y[0] + y[y.length - 1]) / 2;
        return shapes.stream().map(s -> s.stream()
            .map(p -> new Point(cx + (p.x() - mx) * k, cy + (p.y() - my) * k)).toList()).toList();
    }

    static Point centre(List<Point> shape) {
        return new Point(shape.stream().mapToDouble(Point::x).average().orElseThrow(),
            shape.stream().mapToDouble(Point::y).average().orElseThrow());
    }

    private static Point outward(Point a, Point b, Point inside) {
        double len = distance(a, b);
        double nx = (b.y() - a.y()) / len;
        double ny = (a.x() - b.x()) / len;
        boolean out = nx * (a.x() - inside.x()) + ny * (a.y() - inside.y()) > 0;
        return out ? new Point(nx, ny) : new Point(-nx, -ny);
    }

    static double distance(Point a, Point b) {
        return Math.hypot(a.x() - b.x(), a.y() - b.y());
    }

    static double[] xy(List<Point> shape) {
        return shape.stream().flatMapToDouble(p -> Arrays.stream(new double[] {p.x(), p.y()})).toArray();
    }
}
