package org.scholarstride.scholarsprout.content.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.CircleLine;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Joined;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Quad;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Tiling;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.Point;

/** Shape, tiling, circle, weaving, net and cube diagrams (docs#60). Samples also go through {@link DiagramsTest}. */
class ShapeDiagramsTest {

    /** The best name of a shape from its corners alone: null for a shape the chapter does not name. */
    static String bestName(List<Point> at) {
        int n = at.size();
        List<Double> sides = IntStream.range(0, n).mapToObj(i -> ShapeDiagrams.distance(at.get(i), at.get((i + 1) % n)))
            .toList();
        if (n == 3) {
            return "triangle";
        }
        if (n != 4) {
            return null;
        }
        boolean right = IntStream.range(0, 4).allMatch(i -> {
            Point a = at.get((i + 3) % 4);
            Point b = at.get(i);
            Point c = at.get((i + 1) % 4);
            return Math.abs((a.x() - b.x()) * (c.x() - b.x()) + (a.y() - b.y()) * (c.y() - b.y())) < 1e-6;
        });
        boolean all = same(sides.get(0), sides.get(1)) && same(sides.get(1), sides.get(2)) && same(sides.get(2), sides.get(3));
        boolean opposite = same(sides.get(0), sides.get(2)) && same(sides.get(1), sides.get(3));
        boolean adjacent = same(sides.get(0), sides.get(1)) && same(sides.get(2), sides.get(3))
            || same(sides.get(1), sides.get(2)) && same(sides.get(3), sides.get(0));
        return all && right ? "square" : all ? "rhombus" : opposite && right ? "rectangle" : opposite ? "parallelogram"
            : adjacent ? "kite" : null;
    }

    private static boolean same(double a, double b) {
        return Math.abs(a - b) < 1e-6;
    }

    @ParameterizedTest
    @EnumSource(Quad.class)
    void quadrilateralsAreDrawnSoTheirNameIsTheBestOne(Quad quad) {
        for (int form = 0; form < 3; form++) {
            assertThat(bestName(ShapeDiagrams.corners(quad, form))).isEqualToIgnoringCase(quad.name());
        }
    }

    /** Joins the pieces again: edges used twice are inside; the rest, walked round, are the outline. */
    @ParameterizedTest
    @EnumSource(Joined.class)
    void joinedShapesHaveTheNameAndSidesTheQuestionsRelyOn(Joined joined) {
        List<Point[]> edges = new ArrayList<>();
        for (List<Point> piece : joined.pieces) {
            for (int i = 0; i < piece.size(); i++) {
                Point a = piece.get(i);
                Point b = piece.get((i + 1) % piece.size());
                if (!edges.removeIf(e -> near(e[0], a) && near(e[1], b) || near(e[0], b) && near(e[1], a))) {
                    edges.add(new Point[] {a, b});
                }
            }
        }
        List<Point> outline = new ArrayList<>();
        Point at = edges.get(0)[0];
        while (!edges.isEmpty()) {
            Point here = at;
            List<Point[]> next = edges.stream().filter(e -> near(e[0], here) || near(e[1], here)).toList();
            assertThat(next).as("one closed outline").isNotEmpty();
            edges.remove(next.get(0));
            outline.add(at);
            at = near(next.get(0)[0], at) ? next.get(0)[1] : next.get(0)[0];
        }
        List<Point> corners = new ArrayList<>();
        for (int i = 0; i < outline.size(); i++) {
            Point a = outline.get((i + outline.size() - 1) % outline.size());
            Point b = outline.get(i);
            Point c = outline.get((i + 1) % outline.size());
            if (Math.abs((b.x() - a.x()) * (c.y() - b.y()) - (b.y() - a.y()) * (c.x() - b.x())) > 1e-6) {
                corners.add(b);
            }
        }
        assertThat(corners).hasSize(joined.sides);
        assertThat(joined.word).isEqualTo(bestName(corners));
    }

    private static boolean near(Point a, Point b) {
        return ShapeDiagrams.distance(a, b) < 1e-6;
    }

