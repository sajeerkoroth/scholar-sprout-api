package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.TIME.ELAPSED}, durations, a.m./p.m. and 24-hour time (chapter NCERT.MM5.C12, docs#60). Scope: hours,
 * minutes and seconds; durations up to 12 hours, an end time may fall on the next morning; worked by counting on, so
 * no item needs column subtraction of times. Times are written 6:15 a.m. and, in 24-hour time, 06:15 and 18:15.
 * <ul>
 *   <li>{@code elapsed-same-half-day}: minutes between two morning (or two afternoon) times; from difficulty 4 longer
 *       spans, answered in hours and minutes (a choice).</li>
 *   <li>{@code elapsed-across-noon}: from a morning time to an afternoon one (a choice).</li>
 *   <li>{@code to-24-hour}, {@code from-24-hour}: a choice; 12 a.m. and 12 p.m. only at difficulty 5.</li>
 *   <li>{@code hours-to-minutes}, {@code minutes-to-seconds}: mixed units into the small unit; at difficulty 4–5
 *       seconds also back into minutes and seconds (a choice).</li>
 *   <li>{@code end-time}, {@code start-time}: a time and a duration (a choice); crossing noon from difficulty 4 and
 *       midnight at 5.</li>
 *   <li>{@code seconds-or-minutes}: which unit fits an activity.</li>
 * </ul>
 */
final class ElapsedTimeGenerator extends ChapterGenerator {

    static final String SKILL = "M.TIME.ELAPSED";
    static final List<String> ATOMS = List.of("elapsed-same-half-day", "elapsed-across-noon", "to-24-hour",
        "from-24-hour", "hours-to-minutes", "minutes-to-seconds", "end-time", "start-time", "seconds-or-minutes");
    static final int DAY = 24 * 60;

    /** An activity and the unit that fits how long it takes. */
    record Activity(String what, String unit) {
    }

    static final List<Activity> ACTIVITIES = List.of(
        new Activity("clapping your hands 5 times", "Seconds"), new Activity("blinking your eyes", "Seconds"),
        new Activity("jumping once", "Seconds"), new Activity("writing the letter A", "Seconds"),
        new Activity("taking a sip of water", "Seconds"), new Activity("tying one shoelace", "Seconds"),
        new Activity("brushing your teeth", "Minutes"), new Activity("boiling an egg", "Minutes"),
        new Activity("taking a bath", "Minutes"), new Activity("eating your lunch", "Minutes"),
        new Activity("walking 1 km", "Minutes"), new Activity("doing morning yoga", "Minutes"),
        new Activity("a train journey to another city", "Hours"), new Activity("a night's sleep", "Hours"),
        new Activity("a school day", "Hours"), new Activity("a long bus ride to the hills", "Hours"));

    static final List<String> EVENTS = List.of("Morning yoga", "A painting class", "A cricket match", "A picnic",
        "A walking race", "A music lesson", "A train journey", "A film", "A school trip", "A homework session");

    ElapsedTimeGenerator() {
        super("elapsed-time", Map.of(SKILL, ATOMS), Map.of(
            "elapsed-same-half-day", "time taken in the morning or afternoon",
            "elapsed-across-noon", "time taken across noon",
            "to-24-hour", "writing 24-hour time",
            "from-24-hour", "reading 24-hour time",
            "hours-to-minutes", "changing hours into minutes",
            "minutes-to-seconds", "changing minutes into seconds",
            "end-time", "finding when something ends",
            "start-time", "finding when something starts",
            "seconds-or-minutes", "choosing seconds or minutes"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, List.of("seconds-or-minutes", "hours-to-minutes", "minutes-to-seconds",
                "elapsed-same-half-day"));
            case 2 -> pick(rng, List.of("hours-to-minutes", "minutes-to-seconds", "elapsed-same-half-day",
                "to-24-hour", "from-24-hour", "end-time"));
            case 3 -> pick(rng, List.of("elapsed-same-half-day", "to-24-hour", "from-24-hour", "end-time",
                "start-time", "hours-to-minutes"));
            case 4 -> pick(rng, List.of("elapsed-same-half-day", "elapsed-across-noon", "end-time", "start-time",
                "minutes-to-seconds"));
            default -> pick(rng, List.of("elapsed-across-noon", "end-time", "start-time", "to-24-hour",
                "from-24-hour"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        Question q = switch (atom) {
            case "elapsed-same-half-day" -> sameHalf(d, rng);
            case "elapsed-across-noon" -> acrossNoon(rng);
            case "to-24-hour" -> to24(d, rng);
            case "from-24-hour" -> from24(d, rng);
            case "hours-to-minutes" -> hoursToMinutes(d, rng);
            case "minutes-to-seconds" -> minutesToSeconds(d, rng);
            case "end-time" -> endTime(d, rng);
            case "start-time" -> startTime(d, rng);
            default -> unit(rng);
        };
        return new Question(q.atom(), tidy(q.stem()), tidy(q.hint()), tidy(q.explanation()), q.diagram(), q.answer(),
            q.mistakes(), q.specific(), q.choice(), q.wrong(), q.offerAll(), q.audio());
    }

    /** A sentence ending in a time keeps one full stop: "ends at 3:25 p.m." not "p.m..". */
    static String tidy(String text) {
        return text.replace(".m..", ".m.");
    }

    /** Minutes after midnight as 12-hour time: 6:05 a.m., 12:30 p.m. */
    static String clock12(int t) {
        t = Math.floorMod(t, DAY);
        int h = t / 60;
        int hour = h % 12 == 0 ? 12 : h % 12;
        return hour + ":" + two(t % 60) + (h < 12 ? " a.m." : " p.m.");
    }

    /** Minutes after midnight as 24-hour time: 06:05, 18:30. */
    static String clock24(int t) {
        t = Math.floorMod(t, DAY);
        return two(t / 60) + ":" + two(t % 60);
    }

    private static String two(int x) {
        return String.format(Locale.ROOT, "%02d", x);
    }

    /** {@code 2 hours 45 minutes}, {@code 1 hour}, {@code 45 minutes}. */
    static String duration(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        String hours = count(h, "hour", "hours");
        String mins = count(m, "minute", "minutes");
        return h == 0 ? mins : m == 0 ? hours : hours + " " + mins;
    }

    /** A time between {@code from} and {@code to} minutes after midnight, on 5 minutes, never on the hour. */
    private static int time(SplittableRandom rng, int from, int to) {
        int t;
        do {
            t = 5 * between(rng, (from + 4) / 5, to / 5);
        } while (t % 60 == 0);
        return t;
    }

    /** As if the clock's hours and minutes were one number: 7:40 is 740 (the slip of treating an hour as 100). */
    private static int decimal(int t) {
        return t / 60 * 100 + t % 60;
    }

    private static Question sameHalf(int d, SplittableRandom rng) {
        int maxSpan = d == 1 ? 60 : d == 2 ? 120 : d == 3 ? 180 : 360;
        int half = rng.nextBoolean() ? 0 : 12 * 60;
        int start;
        int end;
        do {
            start = time(rng, half + 60, half + 11 * 60);
            end = time(rng, start + 10, Math.min(start + maxSpan, half + 12 * 60 - 5));
        } while (end <= start || (d >= 4 && end - start <= 120));
        int span = end - start;
        String event = pick(rng, EVENTS);
        String hint = "Count on from the start time to the next hour, then on to the end time.";
        String explain = "From " + clock12(start) + " to " + clock12(end) + " is " + duration(span) + ".";
        if (d >= 4) {
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(duration(span + 60), ErrorTags.OFF_BY_ONE_HOUR);
            wrong.put(duration(span - 60), ErrorTags.OFF_BY_ONE_HOUR);
            int asDecimal = decimal(end) - decimal(start);
            if (asDecimal % 100 != span % 60 || asDecimal / 100 != span / 60) {
                wrong.put(count(asDecimal / 100, "hour", "hours") + " " + count(asDecimal % 100, "minute", "minutes"),
                    ErrorTags.TIME_AS_DECIMAL);
            }
            return Question.choice("elapsed-same-half-day", event + " starts at " + clock12(start) + " and ends at "
                + clock12(end) + ". How long does it last?", duration(span), wrong, hint, explain);
        }
        Mistakes m = new Mistakes(span, 1, 720).add(decimal(end) - decimal(start), ErrorTags.TIME_AS_DECIMAL)
            .add(span + 60, ErrorTags.OFF_BY_ONE_HOUR).add(span - 60, ErrorTags.OFF_BY_ONE_HOUR)
            .add(Math.abs(end % 60 - start % 60), ErrorTags.PART_LEFT_OUT);
        return Question.number("elapsed-same-half-day", event + " starts at " + clock12(start) + " and ends at "
            + clock12(end) + ". How many minutes does it last?", span, m, hint, explain + " That is " + span
            + " minutes.");
    }

    private static Question acrossNoon(SplittableRandom rng) {
        int start;
        int end;
        do {
            start = time(rng, 7 * 60, 11 * 60 + 55);
            end = time(rng, 12 * 60 + 5, 18 * 60);
        } while (end - start < 90);
        int span = end - start;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(duration(12 * 60 - span), ErrorTags.AM_PM_MIXED);
        wrong.put(duration(span + 60), ErrorTags.OFF_BY_ONE_HOUR);
        wrong.put(duration(span - 60), ErrorTags.OFF_BY_ONE_HOUR);
        String event = pick(rng, EVENTS);
        return Question.choice("elapsed-across-noon", event + " starts at " + clock12(start) + " and ends at "
                + clock12(end) + ". How long does it last?", duration(span), wrong,
            "Count on from " + clock12(start) + " to 12 noon, then from noon to " + clock12(end) + ".",
            clock12(start) + " to 12 noon is " + duration(12 * 60 - start) + ", and noon to " + clock12(end) + " is "
                + duration(end - 12 * 60) + ". Together: " + duration(span) + ".");
    }

    /** A time for 24-hour questions: never on the hour; 12 a.m. or 12 p.m. only at difficulty 5. */
    private static int anyTime(int d, SplittableRandom rng) {
        if (d == 5 && rng.nextInt(3) == 0) {
            return time(rng, 0, 55) + (rng.nextBoolean() ? 0 : 12 * 60);
        }
        return rng.nextBoolean() ? time(rng, 60, 11 * 60 + 55) : time(rng, 13 * 60, 23 * 60 + 55);
    }

    private static Question to24(int d, SplittableRandom rng) {
        int t = anyTime(d, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(clock24(t + 12 * 60), ErrorTags.AM_PM_MIXED);
        wrong.put(clock24(t + (t >= 12 * 60 ? -2 * 60 : 10 * 60)), ErrorTags.HOUR_24_WRONG);
        wrong.put(clock24(t + 60), ErrorTags.OFF_BY_ONE_HOUR);
        if (t / 60 == 0) {
            wrong.put("12:" + two(t % 60), ErrorTags.AM_PM_MIXED);
            wrong.put("24:" + two(t % 60), ErrorTags.HOUR_24_WRONG);
        }
        return Question.choice("to-24-hour", "Write " + clock12(t) + " in 24-hour time.", clock24(t), wrong,
            "Times after noon add 12 to the hour. Times before noon keep their hour, written with two digits. "
                + "Midnight is 00.",
            clock12(t) + " is " + clock24(t) + " in 24-hour time.");
    }

    private static Question from24(int d, SplittableRandom rng) {
        int t = anyTime(d, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(clock12(t + 12 * 60), ErrorTags.AM_PM_MIXED);
        if (t >= 13 * 60 && t < 22 * 60) {
            wrong.put(clock12(t - 10 * 60 + 12 * 60), ErrorTags.HOUR_24_WRONG);
        }
        wrong.put(clock12(t + 60), ErrorTags.OFF_BY_ONE_HOUR);
        wrong.put(clock12(t - 60), ErrorTags.OFF_BY_ONE_HOUR);
        return Question.choice("from-24-hour", "What is " + clock24(t) + " in 12-hour time?", clock12(t), wrong,
            "If the hour is 13 or more, take away 12 and it is p.m. Hours before 12 are a.m.",
            clock24(t) + " is " + clock12(t) + ".");
    }

    private static Question hoursToMinutes(int d, SplittableRandom rng) {
        int h = between(rng, 2, d == 1 ? 6 : 12);
        int m = d == 1 ? 0 : 5 * between(rng, 1, 11);
        int answer = h * 60 + m;
        Mistakes mk = new Mistakes(answer, 1, 99_999).add(h * 100 + m, ErrorTags.TIME_AS_DECIMAL)
            .add(h * 60, ErrorTags.PART_LEFT_OUT).add(answer + 60, ErrorTags.OFF_BY_ONE_HOUR)
            .add(answer - 60, ErrorTags.OFF_BY_ONE_HOUR);
        String shown = duration(answer);
        return Question.number("hours-to-minutes", shown + " = ? minutes", answer, mk,
            "Every hour is 60 minutes." + (m > 0 ? " Then add the minutes left over." : ""),
            h + " × 60 = " + h * 60 + (m > 0 ? ", and " + h * 60 + " + " + m + " = " + answer : "") + ", so " + shown
                + " = " + answer + " minutes.");
    }

    private static Question minutesToSeconds(int d, SplittableRandom rng) {
        int min = between(rng, 2, d == 1 ? 9 : 15);
        int sec = d == 1 ? 0 : between(rng, 5, 59);
        int total = min * 60 + sec;
        String shown = count(min, "minute", "minutes") + (sec > 0 ? " " + count(sec, "second", "seconds") : "");
        if (d >= 4 && rng.nextBoolean()) {
            Map<String, String> wrong = new LinkedHashMap<>();
            if (total % 100 < 60) {
                wrong.put(count(total / 100, "minute", "minutes") + " " + count(total % 100, "second", "seconds"),
                    ErrorTags.TIME_AS_DECIMAL);
            }
            wrong.putIfAbsent(count(min + 1, "minute", "minutes") + " " + count(sec, "second", "seconds"),
                ErrorTags.OFF_BY_ONE);
            wrong.putIfAbsent(count(min - 1, "minute", "minutes") + " " + count(sec, "second", "seconds"),
                ErrorTags.OFF_BY_ONE);
            return Question.choice("minutes-to-seconds", "Write " + total + " seconds in minutes and seconds.", shown,
                wrong, "Every 60 seconds make 1 minute. Find how many whole minutes there are, then the seconds left.",
                min + " × 60 = " + min * 60 + ", and " + total + " − " + min * 60 + " = " + sec + ", so " + total
                    + " seconds = " + shown + ".");
        }
        Mistakes mk = new Mistakes(total, 1, 99_999).add(min * 100 + sec, ErrorTags.TIME_AS_DECIMAL)
            .add(min * 60, ErrorTags.PART_LEFT_OUT);
        return Question.number("minutes-to-seconds", shown + " = ? seconds", total, mk,
            "Every minute is 60 seconds." + (sec > 0 ? " Then add the seconds left over." : ""),
            min + " × 60 = " + min * 60 + (sec > 0 ? ", and " + min * 60 + " + " + sec + " = " + total : "") + ", so "
                + shown + " = " + total + " seconds.");
    }

    /** A start time and a duration for {@code end-time} and {@code start-time}, by difficulty. */
    private record Span(int start, int minutes) {
    }

    private static Span span(int d, SplittableRandom rng) {
        while (true) {
            int start = switch (d) {
                case 1, 2, 3 -> time(rng, 6 * 60, 9 * 60 + 55) + (rng.nextBoolean() ? 0 : 12 * 60);
                case 4 -> time(rng, 8 * 60, 11 * 60 + 55);
                default -> time(rng, 18 * 60, 23 * 60 + 25);
            };
            int hours = between(rng, d == 1 ? 1 : 0, d <= 3 ? 2 : 9);
            int mins = d == 1 ? 0 : 5 * between(rng, 1, 11);
            int minutes = hours * 60 + mins;
            int end = start + minutes;
            boolean carries = start % 60 + mins >= 60;
            boolean ok = switch (d) {
                case 1 -> true;
                case 2 -> !carries;
                case 3 -> carries;
                case 4 -> end > 12 * 60 && end < 24 * 60;
                default -> end > DAY;
            };
            boolean sameHalf = start / (12 * 60) == end / (12 * 60);
            if (ok && minutes > 0 && minutes <= 12 * 60 && (d >= 4 || sameHalf) && end % 60 != 0) {
                return new Span(start, minutes);
            }
        }
    }

    private static Question endTime(int d, SplittableRandom rng) {
        Span s = span(d, rng);
        int end = s.start() + s.minutes();
        Map<String, String> wrong = new LinkedHashMap<>();
        if (s.start() % 60 + s.minutes() % 60 >= 60) {
            wrong.put(clock12(end - 60), ErrorTags.UNITS_NOT_REGROUPED);
        }
        if (s.start() / (12 * 60) != Math.floorMod(end, DAY) / (12 * 60)) {
            wrong.put(clock12(end + 12 * 60), ErrorTags.AM_PM_MIXED);
        }
        wrong.putIfAbsent(clock12(end + 60), ErrorTags.OFF_BY_ONE_HOUR);
        wrong.putIfAbsent(clock12(end - 60), ErrorTags.OFF_BY_ONE_HOUR);
        String event = pick(rng, EVENTS);
        return Question.choice("end-time", event + " starts at " + clock12(s.start()) + " and lasts "
                + duration(s.minutes()) + ". When does it end?", clock12(end), wrong,
            "Count on the hours first, then the minutes. 60 minutes make 1 hour.",
            clock12(s.start()) + " + " + duration(s.minutes()) + " = " + clock12(end)
                + (end >= DAY ? " the next morning." : "."));
    }

    private static Question startTime(int d, SplittableRandom rng) {
        Span s = span(d, rng);
        int end = s.start() + s.minutes();
        Map<String, String> wrong = new LinkedHashMap<>();
        if (s.start() % 60 + s.minutes() % 60 >= 60) {
            wrong.put(clock12(s.start() + 60), ErrorTags.UNITS_NOT_REGROUPED);
        }
        if (s.start() / (12 * 60) != Math.floorMod(end, DAY) / (12 * 60)) {
            wrong.put(clock12(s.start() + 12 * 60), ErrorTags.AM_PM_MIXED);
        }
        wrong.putIfAbsent(clock12(end + s.minutes()), ErrorTags.OPPOSITE_OPERATION);
        wrong.putIfAbsent(clock12(s.start() - 60), ErrorTags.OFF_BY_ONE_HOUR);
        wrong.putIfAbsent(clock12(s.start() + 60), ErrorTags.OFF_BY_ONE_HOUR);
        String event = pick(rng, EVENTS);
        String endText = clock12(end) + (end >= DAY ? " the next morning" : "");
        return Question.choice("start-time", event + " ends at " + endText + ". It lasted " + duration(s.minutes())
                + ". When did it start?", clock12(s.start()), wrong,
            "Count back from the end time: the hours first, then the minutes.",
            clock12(end) + " − " + duration(s.minutes()) + " = " + clock12(s.start()) + ".");
    }

    private static Question unit(SplittableRandom rng) {
        Activity a = pick(rng, ACTIVITIES);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String u : List.of("Seconds", "Minutes", "Hours")) {
            wrong.put(u, ErrorTags.WRONG_TIME_UNIT);
        }
        return Question.choice("seconds-or-minutes", "Would you time " + a.what() + " in seconds, minutes or hours?",
            a.unit(), wrong, "Think about how long it takes: a clap is over very quickly, a meal takes longer, and a journey much longer.",
            capital(a.what()) + " takes a few " + a.unit().toLowerCase(Locale.ROOT) + ".");
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
