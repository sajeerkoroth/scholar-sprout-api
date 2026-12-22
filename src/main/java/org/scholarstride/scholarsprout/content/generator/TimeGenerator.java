package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Time for Grade 2 (chapters NCERT.JM2.C09, and NCERT.JM2.C01 for reading one month's calendar). Scope from the
 * cards: o'clock times only (no half past, no minutes past the hour); whole hours up to 12 and whole days; no am/pm
 * or 24-hour time. February's length is never asked (in days in a month, two months' days or dates), because it
 * needs leap years, which the chapter leaves out; February still appears in the order of the months.
 * Seasons are left to static items: which months make each season differs across India. Skills and atoms:
 * <ul>
 *   <li>{@code M.TIME.CALENDAR}: {@code month-order}, {@code day-order}, {@code days-in-month},
 *       {@code weeks-to-days}, {@code date-to-day}, {@code count-weekdays}, {@code two-months}. Difficulty:
 *       1 the next or last month or day; 2 adds days in a month, weeks to days and days two or three ahead;
 *       3 adds the day for a date a week or two on; 4 and 5 add counting one weekday in a month and two months'
 *       days.</li>
 *   <li>{@code M.TIME.DURATION}: {@code choose-unit}, {@code hours-between}, {@code end-time},
 *       {@code days-later}, {@code days-between}. Difficulty: 1 choosing the unit; 2 adds hours up to 4;
 *       3 hours up to 11, end times and dates some days later; 4 and 5 add days between two dates.</li>
 *   <li>{@code M.TIME.HOUR}: {@code read-clock} (with a clock face), {@code hand-points}. Difficulty: 1 reading the
 *       clock; from 2 also where each hand points.</li>
 * </ul>
 */
final class TimeGenerator extends ChapterGenerator {

    static final String CALENDAR = "M.TIME.CALENDAR";
    static final String DURATION = "M.TIME.DURATION";
    static final String HOUR = "M.TIME.HOUR";

    static final List<String> MONTHS = List.of("January", "February", "March", "April", "May", "June", "July",
        "August", "September", "October", "November", "December");
    /** Days in each month; February is 0 because it is never asked. */
    private static final List<Integer> LENGTHS = List.of(31, 0, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31);
    static final List<String> DAYS = List.of("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday",
        "Saturday");

    /** Things that take a few hours, days or months (C09 O4; minutes are out of the chapter), in that order. */
    static final Map<String, List<String>> UNITS = units();

    private static final List<String> CLOCK_TIMES = List.of("The school bell rings", "Lunch is ready",
        "The train leaves", "Grandpa wakes up", "The shop opens", "The music class begins");
    private static final List<String> HOUR_STORIES = List.of(
        "The bus leaves at {a} o'clock and reaches the village at {b} o'clock. How many hours does the trip take?",
        "The fair opens at {a} o'clock and closes at {b} o'clock. How many hours is the fair open?",
        "A girl starts painting at {a} o'clock and stops at {b} o'clock. How many hours does she paint?",
        "The shop opens at {a} o'clock and closes at {b} o'clock. How many hours is the shop open?");
    private static final List<String> END_STORIES = List.of("A party starts at {a} o'clock and lasts {n} hours.",
        "A cricket match starts at {a} o'clock and lasts {n} hours.",
        "A train ride starts at {a} o'clock and lasts {n} hours.");

    TimeGenerator() {
        super("time-grade2", Map.of(
            CALENDAR, List.of("month-order", "day-order", "days-in-month", "weeks-to-days", "date-to-day",
                "count-weekdays", "two-months"),
            DURATION, List.of("choose-unit", "hours-between", "end-time", "days-later", "days-between"),
            HOUR, List.of("read-clock", "hand-points")), Map.ofEntries(
            Map.entry("month-order", "the order of the months"), Map.entry("day-order", "the days of the week"),
            Map.entry("days-in-month", "days in each month"), Map.entry("weeks-to-days", "days in a week"),
            Map.entry("date-to-day", "finding the day for a date"),
            Map.entry("count-weekdays", "counting one weekday in a month"),
            Map.entry("two-months", "adding the days of two months"),
            Map.entry("choose-unit", "choosing hours, days or months"),
            Map.entry("hours-between", "hours between two times"), Map.entry("end-time", "finding the end time"),
            Map.entry("days-later", "the date some days later"),
            Map.entry("days-between", "days between two dates"),
            Map.entry("read-clock", "reading o'clock times"), Map.entry("hand-points", "the hour and minute hands")));
    }

