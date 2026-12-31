package org.scholarstride.scholarsprout.content.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.FlatShape;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.LineKind;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Shape;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Tilt;

/** Diagrams drawn by code (docs#61): every one passes the media repo's safe-SVG rules and has alt text. */
class DiagramsTest {

    /** Elements a diagram may contain; anything else means the writer has grown past what was reviewed. */
    static final List<String> ALLOWED = List.of("svg", "title", "rect", "circle", "path", "polygon", "line", "text");

    /** Every builder over its whole input range, plus the endpoint's samples. */
    static Stream<Diagram> everyDiagram() {
        List<Diagram> all = new ArrayList<>();
        for (int parts = 1; parts <= 12; parts++) {
            for (int shaded = 0; shaded <= parts; shaded++) {
                all.add(Diagrams.fractionStrip(parts, shaded));
                all.add(Diagrams.shadedShape(Shape.CIRCLE, parts, shaded));
                all.add(Diagrams.shadedShape(Shape.RECTANGLE, parts, shaded));
            }
        }
        all.add(Diagrams.numberLine(0, 20, 1, List.of(0, 20), 10));
        all.add(Diagrams.numberLine(-5, 5, 2, List.of(), null));
        all.add(Diagrams.numberLine(0, 1, 12, List.of(5), 11));
        all.add(Diagrams.blockStack(List.of(10, 0, 10, 1, 2, 3), List.of("a", "bb", "ccc", "1", "22", "333")));
        all.add(Diagrams.blockStack(List.of(0), null));
        for (Tilt t : Tilt.values()) {
            all.add(Diagrams.balance("10 kg", "?", t));
        }
        for (int h = 1; h <= 12; h++) {
            all.add(Diagrams.clock(h));
        }
        for (FlatShape s : FlatShape.values()) {
            all.add(Diagrams.flatShape(s));
            all.add(Diagrams.shapeRow(List.of(s)));
        }
        all.add(Diagrams.shapeRow(Collections.nCopies(Diagrams.MAX_SHAPES, FlatShape.RECTANGLE)));
        all.add(Diagrams.shapeRow(Arrays.asList(FlatShape.CIRCLE, null, FlatShape.TRIANGLE, null, FlatShape.SQUARE,
            FlatShape.RECTANGLE, null)));
        for (FlatShape s : FlatShape.values()) {
            all.add(Diagrams.shapeSteps(s, List.of(1, 3, 5, Diagrams.MAX_ROW_SHAPES)));
        }
        all.add(Diagrams.turningRow(Collections.nCopies(Diagrams.MAX_SHAPES, Diagrams.Pointing.LEFT)));
        all.add(Diagrams.turningRow(Arrays.asList(Diagrams.Pointing.UP, null, Diagrams.Pointing.DOWN)));
        for (LineKind k : LineKind.values()) {
            all.add(Diagrams.lines(List.of(k)));
        }
        all.add(Diagrams.lines(List.of(LineKind.CURVED, LineKind.CURVED, LineKind.VERTICAL, LineKind.SLANTING)));
        all.add(Diagrams.pictograph(List.of("a"), List.of(0)));
        all.add(Diagrams.pictograph(List.of("a", "b", "c", "d", "e"), List.of(15, 15, 15, 15, 15)));
        all.add(Diagrams.plan(Arrays.asList(null, null, null, null, "x", null, null, null, null)));
        for (int cm = 2; cm <= Diagrams.MAX_RULER_CM; cm++) {
            all.add(Diagrams.ruler(cm, false, 0, cm * 10));
        }
        for (int cm = 2; cm <= Diagrams.MAX_RULER_CM_WITH_MM; cm++) {
            all.add(Diagrams.ruler(cm, true, 3, cm * 10 - 1));
        }
        all.add(Diagrams.squareGrid(1, 1, List.of(Diagrams.Cell.EMPTY)));
        all.add(Diagrams.squareGrid(Diagrams.MAX_GRID, Diagrams.MAX_GRID,
            Collections.nCopies(Diagrams.MAX_GRID * Diagrams.MAX_GRID, Diagrams.Cell.FULL)));
        all.add(Diagrams.fractionWall(List.of(new Diagrams.Strip(1, 0), new Diagrams.Strip(12, 12))));
        all.add(Diagrams.fractionWall(Collections.nCopies(Diagrams.MAX_STRIPS, new Diagrams.Strip(5, 2))));
        all.add(Diagrams.pictograph(Collections.nCopies(Diagrams.MAX_ROWS, "W".repeat(6)),
            Collections.nCopies(Diagrams.MAX_ROWS, 2 * Diagrams.MAX_SCALED_ICONS - 1), 10, "two-wheelers"));
        all.add(Diagrams.barGraph("x", List.of("a"), List.of(0), 1));
        DiagramController.SAMPLES.forEach(s -> all.add(s.diagram()));
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("everyDiagram")
    void everyDiagramIsSafeScalableAndDescribed(Diagram d) {
        assertThat(SafeSvg.problems(d.svg())).isEmpty();
        assertThat(d.svg()).startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ");
        assertThat(d.svg()).doesNotContain("width=\"100%\"").contains("<title>");
        assertThat(d.alt()).isNotBlank().endsWith(".");
        Matcher tag = Pattern.compile("<([a-zA-Z][a-zA-Z0-9]*)").matcher(d.svg());
        while (tag.find()) {
            assertThat(ALLOWED).as("element in %s", d.alt()).contains(tag.group(1));
        }
    }

    @Test
    void altTextSaysWhatThePictureShows() {
        assertThat(Diagrams.fractionStrip(4, 1).alt()).isEqualTo("A strip cut into 4 equal parts, with 1 part shaded.");
        assertThat(Diagrams.shadedShape(Shape.CIRCLE, 4, 3).alt())
            .isEqualTo("A circle cut into 4 equal parts, with 3 parts shaded.");
        assertThat(Diagrams.numberLine(0, 2, 4, List.of(3), 6).alt())
            .isEqualTo("A number line from 0 to 2, with each whole cut into 4 equal steps. A dot is at 3 steps after 0."
                + " A question mark is at 2 steps after 1.");
        assertThat(Diagrams.numberLine(0, 10, 1, List.of(7, 3), null).alt())
            .isEqualTo("A number line from 0 to 10. Dots are at 3 and 7.");
        assertThat(Diagrams.numberLine(45, 46, 10, List.of(7), null, 1000).alt())
            .isEqualTo("A number line from 45,000 to 46,000 in steps of 100. A dot is at 45,700.");
        assertThat(Diagrams.numberLine(456, 457, 10, List.of(3), 8, 10).alt())
            .isEqualTo("A number line from 4,560 to 4,570 in steps of 1. A dot is at 4,563. A question mark is at "
                + "4,568.");
        assertThat(Diagrams.numberLine(45, 46, 10, List.of(7), null, 1000).svg()).contains(">45,000<", ">46,000<");
        assertThatThrownBy(() -> Diagrams.numberLine(45, 46, 3, List.of(), null, 1000))
            .as("steps of 333⅓ are not whole").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.numberLine(99, 100, 10, List.of(), null, 1000))
            .as("past 99,999").isInstanceOf(IllegalArgumentException.class);
        assertThat(Diagrams.grouped(999)).isEqualTo("999");
        assertThat(Diagrams.grouped(45_078)).isEqualTo("45,078");
        assertThat(Diagrams.grouped(120_000)).isEqualTo("1,20,000");
        assertThat(Diagrams.blockStack(List.of(4, 1), List.of("A", "B")).alt())
            .isEqualTo("2 stacks of blocks, from left to right: 4 blocks (A) and 1 block (B).");
        assertThat(Diagrams.balance("3 kg", "?", Tilt.RIGHT_DOWN).alt())
            .isEqualTo("A balance with 3 kg on the left pan and ? on the right pan. The right side is lower.");
        assertThat(Diagrams.clock(4).alt()).isEqualTo("A clock face with the numbers 1 to 12. The short hour hand "
            + "points to 4 and the long minute hand points to 12.");
    }