    @ParameterizedTest
    @EnumSource(Tiling.class)
    void tilingsMeetTheSameWayAtEveryMarkedPoint(Tiling tiling) {
        String want = switch (tiling) {
            case OCTAGONS_SQUARES -> "octagon,octagon,square";
            case HEXAGONS_TRIANGLES -> "hexagon,hexagon,triangle,triangle";
            case SQUARES_TRIANGLES -> "square,square,triangle,triangle,triangle";
        };
        for (int place = 0; place < 12; place++) {
            String alt = ShapeDiagrams.tiling(tiling, 0, place).alt();
            String marked = alt.substring(alt.indexOf("Round the marked"));
            assertThat(java.util.regex.Pattern.compile("octagon|square|hexagon|triangle").matcher(marked).results()
                .map(java.util.regex.MatchResult::group).sorted().toList()).isEqualTo(List.of(want.split(",")));
        }
        // Every tile has equal sides, so it is drawn regular.
        for (List<Point> tile : tiling.patch()) {
            for (int i = 0; i < tile.size(); i++) {
                assertThat(ShapeDiagrams.distance(tile.get(i), tile.get((i + 1) % tile.size()))).isBetween(0.9999, 1.0001);
            }
        }
    }

    @Test
    void altTextSaysWhatThePictureShowsWithoutTheAnswer() {
        assertThat(ShapeDiagrams.triangle(5, 5, 8, true, 0).alt())
            .isEqualTo("Triangle PQR. PQ is 5 cm, QR is 5 cm and RP is 8 cm.");
        for (Quad q : Quad.values()) {
            assertThat(ShapeDiagrams.quadrilateral(q, 0, 0).alt()).doesNotContainIgnoringCase(q.name());
        }
        for (Joined j : Joined.values()) {
            if (j.word != null && !j.word.equals("triangle")) {
                assertThat(ShapeDiagrams.pieces(j, true, 0).alt()).doesNotContainPattern("\\b" + j.word + "\\b");
            }
        }
        assertThat(ShapeDiagrams.circleLines(List.of(CircleLine.SIDE, CircleLine.ACROSS, CircleLine.FROM_CENTRE), 0).alt())
            .isEqualTo("A circle with a dot at its centre. Line A goes from edge to edge but misses the centre. Line B goes "
                + "from edge to edge through the centre. Line C goes from the centre to the edge.");
        assertThat(SolidDiagrams.net("PQ00/0RST/000U").alt()).isEqualTo("A net of 6 equal squares. Row 1: P in column 1 and "
            + "Q in column 2. Row 2: R in column 2, S in column 3 and T in column 4. Row 3: U in column 4.");
        assertThat(SolidDiagrams.cubes(new int[][] {{2, 1}, {1, 0}}).alt()).endsWith("Row 1: 2, 1. Row 2: 1, 0.");
    }

    @Test
    void unclearOrImpossiblePicturesAreRefused() {
        List<Runnable> bad = List.of(() -> ShapeDiagrams.triangle(3, 4, 7, false, 0),
            () -> ShapeDiagrams.triangle(5, 5, 13, false, 0), () -> ShapeDiagrams.triangle(12, 5, 12, true, 0), () -> ShapeDiagrams.quadrilateral(Quad.KITE, 3, 0),
            () -> ShapeDiagrams.aroundPoint(List.of(4, 4, 4, 4), 0), () -> ShapeDiagrams.aroundPoint(List.of(7), 0),
            () -> ShapeDiagrams.tiling(Tiling.OCTAGONS_SQUARES, 6, 0), () -> ShapeDiagrams.cutRectangle(1, 1, false),
            () -> ShapeDiagrams.bigTriangle(6, true), () -> ShapeDiagrams.circleLines(List.of(CircleLine.ACROSS), 0),
            () -> ShapeDiagrams.circlePoints(10, List.of()), () -> ShapeDiagrams.circlePoints(8, List.of(List.of(1, 9))),
            () -> ShapeDiagrams.weave(List.of("1010", "101")), () -> SolidDiagrams.net("PQRST"),
            () -> SolidDiagrams.nets(List.of("111/111")), () -> SolidDiagrams.cubes(new int[][] {{1, 2}}));
        for (Runnable r : bad) {
            assertThatThrownBy(r::run).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
