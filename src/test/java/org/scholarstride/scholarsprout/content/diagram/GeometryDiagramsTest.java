package org.scholarstride.scholarsprout.content.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.diagram.MapDiagrams.Place;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.AngleKind;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.Point;

/** Turn, symmetry and map diagrams (docs#60). Their samples also go through {@link DiagramsTest}'s safety checks. */
class GeometryDiagramsTest {

    static final UnaryOperator<double[]> ACROSS = p -> new double[] {SymmetryDiagrams.W - p[0], p[1]};
    static final UnaryOperator<double[]> DOWN = p -> new double[] {p[0], SymmetryDiagrams.H - p[1]};
    static final UnaryOperator<double[]> HALF_TURN = p -> DOWN.apply(ACROSS.apply(p));

    /** The strokes themselves are symmetrical exactly when the questions say so: no letter is only nearly symmetrical. */
    @Test
    void lettersAreDrawnWithTheSymmetryTheQuestionsRelyOn() {
        for (char c : SymmetryDiagrams.GLYPHS.keySet()) {
            // 1 is a plain upright stroke, only used inside numbers.
            assertThat(same(c, c, ACROSS)).as("vertical line of " + c).isEqualTo("AMTUVWYHOX801".indexOf(c) >= 0);
            assertThat(same(c, c, DOWN)).as("horizontal line of " + c).isEqualTo("BCDEK3HOX801".indexOf(c) >= 0);
            assertThat(same(c, c, HALF_TURN)).as("half turn of " + c).isEqualTo("NSZHOX801".indexOf(c) >= 0);
        }
        assertThat(same('6', '9', HALF_TURN)).as("a 6 turned is a 9").isTrue();
    }

    private static boolean same(char from, char to, UnaryOperator<double[]> move) {
        return strokes(from, move).equals(strokes(to, p -> p));
    }

    /** Every stroke moved and written the same way round, sorted. */
    private static List<String> strokes(char c, UnaryOperator<double[]> move) {
        return Arrays.stream(SymmetryDiagrams.GLYPHS.get(c)).map(s -> {
            StringBuilder there = new StringBuilder();
            StringBuilder back = new StringBuilder();
            for (int i = 0; i < s.length; i += 2) {
                double[] p = move.apply(new double[] {s[i], s[i + 1]});
                String at = "(" + Svg.num(p[0]) + "," + Svg.num(p[1]) + ")";
                there.append(at);
                back.insert(0, at);
            }
            return there.compareTo(back) < 0 ? there.toString() : back.toString();
        }).sorted().toList();
    }

    @Test
    void altTextSaysWhatThePictureShowsWithoutTheAnswer() {
        assertThat(TurnDiagrams.turn(8, 3, false).alt()).isEqualTo("A circle marked into 8 equal parts, with an arrow that "
            + "started at the top. It moved off towards the left and went through 3 of the parts.");
        assertThat(TurnDiagrams.clockTurn(12, 3).alt())
            .isEqualTo("A clock face with only the minute hand. It started at 12 and moved forward to 3.");
        assertThat(TurnDiagrams.clockTurn(5, 5).alt()).endsWith("moved forward, all the way round, back to 5.");
        for (int degrees : List.of(40, 90, 130, 180)) {
            assertThat(TurnDiagrams.angle(degrees, 30).alt()).doesNotContainPattern("acute|right|obtuse|straight|\\d");
        }
        assertThat(MapDiagrams.streetMap(List.of(new Place("bank", 0, 3)), List.of(), 1).alt()).isEqualTo("A street map. The "
            + "direction arrow shows that north is at the right. Streets cross in 5 columns, counted from the left, and 4 "
            + "rows, counted from the bottom. Places: bank at column 1, row 4.");
        assertThat(MapDiagrams.metroMap("Park", "Fort", "Zoo", List.of(1, 2, 3), 1, 1).alt()).isEqualTo("A metro map with "
            + "three lines from Park to Fort: the green line has 1 station in between, the orange line has 2 stations in "
            + "between and the black line has 3 stations in between. Only the orange line goes on after Fort, straight to "
            + "Zoo.");
    }

    @Test
    void cornersAreMeasured() {
        List<Point> shape = List.of(new Point(0, 0), new Point(3, 0), new Point(5, 3), new Point(0, 3));
        assertThat(List.of(0, 1, 2, 3).stream().map(i -> TurnDiagrams.kindAt(shape, i)))
            .containsExactly(AngleKind.RIGHT, AngleKind.OBTUSE, AngleKind.ACUTE, AngleKind.RIGHT);
    }

    @Test
    void unclearOrImpossiblePicturesAreRefused() {
        List<Runnable> bad = List.of(() -> TurnDiagrams.turn(5, 1, true), () -> TurnDiagrams.turn(8, 9, true),
            () -> TurnDiagrams.clockTurn(0, 3), () -> TurnDiagrams.angle(85, 0), () -> TurnDiagrams.angle(170, 0),
            () -> TurnDiagrams.cornerShape(List.of(new Point(0, 0), new Point(10, 0), new Point(11, 10))),
            () -> SymmetryDiagrams.glyphs(List.of("Q")), () -> SymmetryDiagrams.glyphs(List.of("AB")),
            () -> SymmetryDiagrams.designs(null, List.of("10101")),
            () -> SymmetryDiagrams.designs(null, List.of("101010101", "101010101")),
            () -> MapDiagrams.streetMap(List.of(new Place("bank", 5, 0)), List.of(), 0),
            () -> MapDiagrams.streetMap(List.of(new Place("bank", 0, 0)), List.of(new Place("", 0, 0), new Place("", 1, 1)), 0),
            () -> MapDiagrams.metroMap("A", "B", "C", List.of(1, 2, 6), 0, 1),
            () -> MapDiagrams.numberedGrid(13, List.of(new Place("lion", 1, 1))),
            () -> MapDiagrams.numberedGrid(6, List.of(new Place("lion", 1, 1), new Place("bear", 4, 1))));
        for (Runnable r : bad) {
            assertThatThrownBy(r::run).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