    @Test
    void altTextDescribesShapesLinesPictographsAndPlans() {
        assertThat(Diagrams.flatShape(FlatShape.TRIANGLE).alt())
            .isEqualTo("A flat shape with 3 straight sides and 3 corners.");
        assertThat(Diagrams.flatShape(FlatShape.CIRCLE).alt()).isEqualTo("A flat shape with one curved edge and no corners.");
        // A single shape is described, never named, so "which shape is this?" stays a question.
        for (FlatShape s : FlatShape.values()) {
            assertThat(Diagrams.flatShape(s).alt().toLowerCase()).doesNotContain(s.word());
        }
        assertThat(Diagrams.shapeRow(Arrays.asList(FlatShape.CIRCLE, FlatShape.SQUARE, null)).alt())
            .isEqualTo("Shapes from left to right: circle, square and a question mark.");
        assertThat(Diagrams.shapeRow(Collections.nCopies(7, FlatShape.TRIANGLE)).alt()).startsWith(
            "Shapes in two rows, from left to right and top to bottom: triangle, triangle");
        assertThat(Diagrams.lines(List.of(LineKind.SLANTING)).alt()).isEqualTo("A straight line that leans to one side.");
        assertThat(Diagrams.lines(List.of(LineKind.VERTICAL, LineKind.CURVED)).alt()).isEqualTo("2 lines labelled A and B."
            + " Line A is a straight line going straight up and down. Line B is a line that bends like a bow.");
        assertThat(Diagrams.pictograph(List.of("mango", "guava"), List.of(4, 1)).alt())
            .isEqualTo("A pictograph where each circle stands for 1. mango: 4 circles and guava: 1 circle.");
        assertThat(Diagrams.plan(Arrays.asList("window", null, "clock", "shelf", "table", "cupboard", null, "door",
            "plant")).alt()).isEqualTo("A plan of a room seen from above, with north at the top, south at the bottom,"
            + " west on the left and east on the right. Top row: window, empty, clock. Middle row: shelf, table,"
            + " cupboard. Bottom row: empty, door, plant.");
    }

