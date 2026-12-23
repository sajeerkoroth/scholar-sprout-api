package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.diagram.MeasureDiagrams;

/**
 * {@code M.MEAS.TEMP}, temperature for Grade 5 (chapter CORDOVA.MME5.C10 O2). Scope: whole degrees Celsius from 0 to 50
 * (and 100 for boiling water); nothing below 0 and no Fahrenheit. Atoms: {@code read-thermometer} (marks every 5
 * degrees at difficulty 1, every 2 at 2 and 3, every 1 from 4), {@code warmer-cooler}, {@code temperature-difference},
 * {@code compare-temperatures} and {@code known-temperatures}.
 */
final class TemperatureGenerator extends ChapterGenerator {

    static final String SKILL = "M.MEAS.TEMP";
    private static final List<String> DAYS = List.of("Monday", "Tuesday", "Wednesday", "Thursday");

    TemperatureGenerator() {
        super("temperature", Map.of(SKILL, List.of("read-thermometer", "warmer-cooler", "temperature-difference",
            "compare-temperatures", "known-temperatures")), Map.of(
                "read-thermometer", "reading a thermometer",
                "warmer-cooler", "getting warmer or cooler",
                "temperature-difference", "the difference between temperatures",
                "compare-temperatures", "comparing temperatures",
                "known-temperatures", "temperatures to know"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("read-thermometer", "compare-temperatures", "known-temperatures")
            : d == 2 ? atoms(skill) : atoms(skill).subList(0, 4));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "read-thermometer" -> read(d, rng);
            case "warmer-cooler" -> change(d, rng);
            case "temperature-difference" -> difference(d, rng);
            case "compare-temperatures" -> compare(d, rng);
            default -> known(rng);
        };
    }

    private static Question read(int d, SplittableRandom rng) {
        int step = d == 1 ? 5 : d <= 3 ? 2 : 1;
        int span = step == 5 ? 50 : step == 2 ? 30 : 20;
        int from = 10 * between(rng, 0, (50 - span) / 10);
        int answer = from + step * between(rng, 1, span / step);
        int below = (answer - 1) / 10 * 10;
        int marks = (answer - below) / step;
        Mistakes m = new Mistakes(answer, 0, 60).add(below + marks, ErrorTags.SCALE_MARKS_MISREAD)
            .add(answer - step, ErrorTags.SCALE_MARKS_MISREAD).add(answer + step, ErrorTags.SCALE_MARKS_MISREAD);
        return Question.number("read-thermometer", "What temperature does the thermometer show, in °C?", answer, m,
            "Look at two numbers next to each other. How many degrees is each small mark between them?",
            "Each mark is " + count(step, "degree", "degrees") + ". The liquid is " + count(marks, "mark", "marks") + " above "
                + below + ": " + below + " + " + marks * step + " = " + answer + ", so it shows " + answer + "°C.")
            .withDiagram(MeasureDiagrams.thermometer(from, from + span, step, answer));
    }

    /** Two temperatures {low, high} at least 3 degrees apart; from difficulty 3 taking away needs a borrow. */
    private static int[] pair(int d, SplittableRandom rng) {
        int low;
        int high;
        do {
            low = between(rng, d <= 2 ? 10 : 5, 38);
            high = low + between(rng, 3, d <= 2 ? 9 : 25);
        } while (high > 48 || d == 1 && high % 10 < low % 10 || d >= 3 && high % 10 >= low % 10);
        return new int[] {low, high};
    }

    private static Question change(int d, SplittableRandom rng) {
        int[] t = pair(d, rng);
        boolean up = rng.nextBoolean();
        int by = t[1] - t[0];
        int start = up ? t[0] : t[1];
        int answer = up ? t[1] : t[0];
        Mistakes m = new Mistakes(answer, 0, 99).add(up ? start - by : start + by, ErrorTags.OPPOSITE_OPERATION)
            .add(by, ErrorTags.PART_LEFT_OUT);
        return Question.number("warmer-cooler", up
                ? "It was " + start + "°C in the morning. By noon it was " + by + " degrees warmer. What was the temperature at noon, in °C?"
                : "It was " + start + "°C at noon. By night it was " + by + " degrees cooler. What was the temperature at night, in °C?",
            answer, m, "Does the temperature go up or down? Count on or count back.",
            start + (up ? " + " : " − ") + by + " = " + answer + ", so it was " + answer + "°C.");
    }

