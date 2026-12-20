package org.scholarstride.scholarsprout.content.diagram;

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

    enum Kind { FRACTION_STRIP, SHADED_SHAPE, NUMBER_LINE, BLOCK_STACK, BALANCE, CLOCK }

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
        // The longest labels allowed, to check they still fit at phone width.
        new DiagramSample(Kind.BLOCK_STACK, Diagrams.blockStack(List.of(3, 7, 2),
            List.of("Monday", "Saturday", "Tuesday"))),
        new DiagramSample(Kind.BALANCE, Diagrams.balance("WWWWWWWWWW", "10 marbles", Diagrams.Tilt.RIGHT_DOWN)));

    @GetMapping
    List<DiagramSample> samples() {
        return SAMPLES;
    }
}
