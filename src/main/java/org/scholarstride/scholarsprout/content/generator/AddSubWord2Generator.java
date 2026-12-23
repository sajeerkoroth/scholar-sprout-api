package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADDSUB.WORD2}, stories with two to four steps of adding and taking away (chapters NCERT.MM5.C04 O7,
 * C05 O8, C08 O9, docs#60). Scope: whole numbers to 99,999 (to 999 at difficulty 1, 9,999 at 2), addition and
 * subtraction only, one unit per story (₹, km, kg or m; stories in mixed units belong with {@code M.MEAS.CONVERT}),
 * nothing ever below zero. Atoms by the number of steps: {@code two-step} (difficulty 1–3), {@code three-step}
 * (3–5), {@code four-step} (5). Stories: a school council's money left after spending, a road trip's distance in
 * all, rice on a ship after loading and unloading at ports, metres still to climb to a peak (never higher than a
 * real mountain).
 */
final class AddSubWord2Generator extends ChapterGenerator {

    static final String SKILL = "M.ADDSUB.WORD2";
    static final List<String> ATOMS = List.of("two-step", "three-step", "four-step");
    private static final String TRAVEL = "NCERT.MM5.C04";
    private static final String LENGTH = "NCERT.MM5.C05";
    private static final String WEIGHT = "NCERT.MM5.C08";
    static final List<String> ORDINALS = List.of("first", "second", "third", "fourth", "fifth");
    private static final List<String> SPENT_ON = List.of("books", "paint", "plants", "sports kit", "a banner",
        "snacks");

    AddSubWord2Generator() {
        super("addsub-word2", Map.of(SKILL, ATOMS), Map.of(
            "two-step", "stories with two steps",
            "three-step", "stories with three steps",
            "four-step", "stories with four steps"));
    }

    /** Every number of steps in each chapter; they differ in what the stories are about (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of(TRAVEL, ATOMS, LENGTH, ATOMS, WEIGHT, ATOMS);
    }

    private enum Kind { MONEY, JOURNEY, CARGO, CLIMB }

    /** C04 has all four stories; C05 those in km or m, C08 the one in kg. */
    private static List<Kind> kinds(ChapterLimits limits) {
        return List.of(Kind.values()).stream().filter(k -> switch (k) {
            case MONEY -> limits.allow(TRAVEL);
            case JOURNEY, CLIMB -> limits.allow(TRAVEL, LENGTH);
            case CARGO -> limits.allow(TRAVEL, WEIGHT);
        }).toList();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1, 2 -> "two-step";
            case 3 -> pick(rng, List.of("two-step", "three-step"));
            case 4 -> "three-step";
            default -> pick(rng, List.of("three-step", "four-step"));
        };
    }

    /** One story: the starting amount and each step's amount, negative for taking away. */
    private record Story(int start, List<Integer> steps, String stem, String hint) {

        int answer() {
            return start + steps.stream().mapToInt(Integer::intValue).sum();
        }
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return question(skill, 0, atom, d, ChapterLimits.NONE, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, ChapterLimits limits,
                                SplittableRandom rng) {
        int ops = switch (atom) {
            case "two-step" -> 2;
            case "three-step" -> 3;
            default -> 4;
        };
        int cap = d == 1 ? 999 : d == 2 ? 9999 : 99_999;
        int lo = d == 1 ? 10 : d == 2 ? 100 : 1000;
        List<Kind> kinds = kinds(limits);
        Story story;
        do {
            story = switch (pick(rng, kinds)) {
                case MONEY -> money(ops, cap, lo, rng);
                case JOURNEY -> journey(ops, cap, lo, rng);
                case CARGO -> cargo(ops, cap, lo, rng);
                case CLIMB -> climb(ops, cap, lo, rng);
            };
        } while (!valid(story, cap));
        int answer = story.answer();
        List<Integer> steps = story.steps();
        int last = steps.get(steps.size() - 1);
        int middle = steps.get(steps.size() / 2);
        Mistakes m = new Mistakes(answer, 0, cap).add(answer - 2 * last, ErrorTags.OPPOSITE_OPERATION)
            .add(answer - middle, ErrorTags.MISSED_AN_ITEM);
        return Question.number(atom, story.stem(), answer, m, story.hint(), explain(story));
    }

    /** Every amount from {@code lo}, every running total from 1 to {@code cap}. */
    private static boolean valid(Story s, int cap) {
        int total = s.start();
        if (total < 1 || total > cap) {
            return false;
        }
        for (int step : s.steps()) {
            total += step;
            if (total < 1 || total > cap) {
                return false;
            }
        }
        return true;
    }

    private static String explain(Story s) {
        List<String> lines = new ArrayList<>();
        int total = s.start();
        for (int step : s.steps()) {
            int next = total + step;
            lines.add(n(total) + (step < 0 ? " − " : " + ") + n(Math.abs(step)) + " = " + n(next) + ".");
            total = next;
        }
        return String.join(" ", lines);
    }

    private static String list(List<String> parts) {
        return parts.size() == 1 ? parts.get(0)
            : String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    /** Money left: four steps collect money once, then spend three times. */
    private static Story money(int ops, int cap, int lo, SplittableRandom rng) {
        int start = between(rng, cap / 2, cap);
        List<Integer> steps = new ArrayList<>();
        int spends = ops == 4 ? 3 : ops;
        String collected = "";
        if (ops == 4) {
            int more = between(rng, lo, Math.max(lo, (cap - start) / 2 + lo));
            steps.add(more);
            collected = " It collects ₹" + n(more) + " more at a school fair.";
        }
        List<String> on = new ArrayList<>(SPENT_ON);
        MulFacts69Generator.shuffle(on, rng);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < spends; i++) {
            int spend = between(rng, lo, Math.max(lo, start / (spends + 1)));
            steps.add(-spend);
            parts.add("₹" + n(spend) + " on " + on.get(i));
        }
        return new Story(start, steps, "The school council has ₹" + n(start) + "." + collected + " It spends "
            + list(parts) + ". How much money is left?",
            "Work one step at a time. Money collected adds to what the council has; money spent takes away.");
    }

    /** A road trip: one more day than steps, all added. */
    private static Story journey(int ops, int cap, int lo, SplittableRandom rng) {
        int days = ops + 1;
        int each = cap / days;
        int start = between(rng, lo, Math.max(lo, each));
        List<Integer> steps = new ArrayList<>();
        List<String> parts = new ArrayList<>(List.of(n(start) + " km on the first day"));
        for (int i = 1; i < days; i++) {
            int km = between(rng, lo, Math.max(lo, each));
            steps.add(km);
            parts.add(n(km) + " km on the " + ORDINALS.get(i) + " day");
        }
        return new Story(start, steps, "On a road trip, a family drives " + list(parts)
            + ". How many kilometres do they drive in all?",
            "Add the distances one day at a time, keeping a running total.");
    }

    /** Rice on a ship: each port unloads or loads; the first port always unloads. */
    private static Story cargo(int ops, int cap, int lo, SplittableRandom rng) {
        int start = between(rng, cap / 2, cap);
        List<Integer> steps = new ArrayList<>();
        StringBuilder stem = new StringBuilder("A ship leaves with " + n(start) + " kg of rice.");
        for (int i = 0; i < ops; i++) {
            boolean unload = i == 0 || rng.nextBoolean();
            int kg = between(rng, lo, Math.max(lo, cap / (ops + 2)));
            steps.add(unload ? -kg : kg);
            stem.append(" At the ").append(ORDINALS.get(i)).append(" port it ").append(unload ? "unloads " : "loads ")
                .append(n(kg)).append(" kg.");
        }
        stem.append(" How many kilograms of rice are on the ship now?");
        return new Story(start, steps, stem.toString(),
            "Go port by port. Loading adds rice to the ship; unloading takes rice off.");
    }

    /**
     * Metres still to climb: the camp's height and each day's climb are taken from the peak's height. Peaks stay
     * real-sized whatever the difficulty: hills of 400–999 m at difficulty 1, peaks of 2,000–8,800 m from 2 (no
     * mountain on Earth is higher than 8,849 m).
     */
    private static Story climb(int ops, int cap, int lo, SplittableRandom rng) {
        int start = cap <= 999 ? between(rng, 400, 999) : between(rng, 2000, 8800);
        lo = Math.min(lo, 100);
        List<Integer> steps = new ArrayList<>();
        int camp = between(rng, lo, Math.max(lo, start / 3));
        steps.add(-camp);
        List<String> climbs = new ArrayList<>();
        for (int i = 1; i < ops; i++) {
            int m = between(rng, lo, Math.max(lo, start / (2 * ops)));
            steps.add(-m);
            climbs.add(n(m) + " m on the " + ORDINALS.get(i) + " day");
        }
        return new Story(start, steps, "A peak is " + n(start) + " m high. A team sets up camp at " + n(camp)
            + " m. From the camp it climbs " + list(climbs) + ". How many more metres must it climb to reach the top?",
            "Start from the height of the peak and take away each height the team has already climbed.");
    }
}