    private static Question difference(int d, SplittableRandom rng) {
        int[] t = pair(d, rng);
        int answer = t[1] - t[0];
        Mistakes m = new Mistakes(answer, 0, 99).add(t[0] + t[1], ErrorTags.OPPOSITE_OPERATION)
            .add(t[1], ErrorTags.WHOLE_NOT_DIFFERENCE);
        if (t[1] % 10 < t[0] % 10) {
            m.add((t[1] / 10 - t[0] / 10) * 10 + t[0] % 10 - t[1] % 10, ErrorTags.SMALLER_FROM_LARGER);
        }
        return Question.number("temperature-difference", "One day the highest temperature was " + t[1]
                + "°C and the lowest was " + t[0] + "°C. How many degrees apart are they?", answer, m,
            "Count up from the lowest temperature to the highest.",
            t[1] + " − " + t[0] + " = " + answer + ", so they are " + answer + " degrees apart.");
    }

    private static Question compare(int d, SplittableRandom rng) {
        int days = d == 1 ? 3 : 4;
        int base = between(rng, 12, 30);
        List<Integer> temps = new ArrayList<>();
        while (temps.size() < days) {
            int t = base + between(rng, 0, d <= 2 ? 15 : 8);
            if (!temps.contains(t)) {
                temps.add(t);
            }
        }
        List<Integer> sorted = temps.stream().sorted().toList();
        // From difficulty 4 the second hottest or second coolest, so one look at the numbers is not enough.
        boolean second = d >= 4;
        boolean hot = rng.nextBoolean();
        int answer = hot ? sorted.get(days - (second ? 2 : 1)) : sorted.get(second ? 1 : 0);
        int opposite = hot ? sorted.getFirst() : sorted.getLast();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            if (temps.get(i) != answer) {
                wrong.put(DAYS.get(i), temps.get(i) == opposite ? ErrorTags.OPPOSITE_COMPARISON : ErrorTags.NOT_COMPARED_ALL);
            }
        }
        List<String> shown = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            shown.add(DAYS.get(i) + " " + temps.get(i) + "°C");
        }
        String day = DAYS.get(temps.indexOf(answer));
        String what = (second ? "second " : "") + (hot ? "hottest" : "coolest");
        return Question.choice("compare-temperatures", String.join(", ", shown) + ". Which day was the " + what + "?", day, wrong,
            "Put the temperatures in order first. A bigger number of degrees is hotter.",
            "From coolest to hottest: " + sorted.stream().map(t -> t + "°C").collect(Collectors.joining(", ")) + ". " + day
                + " was the " + what + ".").offeringAll();
    }

    private record Fact(String ask, String answer, List<String> others, String why) {
    }

    private static final List<Fact> FACTS = List.of(
        new Fact("At about what temperature does water boil?", "100°C", List.of("37°C", "50°C", "10°C"),
            "Water boils at about 100°C."),
        new Fact("At what temperature does water freeze into ice?", "0°C", List.of("10°C", "37°C", "100°C"),
            "Water freezes at 0°C."),
        new Fact("About what temperature is a healthy person's body?", "37°C", List.of("10°C", "60°C", "100°C"),
            "A healthy body is about 37°C."),
        new Fact("Which could be the temperature on a very hot summer day?", "42°C", List.of("4°C", "12°C", "95°C"),
            "42°C is a very hot day. 4°C and 12°C are cold, and 95°C is nearly boiling."),
        new Fact("Which could be the temperature inside a fridge?", "4°C", List.of("37°C", "25°C", "60°C"),
            "A fridge is cold but does not freeze its food: about 4°C."));

    private static Question known(SplittableRandom rng) {
        Fact f = pick(rng, FACTS);
        Map<String, String> wrong = new LinkedHashMap<>();
        f.others().forEach(o -> wrong.put(o, ErrorTags.TEMPERATURE_NOT_SENSIBLE));
        return Question.choice("known-temperatures", f.ask(), f.answer(), wrong,
            "Think of what you know: ice is very cold, a room feels just right, and steam is very hot.", f.why());
    }
}
