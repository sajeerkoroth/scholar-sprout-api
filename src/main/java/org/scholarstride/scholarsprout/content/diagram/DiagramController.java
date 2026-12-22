package org.scholarstride.scholarsprout.content.diagram;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADMIN only (SecurityConfig: /api/v1/admin/**). Contract: listDiagramSamples.
 * Fixed samples of every diagram kind, so they can be checked at phone width before a generator uses them (docs#61).
 */
@RestController
@RequestMapping("/api/v1/admin/diagrams")
class DiagramController {

    /** Contract: DiagramSample. */
    record DiagramSample(Kind kind, Diagram diagram) {
    }

    enum Kind { FRACTION_STRIP, SHADED_SHAPE, NUMBER_LINE, BLOCK_STACK, BALANCE, CLOCK, FLAT_SHAPE, SHAPE_ROW, LINES,
        PICTOGRAPH, PLAN, RULER, SQUARE_GRID, FRACTION_WALL, BAR_GRAPH, TURN, CLOCK_TURN, ANGLE, GLYPHS, DESIGN, STREET_MAP, KEY_MAP,
        METRO_MAP, NUMBERED_GRID, POLYGON, TILING, SHAPE_PIECES, CIRCLE, WEAVE, CUBE_NET, CUBES }

    static final List<DiagramSample> SAMPLES = List.of(
        new DiagramSample(Kind.FRACTION_STRIP, Diagrams.fractionStrip(4, 1)),
        new DiagramSample(Kind.FRACTION_STRIP, Diagrams.fractionStrip(8, 5)),
        new DiagramSample(Kind.SHADED_SHAPE, Diagrams.shadedShape(Diagrams.Shape.CIRCLE, 4, 3)),
        new DiagramSample(Kind.SHADED_SHAPE, Diagrams.shadedShape(Diagrams.Shape.CIRCLE, 2, 1)),
        new DiagramSample(Kind.SHADED_SHAPE, Diagrams.shadedShape(Diagrams.Shape.RECTANGLE, 3, 2)),
        new DiagramSample(Kind.NUMBER_LINE, Diagrams.numberLine(0, 10, 1, List.of(3, 7), null)),
        new DiagramSample(Kind.NUMBER_LINE, Diagrams.numberLine(0, 2, 4, List.of(3), 6)),
        new DiagramSample(Kind.BLOCK_STACK, Diagrams.blockStack(List.of(4, 2, 6), List.of("A", "B", "C"))),
        new DiagramSample(Kind.BLOCK_STACK, Diagrams.blockStack(List.of(5), null)),
        new DiagramSample(Kind.BALANCE, Diagrams.balance("3 kg", "?", Diagrams.Tilt.LEVEL)),
        new DiagramSample(Kind.BALANCE, Diagrams.balance("apple", "2 cubes", Diagrams.Tilt.LEFT_DOWN)),
        new DiagramSample(Kind.CLOCK, Diagrams.clock(3)),
        new DiagramSample(Kind.CLOCK, Diagrams.clock(11)),
        new DiagramSample(Kind.FLAT_SHAPE, Diagrams.flatShape(Diagrams.FlatShape.TRIANGLE)),
        new DiagramSample(Kind.FLAT_SHAPE, Diagrams.flatShape(Diagrams.FlatShape.RECTANGLE)),
        new DiagramSample(Kind.SHAPE_ROW, Diagrams.shapeRow(Arrays.asList(Diagrams.FlatShape.CIRCLE,
            Diagrams.FlatShape.SQUARE, Diagrams.FlatShape.SQUARE, Diagrams.FlatShape.CIRCLE, Diagrams.FlatShape.SQUARE,
            null))),
        new DiagramSample(Kind.SHAPE_ROW, Diagrams.shapeRow(List.of(Diagrams.FlatShape.TRIANGLE,
            Diagrams.FlatShape.CIRCLE, Diagrams.FlatShape.RECTANGLE, Diagrams.FlatShape.SQUARE,
            Diagrams.FlatShape.TRIANGLE, Diagrams.FlatShape.CIRCLE, Diagrams.FlatShape.TRIANGLE,
            Diagrams.FlatShape.RECTANGLE, Diagrams.FlatShape.TRIANGLE))),
        // The widest row, to check it still reads at phone width.
        new DiagramSample(Kind.SHAPE_ROW, Diagrams.shapeSteps(Diagrams.FlatShape.RECTANGLE, List.of(3, 5, 7))),
        new DiagramSample(Kind.SHAPE_ROW, Diagrams.turningRow(Arrays.asList(Diagrams.Pointing.UP,
            Diagrams.Pointing.RIGHT, Diagrams.Pointing.DOWN, Diagrams.Pointing.LEFT, Diagrams.Pointing.UP,
            Diagrams.Pointing.RIGHT, null))),
        new DiagramSample(Kind.LINES, Diagrams.lines(List.of(Diagrams.LineKind.SLANTING))),
        new DiagramSample(Kind.LINES, Diagrams.lines(List.of(Diagrams.LineKind.VERTICAL, Diagrams.LineKind.CURVED,
            Diagrams.LineKind.HORIZONTAL, Diagrams.LineKind.SLANTING))),
        new DiagramSample(Kind.PICTOGRAPH, Diagrams.pictograph(List.of("mango", "banana", "guava"),
            List.of(4, 7, 2))),
        new DiagramSample(Kind.PLAN, Diagrams.plan(Arrays.asList("window", null, "clock", "shelf", "table",
            "cupboard", null, "door", "plant"))),
        new DiagramSample(Kind.RULER, Diagrams.ruler(10, true, 0, 47)),
        new DiagramSample(Kind.RULER, Diagrams.ruler(15, false, 30, 120)),
        new DiagramSample(Kind.SQUARE_GRID, Diagrams.squareGrid(4, 3, List.of(
            Diagrams.Cell.FULL, Diagrams.Cell.FULL, Diagrams.Cell.HALF, Diagrams.Cell.EMPTY,
            Diagrams.Cell.FULL, Diagrams.Cell.FULL, Diagrams.Cell.FULL, Diagrams.Cell.HALF,
            Diagrams.Cell.EMPTY, Diagrams.Cell.FULL, Diagrams.Cell.EMPTY, Diagrams.Cell.EMPTY))),
        // The most squares a grid may have, to check it still reads at phone width.
        new DiagramSample(Kind.SQUARE_GRID, Diagrams.squareGrid(12, 12, java.util.Collections.nCopies(144,
            Diagrams.Cell.HALF))),
        new DiagramSample(Kind.FRACTION_WALL, Diagrams.fractionWall(List.of(new Diagrams.Strip(3, 1),
            new Diagrams.Strip(6, 2)))),
        // The most strips and the smallest parts, to check they still read at phone width.
        new DiagramSample(Kind.FRACTION_WALL, Diagrams.fractionWall(List.of(new Diagrams.Strip(1, 1),
            new Diagrams.Strip(4, 3), new Diagrams.Strip(8, 5), new Diagrams.Strip(12, 7)))),
        new DiagramSample(Kind.PICTOGRAPH, Diagrams.pictograph(List.of("car", "doll", "ball"), List.of(7, 4, 3), 10,
            "toys")),
        new DiagramSample(Kind.BAR_GRAPH, Diagrams.barGraph("Number of toys", List.of("car", "doll", "ball"),
            List.of(35, 20, 15), 5)),
        // The most bars and steps, to check they still read at phone width.
        new DiagramSample(Kind.BAR_GRAPH, Diagrams.barGraph("Two-wheelers", List.of("Mon", "Tue", "Wed", "Thu",
            "Fri", "Sat"), List.of(20, 110, 40, 0, 70, 90), 10)),
        new DiagramSample(Kind.TURN, TurnDiagrams.turn(8, 3, true)),
        new DiagramSample(Kind.TURN, TurnDiagrams.turn(4, 3, false)),
        new DiagramSample(Kind.CLOCK_TURN, TurnDiagrams.clockTurn(12, 3)),
        new DiagramSample(Kind.CLOCK_TURN, TurnDiagrams.clockTurn(5, 5)),
        new DiagramSample(Kind.ANGLE, TurnDiagrams.angle(130, 45)),
        new DiagramSample(Kind.ANGLE, TurnDiagrams.cornerShape(List.of(new TurnDiagrams.Point(0, 0),
            new TurnDiagrams.Point(3, 0), new TurnDiagrams.Point(5, 3), new TurnDiagrams.Point(0, 3)))),
        new DiagramSample(Kind.GLYPHS, SymmetryDiagrams.glyphs(List.of("B", "M", "S", "X"))),
        new DiagramSample(Kind.GLYPHS, SymmetryDiagrams.glyphs(List.of("609", "818", "866", "991"))),
        new DiagramSample(Kind.DESIGN, SymmetryDiagrams.designs(null, List.of("A1000C10B1000010"))),
        new DiagramSample(Kind.DESIGN, SymmetryDiagrams.designs(List.of("1st print", "A", "B", "C", "D"),
            List.of("110010000", "001011000", "000010011", "011010000", "110010000"))),
        new DiagramSample(Kind.STREET_MAP, MapDiagrams.streetMap(List.of(new MapDiagrams.Place("school", 0, 0),
            new MapDiagrams.Place("garden", 1, 0), new MapDiagrams.Place("market", 2, 3),
            new MapDiagrams.Place("temple", 4, 3), new MapDiagrams.Place("stop A", 4, 1)),
            List.of(new MapDiagrams.Place("", 0, 0), new MapDiagrams.Place("", 0, 2), new MapDiagrams.Place("", 2, 2),
                new MapDiagrams.Place("", 2, 3)), 1)),
        new DiagramSample(Kind.KEY_MAP, MapDiagrams.keyMap(Arrays.asList(MapDiagrams.Mark.CIRCLE, null,
            MapDiagrams.Mark.CROSS, null, null, MapDiagrams.Mark.TRIANGLE, null, MapDiagrams.Mark.SQUARE,
            MapDiagrams.Mark.CROSS, null, null, MapDiagrams.Mark.TRIANGLE, null, MapDiagrams.Mark.CIRCLE, null, null),
            List.of("tent", "well", "bridge", "tree"))),
        new DiagramSample(Kind.METRO_MAP, MapDiagrams.metroMap("Museum", "Temple", "Palace", List.of(5, 3, 2), 0, 3)),
        new DiagramSample(Kind.METRO_MAP, MapDiagrams.metroMap("Park", "Zoo", "Fort", List.of(1, 4, 5), 2, 1)),
        new DiagramSample(Kind.NUMBERED_GRID, MapDiagrams.numberedGrid(6, List.of(new MapDiagrams.Place("lion", 2, 5),
            new MapDiagrams.Place("zebra", 5, 2)))),
        // The biggest grid, with signs next to each other and at the edge, to check it still reads at phone width.
        new DiagramSample(Kind.NUMBERED_GRID, MapDiagrams.numberedGrid(12, List.of(new MapDiagrams.Place("peacock", 12, 7),
            new MapDiagrams.Place("monkey", 11, 8), new MapDiagrams.Place("tiger", 3, 3), new MapDiagrams.Place("camel", 4, 2)))),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.triangle(5, 5, 8, true, 0)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.triangle(12, 9, 7, false, 45)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.quadrilateral(ShapeDiagrams.Quad.KITE, 0, 0)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.quadrilateral(ShapeDiagrams.Quad.PARALLELOGRAM, 1, 15)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.quadrilateral(ShapeDiagrams.Quad.RECTANGLE, 2, 30)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.quadrilateral(ShapeDiagrams.Quad.RHOMBUS, 0, 0)),
        new DiagramSample(Kind.POLYGON, ShapeDiagrams.quadrilateral(ShapeDiagrams.Quad.SQUARE, 0, 45)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.aroundPoint(List.of(5, 5, 5), 0)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.aroundPoint(List.of(8, 8), 30)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.aroundPoint(List.of(6, 4, 4), 0)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.tiling(ShapeDiagrams.Tiling.OCTAGONS_SQUARES, 4, 0)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.tiling(ShapeDiagrams.Tiling.HEXAGONS_TRIANGLES, 3, 1)),
        new DiagramSample(Kind.TILING, ShapeDiagrams.tiling(ShapeDiagrams.Tiling.SQUARES_TRIANGLES, 0, 0)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.pieces(ShapeDiagrams.Joined.KITE, true, 0)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.pieces(ShapeDiagrams.Joined.PENTAGON, false, 0)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.pieces(ShapeDiagrams.Joined.SQUARE_FROM_TWO, true, 0)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.cutRectangle(4, 2, true)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.bigTriangle(3, true)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.bigParallelogram(4, 3, false)),
        new DiagramSample(Kind.SHAPE_PIECES, ShapeDiagrams.tangram(0)),
        new DiagramSample(Kind.CIRCLE, ShapeDiagrams.circleLines(List.of(ShapeDiagrams.CircleLine.SIDE,
            ShapeDiagrams.CircleLine.ACROSS, ShapeDiagrams.CircleLine.FROM_CENTRE, ShapeDiagrams.CircleLine.SHORT_SIDE), 15)),
        new DiagramSample(Kind.CIRCLE, ShapeDiagrams.circlePoints(12, List.of(List.of(1, 7), List.of(3, 9)))),
        new DiagramSample(Kind.WEAVE, ShapeDiagrams.weave(List.of("1101101101", "1001001001", "11011??101", "1001001001"))),
        new DiagramSample(Kind.CUBE_NET, SolidDiagrams.nets(List.of("0100/1111/0010", "11111/00100", "10/11/01/01/01",
            "111/111"))),
        new DiagramSample(Kind.CUBE_NET, SolidDiagrams.net("PQ00/0RST/000U")),
        new DiagramSample(Kind.CUBES, SolidDiagrams.cubes(new int[][] {{3, 2, 1}, {2, 2, 0}, {1, 0, 0}})),
        new DiagramSample(Kind.CUBES, SolidDiagrams.paintedCube()),
        // The longest labels allowed, to check they still fit at phone width.
        new DiagramSample(Kind.BLOCK_STACK, Diagrams.blockStack(List.of(3, 7, 2),
            List.of("Monday", "Saturday", "Tuesday"))),
        new DiagramSample(Kind.PICTOGRAPH, Diagrams.pictograph(List.of("WWWWWWWWWW", "kho-kho", "cricket",
            "kabaddi", "hopscotch"), List.of(15, 0, 9, 12, 1))),
        new DiagramSample(Kind.PLAN, Diagrams.plan(List.of("WWWWWWWWWW", "WWWWWWWWWW", "WWWWWWWWWW", "WWWWWWWWWW",
            "WWWWWWWWWW", "WWWWWWWWWW", "WWWWWWWWWW", "WWWWWWWWWW", "WWWWWWWWWW"))),
        new DiagramSample(Kind.BALANCE, Diagrams.balance("WWWWWWWWWW", "10 marbles", Diagrams.Tilt.RIGHT_DOWN)));

    @GetMapping
    List<DiagramSample> samples() {
        return SAMPLES;
    }
}