    private static Map<String, List<String>> units() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("hours", List.of("You sleep at night.", "You spend the day at school.",
            "You watch a film at the cinema.", "You go on a long bus ride to another town.",
            "The family cooks a big festival meal."));
        map.put("days", List.of("A seed sprouts into a small plant.", "A green banana turns yellow.",
            "A small cut on your knee heals.", "You visit your grandparents for a short holiday."));
        map.put("months", List.of("A puppy grows into a big dog.", "A kitten grows into a cat.",
            "A baby grows its first teeth.", "A banana plant grows its first bunch of bananas.",
            "Winter slowly changes into summer."));
        return Map.copyOf(map);
    }

    /** C01 reads one month's calendar only: no months, and no days to add up (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return skill.equals(CALENDAR) ? Map.of("NCERT.JM2.C01", List.of("day-order", "date-to-day"),
            "NCERT.JM2.C09", atoms(CALENDAR)) : Map.of();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case CALENDAR -> switch (d) {
                case 1 -> pick(rng, List.of("month-order", "day-order"));
                case 2 -> pick(rng, List.of("month-order", "day-order", "days-in-month", "weeks-to-days"));
                case 3 -> pick(rng, List.of("day-order", "days-in-month", "weeks-to-days", "date-to-day"));
                default -> pick(rng, atoms(CALENDAR));
            };
            case DURATION -> switch (d) {
                case 1 -> "choose-unit";
                case 2 -> pick(rng, List.of("choose-unit", "hours-between"));
                case 3 -> pick(rng, List.of("hours-between", "end-time", "days-later"));
                default -> pick(rng, atoms(DURATION));
            };
            default -> d == 1 ? "read-clock" : pick(rng, atoms(HOUR));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "month-order" -> monthOrder(rng);
            case "day-order" -> dayOrder(d, rng);
            case "days-in-month" -> daysInMonth(rng);
            case "weeks-to-days" -> weeksToDays(rng);
            case "date-to-day" -> dateToDay(d, rng);
            case "count-weekdays" -> countWeekdays(rng);
            case "two-months" -> twoMonths(rng);
            case "choose-unit" -> chooseUnit(rng);
            case "hours-between" -> hoursBetween(d, rng);
            case "end-time" -> endTime(rng);
            case "days-later" -> daysLater(rng);
            case "days-between" -> daysBetween(rng);
            case "read-clock" -> readClock(rng);
            default -> handPoints(rng);
        };
    }

    // Calendar

    private static String month(int i) {
        return MONTHS.get(Math.floorMod(i, 12));
    }

    private static String day(int i) {
        return DAYS.get(Math.floorMod(i, 7));
    }

    private static Question monthOrder(SplittableRandom rng) {
        int m = rng.nextInt(12);
        boolean after = rng.nextBoolean();
        int step = after ? 1 : -1;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(month(m - step), ErrorTags.WRONG_DIRECTION);
        wrong.put(month(m + 2 * step), ErrorTags.OFF_BY_ONE);
        wrong.put(month(m - 2 * step), ErrorTags.WRONG_DIRECTION);
        return Question.choice("month-order", "Which month comes just " + (after ? "after " : "before ") + month(m)
                + "?", month(m + step), wrong, "Say the months of the year in order.",
            month(m + step) + " comes just " + (after ? "after " : "before ") + month(m) + ".");
    }

    private static Question dayOrder(int d, SplittableRandom rng) {
        int today = rng.nextInt(7);
        boolean ahead = rng.nextBoolean();
        int n = d == 1 ? 1 : between(rng, 1, 3);
        int step = ahead ? n : -n;
        String ask;
        if (n == 1) {
            ask = ahead ? "What day will it be tomorrow?" : "What day was it yesterday?";
        } else {
            ask = ahead ? "What day will it be in " + n + " days?" : "What day was it " + n + " days ago?";
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(day(today - step), ErrorTags.WRONG_DIRECTION);
        wrong.put(day(today + step + (ahead ? 1 : -1)), ErrorTags.OFF_BY_ONE);
        wrong.put(day(today + step - (ahead ? 1 : -1)), ErrorTags.OFF_BY_ONE);
        return Question.choice("day-order", "Today is " + day(today) + ". " + ask, day(today + step), wrong,
            "Say the days of the week in order.",
            "Counting " + (ahead ? "on " : "back ") + count(n, "day", "days") + " from " + day(today) + " gives "
                + day(today + step) + ".");
    }

    private static int monthWithLength(SplittableRandom rng) {
        int m;
        do {
            m = rng.nextInt(12);
        } while (LENGTHS.get(m) == 0);
        return m;
    }

    private static Question daysInMonth(SplittableRandom rng) {
        int m = monthWithLength(rng);
        int answer = LENGTHS.get(m);
        Mistakes mistakes = new Mistakes(answer, 0, 31).add(answer == 30 ? 31 : 30, ErrorTags.MONTH_LENGTH_MIXED)
            .add(28, ErrorTags.MONTH_LENGTH_MIXED);
        return Question.number("days-in-month", "How many days are there in " + month(m) + "?", answer, mistakes,
            "Count on your knuckles: a month on a knuckle is one of the long months.",
            month(m) + " has " + answer + " days.");
    }

    private static Question weeksToDays(SplittableRandom rng) {
        int n = between(rng, 1, 4);
        Mistakes m = new Mistakes(7 * n, 0, 100).add(7 * n - 7, ErrorTags.OFF_BY_ONE_GROUP)
            .add(7 * n + 7, ErrorTags.OFF_BY_ONE_GROUP).add(n + 7, ErrorTags.ADD_NOT_MULTIPLY);
        String stem = n == 1 ? "How many days are there in 1 week?" : "How many days are there in " + n + " weeks?";
        return Question.number("weeks-to-days", stem, 7 * n, m, "Say the days of the week and count them.",
            n == 1 ? "A week has 7 days." : "A week has 7 days, so " + n + " weeks have "
                + String.join(" + ", Collections.nCopies(n, "7")) + " = " + 7 * n + " days.");
    }

    /** 1st, 2nd, 3rd, 4th … 11th, 12th, 13th … 21st, 22nd, 23rd … 31st. */
    static String ordinal(int n) {
        String suffix = n % 100 >= 11 && n % 100 <= 13 ? "th" : switch (n % 10) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        return n + suffix;
    }

    private static Question dateToDay(int d, SplittableRandom rng) {
        int offset = d <= 3 ? pick(rng, List.of(7, 14)) : pick(rng, List.of(7, 14, 6, 8, 13, 15));
        int first = between(rng, 1, 30 - offset);
        int start = rng.nextInt(7);
        String answer = day(start + offset);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(day(start + offset + 1), ErrorTags.OFF_BY_ONE);
        wrong.put(day(start + offset - 1), ErrorTags.OFF_BY_ONE);
        wrong.put(day(start - offset), ErrorTags.WRONG_DIRECTION);
        return Question.choice("date-to-day", "In this month, the " + ordinal(first) + " is a " + day(start)
                + ". What day is the " + ordinal(first + offset) + "?", answer, wrong,
            "The same day of the week comes again every seven days.",
            "The " + ordinal(first + offset) + " is " + count(offset, "day", "days") + " after the "
                + ordinal(first) + ", so it is a " + answer + ".");
    }

    private static Question countWeekdays(SplittableRandom rng) {
        int length = pick(rng, List.of(30, 31));
        int start = rng.nextInt(7);
        int asked = rng.nextInt(7);
        int answer = 0;
        int firstAsked = 0;
        for (int date = 1; date <= length; date++) {
            if (Math.floorMod(start + date - 1, 7) == asked) {
                answer++;
                if (firstAsked == 0) {
                    firstAsked = date;
                }
            }
        }
        Mistakes m = new Mistakes(answer, 0, 31);
        List<String> dates = new ArrayList<>();
        for (int date = firstAsked; date <= length; date += 7) {
            dates.add(ordinal(date));
        }
        return Question.number("count-weekdays", "A month has " + length + " days. The 1st is a " + day(start)
                + ". How many " + day(asked) + "s are in the month?", answer, m,
            "Find the first one, then jump on seven days at a time to the end of the month.",
            "The " + day(asked) + "s fall on the " + String.join(", ", dates) + ": " + answer + " of them.");
    }

    private static Question twoMonths(SplittableRandom rng) {
        int m;
        do {
            m = rng.nextInt(12);
        } while (LENGTHS.get(m) == 0 || LENGTHS.get((m + 1) % 12) == 0);
        int a = LENGTHS.get(m);
        int b = LENGTHS.get((m + 1) % 12);
        int answer = a + b;
        Mistakes mistakes = new Mistakes(answer, 0, 62).add(60, ErrorTags.MONTH_LENGTH_MIXED)
            .add(61, ErrorTags.MONTH_LENGTH_MIXED).add(62, ErrorTags.MONTH_LENGTH_MIXED);
        return Question.number("two-months", "How many days are there in " + month(m) + " and " + month(m + 1)
                + " together?", answer, mistakes, "Find how many days each month has, then add them.",
            month(m) + " has " + a + " days and " + month(m + 1) + " has " + b + ": " + a + " + " + b + " = "
                + answer + ".");
    }

    // Durations

    private static Question chooseUnit(SplittableRandom rng) {
        List<String> units = List.of("hours", "days", "months");
        String unit = pick(rng, units);
        String sentence = pick(rng, UNITS.get(unit));
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String u : units) {
            wrong.put(u, ErrorTags.WRONG_TIME_UNIT);
        }
        return Question.choice("choose-unit", sentence + " Does it take a few hours, days or months?", unit,
            wrong,
            "Think about how long it really takes: would it be done by tomorrow, or much later?",
            "It takes a few " + unit + ".").offeringAll();
    }

    private static Question hoursBetween(int d, SplittableRandom rng) {
        int most = d <= 2 ? 4 : 11;
        int a = between(rng, 1, 11);
        int b = between(rng, a + 1, Math.min(12, a + most));
        int answer = b - a;
        Mistakes m = new Mistakes(answer, 1, 12).add(answer + 1, ErrorTags.COUNTED_BOTH_ENDS)
            .add(b, ErrorTags.TIME_NOT_DURATION).add(a, ErrorTags.TIME_NOT_DURATION)
            .add(a + b, ErrorTags.OPPOSITE_OPERATION);
        String stem = pick(rng, HOUR_STORIES).replace("{a}", Integer.toString(a)).replace("{b}", Integer.toString(b));
        return Question.number("hours-between", stem, answer, m,
            "Count the hours on from the start time to the end time.",
            "From " + a + " o'clock to " + b + " o'clock is " + count(answer, "hour", "hours") + ".");
    }

    private static Question endTime(SplittableRandom rng) {
        int a = between(rng, 1, 10);
        int n = between(rng, 1, Math.min(6, 12 - a));
        int end = a + n;
        Map<String, String> wrong = new LinkedHashMap<>();
        if (end + 1 <= 12) {
            wrong.put((end + 1) + " o'clock", ErrorTags.COUNTED_BOTH_ENDS);
        }
        wrong.put((end - 1) + " o'clock", ErrorTags.OFF_BY_ONE);
        if (a - n >= 1) {
            wrong.put((a - n) + " o'clock", ErrorTags.WRONG_DIRECTION);
        }
        wrong.put(n + " o'clock", ErrorTags.TIME_NOT_DURATION);
        wrong.put(a + " o'clock", ErrorTags.TIME_NOT_DURATION);
        String stem = pick(rng, END_STORIES).replace("{a}", Integer.toString(a))
            .replace("{n} hours", count(n, "hour", "hours")) + " At what time does it end?";
        return Question.choice("end-time", stem, end + " o'clock", wrong,
            "Count on one hour at a time from the start.",
            count(n, "hour", "hours") + " after " + a + " o'clock is " + end + " o'clock.");
    }

    private static Question daysLater(SplittableRandom rng) {
        int start = between(rng, 1, 20);
        int n = between(rng, 2, 9);
        int answer = start + n;
        String month = month(monthWithLength(rng));
        Mistakes m = new Mistakes(answer, 1, 31).add(answer + 1, ErrorTags.COUNTED_BOTH_ENDS)
            .add(start - n, ErrorTags.WRONG_DIRECTION).add(n, ErrorTags.TIME_NOT_DURATION);
        return Question.number("days-later", "A seed is planted on the " + ordinal(start) + " of " + month
                + ". It sprouts " + n + " days later. On what date of the month does it sprout?", answer, m,
            "Count on one day at a time from the day it is planted.",
            n + " days after the " + ordinal(start) + " is the " + ordinal(answer) + ".");
    }

    private static Question daysBetween(SplittableRandom rng) {
        int today = between(rng, 1, 25);
        int festival = between(rng, today + 2, Math.min(30, today + 12));
        int answer = festival - today;
        Mistakes m = new Mistakes(answer, 1, 31).add(answer + 1, ErrorTags.COUNTED_BOTH_ENDS)
            .add(festival, ErrorTags.TIME_NOT_DURATION).add(today + festival, ErrorTags.OPPOSITE_OPERATION);
        return Question.number("days-between", "Today is the " + ordinal(today) + ". A festival is on the "
                + ordinal(festival) + " of the same month. In how many days is the festival?", answer, m,
            "Count on from today, one day at a time, until you reach the festival.",
            "From the " + ordinal(today) + " to the " + ordinal(festival) + " is " + festival + " − " + today + " = "
                + answer + " days.");
    }

    // O'clock

    private static int hourAround(int h, int step) {
        return Math.floorMod(h - 1 + step, 12) + 1;
    }

    private static Question readClock(SplittableRandom rng) {
        int h = between(rng, 1, 12);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (h != 12) {
            wrong.put("12 o'clock", ErrorTags.HANDS_SWAPPED);
        }
        wrong.put(hourAround(h, 1) + " o'clock", ErrorTags.OFF_BY_ONE);
        wrong.put(hourAround(h, -1) + " o'clock", ErrorTags.OFF_BY_ONE);
        Question q = Question.choice("read-clock", pick(rng, CLOCK_TIMES) + " at the time on this clock. What time is "
                + "it?", h + " o'clock", wrong, "The short hand shows the hour; the long hand points straight up.",
            "The short hour hand points to " + h + " and the long minute hand points to 12, so it is " + h
                + " o'clock.");
        return q.withDiagram(Diagrams.clock(h));
    }

    private static Question handPoints(SplittableRandom rng) {
        int h = between(rng, 1, 12);
        boolean hourHand = rng.nextBoolean();
        String answer = hourHand ? Integer.toString(h) : "12";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(hourHand ? "12" : Integer.toString(h), ErrorTags.HANDS_SWAPPED);
        int around = hourHand ? h : 12;
        wrong.put(Integer.toString(hourAround(around, 1)), ErrorTags.OFF_BY_ONE);
        wrong.put(Integer.toString(hourAround(around, -1)), ErrorTags.OFF_BY_ONE);
        return Question.choice("hand-points", "At " + h + " o'clock, which number does the " + (hourHand ? "hour"
                : "minute") + " hand point to?", answer, wrong,
            "The short hand shows the hour; the long hand points straight up at every o'clock time.",
            "At " + h + " o'clock the hour hand points to " + h + " and the minute hand points to 12.");
    }
}
