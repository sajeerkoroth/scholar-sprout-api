package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * {@code M.NUM.ROUND}, rounding to the nearest 10, 100 and 1,000 (chapter NCERT.MM5.C01 O5, docs#60). Numbers to
 * 99,999; a number exactly halfway rounds up. Atoms {@code nearest-10}, {@code nearest-100}, {@code nearest-1000}.
 * By difficulty:
 * <ol>
 *   <li>nearest 10 of a 3- or 4-digit number, with a number line from the ten below to the ten above</li>
 *   <li>nearest 100 of a 4-digit multiple of 10, with a number line in tens</li>
 *   <li>nearest 10 or 100 of a 5-digit number</li>
 *   <li>nearest 1,000 of a 4- or 5-digit number</li>
 *   <li>any place; or which number shares a rounded value (rounds to 46,000)</li>
 * </ol>
 * The number line shows both ends, the answer among them: like the chapter's rabbit hopping to the nearer end, it
 * shows the choice, not the answer.
 */
final class RoundingGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.ROUND";
    static final List<String> ATOMS = List.of("nearest-10", "nearest-100", "nearest-1000");
    private static final int MAX = 99_999;

    RoundingGenerator() {
        super("round", Map.of(SKILL, ATOMS), Map.of(
            "nearest-10", "rounding to the nearest ten",
            "nearest-100", "rounding to the nearest hundred",
            "nearest-1000", "rounding to the nearest thousand"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> "nearest-10";
            case 2 -> "nearest-100";
            case 3 -> pick(rng, List.of("nearest-10", "nearest-100"));
            case 4 -> "nearest-1000";
            default -> pick(rng, ATOMS);
        };
    }

    static int place(String atom) {
        return switch (atom) {
            case "nearest-10" -> 10;
            case "nearest-100" -> 100;
            default -> 1000;
        };
    }

    static String placeName(int place) {
        return switch (place) {
            case 10 -> "ten";
            case 100 -> "hundred";
            default -> "thousand";
        };
    }

    static int round(int x, int place) {
        return (x + place / 2) / place * place;
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        int place = place(atom);
        if (d == 5 && rng.nextBoolean()) {
            return shares(atom, place, rng);
        }
        int x = number(place, d, rng);
        int answer = round(x, place);
        int other = answer == x - x % place ? x - x % place + place : x - x % place; // the other end
        Mistakes m = new Mistakes(answer, 0, MAX).add(other, ErrorTags.ROUNDED_WRONG_WAY);
        for (int p : List.of(10, 100, 1000)) {
            if (p != place) {
                m.add(round(x, p), ErrorTags.ROUNDED_WRONG_PLACE);
            }
        }
        m.add(answer + place, ErrorTags.ROUNDED_WRONG_WAY).add(answer - place, ErrorTags.ROUNDED_WRONG_WAY);
        Question q = Question.number(atom, "Round " + n(x) + " to the nearest " + placeName(place) + ".", answer, m,
            "Look at the digit just to the right of the " + placeName(place) + "s place: 5 or more rounds up, "
                + "4 or less rounds down.",
            n(x) + " is between " + n(x - x % place) + " and " + n(x - x % place + place) + ". It is nearer "
                + n(answer) + (x % place * 2 == place ? " (halfway rounds up)" : "") + ".");
        if (d <= 2) {
            int lo = (x - x % place) / place;
            int stepValue = place / 10;
            q = q.withDiagram(Diagrams.numberLine(lo, lo + 1, 10, List.of((x % place) / stepValue), null, place));
        }
        return q;
    }

    /** A number to round, never already rounded; at difficulty 1–2 on a step of the number line (a tenth of the place). */
    private static int number(int place, int d, SplittableRandom rng) {
        int lo = switch (d) {
            case 1 -> 100;
            case 2, 4 -> 1000;
            default -> 10_000;
        };
        int hi = switch (d) {
            case 1, 2 -> 9999;
            case 4 -> MAX - 500;
            default -> MAX - 50;
        };
        if (place == 1000 && hi > MAX - 500) {
            hi = MAX - 500;
        }
        lo = Math.max(lo, place);
        while (true) {
            int x = between(rng, lo, hi);
            if (d <= 2) {
                x -= x % (place / 10); // on a step of the number line
            }
            if (x % place != 0 && x - x % place + place <= MAX) { // both ends of the range shown stay in scope
                return x;
            }
        }
    }

    /** Which number rounds to a given value: one inside the range, others just outside it on each side. */
    private static Question shares(String atom, int place, SplittableRandom rng) {
        int target = place * between(rng, 10_000 / place + 1, (MAX - place) / place);
        int lo = target - place / 2;          // smallest number that rounds to target
        int hi = target + place / 2 - 1;      // largest
        int answer = between(rng, lo, hi);
        if (answer == target) {
            answer = lo;
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n(lo - between(rng, 1, Math.max(1, place / 10))), ErrorTags.ROUNDED_WRONG_WAY);
        wrong.put(n(hi + between(rng, 1, Math.max(1, place / 10))), ErrorTags.ROUNDED_WRONG_WAY);
        wrong.put(n(target + place + between(rng, 1, place / 2 - 1)), ErrorTags.ROUNDED_WRONG_PLACE);
        return Question.choice(atom, "Which number rounds to " + n(target) + " when you round it to the nearest "
                + placeName(place) + "?", n(answer), wrong,
            "A number rounds to this value when it is less than halfway to the next " + placeName(place)
                + " on either side.",
            "The numbers from " + n(lo) + " to " + n(hi) + " round to " + n(target) + ".");
    }
}