    @Test
    void shapesLinesAndIconsAreDrawnAsAsked() {
        String row = Diagrams.shapeRow(Arrays.asList(FlatShape.CIRCLE, FlatShape.TRIANGLE, FlatShape.SQUARE, null))
            .svg();
        assertThat(count(row, "<circle")).isEqualTo(1);
        assertThat(count(row, "<polygon")).isEqualTo(1);
        assertThat(count(row, "<rect")).isEqualTo(2);
        assertThat(count(row, ">?</text>")).isEqualTo(1);
        // A rectangle is clearly wider than tall; a square is not.
        List<double[]> rect = numbers(Diagrams.flatShape(FlatShape.RECTANGLE).svg(),
            "<rect x=\"[-0-9.]+\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\" height=\"([-0-9.]+)\"");
        assertThat(rect.get(0)[0] / rect.get(0)[1]).isGreaterThan(2);
        List<double[]> square = numbers(Diagrams.flatShape(FlatShape.SQUARE).svg(),
            "<rect x=\"[-0-9.]+\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\" height=\"([-0-9.]+)\"");
        assertThat(square.get(0)[0]).isEqualTo(square.get(0)[1]);
        assertThat(Diagrams.lines(List.of(LineKind.VERTICAL)).svg()).contains("x1=\"120\" y1=\"20\" x2=\"120\" y2=\"180\"");
        assertThat(Diagrams.lines(List.of(LineKind.HORIZONTAL)).svg()).contains("x1=\"40\" y1=\"100\" x2=\"200\" y2=\"100\"");
        assertThat(count(Diagrams.lines(List.of(LineKind.CURVED)).svg(), "<path")).isEqualTo(1);
        String picto = Diagrams.pictograph(List.of("a", "b", "c"), List.of(3, 0, 5)).svg();
        assertThat(count(picto, "<circle")).as("8 icons and 1 in the key").isEqualTo(9);
        assertThat(viewBoxWidth(Diagrams.pictograph(List.of("W".repeat(Diagrams.MAX_LABEL)), List.of(15)).svg()))
            .isLessThanOrEqualTo(Diagrams.MAX_WIDTH);
        assertThat(viewBoxWidth(Diagrams.plan(Collections.nCopies(9, "W".repeat(Diagrams.MAX_LABEL))).svg()))
            .isLessThanOrEqualTo(Diagrams.MAX_WIDTH);
        String plan = Diagrams.plan(Arrays.asList("WWWWWWWWWW", "door", null, null, null, null, null, null, null)).svg();
        List<double[]> sizes = numbers(plan, "font-size=\"([0-9.]+)\"[^>]*>(?:WWWWWWWWWW|door)<");
        assertThat(sizes.get(0)[0]).as("a long label shrinks to fit its square")
            .isLessThanOrEqualTo(92 / Diagrams.textWidth("WWWWWWWWWW", 1));
        assertThat(sizes.get(1)[0]).as("a short label keeps its size").isEqualTo(Diagrams.PLAN_LABEL_SIZE);
    }

