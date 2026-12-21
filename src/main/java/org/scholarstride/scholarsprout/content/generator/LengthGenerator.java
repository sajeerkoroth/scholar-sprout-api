package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * {@code M.MEAS.LEN}, choosing a unit of length and measuring with a ruler (chapter NCERT.MM5.C05 O1, O4, docs#60).
 * Only Grade 5 maps it, but the skill map puts it at Grade 2 (DECISIONS, Exam Prep answers G), so a Grade 2 child
 * gets a small version, as for {@code M.NUM.EVENODD}: centimetres and metres only, rulers to 15 cm read from 0. A
 * request without {@code grade} gets the Grade 2 limits.
 * <ul>
 *   <li>{@code best-unit}: Grade 5, which of mm, cm, m or km fits; Grade 2, about how long a thing is (15 cm, not
 *       15 m).</li>
 *   <li>{@code read-ruler-cm}: a strip on a ruler in whole centimetres; at Grade 5 from difficulty 3 it does not
 *       start at 0.</li>
 *   <li>{@code read-ruler-mm} (Grade 5 only): a strip on a 10 cm ruler with millimetre marks, answered in mm; from
 *       difficulty 4 it does not start at 0.</li>
 * </ul>
 */
final class LengthGenerator extends ChapterGenerator {

    static final String SKILL = "M.MEAS.LEN";
    static final List<String> GRADE2_ATOMS = List.of("best-unit", "read-ruler-cm");
    static final List<String> GRADE5_ATOMS = List.of("best-unit", "read-ruler-cm", "read-ruler-mm");
    static final List<String> UNITS = List.of("mm", "cm", "m", "km");

    /** What to measure, and the unit that fits it (Grade 5). */
    record Thing(String what, String unit) {
    }

    static final List<Thing> THINGS = List.of(
        new Thing("the length of an ant", "mm"), new Thing("the thickness of a coin", "mm"),
        new Thing("the length of a grain of rice", "mm"), new Thing("a sprouting seed's growth in a day", "mm"),
        new Thing("the length of a pencil", "cm"), new Thing("the width of your notebook", "cm"),
        new Thing("the length of your hand", "cm"), new Thing("the height of a cup", "cm"),
        new Thing("the height of a door", "m"), new Thing("the length of a classroom", "m"),
        new Thing("the height of a tall statue", "m"), new Thing("the length of a sari", "m"),
        new Thing("the distance from Delhi to Mumbai", "km"), new Thing("the length of a long train route", "km"),
        new Thing("the distance a cable car travels up a mountain", "km"),
        new Thing("the distance between two cities", "km"));

    /** A thing, about how long it is, and lengths in the wrong unit (Grade 2: cm and m only). */
    record Estimate(String what, String right, List<String> wrong) {
    }

    static final List<Estimate> ESTIMATES = List.of(
        new Estimate("a pencil", "15 cm", List.of("15 m", "50 m", "1 cm")),
        new Estimate("a door", "2 m", List.of("2 cm", "20 m", "20 cm")),
        new Estimate("your hand", "12 cm", List.of("12 m", "50 m", "1 m")),
        new Estimate("a school bus", "10 m", List.of("10 cm", "100 m", "1 cm")),
        new Estimate("a crayon", "8 cm", List.of("8 m", "80 m", "80 cm")),
        new Estimate("a classroom", "8 m", List.of("8 cm", "80 cm", "80 m")),
        new Estimate("a spoon", "14 cm", List.of("14 m", "40 m", "1 m")),
        new Estimate("a bed", "2 m", List.of("2 cm", "20 cm", "20 m")),
        new Estimate("an eraser", "4 cm", List.of("4 m", "40 m", "40 cm")),
        new Estimate("a cricket pitch", "20 m", List.of("20 cm", "2 cm", "2 m")));

    LengthGenerator() {
        super("length", Map.of(SKILL, GRADE5_ATOMS), Map.of(
            "best-unit", "choosing a sensible unit of length",
            "read-ruler-cm", "measuring with a ruler in centimetres",
            "read-ruler-mm", "measuring with a ruler in millimetres"));
    }

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return grade >= 5 ? GRADE5_ATOMS : GRADE2_ATOMS;
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pickAtom(skill, 2, d, rng);
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        if (grade < 5) {
            return d == 1 ? "best-unit" : pick(rng, GRADE2_ATOMS);
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("best-unit", "read-ruler-cm"));
            case 2 -> pick(rng, GRADE5_ATOMS);
            default -> pick(rng, List.of("best-unit", "read-ruler-cm", "read-ruler-mm", "read-ruler-mm"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return question(skill, 2, atom, d, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, SplittableRandom rng) {
        boolean g5 = grade >= 5;
        return switch (atom) {
            case "best-unit" -> g5 ? bestUnit(rng) : estimate(rng);
            case "read-ruler-cm" -> rulerCm(g5, d, rng);
            default -> rulerMm(d, rng);
        };
    }

    private static Question bestUnit(SplittableRandom rng) {
        Thing t = pick(rng, THINGS);
        Map<String, String> wrong = new LinkedHashMap<>();
        UNITS.forEach(u -> wrong.put(u, ErrorTags.UNIT_NOT_SENSIBLE));
        return Question.choice("best-unit", "Which unit would you use to measure " + t.what() + "?", t.unit(), wrong,
            "Think about how big it is. Millimetres are for tiny things, centimetres for things you can hold, metres "
                + "for rooms and buildings, kilometres for long journeys.",
            "Use " + t.unit() + " for " + t.what() + ".");
    }

    private static Question estimate(SplittableRandom rng) {
        Estimate e = pick(rng, ESTIMATES);
        Map<String, String> wrong = new LinkedHashMap<>();
        e.wrong().forEach(w -> wrong.put(w, ErrorTags.UNIT_NOT_SENSIBLE));
        return Question.choice("best-unit", "About how long is " + e.what() + "?", e.right(), wrong,
            "A centimetre is about the width of your finger. A metre is about one big step.",
            capitalised(e.what()) + " is about " + e.right() + " long.");
    }

    private static Question rulerCm(boolean g5, int d, SplittableRandom rng) {
        int cm = between(rng, 10, Diagrams.MAX_RULER_CM);
        boolean fromZero = !g5 || d <= 2;
        int start = fromZero ? 0 : between(rng, 1, cm - 3);
        int end = between(rng, start + 2, cm);
        int length = end - start;
        Mistakes m = new Mistakes(length, 1, 99);
        if (start > 0) {
            m.add(end, ErrorTags.RULER_START_IGNORED);
        }
        String hint = start == 0 ? "The strip starts at 0. Read the number where it ends."
            : "The strip does not start at 0. Count the centimetres from where it starts to where it ends.";
        String explain = start == 0 ? "The strip ends at " + end + ", so it is " + length + " cm long."
            : end + " − " + start + " = " + length + ", so the strip is " + length + " cm long.";
        return Question.number("read-ruler-cm", "How long is the strip, in centimetres?", length, m, hint, explain)
            .withDiagram(Diagrams.ruler(cm, false, start * 10, end * 10));
    }

    private static Question rulerMm(int d, SplittableRandom rng) {
        int cm = Diagrams.MAX_RULER_CM_WITH_MM;
        int start = d <= 3 ? 0 : between(rng, 1, 40);
        int end;
        do {
            end = between(rng, start + 15, cm * 10);
        } while (end % 10 == 0 || (end - start) % 10 == 0);
        int length = end - start;
        Mistakes m = new Mistakes(length, 1, 999).add(length / 10 * 10, ErrorTags.PART_LEFT_OUT);
        if (start > 0) {
            m.add(end, ErrorTags.RULER_START_IGNORED);
        }
        String hint = "1 cm is 10 mm. Count the whole centimetres, then the small marks."
            + (start > 0 ? " The strip does not start at 0." : "");
        String explain = start == 0
            ? "The strip ends " + (end % 10) + " small marks after " + end / 10 + " cm: " + end / 10 + " cm "
                + end % 10 + " mm = " + length + " mm."
            : "It ends at " + end + " mm and starts at " + start + " mm: " + end + " − " + start + " = " + length
                + " mm.";
        return Question.number("read-ruler-mm", "How long is the strip, in millimetres?", length, m, hint, explain)
            .withDiagram(Diagrams.ruler(cm, true, start, end));
    }

    private static String capitalised(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
