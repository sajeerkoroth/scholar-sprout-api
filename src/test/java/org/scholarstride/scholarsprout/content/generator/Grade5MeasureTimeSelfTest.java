package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.g;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.ints;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.num;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the Grade 5 measurement, time and multiplication/division-story skills (docs#60): for every skill,
 * grade and difficulty 1,000 items, and for every atom at every difficulty 200 more. Each item is solved again from
 * its stem (and picture, for rulers, grids and scales) by solvers written apart from the generators, with their own
 * table of units, and checked against the Maths Mela 5 cards (content {@code chapters/maths/NCERT.MM5.C01, C05, C06,
 * C08, C09, C11, C12}): whole numbers to 99,999 written with commas, never negative; units only from the cards;
 * sides to 50 and areas to 4 digits; durations to 12 hours; dividends to 4 digits and multipliers and divisors to
 * 20. {@code M.MEAS.LEN}'s small Grade 2 version (centimetres and metres, rulers read from 0) is checked here too.
 */
class Grade5MeasureTimeSelfTest {

    static final Set<String> SKILLS = Set.of("M.MEAS.LEN", "M.MEAS.CONVERT", "M.MEAS.WEIGHT", "M.MEAS.CAPACITY",
        "M.MEAS.PERIM", "M.MEAS.AREA", "M.TIME.ELAPSED", "M.MULDIV.WORD");

    /** Atoms whose picture is the data itself (a ruler with its strip, a grid with its squares). */
    static final Set<String> PICTURE_IS_THE_DATA = Set.of("read-ruler-cm", "read-ruler-mm", "count-squares",
        "approximate-area");

    /** The test's own units: each in the smallest unit of its kind (mm, mg, ml). */
    static final Map<String, Long> UNIT = Map.ofEntries(Map.entry("mm", 1L), Map.entry("cm", 10L),
        Map.entry("m", 1000L), Map.entry("km", 1_000_000L), Map.entry("mg", 1L), Map.entry("g", 1000L),
        Map.entry("kg", 1_000_000L), Map.entry("quintal", 100_000_000L), Map.entry("tonne", 1_000_000_000L),
        Map.entry("ml", 1L), Map.entry("l", 1000L));
    static final Map<String, String> UNIT_NAMES = Map.of("millimetres", "mm", "centimetres", "cm", "metres", "m",
        "kilometres", "km", "milligrams", "mg", "grams", "g", "kilograms", "kg", "millilitres", "ml", "litres", "l");
    static final Map<String, String> KIND = Map.ofEntries(Map.entry("mm", "L"), Map.entry("cm", "L"),
        Map.entry("m", "L"), Map.entry("km", "L"), Map.entry("mg", "W"), Map.entry("g", "W"), Map.entry("kg", "W"),
        Map.entry("quintal", "W"), Map.entry("tonne", "W"), Map.entry("ml", "C"), Map.entry("l", "C"));

    // Answer keys for the "which fits" questions, kept apart from the generators' lists.
    static final Map<String, String> UNIT_FOR = Map.ofEntries(Map.entry("the length of an ant", "mm"),
        Map.entry("the thickness of a coin", "mm"), Map.entry("the length of a grain of rice", "mm"),
        Map.entry("a sprouting seed's growth in a day", "mm"), Map.entry("the length of a pencil", "cm"),
        Map.entry("the width of your notebook", "cm"), Map.entry("the length of your hand", "cm"),
        Map.entry("the height of a cup", "cm"), Map.entry("the height of a door", "m"),
        Map.entry("the length of a classroom", "m"), Map.entry("the height of a tall statue", "m"),
        Map.entry("the length of a sari", "m"), Map.entry("the distance from Delhi to Mumbai", "km"),
        Map.entry("the length of a long train route", "km"),
        Map.entry("the distance a cable car travels up a mountain", "km"),
        Map.entry("the distance between two cities", "km"));
    static final Map<String, String> HOW_LONG = Map.ofEntries(Map.entry("a pencil", "15 cm"),
        Map.entry("a door", "2 m"), Map.entry("your hand", "12 cm"), Map.entry("a school bus", "10 m"),
        Map.entry("a crayon", "8 cm"), Map.entry("a classroom", "8 m"), Map.entry("a spoon", "14 cm"),
        Map.entry("a bed", "2 m"), Map.entry("an eraser", "4 cm"), Map.entry("a cricket pitch", "20 m"));
    static final Map<String, String> HOW_HEAVY = Map.ofEntries(Map.entry("a mango", "250 g"),
        Map.entry("a school bag", "4 kg"), Map.entry("a gold ring", "5 g"), Map.entry("a pencil", "5 g"),
        Map.entry("a grown-up person", "60 kg"), Map.entry("a tablet of medicine", "500 mg"),
        Map.entry("a loaf of bread", "400 g"), Map.entry("a watermelon", "3 kg"), Map.entry("a car", "1 tonne"),
        Map.entry("a lorry full of sand", "10 tonnes"), Map.entry("a bag of rice for a family", "5 kg"),
        Map.entry("a hen's egg", "50 g"));
    static final Map<String, String> HOW_MUCH = Map.ofEntries(Map.entry("a cup of tea", "150 ml"),
        Map.entry("a bucket", "15 l"), Map.entry("a spoon", "5 ml"), Map.entry("a school water bottle", "1 l"),
        Map.entry("a bathtub", "200 l"), Map.entry("a car's petrol tank", "40 l"),
        Map.entry("a carton of milk", "500 ml"), Map.entry("a glass of juice", "200 ml"),
        Map.entry("a water tank on a roof", "1,000 l"), Map.entry("a small bottle of ink", "50 ml"));
    static final Map<String, String> TIME_UNIT = Map.ofEntries(Map.entry("clapping your hands 5 times", "Seconds"),
        Map.entry("blinking your eyes", "Seconds"), Map.entry("jumping once", "Seconds"),
        Map.entry("writing the letter A", "Seconds"), Map.entry("taking a sip of water", "Seconds"),
        Map.entry("tying one shoelace", "Seconds"), Map.entry("brushing your teeth", "Minutes"),
        Map.entry("boiling an egg", "Minutes"), Map.entry("taking a bath", "Minutes"),
        Map.entry("eating your lunch", "Minutes"), Map.entry("walking 1 km", "Minutes"),
        Map.entry("doing morning yoga", "Minutes"), Map.entry("a train journey to another city", "Hours"),
        Map.entry("a night's sleep", "Hours"), Map.entry("a school day", "Hours"),
        Map.entry("a long bus ride to the hills", "Hours"));

    /** A time of day: 6:05 a.m. or 18:05. */
    static final String T12 = "(\\d{1,2}):(\\d{2}) (a\\.m\\.|p\\.m\\.)";
    /** An amount in one or two units: 6 m 34 cm, 450 cm, 3 tonnes. */
    static final Pattern PART = Pattern.compile("([\\d,]+) (mm|cm|km|m|mg|kg|g|ml|l|quintals?|tonnes?)(?![a-z])");

    record Case(ChapterGenerator gen, String skill, int grade) {

        @Override
        public String toString() {
            return gen.id() + " " + skill + (grade == 0 ? "" : " grade " + grade);
        }
    }

    static List<Case> skillCases() {
        List<Case> out = new ArrayList<>();
        for (ChapterGenerator g : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String s : g.skills()) {
                if (!SKILLS.contains(s)) {
                    continue;
                }
                List<Integer> grades = g.grades(s);
                if (grades.isEmpty()) {
                    out.add(new Case(g, s, 0));
                }
                grades.forEach(grade -> out.add(new Case(g, s, grade)));
            }
        }
        return out;
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.gen().atoms(c.skill(), c.grade()).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    static Map<String, String> params(Case c, String atom) {
        Map<String, String> p = new java.util.HashMap<>();
        if (c.grade() != 0 && c.grade() != c.gen().grades(c.skill()).get(0)) {
            p.put("grade", Integer.toString(c.grade()));
        }
        if (atom != null) {
            p.put("atom", atom);
        }
        return p;
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        for (long seed = 0; seed < 1000; seed++) {
            check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty, params(c, null)));
        }
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty,
                params(c, atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    private static GeneratedItem check(Case c, GenRequest req) {
        ChapterGenerator gen = c.gen();
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = c + " seed " + req.seed() + ": " + item;

        assertThat(item.skill()).as(where).isEqualTo(req.skill());
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.stem()).as(where).isNotBlank();
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.explanation()).as(where).isNotBlank();
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill(), c.grade())).as(where).contains(item.atom());

        List<String> optionTexts = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        String answer = solve(c, item, optionTexts);
        boolean choice = !answer.matches("[\\d,]+");
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();
        if (item.diagram() != null && !PICTURE_IS_THE_DATA.contains(item.atom())) {
            assertThat(revealed(item.diagram().alt(), answer)).as("picture gives away answer: " + where).isFalse();
        }

        List<String> shown = new ArrayList<>();
        switch (item.body()) {
            case Mcq mcq -> {
                int expected = d == 1 ? 3 : 4;
                if (choice) {
                    assertThat(mcq.options().size()).as(where).isBetween(3, expected);
                } else {
                    assertThat(mcq.options()).as(where).hasSize(expected);
                }
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                Set<String> texts = new HashSet<>();
                for (Option o : mcq.options()) {
                    assertThat(texts.add(o.text())).as("distinct options: " + where).isTrue();
                    if (!o.correct()) {
                        assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                    }
                    shown.add(o.text());
                }
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice answers are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Diagrams.grouped(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(Long.toString(num.answer()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                shown.add(answer);
                num.errorTags().keySet().forEach(k -> shown.add(Diagrams.grouped(Long.parseLong(k))));
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        if (!choice) {
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        }
        checkScope(c, item, shown, where);
        return item;
    }

    // Scope: the Maths Mela 5 cards' limits.

    private static void checkScope(Case c, GeneratedItem item, List<String> shown, String where) {
        List<String> texts = new ArrayList<>(shown);
        texts.add(item.stem());
        texts.add(item.hint());
        texts.add(item.explanation());
        if (item.diagram() != null) {
            texts.add(item.diagram().alt());
        }
        boolean grade2 = c.skill().equals("M.MEAS.LEN") && c.grade() == 2;
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d\\p{L}])-\\d");
            assertThat(text).as("big numbers with commas: " + where)
                .doesNotContainPattern(Grade5NumberSelfTest.UNGROUPED);
            assertThat(text).as("no decimals: " + where).doesNotContainPattern("\\d\\.\\d");
            assertThat(text).as("one full stop: " + where).doesNotContain("..");
            assertThat(text.toLowerCase()).as("no lakhs: " + where).doesNotContain("lakh");
            assertThat(text).as("no inches, feet, pounds or ounces: " + where)
                .doesNotContainPattern("(?i)\\b(inch|inches|feet|foot|pounds?|ounces?)\\b");
            for (int x : ints(text)) {
                assertThat(x).as("number in range: " + where).isBetween(0, grade2 ? 100 : 99_999);
            }
            if (grade2) {
                assertThat(text).as("Grade 2 lengths in cm and m only: " + where)
                    .doesNotContainPattern("\\d (mm|km)\\b").doesNotContain("millimetre");
            }
        }
        String s = item.stem();
        String atom = item.atom();
        int d = item.difficulty();
        switch (c.skill()) {
            case "M.MEAS.LEN" -> {
                if (atom.startsWith("read-ruler")) {
                    int[] strip = strip(item.diagram().alt());
                    boolean fromZero = grade2 || (atom.equals("read-ruler-cm") ? d <= 2 : d <= 3);
                    if (fromZero) {
                        assertThat(strip[0]).as("read from 0: " + where).isZero();
                    } else {
                        assertThat(strip[0]).as("does not start at 0: " + where).isPositive();
                    }
                    assertThat(item.diagram().alt().contains("millimetre"))
                        .as("millimetre marks only for mm: " + where).isEqualTo(atom.equals("read-ruler-mm"));
                }
            }
            case "M.MEAS.PERIM", "M.MEAS.AREA" -> {
                assertThat(s).as("cm and m only: " + where).doesNotContainPattern("\\d (mm|km)\\b");
                if (!atom.equals("count-squares") && !atom.equals("approximate-area")) {
                    for (int x : ints(s)) {
                        if (!s.contains("area of " + g(x)) && !s.contains("perimeter of " + g(x))
                            && !s.contains("has " + x + " sides")) {
                            assertThat(x).as("sides up to 50: " + where).isLessThanOrEqualTo(50);
                        }
                    }
                }
                ints(item.explanation()).forEach(x -> assertThat(x).as("areas up to 4 digits: " + where)
                    .isLessThanOrEqualTo(9999));
            }
            case "M.TIME.ELAPSED" -> {
                Matcher m = Pattern.compile("(?:lasts|lasted) (.+?)\\.").matcher(s);
                if (m.find()) {
                    assertThat(seconds(m.group(1)) / 60).as("durations to 12 hours: " + where).isBetween(1, 720);
                }
                if (!atom.equals("seconds-or-minutes")) {
                    assertThat(s).as("no days or calendars: " + where).doesNotContainPattern("\\b(days?|weeks?)\\b");
                }
            }
            case "M.MULDIV.WORD" -> {
                if (atom.equals("divide-length") || atom.equals("vehicles-needed")
                    || (atom.equals("multi-step") && s.contains("packed equally"))) {
                    assertThat(ints(s).get(0)).as("dividends to 4 digits: " + where).isLessThanOrEqualTo(9999);
                }
                if (atom.equals("price-per-kg") || atom.equals("share-equally") && !s.contains("glass")) {
                    Matcher k = Pattern.compile("do (\\d+) kg").matcher(s);
                    if (atom.equals("share-equally")) {
                        Matcher by = Pattern.compile("among (\\d+)|into (\\d+)").matcher(s);
                        assertThat(by.find()).as(where).isTrue();
                        int div = num(by.group(1) != null ? by.group(1) : by.group(2));
                        assertThat(div).as("divisors to 10 for kg and l: " + where).isBetween(2, 10);
                    } else {
                        assertThat(k.find()).as(where).isTrue();
                        assertThat(num(k.group(1))).as("to 10 kg: " + where).isLessThanOrEqualTo(10);
                    }
                }
                if (atom.equals("unit-rate")) {
                    List<Integer> n = ints(s);
                    int most = s.contains(" kg ") ? 10 : 20;
                    assertThat(n.get(0)).as(where).isLessThanOrEqualTo(most);
                    assertThat(n.get(2)).as(where).isLessThanOrEqualTo(most);
                }
            }
            default -> {
            }
        }
    }

    // Independent solvers.

    private static String solve(Case c, GeneratedItem item, List<String> options) {
        String s = item.stem();
        String atom = item.atom();
        Matcher m;
        return switch (c.skill()) {
            case "M.MEAS.LEN" -> {
                if ((m = Pattern.compile("^Which unit would you use to measure (.+)\\?$").matcher(s)).matches()) {
                    assertThat(c.grade()).as("Grade 5 units: " + s).isEqualTo(5);
                    yield key(UNIT_FOR, m.group(1));
                }
                if ((m = Pattern.compile("^About how long is (.+)\\?$").matcher(s)).matches()) {
                    assertThat(c.grade()).as("Grade 2 estimates: " + s).isEqualTo(2);
                    yield key(HOW_LONG, m.group(1));
                }
                int[] strip = strip(item.diagram().alt());
                int mm = strip[1] - strip[0];
                if (s.equals("How long is the strip, in centimetres?")) {
                    assertThat(atom).isEqualTo("read-ruler-cm");
                    assertThat(mm % 10).as("whole centimetres: " + s).isZero();
                    yield g(mm / 10);
                }
                assertThat(s).isEqualTo("How long is the strip, in millimetres?");
                assertThat(atom).isEqualTo("read-ruler-mm");
                assertThat(mm % 10).as("not whole centimetres: " + s).isNotZero();
                yield g(mm);
            }
            case "M.MEAS.CONVERT" -> convert(s, atom, options);
            case "M.MEAS.WEIGHT", "M.MEAS.CAPACITY" -> weightCapacity(item, options);
            case "M.MEAS.PERIM", "M.MEAS.AREA" -> areaPerimeter(item, options);
            case "M.TIME.ELAPSED" -> time(s, atom);
            case "M.MULDIV.WORD" -> mulDiv(s, atom);
            default -> throw new AssertionError("no solver for " + c.skill());
        };
    }

    private static String key(Map<String, String> answers, String what) {
        assertThat(answers).as("answer key knows " + what).containsKey(what);
        return answers.get(what);
    }

    /** The strip on a ruler, from its alt text: {start, end} in millimetres from 0. */
    static int[] strip(String alt) {
        Matcher m = Pattern.compile("A strip lies along it from (.+?) to (.+?)\\.$").matcher(alt);
        assertThat(m.find()).as(alt).isTrue();
        return new int[] {rulerMark(m.group(1)), rulerMark(m.group(2))};
    }

    static int rulerMark(String place) {
        Matcher m = Pattern.compile("^(?:(\\d+) small marks? after )?the (\\d+) cm mark$").matcher(place);
        assertThat(m.matches()).as(place).isTrue();
        return num(m.group(2)) * 10 + (m.group(1) == null ? 0 : num(m.group(1)));
    }

    /** An amount in its kind's smallest unit: {@code 6 m 34 cm} is 6,340 mm. */
    static long amount(String text) {
        Matcher m = PART.matcher(text);
        long total = 0;
        int parts = 0;
        String kind = null;
        while (m.find()) {
            String unit = m.group(2).replaceAll("s$", "");
            assertThat(kind == null || kind.equals(KIND.get(unit))).as("one kind in " + text).isTrue();
            kind = KIND.get(unit);
            total += num(m.group(1)) * UNIT.get(unit);
            parts++;
        }
        assertThat(parts).as("an amount: " + text).isBetween(1, 2);
        return total;
    }

    /** {@code total} (in the smallest unit) in two units, as a child writes it. */
    static String mixed(long total, String big, String small) {
        long b = total / UNIT.get(big);
        long rest = total % UNIT.get(big);
        assertThat(rest % UNIT.get(small)).isZero();
        long sm = rest / UNIT.get(small);
        return b == 0 ? g(sm) + " " + small : sm == 0 ? g(b) + " " + big : g(b) + " " + big + " " + g(sm) + " " + small;
    }

    /** The two units of a mixed amount, big first. */
    static String[] unitsOf(String text) {
        Matcher m = PART.matcher(text);
        List<String> units = new ArrayList<>();
        while (m.find()) {
            units.add(m.group(2));
        }
        return units.toArray(String[]::new);
    }

    private static String convert(String s, String atom, List<String> options) {
        Matcher m;
        if ((m = Pattern.compile("^(.+) = \\? (\\w+)$").matcher(s)).matches()) {
            String to = m.group(2).replaceAll("s$", "");
            long value = amount(m.group(1));
            assertThat(value % UNIT.get(to)).as("a whole number of " + to + ": " + s).isZero();
            String[] units = unitsOf(m.group(1));
            if (atom.equals("quintal-tonne")) {
                assertThat(List.of(units[0].replaceAll("s$", ""), to)).as(s).containsAnyOf("quintal", "tonne");
            } else if (List.of("mm-cm", "cm-m", "m-km", "kg-g", "g-mg", "l-ml").contains(atom)) {
                assertThat(units).as(s).hasSize(1);
                Set<String> pair = Set.of(units[0], to);
                assertThat(pair).as("the atom names the units: " + s).isEqualTo(Set.of(atom.split("-")));
            } else {
                assertThat(units).as("mixed: " + s).hasSize(2);
                assertThat(to).isEqualTo(units[1]);
                int part = ints(m.group(1)).get(1);
                int places = Long.toString(UNIT.get(units[0]) / UNIT.get(units[1])).length() - 1;
                assertThat(Integer.toString(part).length() < places).as("a zero holds a place: " + s)
                    .isEqualTo(atom.equals("place-of-zero-error"));
            }
            return g(value / UNIT.get(to));
        }
        if ((m = Pattern.compile("^Write (.+) in (\\w+) and (\\w+)\\.$").matcher(s)).matches()) {
            assertThat(atom).isEqualTo("single-to-mixed");
            return mixed(amount(m.group(1)), m.group(2), m.group(3));
        }
        if ((m = Pattern.compile("^Compare (.+) and (.+)\\. Which is true\\?$").matcher(s)).matches()) {
            assertThat(atom).isEqualTo("compare-mixed");
            long a = amount(m.group(1));
            long b = amount(m.group(2));
            return m.group(1) + " " + (a < b ? "<" : a == b ? "=" : ">") + " " + m.group(2);
        }
        m = Pattern.compile("^(.+) ([+−]) (.+?)(?: = \\?|\\. How many (\\w+) is that(?: in all)?\\?)$").matcher(s);
        assertThat(m.matches()).as(s).isTrue();
        boolean plus = m.group(2).equals("+");
        assertThat(atom).isEqualTo(plus ? "add-mixed" : "subtract-mixed");
        String[] u = unitsOf(m.group(1));
        String[] u2 = unitsOf(m.group(3));
        String big = u[0];
        String small = u.length > 1 ? u[1] : u2[u2.length - 1];
        List<Integer> left = ints(m.group(1));
        List<Integer> right = ints(m.group(3));
        int smallLeft = u.length > 1 ? left.get(1) : 0;
        int smallRight = u2.length > 1 ? right.get(1) : 0;
        long factor = UNIT.get(big) / UNIT.get(small);
        if (plus) {
            assertThat(smallLeft + smallRight).as("regroups: " + s).isGreaterThan((int) factor);
        } else {
            assertThat(smallLeft).as("opens a big unit: " + s).isLessThan(smallRight);
        }
        long total = plus ? amount(m.group(1)) + amount(m.group(3)) : amount(m.group(1)) - amount(m.group(3));
        assertThat(total).as("never below zero: " + s).isPositive();
        if (m.group(4) != null) {
            String unit = UNIT_NAMES.get(m.group(4));
            assertThat(unit).isEqualTo(small);
            return g(total / UNIT.get(unit));
        }
        return mixed(total, big, small);
    }

    private static String weightCapacity(GeneratedItem item, List<String> options) {
        String s = item.stem();
        Matcher m;
        if ((m = Pattern.compile("^About how heavy is (.+)\\?$").matcher(s)).matches()) {
            return key(HOW_HEAVY, m.group(1));
        }
        if ((m = Pattern.compile("^About how much does (.+) hold\\?$").matcher(s)).matches()) {
            return key(HOW_MUCH, m.group(1));
        }
        if ((m = Pattern.compile("each kilogram is cut into (\\d+) equal steps").matcher(s)).find()) {
            int perKg = num(m.group(1));
            Matcher dot = Pattern.compile("A dot is at (\\d+) steps? after (\\d+)\\.").matcher(item.diagram().alt());
            assertThat(dot.find()).as(item.diagram().alt()).isTrue();
            int steps = num(dot.group(2)) * perKg + num(dot.group(1));
            assertThat(1000 % perKg).isZero();
            return g(steps * (1000 / perKg));
        }
        List<String> amounts;
        boolean most;
        if ((m = Pattern.compile("^Which is the (heaviest|lightest): (.+) or (.+)\\?$").matcher(s)).matches()) {
            amounts = new ArrayList<>(Arrays.asList(m.group(2).split(", ")));
            amounts.add(m.group(3));
            most = m.group(1).equals("heaviest");
        } else if ((m = Pattern.compile("^(Three|Four) \\w+s hold (.+) and (.+)\\. Which amount is the (most|least)\\?$")
            .matcher(s)).matches()) {
            amounts = new ArrayList<>(Arrays.asList(m.group(2).split(", ")));
            amounts.add(m.group(3));
            assertThat(amounts).hasSize(m.group(1).equals("Three") ? 3 : 4);
            most = m.group(4).equals("most");
        } else {
            return g(capacityStory(s));
        }
        assertThat(options).as("the options are the amounts listed: " + s)
            .containsExactlyInAnyOrderElementsOf(amounts);
        List<String> sorted = amounts.stream().sorted(Comparator.comparingLong(Grade5MeasureTimeSelfTest::amount))
            .toList();
        assertThat(amount(sorted.get(0))).as("no ties: " + s).isLessThan(amount(sorted.get(1)));
        assertThat(amount(sorted.get(sorted.size() - 2))).as("no ties: " + s)
            .isLessThan(amount(sorted.get(sorted.size() - 1)));
        return most ? sorted.get(sorted.size() - 1) : sorted.get(0);
    }

    private static long capacityStory(String s) {
        Matcher m;
        if ((m = Pattern.compile("^A juice stall fills (?:a bottle|(\\d+) bottles) of (\\d+) ml(?: each)? and a jug "
            + "of (.+)\\. How many millilitres of juice is that in all\\?$").matcher(s)).matches()) {
            int bottles = m.group(1) == null ? 1 : num(m.group(1));
            return bottles * num(m.group(2)) + amount(m.group(3));
        }
        m = Pattern.compile("^A \\w+ holds (\\d+) l of milk\\. (.+) is poured out\\. How many millilitres of milk are "
            + "left\\?$").matcher(s);
        assertThat(m.matches()).as(s).isTrue();
        long left = num(m.group(1)) * 1000L - amount(m.group(2));
        assertThat(left).as("never below zero: " + s).isPositive();
        return left;
    }

    private static String areaPerimeter(GeneratedItem item, List<String> options) {
        String s = item.stem();
        String atom = item.atom();
        Matcher m;
        if ((m = Pattern.compile("^A \\w+ has (\\d) sides of (.+)\\. What is its perimeter, in metres\\?$").matcher(s))
            .matches()) {
            List<Integer> sides = ints(m.group(2));
            assertThat(sides).as("as many sides as it says: " + s).hasSize(num(m.group(1)));
            sides.forEach(x -> assertThat(x).as("sides up to 50: " + s).isLessThanOrEqualTo(50));
            return g(sides.stream().mapToInt(Integer::intValue).sum());
        }
        if ((m = Pattern.compile("is a rectangle (\\d+) (cm|m) long and (\\d+) \\2 wide\\. What is its perimeter")
            .matcher(s)).find()) {
            return g(2 * (num(m.group(1)) + num(m.group(3))));
        }
        if ((m = Pattern.compile("^A square .+ has sides of (\\d+) (cm|m)\\. What is its (perimeter|area)").matcher(s))
            .find()) {
            int side = num(m.group(1));
            return g(m.group(3).equals("perimeter") ? 4 * side : side * side);
        }
        if ((m = Pattern.compile("^A square has a perimeter of (\\d+) (cm|m)\\.").matcher(s)).find()) {
            assertThat(num(m.group(1)) % 4).isZero();
            return g(num(m.group(1)) / 4);
        }
        if ((m = Pattern.compile("^A rectangle has a perimeter of (\\d+) (cm|m)\\. It is (\\d+) \\2 long\\. How wide")
            .matcher(s)).find()) {
            int breadth = num(m.group(1)) / 2 - num(m.group(3));
            assertThat(breadth).as("a real rectangle: " + s).isPositive();
            return g(breadth);
        }
        if (atom.equals("count-squares") || atom.equals("approximate-area")) {
            String alt = item.diagram().alt();
            int full = 0;
            int half = 0;
            Matcher f = Pattern.compile("(\\d+) shaded squares?").matcher(alt);
            while (f.find()) {
                full += num(f.group(1));
            }
            Matcher h = Pattern.compile("(\\d+) half-shaded squares?").matcher(alt);
            while (h.find()) {
                half += num(h.group(1));
            }
            assertThat(half % 2).as("halves pair up: " + alt).isZero();
            assertThat(half > 0).as("half squares only when approximating: " + alt)
                .isEqualTo(atom.equals("approximate-area"));
            return g(full + half / 2);
        }
        if ((m = Pattern.compile("is (\\d+) (cm|m) long and (\\d+) \\2 wide\\. What is its area").matcher(s)).find()) {
            return g(num(m.group(1)) * num(m.group(3)));
        }
        if ((m = Pattern.compile("^A rectangle has an area of (\\S+) square (cm|m)\\. It is (\\d+) \\2 long\\. How wide")
            .matcher(s)).find()) {
            int area = num(m.group(1));
            int length = num(m.group(3));
            assertThat(area % length).as("exact: " + s).isZero();
            return g(area / length);
        }
        if ((m = Pattern.compile("one is (\\d+) m by (\\d+) m and the other is (\\d+) m by (\\d+) m").matcher(s))
            .find()) {
            return g(num(m.group(1)) * num(m.group(2)) + num(m.group(3)) * num(m.group(4)));
        }
        if ((m = Pattern.compile("^A garden is (\\d+) m long and (\\d+) m wide\\. A pond (\\d+) m by (\\d+) m is dug")
            .matcher(s)).find()) {
            int l = num(m.group(1));
            int b = num(m.group(2));
            int pl = num(m.group(3));
            int pb = num(m.group(4));
            assertThat(pl < l && pb < b).as("the pond fits: " + s).isTrue();
            return g(l * b - pl * pb);
        }
        m = Pattern.compile("^Which rectangle has the same (area|perimeter) as a (\\d+) cm by (\\d+) cm rectangle, but "
            + "a different (perimeter|area)\\?$").matcher(s);
        assertThat(m.matches()).as(s).isTrue();
        boolean keepArea = m.group(1).equals("area");
        int l = num(m.group(2));
        int b = num(m.group(3));
        List<String> fit = options.stream().filter(o -> {
            List<Integer> x = ints(o);
            boolean sameArea = x.get(0) * x.get(1) == l * b;
            boolean samePerim = x.get(0) + x.get(1) == l + b;
            return keepArea ? sameArea && !samePerim : samePerim && !sameArea;
        }).toList();
        assertThat(fit).as("exactly one fits: " + s + " " + options).hasSize(1);
        return fit.get(0);
    }

    /** Minutes after midnight for 6:05 a.m., or for 18:05. */
    static int clock(String text) {
        Matcher m = Pattern.compile("^" + T12 + "$").matcher(text);
        if (m.matches()) {
            int h = num(m.group(1));
            assertThat(h).as(text).isBetween(1, 12);
            int mins = num(m.group(2));
            assertThat(mins).as(text).isLessThan(60);
            return (h % 12 + (m.group(3).equals("p.m.") ? 12 : 0)) * 60 + mins;
        }
        m = Pattern.compile("^(\\d{2}):(\\d{2})$").matcher(text);
        assertThat(m.matches()).as(text).isTrue();
        assertThat(num(m.group(1))).as(text).isLessThan(24);
        return num(m.group(1)) * 60 + num(m.group(2));
    }

    static String to12(int t) {
        t = Math.floorMod(t, 24 * 60);
        int h = t / 60;
        return (h % 12 == 0 ? 12 : h % 12) + ":" + String.format(java.util.Locale.ROOT, "%02d", t % 60)
            + (h < 12 ? " a.m." : " p.m.");
    }

    /** {@code 2 hours 45 minutes} or {@code 3 minutes 5 seconds} in seconds. */
    static int seconds(String text) {
        Matcher m = Pattern.compile("(\\d+) (hour|minute|second)s?").matcher(text);
        int total = 0;
        int parts = 0;
        while (m.find()) {
            total += num(m.group(1)) * switch (m.group(2)) {
                case "hour" -> 3600;
                case "minute" -> 60;
                default -> 1;
            };
            parts++;
        }
        assertThat(parts).as(text).isBetween(1, 2);
        assertThat(text).as(text).matches("^(\\d+ (hours?|minutes?|seconds?) ?){1,2}$");
        return total;
    }

    static String duration(int mins, String big, String small) {
        int a = mins / 60;
        int b = mins % 60;
        String bigText = a + " " + big + (a == 1 ? "" : "s");
        String smallText = b + " " + small + (b == 1 ? "" : "s");
        return a == 0 ? smallText : b == 0 ? bigText : bigText + " " + smallText;
    }

    private static String time(String s, String atom) {
        Matcher m;
        if ((m = Pattern.compile("^.+ starts at (" + T12 + ") and ends at (" + T12 + ") How (many minutes|long) "
            + "does it last\\?$").matcher(s)).matches()) {
            int start = clock(m.group(1));
            int end = clock(m.group(5));
            assertThat(end).as("same day: " + s).isGreaterThan(start);
            boolean sameHalf = start / 720 == end / 720;
            assertThat(sameHalf).as("the atom says whether it crosses noon: " + s)
                .isEqualTo(atom.equals("elapsed-same-half-day"));
            return m.group(9).equals("long") ? duration(end - start, "hour", "minute") : g(end - start);
        }
        if ((m = Pattern.compile("^Write (" + T12 + ") in 24-hour time\\.$").matcher(s)).matches()) {
            int t = clock(m.group(1));
            return String.format(java.util.Locale.ROOT, "%02d:%02d", t / 60, t % 60);
        }
        if ((m = Pattern.compile("^What is (\\d{2}:\\d{2}) in 12-hour time\\?$").matcher(s)).matches()) {
            return to12(clock(m.group(1)));
        }
        if ((m = Pattern.compile("^(.+) = \\? (minutes|seconds)$").matcher(s)).matches()) {
            assertThat(atom).isEqualTo(m.group(2).equals("minutes") ? "hours-to-minutes" : "minutes-to-seconds");
            int secs = seconds(m.group(1));
            return g(m.group(2).equals("minutes") ? secs / 60 : secs);
        }
        if ((m = Pattern.compile("^Write (\\d+) seconds in minutes and seconds\\.$").matcher(s)).matches()) {
            return duration(num(m.group(1)), "minute", "second");
        }
        if ((m = Pattern.compile("^.+ starts at (" + T12 + ") and lasts (.+)\\. When does it end\\?$").matcher(s))
            .matches()) {
            return to12(clock(m.group(1)) + seconds(m.group(5)) / 60);
        }
        if ((m = Pattern.compile("^.+ ends at (" + T12 + ")( the next morning\\.)? It lasted (.+)\\. When did it "
            + "start\\?$").matcher(s)).matches()) {
            int end = clock(m.group(1)) + (m.group(5) != null ? 24 * 60 : 0);
            int start = end - seconds(m.group(6)) / 60;
            assertThat(start).as("starts the same day: " + s).isBetween(0, 24 * 60 - 1);
            return to12(start);
        }
        m = Pattern.compile("^Would you time (.+) in seconds, minutes or hours\\?$").matcher(s);
        assertThat(m.matches()).as(s).isTrue();
        return key(TIME_UNIT, m.group(1));
    }

    private static String mulDiv(String s, String atom) {
        Matcher m;
        int answer;
        if ((m = Pattern.compile("needs (\\d+) m (\\d+) cm of cloth for each shirt\\. .+ for (\\d+) shirts\\?$")
            .matcher(s)).find()) {
            answer = (num(m.group(1)) * 100 + num(m.group(2))) * num(m.group(3));
            multiplier(num(m.group(3)), s);
        } else if ((m = Pattern.compile("needs (\\d+) cm of silk for each stole\\. .+ needed for (\\d+) stoles\\?$")
            .matcher(s)).find()) {
            answer = num(m.group(1)) * num(m.group(2));
            multiplier(num(m.group(2)), s);
        } else if ((m = Pattern.compile("cuts (\\d+) pieces of cable, each (\\d+) m long").matcher(s)).find()) {
            answer = num(m.group(1)) * num(m.group(2));
            multiplier(num(m.group(1)), s);
        } else if ((m = Pattern.compile("^A (?:road|ribbon) (\\S+) (?:m|cm) long is (?:laid in|cut into) (\\d+) ")
            .matcher(s)).find()) {
            answer = exact(num(m.group(1)), num(m.group(2)), s);
            multiplier(num(m.group(2)), s);
        } else if ((m = Pattern.compile("^(\\d+) (m|kg) of \\w+ cost ₹(\\S+)\\. How many rupees do (\\d+) \\2 cost\\?$")
            .matcher(s)).matches()) {
            int rate = exact(num(m.group(3)), num(m.group(1)), s);
            answer = rate * num(m.group(4));
        } else if ((m = Pattern.compile("costs ₹(\\d+) for 1 kg\\. How many rupees do (\\d+) kg( 500 g)? cost\\?$")
            .matcher(s)).find()) {
            int price = num(m.group(1));
            answer = price * num(m.group(2)) + (m.group(3) == null ? 0 : exact(price, 2, s));
        } else if ((m = Pattern.compile("has (\\d+) l of juice\\. Each glass holds (\\d+) ml\\.").matcher(s)).find()) {
            answer = exact(num(m.group(1)) * 1000, num(m.group(2)), s);
        } else if ((m = Pattern.compile("^(\\d+) (kg|l) of \\w+ is (?:shared equally among|poured equally into) "
            + "(\\d+) ").matcher(s)).find()) {
            answer = exact(num(m.group(1)) * 1000, num(m.group(3)), s);
        } else if ((m = Pattern.compile("^(\\S+) \\w+ go on a trip\\. Each .+ (?:seats|carries) (\\d+) \\w+\\.")
            .matcher(s)).find()) {
            int people = num(m.group(1));
            int size = num(m.group(2));
            assertThat(people % size).as("some left over: " + s).isNotZero();
            answer = people / size + 1;
        } else if ((m = Pattern.compile("has (\\d+) cows\\. Each cow gives (\\d+) l of milk a day\\. The farm sells "
            + "(\\S+) l").matcher(s)).find()) {
            answer = num(m.group(1)) * num(m.group(2)) - num(m.group(3));
        } else if ((m = Pattern.compile("has (\\d+) pens\\. It buys (\\d+) boxes with (\\d+) pens").matcher(s)).find()) {
            answer = num(m.group(1)) + num(m.group(2)) * num(m.group(3));
        } else {
            m = Pattern.compile("^(\\S+) coconuts are packed equally into (\\d+) sacks\\. How many coconuts are in "
                + "(\\d+) sacks\\?$").matcher(s);
            assertThat(m.matches()).as(s).isTrue();
            assertThat(num(m.group(3))).isLessThan(num(m.group(2)));
            answer = exact(num(m.group(1)), num(m.group(2)), s) * num(m.group(3));
        }
        assertThat(answer).as("never below zero: " + s).isPositive();
        return g(answer);
    }

    private static void multiplier(int x, String s) {
        assertThat(x).as("multipliers and divisors to 20: " + s).isBetween(2, 20);
    }

    private static int exact(int a, int b, String s) {
        assertThat(a % b).as("divides exactly: " + s).isZero();
        return a / b;
    }

    private static boolean revealed(String text, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N},:])" + Pattern.quote(answer.toLowerCase())
            + "($|[^\\p{L}\\p{N}:]|,(?!\\d))").matcher(text.toLowerCase()).find();
    }

    // Grades, wiring and pictures.

    @Test
    void lengthHasASmallGrade2Version() {
        LengthGenerator gen = new LengthGenerator();
        assertThat(gen.usesGrade(LengthGenerator.SKILL)).isTrue();
        assertThat(gen.paramsFor(LengthGenerator.SKILL, 2)).isEmpty();
        assertThat(gen.paramsFor(LengthGenerator.SKILL, 5)).containsExactly(Map.entry("grade", "5"));
        assertThatThrownBy(() -> gen.generate(new GenRequest(1, LengthGenerator.SKILL, 3,
            Map.of("atom", "read-ruler-mm")))).as("no millimetres in Grade 2")
            .isInstanceOf(IllegalArgumentException.class);
        for (String skill : SKILLS) {
            if (!skill.equals(LengthGenerator.SKILL)) {
                assertThat(GeneratorRegistry.CHAPTER_GENERATORS.stream().filter(g -> g.skills().contains(skill))
                    .findFirst().orElseThrow().usesGrade(skill)).as(skill + " has one set of limits").isFalse();
            }
        }
    }

    @Test
    void registryServesEveryMeasureTimeSkill() {
        GeneratorRegistry registry = new GeneratorRegistry(null, null);
        for (String skill : SKILLS) {
            assertThat(registry.forSkill(skill)).as(skill).isPresent();
        }
    }

    @Test
    void rulersGridsAndScalesComeWithTheirPictures() {
        for (long seed = 0; seed < 50; seed++) {
            assertThat(new LengthGenerator().generate(new GenRequest(seed, LengthGenerator.SKILL, 3,
                Map.of("atom", "read-ruler-cm"))).diagram().alt()).startsWith("A ruler marked in centimetres");
            assertThat(new AreaPerimeterGenerator().generate(new GenRequest(seed, AreaPerimeterGenerator.AREA, 2,
                Map.of("atom", "count-squares"))).diagram().alt()).startsWith("A grid of ");
            assertThat(new WeightCapacityGenerator().generate(new GenRequest(seed, WeightCapacityGenerator.WEIGHT, 2,
                Map.of("atom", "read-scale"))).diagram().alt()).startsWith("A number line from 0 to ");
        }
        assertThat(new ConvertGenerator().generate(new GenRequest(1, ConvertGenerator.SKILL, 3)).diagram()).isNull();
    }

    @Test
    void theMisreadZeroIsAnOption() {
        // 5 kg 50 g = ? g at difficulty 2 is an MCQ; the 5,500 slip must be one of its options when it fits.
        int found = 0;
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = new ConvertGenerator().generate(new GenRequest(seed, ConvertGenerator.SKILL, 2,
                Map.of("atom", "place-of-zero-error")));
            found += ((Mcq) item.body()).options().stream()
                .anyMatch(o -> ErrorTags.SMALL_PART_MISPLACED.equals(o.errorTag())) ? 1 : 0;
        }
        assertThat(found).isGreaterThan(150);
    }

    @Test
    void theMisreadMixedAmountIsTaggedWhenItWouldWin() {
        // 5 kg 50 g read as 5,500 g ties its misread twin; when that twin is the heaviest, choosing 5 kg 50 g is the
        // place-value slip, and its option must say so.
        int tagged = 0;
        for (long seed = 0; seed < 400; seed++) {
            GeneratedItem item = new WeightCapacityGenerator().generate(new GenRequest(seed,
                WeightCapacityGenerator.WEIGHT, 3, Map.of("atom", "heaviest-mixed")));
            List<Option> options = ((Mcq) item.body()).options();
            Option slip = options.stream().filter(o -> ErrorTags.SMALL_PART_MISPLACED.equals(o.errorTag()))
                .findFirst().orElse(null);
            if (slip != null) {
                tagged++;
                assertThat(item.stem()).as(item.toString()).contains("heaviest");
                assertThat(slip.text()).as(item.toString()).matches("\\d+ kg \\d+ g");
            }
        }
        assertThat(tagged).isGreaterThan(10);
    }

    @Test
    void timesAreWrittenAsChildrenSeeThem() {
        assertThat(ElapsedTimeGenerator.clock12(0)).isEqualTo("12:00 a.m.");
        assertThat(ElapsedTimeGenerator.clock12(12 * 60 + 20)).isEqualTo("12:20 p.m.");
        assertThat(ElapsedTimeGenerator.clock12(20 * 60 + 35 + 8 * 60 + 25)).isEqualTo("5:00 a.m.");
        assertThat(ElapsedTimeGenerator.clock24(6 * 60 + 5)).isEqualTo("06:05");
        assertThat(ElapsedTimeGenerator.duration(165)).isEqualTo("2 hours 45 minutes");
        assertThat(ElapsedTimeGenerator.duration(60)).isEqualTo("1 hour");
        assertThat(Units.mixed(5, "kg", 50, "g")).isEqualTo("5 kg 50 g");
        assertThat(Units.KG_G.mixed(5050)).isEqualTo("5 kg 50 g");
        assertThat(Units.amount(3, "tonne")).isEqualTo("3 tonnes");
        assertThat(ConvertGenerator.misplaced(Units.KG_G, 5, 50)).isEqualTo(5500);
        assertThat(ConvertGenerator.misplaced(Units.CM_M, 4, 5)).isEqualTo(450);
    }

    @Test
    void differentSeedsGiveVariety() {
        for (Case c : skillCases()) {
            Set<String> items = new HashSet<>();
            for (long s = 0; s < 200; s++) {
                GeneratedItem item = c.gen().generate(new GenRequest(s, c.skill(), 3, params(c, null)));
                items.add(item.stem() + (item.diagram() == null ? "" : item.diagram().alt()));
            }
            assertThat(items).as(c.toString()).hasSizeGreaterThan(20);
        }
    }
}