    @Test
    void scaledPictographsAndBarGraphsDrawWhatTheyDescribe() {
        Diagram picto = Diagrams.pictograph(List.of("car", "doll", "ball"), List.of(7, 4, 1), 10, "toys");
        assertThat(picto.alt()).isEqualTo("A pictograph where each circle stands for 10 toys. car: 3 and a half circles,"
            + " doll: 2 circles and ball: half a circle.");
        assertThat(count(picto.svg(), "<circle")).as("5 whole icons and 1 in the key").isEqualTo(6);
        assertThat(count(picto.svg(), "<path")).as("2 half icons").isEqualTo(2);

        Diagram bars = Diagrams.barGraph("Number of toys", List.of("car", "doll", "ball"), List.of(15, 5, 0), 5);
        assertThat(bars.alt()).isEqualTo("A bar graph. The axis is labelled Number of toys and goes up in steps of 5,"
            + " from 0 to 20. car: 15, doll: 5 and ball: 0.");
        assertThat(numbers(bars.svg(), "<rect[^>]* height=\"([0-9.]+)\"").stream().map(h -> h[0]).toList())
            .as("3 steps, 1 step and no bar").containsExactly(72.0, 24.0);
        assertThat(count(bars.svg(), "<line")).as("5 lines across and the axis").isEqualTo(6);
    }

