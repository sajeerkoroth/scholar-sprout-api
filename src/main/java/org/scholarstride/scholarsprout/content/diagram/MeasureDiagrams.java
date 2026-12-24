package org.scholarstride.scholarsprout.content.diagram;

import org.scholarstride.scholarsprout.content.diagram.Svg.Anchor;
import org.scholarstride.scholarsprout.content.diagram.Svg.Fill;

/**
 * Measuring tools read by eye: a thermometer (chapter CORDOVA.MME5.C10) and a protractor (C11). The alt texts count
 * the marks and never say the reading, so a child who cannot see the picture has the same work to do.
 */
public final class MeasureDiagrams {

    private MeasureDiagrams() {
    }

    /**
     * An upright thermometer in °C from {@code from} to {@code to} (tens, 0 to 100), numbered every 10 degrees, with a
     * mark every {@code step} degrees (1, 2 or 5; at most 20 marks) and the liquid at {@code reading}, on a mark above
     * {@code from}.
     */
    public static Diagram thermometer(int from, int to, int step, int reading) {
        if (from < 0 || to > 100 || to <= from || from % 10 != 0 || to % 10 != 0) {
            throw new IllegalArgumentException("a thermometer runs between tens from 0 to 100");
        }
        if (step != 1 && step != 2 && step != 5 || (to - from) / step > 20) {
            throw new IllegalArgumentException("a thermometer has at most 20 marks, every 1, 2 or 5 degrees");
        }
        if (reading <= from || reading > to || (reading - from) % step != 0) {
            throw new IllegalArgumentException("the liquid ends on a mark above " + from + ", not at " + reading);
        }
        double top = 30;
        double bottom = 230;
        double perDegree = (bottom - top) / (to - from);
        double level = bottom - (reading - from) * perDegree;
        Svg svg = new Svg(300, 290);
        svg.rect(138, top - 14, 24, bottom - top + 28, Fill.PAPER);
        svg.rect(138, level, 24, bottom + 14 - level, Fill.ACCENT);
        svg.circle(150, 260, 22, Fill.ACCENT);
        for (int t = from; t <= to; t += step) {
            double y = bottom - (t - from) * perDegree;
            boolean ten = t % 10 == 0;
            svg.line(162, y, ten ? 184 : 174, y, ten ? 3 : 2);
            if (ten) {
                svg.text(192, y + 7, Integer.toString(t), 20, Anchor.START);
            }
        }
        svg.text(108, top + 7, "°C", 20, Anchor.MIDDLE);
        int below = (reading - 1) / 10 * 10;
        int marks = (reading - below) / step;
        String alt = "A thermometer in degrees Celsius, numbered every 10 degrees from " + from + " to " + to
            + ", with a mark every " + (step == 1 ? "degree" : step + " degrees") + ". The liquid ends "
            + marks + (marks == 1 ? " mark" : " marks") + " above " + below + ".";
        return new Diagram(svg.build(alt), alt);
    }

    /**
     * An angle of {@code degrees} (5 to 175) on a half-circle protractor, one arm along its flat edge: to the right, or
     * to the left when {@code fromLeft}. Marks are every 10 degrees, or every 5 when {@code fives}, and numbers every
     * 30. One scale starts at that arm; with {@code twoScales} a second one runs the other way outside it.
     */
    public static Diagram protractor(int degrees, boolean fromLeft, boolean twoScales, boolean fives) {
        int step = fives ? 5 : 10;
        if (degrees < step || degrees > 180 - step || degrees % step != 0) {
            throw new IllegalArgumentException("the arm lies on a mark between the ends, not at " + degrees);
        }
        double cx = 180;
        double cy = 170;
        double r = 110;
        Svg svg = new Svg(360, 190);
        svg.sector(cx, cy, r, -0.25, 0.25, Fill.PAPER);
        for (int a = 0; a <= 180; a += step) {
            double cos = Math.cos(Math.toRadians(a));
            double sin = Math.sin(Math.toRadians(a));
            boolean numbered = a % 30 == 0;
            double in = r - (numbered ? 18 : a % 10 == 0 ? 12 : 7);
            svg.line(cx + in * cos, cy - in * sin, cx + r * cos, cy - r * sin, numbered ? 3 : 2);
            if (numbered) {
                // a runs from the right-hand end; the scale in use starts at the arm on the flat edge.
                String used = Integer.toString(fromLeft ? 180 - a : a);
                svg.text(cx + (r + 16) * cos, cy - (r + 14) * sin + 6, used, 16, Anchor.MIDDLE);
                if (twoScales) {
                    String other = Integer.toString(fromLeft ? a : 180 - a);
                    // Far enough out that 30 and 150 don't run together as "15030" (docs#114).
                    svg.text(cx + (r + 50) * cos, cy - (r + 44) * sin + 6, other, 16, Anchor.MIDDLE);
                }
            }
        }
        double base = fromLeft ? -1 : 1;
        double turn = Math.toRadians(degrees);
        svg.line(cx, cy, cx + base * r, cy, 6, Fill.SHADE);
        svg.line(cx, cy, cx + base * r * Math.cos(turn), cy - r * Math.sin(turn), 6, Fill.SHADE);
        svg.circle(cx, cy, 6, Fill.INK);
        int marks = degrees / step;
        String alt = "An angle on a half-circle protractor with a mark every " + step + " degrees"
            + (twoScales ? " and two rows of numbers, one starting from each side" : "") + ". One arm points "
            + (fromLeft ? "left" : "right") + " along the flat edge. The other arm is " + marks
            + (marks == 1 ? " mark" : " marks") + " round from it.";
        return new Diagram(svg.build(alt), alt);
    }
}