    @Test
    void refusesPictographsAndBarGraphsItCannotDraw() {
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a"), List.of(3), 5, "toys")).as("half of an odd scale")
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a"), List.of(2), 1, "toys"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a"), List.of(2 * Diagrams.MAX_SCALED_ICONS + 1), 2, "toys"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.barGraph("Toys", List.of("a"), List.of(7), 5)).as("between two lines")
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.barGraph("Toys", List.of("a"), List.of(Diagrams.MAX_BAR_STEPS), 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.barGraph("Toys", List.of("a", "b"), List.of(1), 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.barGraph("Toys", Collections.nCopies(6, "W".repeat(10)),
            Collections.nCopies(6, 1), 1)).as("too wide for a phone").isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void clockHandsPointWhereTheAltTextSays() {
        // Hour hand: 40 long from the centre (120, 120); at 3 o'clock it points right, at 6 straight down.
        assertThat(Diagrams.clock(3).svg()).contains("x1=\"120\" y1=\"120\" x2=\"160\" y2=\"120\"");
        assertThat(Diagrams.clock(6).svg()).contains("x1=\"120\" y1=\"120\" x2=\"120\" y2=\"160\"");
        // Minute hand always at 12, stopping below the number.
        assertThat(Diagrams.clock(9).svg()).contains("x1=\"120\" y1=\"120\" x2=\"120\" y2=\"58\"");
    }

    @Test
    void shadedPartsMatchTheArguments() {
        String strip = Diagrams.fractionStrip(8, 5).svg();
        assertThat(count(strip, "fill=\"#2a9d8f\"")).isEqualTo(5);
        assertThat(count(strip, "<rect")).isEqualTo(8);
        String circle = Diagrams.shadedShape(Shape.CIRCLE, 6, 2).svg();
        assertThat(count(circle, "<path")).isEqualTo(6);
        assertThat(count(circle, "fill=\"#2a9d8f\"")).isEqualTo(2);
        assertThat(count(Diagrams.blockStack(List.of(3, 4), null).svg(), "<rect")).isEqualTo(7);
    }

    /** The longest labels get room: pans are as wide as their text and inside the picture; stack labels never touch. */
    @Test
    void longLabelsFitTheirSpace() {
        String longest = "W".repeat(Diagrams.MAX_LABEL);
        double need = Diagrams.textWidth(longest, 18);
        for (Tilt t : Tilt.values()) {
            String svg = Diagrams.balance(longest, longest, t).svg();
            double width = viewBoxWidth(svg);
            List<double[]> rects = numbers(svg, "<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\"");
            assertThat(rects).hasSize(2);
            for (double[] r : rects) {
                assertThat(r[1]).isGreaterThanOrEqualTo(need);
                assertThat(r[0]).isGreaterThanOrEqualTo(0);
                assertThat(r[0] + r[1]).isLessThanOrEqualTo(width);
            }
            // Each pan clears the stand: it is at most 22 wide either side of the centre at pan height.
            assertThat(rects.get(0)[0] + rects.get(0)[1]).isLessThanOrEqualTo(width / 2 - 22);
            assertThat(rects.get(1)[0]).isGreaterThanOrEqualTo(width / 2 + 22);
        }
        List<String> labels = List.of(longest, longest);
        String stacks = Diagrams.blockStack(List.of(1, 2), labels).svg();
        assertThat(viewBoxWidth(stacks)).isLessThanOrEqualTo(Diagrams.MAX_WIDTH);
        List<double[]> xs = numbers(stacks, "<text x=\"([-0-9.]+)\"");
        assertThat(xs).hasSize(2);
        double labelWidth = Diagrams.textWidth(longest, 20);
        assertThat(xs.get(0)[0] - labelWidth / 2).isGreaterThanOrEqualTo(0);
        assertThat(xs.get(1)[0] + labelWidth / 2).isLessThanOrEqualTo(viewBoxWidth(stacks));
        assertThat(xs.get(1)[0] - xs.get(0)[0]).isGreaterThan(labelWidth);
        // Six stacks with long labels cannot stay readable at phone width, so they are refused.
        assertThatThrownBy(() -> Diagrams.blockStack(List.of(1, 2, 3, 4, 5, 6),
            List.of(longest, longest, longest, longest, longest, longest)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("phone");
    }

    @Test
    void wideLettersAreMeasuredWide() {
        assertThat(Diagrams.textWidth("WWW", 10)).isGreaterThan(Diagrams.textWidth("iii", 10) * 2.5);
        assertThat(Diagrams.textWidth("", 10)).isZero();
    }

    private static double viewBoxWidth(String svg) {
        Matcher m = Pattern.compile("viewBox=\"0 0 ([0-9.]+) ").matcher(svg);
        assertThat(m.find()).isTrue();
        return Double.parseDouble(m.group(1));
    }

    private static List<double[]> numbers(String svg, String regex) {
        List<double[]> out = new ArrayList<>();
        Matcher m = Pattern.compile(regex).matcher(svg);
        while (m.find()) {
            double[] row = new double[m.groupCount()];
            for (int g = 0; g < row.length; g++) {
                row[g] = Double.parseDouble(m.group(g + 1));
            }
            out.add(row);
        }
        return out;
    }

    @Test
    void labelsAreEscaped() {
        Diagram d = Diagrams.balance("<b>&\"'", "x", Tilt.LEVEL);
        assertThat(d.svg()).contains("&lt;b&gt;&amp;&quot;&#39;").doesNotContain("<b>");
        assertThat(SafeSvg.problems(d.svg())).isEmpty();
    }

    @Test
    void badArgumentsAreRefused() {
        assertThatThrownBy(() -> Diagrams.fractionStrip(0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.fractionStrip(13, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.fractionStrip(4, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.shadedShape(Shape.CIRCLE, 3, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.numberLine(5, 5, 1, List.of(), null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.numberLine(0, 21, 1, List.of(), null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.numberLine(0, 2, 4, List.of(9), null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.numberLine(0, 2, 4, List.of(), -1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.blockStack(List.of(11), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.blockStack(List.of(1, 1, 1, 1, 1, 1, 1), null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.blockStack(List.of(1, 2), List.of("a")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.balance("a very long label", "x", Tilt.LEVEL))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.balance("x onload=1", "x", Tilt.LEVEL))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.balance(" ", "x", Tilt.LEVEL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.clock(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.clock(13)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.flatShape(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.shapeRow(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.shapeRow(Collections.nCopies(Diagrams.MAX_SHAPES + 1, FlatShape.SQUARE)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.lines(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.lines(Collections.nCopies(5, LineKind.CURVED)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a"), List.of(Diagrams.MAX_ICONS + 1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a", "b"), List.of(1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(Collections.nCopies(6, "a"), Collections.nCopies(6, 1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.pictograph(List.of("a=b"), List.of(1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.plan(Collections.nCopies(8, "x"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.plan(Collections.nCopies(9, "a very long label")))
            .isInstanceOf(IllegalArgumentException.class);
    }

    /** The same samples the media repo's checker refuses (scholar-sprout-media/tools/checks.mjs). */
    @ParameterizedTest
    @ValueSource(strings = {
        "<svg viewBox=\"0 0 1 1\"><script>alert(1)</script></svg>",
        "<svg viewBox=\"0 0 1 1\"><foreignObject><div/></foreignObject></svg>",
        "<svg viewBox=\"0 0 1 1\"><rect onclick=\"x()\"/></svg>",
        "<!DOCTYPE svg><svg viewBox=\"0 0 1 1\"></svg>",
        "<svg viewBox=\"0 0 1 1\"><image href=\"https://example.org/x.png\"/></svg>",
        "<svg viewBox=\"0 0 1 1\"><use xlink:href=\"other.svg#a\"/></svg>",
        "<svg viewBox=\"0 0 1 1\"><rect style=\"fill:url(https://example.org/p)\"/></svg>",
        "<svg viewBox=\"0 0 1 1\"><style>@import 'x.css';</style></svg>",
        "<svg viewBox=\"0 0 1 1\"><animate attributeName=\"r\"/></svg>",
        "<svg viewBox=\"0 0 1 1\"><style>@keyframes a{}</style></svg>",
        "<svg width=\"1\"></svg>",
        "<div><svg viewBox=\"0 0 1 1\"></svg></div>",
    })
    void unsafeSvgIsRefused(String svg) {
        assertThat(SafeSvg.problems(svg)).isNotEmpty();
        assertThatThrownBy(() -> new Diagram(svg, "x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void localLinksAreAllowedAndSizeIsLimited() {
        assertThat(SafeSvg.problems("<svg viewBox=\"0 0 1 1\"><use href=\"#a\"/><rect fill=\"url(#g)\"/></svg>")).isEmpty();
        String big = "<svg viewBox=\"0 0 1 1\">" + "<rect/>".repeat(SafeSvg.MAX_BYTES / 7 + 1) + "</svg>";
        assertThat(SafeSvg.problems(big)).singleElement().asString().contains("limit");
    }

    @Test
    void rulersAndGridsSayWhatTheyShow() {
        Diagram ruler = Diagrams.ruler(10, true, 20, 67);
        assertThat(ruler.alt()).isEqualTo("A ruler marked in centimetres from 0 to 10, with 10 small millimetre marks "
            + "in each centimetre. A strip lies along it from the 2 cm mark to 7 small marks after the 6 cm mark.");
        assertThat(count(ruler.svg(), "<line")).as("101 marks").isEqualTo(101);
        assertThat(count(Diagrams.ruler(15, false, 0, 90).svg(), "<line")).as("16 cm marks").isEqualTo(16);
        Diagram grid = Diagrams.squareGrid(3, 2, List.of(Diagrams.Cell.FULL, Diagrams.Cell.HALF, Diagrams.Cell.EMPTY,
            Diagrams.Cell.EMPTY, Diagrams.Cell.EMPTY, Diagrams.Cell.EMPTY));
        assertThat(grid.alt()).isEqualTo("A grid of 3 by 2 equal squares. From the top, row 1: 1 shaded square and "
            + "1 half-shaded square; row 2: none shaded.");
        assertThat(count(grid.svg(), "<rect")).isEqualTo(6);
        assertThat(count(grid.svg(), "<polygon")).isEqualTo(1);
    }

    @Test
    void fractionWallsSayWhatTheyShow() {
        Diagram wall = Diagrams.fractionWall(List.of(new Diagrams.Strip(3, 1), new Diagrams.Strip(6, 0)));
        assertThat(wall.alt()).isEqualTo("2 strips of the same length, one under another. From the top, strip 1 is "
            + "cut into 3 equal parts, with 1 part shaded; strip 2 is cut into 6 equal parts, with no parts shaded.");
        assertThat(count(wall.svg(), "<rect")).isEqualTo(9);
        assertThatThrownBy(() -> Diagrams.fractionWall(List.of(new Diagrams.Strip(3, 1))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.fractionWall(Collections.nCopies(5, new Diagrams.Strip(3, 1))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.fractionWall(List.of(new Diagrams.Strip(3, 1), new Diagrams.Strip(13, 1))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.fractionWall(List.of(new Diagrams.Strip(3, 4), new Diagrams.Strip(3, 1))))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void badRulersAndGridsAreRefused() {
        assertThatThrownBy(() -> Diagrams.ruler(11, true, 0, 50)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.ruler(16, false, 0, 50)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.ruler(10, false, 0, 45)).as("mm reading on a cm ruler")
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.ruler(5, true, 30, 30)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.ruler(5, true, 0, 51)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.squareGrid(13, 1, Collections.nCopies(13, Diagrams.Cell.FULL)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.squareGrid(2, 2, List.of(Diagrams.Cell.FULL)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Diagrams.squareGrid(1, 1, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aDiagramNeedsAltText() {
        String svg = Diagrams.fractionStrip(2, 1).svg();
        assertThatThrownBy(() -> new Diagram(svg, " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Diagram(svg, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void numbersAreWrittenTheSameEverywhere() {
        assertThat(Svg.num(3)).isEqualTo("3");
        assertThat(Svg.num(37.5)).isEqualTo("37.5");
        assertThat(Svg.num(1.0 / 3)).isEqualTo("0.33");
        assertThat(Svg.num(-0.001)).isEqualTo("0");
        assertThatThrownBy(() -> Svg.num(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
