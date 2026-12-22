package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the Grade 5 turns, symmetry and map skills (docs#60): for every skill and difficulty 1,000 items, and for
 * every atom at every difficulty 200 more. Each item is solved again from its stem and its picture's alt text by solvers
 * written apart from the generators, and checked against the Maths Mela 5 cards (content
 * {@code chapters/maths/NCERT.MM5.C03}, {@code C10} and {@code C14}): no degrees, only halves, quarters, sixths, eighths
 * and twelfths of a turn, four directions, grids from 0 to 12.
 */
class Grade5TurnsMapsSelfTest {

    static final Set<String> SKILLS = Set.of("M.GEO.TURNS", "M.GEO.ANGLES", "M.GEO.SYMMETRY", "M.GEO.ROTSYM",
        "M.GEO.MAPS", "M.GEO.GRIDPOS");

    static final List<String> TURN_NAMES = List.of("", "a quarter turn", "a half turn", "a three-quarter turn",
        "a full turn");
    static final List<String> DIRECTIONS = List.of("north", "east", "south", "west");
    static final Pattern DIRECTION = Pattern.compile("\\b(north|east|south|west)\\b");
    static final Pattern FRACTION = Pattern.compile("(\\d+)/(\\d+)");
    static final Pattern POSITION = Pattern.compile("\\((\\d+), (\\d+)\\)");

    // The test's own answer key for letters and digits as the pictures draw them (checked in GeometryDiagramsTest).
    static final String VERTICAL = "AMTUVWYHOX8";
    static final String HORIZONTAL = "BCDEK3HOX8";
    static final String TURNS_HALF = "NSZHOX8";

    record Case(ChapterGenerator gen, String skill) {

        @Override
        public String toString() {
            return gen.id() + " " + skill;
        }
    }

    static List<Case> skillCases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream().filter(SKILLS::contains)
            .map(s -> new Case(g, s))).toList();
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.gen().atoms(c.skill()).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    @Test
    void everySkillIsServed() {
        assertThat(skillCases().stream().map(Case::skill)).containsExactlyInAnyOrderElementsOf(SKILLS);
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        Set<String> questions = new HashSet<>();
        for (long seed = 0; seed < 1000; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty));
            questions.add(item.stem() + (item.diagram() == null ? "" : item.diagram().svg()));
        }
        assertThat(questions).as("variety").hasSizeGreaterThan(100);
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        Set<String> answers = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty,
                Map.of("atom", atom)));
            assertThat(item.atom()).isEqualTo(atom);
            answers.add(item.body() instanceof Mcq m ? m.options().stream().filter(Option::correct).findFirst()
                .orElseThrow().text() : item.body().toString());
        }
        if (!c.skill().equals("M.GEO.ANGLES")) {
            assertThat(answers).as("the answer is not always the same").hasSizeGreaterThan(1);
        }
    }

    private static GeneratedItem check(Case c, GenRequest req) {
        GeneratedItem item = c.gen().generate(req);
        int d = req.difficulty();
        String where = c + " seed " + req.seed() + ": " + item.atom() + " | " + item.stem() + " | " + item.body() + " | "
            + (item.diagram() == null ? "" : item.diagram().alt());
        assertThat(item.skill()).as(where).isEqualTo(req.skill());
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(c.gen().generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(c.gen().atoms(req.skill())).as(where).contains(item.atom());
        assertThat(item.stemAudio()).as("fractions read as words: " + where).doesNotContainPattern("\\d/|/\\d");
        for (String text : List.of(item.stem(), item.hint(), item.explanation())) {
            assertThat(text).as(where).isNotBlank().doesNotContain("..").doesNotContain("  ").doesNotContain("null");
            assertThat(text).as("out of scope: " + where).doesNotContainPattern(
                "(?i)degree|°|protractor|reflex|north-?(east|west)|south-?(east|west)|\\b(he|she|his|her)\\b|[−-]\\d");
        }

        String answer = solve(item, where);
        assertThat(revealed(item.hint(), answer)).as("hint gives away " + answer + ": " + item.hint() + where).isFalse();
        assertThat(revealed(item.explanation(), answer)).as("explanation reaches " + answer + ": " + item.explanation()
            + where).isTrue();
        switch (item.body()) {
            case Mcq mcq -> {
                assertThat(mcq.options().size()).as(where).isBetween(3,
                    d == 1 ? ListedChoicesTest.atDifficulty1(item.atom()) : 4);
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                assertThat(mcq.options().stream().map(Option::text)).as(where).doesNotHaveDuplicates();
                mcq.options().stream().filter(o -> !o.correct()).forEach(o ->
                    assertThat(o.errorTag()).as(where).isIn(ErrorTags.ALL));
                if (answer.matches("\\d+/\\d+")) {
                    double value = value(answer);
                    assertThat(mcq.options().stream().filter(o -> Math.abs(value(o.text()) - value) < 1e-9)).as(where)
                        .hasSize(1);
                }
            }
            case NumberAnswer num -> {
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        return item;
    }

    private static String solve(GeneratedItem item, String where) {
        String s = item.stem();
        String alt = item.diagram() == null ? "" : item.diagram().alt();
        List<String> options = item.body() instanceof Mcq m ? m.options().stream().map(Option::text).toList() : List.of();
        return switch (item.atom()) {
            case "name-turn" -> {
                if (!alt.isEmpty()) {
                    assertThat(alt).as(where).contains("into 4 equal parts");
                    yield TURN_NAMES.get(parts(alt));
                }
                int total = quarters(s.substring(0, s.indexOf(", always"))).stream().mapToInt(i -> i).sum();
                yield TURN_NAMES.get(total);
            }
            case "fraction-of-turn" -> {
                int whole = ints(alt).get(0);
                assertThat(s).as(where).contains("into " + whole + " equal parts");
                assertThat(whole).as(where).isIn(6, 8, 12);
                yield parts(alt) + "/" + whole;
            }
            case "add-turns" -> {
                List<MatchResult> f = FRACTION.matcher(s).results().toList();
                assertThat(f).as(where).hasSize(2);
                int d1 = Integer.parseInt(f.get(0).group(2));
                int d2 = Integer.parseInt(f.get(1).group(2));
                assertThat(List.of(2, 4, 6, 8, 12)).as(where).contains(d1, d2);
                int big = Math.max(d1, d2);
                double sum = value(f.get(0).group()) + value(f.get(1).group());
                assertThat(sum).as("within a full turn: " + where).isLessThan(1);
                yield Math.round(sum * big) + "/" + big;
            }
            case "clock-turn" -> clockTurn(s, alt, where);
            case "clockwise-anticlockwise" -> {
                if (!alt.isEmpty()) {
                    yield TURN_NAMES.get(parts(alt)) + (alt.contains("towards the right") ? " clockwise" : " anti-clockwise");
                }
                int hours = 3 * quarters(s).get(0) * (s.contains("anti-clockwise") ? -1 : 1);
                yield hour(ints(s).get(0) + hours);
            }
            case "facing-after-turn" -> facing(s, where);
            case "right-angle", "acute", "obtuse", "straight" -> angle(item, s, alt, where);
            case "vertical-line", "horizontal-line", "two-lines", "fold-to-cut" -> lines(item.atom(), s, alt, options, where);
            case "half-turn", "quarter-turn" -> {
                if (alt.startsWith("Drawn large")) {
                    assertThat(drawn(alt)).as(where).containsExactlyInAnyOrderElementsOf(options);
                    yield only(options, o -> o.length() > 1 ? sameUpsideDown(o) : TURNS_HALF.contains(o), where);
                }
                boolean half = item.atom().equals("half-turn");
                Map<String, String> designs = designs(alt);
                yield only(options, o -> {
                    String p = designs.get(o.substring(7));
                    return p.equals(half ? turned(turned(p)) : turned(p));
                }, where);
            }
            case "both-symmetries" -> {
                boolean fold;
                boolean turn;
                if (alt.startsWith("Drawn large")) {
                    String letter = drawn(alt).get(0);
                    assertThat(s).as(where).contains(" " + letter + " in the picture");
                    fold = VERTICAL.contains(letter) || HORIZONTAL.contains(letter);
                    turn = TURNS_HALF.contains(letter);
                } else {
                    String p = designs(alt).get("");
                    // Upright, flat, and corner to corner both ways (a flip after a quarter turn).
                    fold = Stream.of(mirrored(p), upsideDown(p), mirrored(turned(p)), upsideDown(turned(p)))
                        .anyMatch(p::equals);
                    turn = turned(turned(p)).equals(p);
                }
                yield fold && turn ? "both kinds of symmetry" : fold ? "only reflection symmetry"
                    : turn ? "only rotational symmetry" : "neither kind of symmetry";
            }
            case "complete-design" -> {
                String p = designs(alt).get("");
                boolean quarter = s.contains("quarter turn");
                yield only(options, o -> {
                    String done = p.replace(o.charAt(7), '1').replaceAll("[A-D]", "0");
                    return done.equals(quarter ? turned(done) : turned(turned(done)));
                }, where);
            }
            case "block-print" -> {
                Map<String, String> designs = designs(alt);
                String p = designs.get("1st print");
                int times = s.contains("half turn") ? 2 : s.contains("anti-clockwise") ? 3 : 1;
                for (int i = 0; i < times; i++) {
                    p = turned(p);
                }
                String want = p;
                yield only(options, o -> designs.get(o.substring(7)).equals(want), where);
            }
            case "direction-from-object", "route-turns", "nearest-stop" -> streets(s, alt, options, where);
            case "read-key" -> key(s, alt, where);
            case "fewest-stops" -> metro(s, alt, where);
            default -> grid(item.atom(), s, alt, where);
        };
    }

    // Turns and angles

    private static int parts(String alt) {
        Matcher m = Pattern.compile("went through (\\d+) of the parts").matcher(alt);
        assertThat(m.find()).isTrue();
        return Integer.parseInt(m.group(1));
    }

    /** Every quarter, half, three-quarter or full turn in {@code text}, in quarters. */
    private static List<Integer> quarters(String text) {
        return Pattern.compile("a (quarter|half|three-quarter|full) turn").matcher(text).results()
            .map(m -> TURN_NAMES.indexOf(m.group())).toList();
    }

    private static int minutes(String text) {
        Matcher f = FRACTION.matcher(text);
        return f.find() ? (int) Math.round(value(f.group()) * 60) : quarters(text).get(0) * 15;
    }

    private static String hour(int n) {
        return Integer.toString((n + 35) % 12 + 1);
    }

    private static String clockTurn(String s, String alt, String where) {
        if (!alt.isEmpty()) {
            List<Integer> n = ints(alt);
            assertThat(ints(s)).as(where).isEqualTo(n);
            int steps = n.get(1) > n.get(0) ? n.get(1) - n.get(0) : n.get(1) - n.get(0) + 12;
            return steps % 3 == 0 ? TURN_NAMES.get(steps / 3) : steps == 1 ? "1/12 of a turn" : "1/6 of a turn";
        }
        return s.contains("How many minutes") ? Integer.toString(minutes(s))
            : hour(ints(s).get(0) + minutes(s) / 5);
    }

    private static String facing(String s, String where) {
        int at = DIRECTIONS.indexOf(first(DIRECTION, s));
        Matcher m = Pattern.compile("turns (clockwise|anti-clockwise|to the right|to the left) through (one|two|three) "
            + "right angles?").matcher(s);
        int turns = 0;
        while (m.find()) {
            int n = List.of("", "one", "two", "three").indexOf(m.group(2));
            at += m.group(1).equals("clockwise") || m.group(1).equals("to the right") ? n : -n;
            turns++;
        }
        assertThat(turns).as(where).isBetween(1, 2);
        return DIRECTIONS.get(Math.floorMod(at, 4));
    }

    private static String kind(double turn) {
        return turn < 0.2499 ? "acute angle" : turn < 0.2501 ? "right angle" : turn < 0.4999 ? "obtuse angle"
            : "straight angle";
    }

    private static String angle(GeneratedItem item, String s, String alt, String where) {
        String want = item.atom().replace("-angle", "") + " angle";
        String words = Map.of("right angle", "exactly a square corner", "acute angle", "narrower than a square corner",
            "obtuse angle", "wider than a square corner", "straight angle", "make one line").get(want);
        if (alt.startsWith("A flat shape")) {
            assertThat(s).as(where).contains(want);
            List<String> corners = Pattern.compile("([A-F]) is ([a-z ]+)").matcher(alt).results()
                .filter(m -> m.group(2).equals(words)).map(m -> m.group(1)).toList();
            if (s.startsWith("How many")) {
                return Integer.toString(corners.size());
            }
            assertThat(corners).as(where).hasSize(1);
            return "corner " + corners.get(0);
        }
        String got;
        if (alt.startsWith("A clock face")) {
            int h = ints(s).get(0);
            assertThat(alt).as(where).contains("hour hand points to " + h + " ");
            assertThat(s.contains("smaller opening")).as("both openings are equal at 6: " + where).isEqualTo(h != 6);
            got = kind(Math.min(h, 12 - h) / 12.0);
        } else if (alt.isEmpty()) {
            got = kind(value(first(FRACTION, s)));
        } else {
            assertThat(alt).as(where).contains(words);
            got = want;
        }
        assertThat(got).as("the atom names the answer: " + where).isEqualTo(want);
        return got;
    }

    // Symmetry

    private static String lines(String atom, String s, String alt, List<String> options, String where) {
        if (s.startsWith("How many lines")) {
            return s.contains("square") ? "4" : "2";
        }
        if (s.startsWith("Look at the ")) {
            String letter = drawn(alt).get(0);
            boolean v = VERTICAL.contains(letter);
            boolean h = HORIZONTAL.contains(letter);
            assertThat(s).as(where).contains(" " + letter + " in the picture");
            return v && h ? "a vertical and a horizontal line" : v ? "only a vertical line" : h ? "only a horizontal line"
                : "no line of symmetry";
        }
        boolean two = atom.equals("two-lines") || s.contains("in half again");
        boolean upright = two || atom.equals("vertical-line") || s.contains("fold is upright");
        boolean flat = two || !upright;
        if (alt.startsWith("Drawn large")) {
            assertThat(drawn(alt)).as(where).containsExactlyInAnyOrderElementsOf(options);
            return only(options, o -> (!upright || VERTICAL.contains(o)) && (!flat || HORIZONTAL.contains(o)), where);
        }
        Map<String, String> designs = designs(alt);
        return only(options, o -> {
            String p = designs.get(o.substring(7));
            return p.equals(upright ? mirrored(p) : upsideDown(p));
        }, where);
    }

    private static List<String> drawn(String alt) {
        return List.of(alt.substring(alt.indexOf(": ") + 2, alt.length() - 1).split(", | and "));
    }

    private static boolean sameUpsideDown(String number) {
        for (int i = 0; i < number.length(); i++) {
            char a = number.charAt(i);
            char b = number.charAt(number.length() - 1 - i);
            assertThat("01689").contains(String.valueOf(a));
            if (!(a == b && "018".indexOf(a) >= 0) && !(a == '6' && b == '9') && !(a == '9' && b == '6')) {
                return false;
            }
        }
        return true;
    }

    /** Label (empty for a design alone) to squares, 1 shaded, 0 white or a letter. */
    private static Map<String, String> designs(String alt) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = Pattern.compile("(?:A design of |(1st print|[A-D]), )(\\d) by \\2 squares, row by row from the top: "
            + "([^.]+)\\.").matcher(alt);
        while (m.find()) {
            StringBuilder p = new StringBuilder();
            for (String sq : m.group(3).split("[,;] ")) {
                p.append(sq.equals("shaded") ? "1" : sq.equals("white") ? "0" : sq.substring(sq.length() - 1));
            }
            assertThat(p.length()).isEqualTo(Integer.parseInt(m.group(2)) * Integer.parseInt(m.group(2)));
            out.put(m.group(1) == null ? "" : m.group(1), p.toString());
        }
        return out;
    }

    /** The design with the square at (r, c) taken from {@code from}. */
    private static String moved(String p, Function<int[], int[]> from) {
        int n = (int) Math.sqrt(p.length());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < p.length(); i++) {
            int[] at = from.apply(new int[] {i / n, i % n, n - 1});
            out.append(p.charAt(at[0] * n + at[1]));
        }
        return out.toString();
    }

    /** A quarter turn clockwise: the top row was the left column, read from the bottom. */
    private static String turned(String p) {
        return moved(p, a -> new int[] {a[2] - a[1], a[0]});
    }

    private static String mirrored(String p) {
        return moved(p, a -> new int[] {a[0], a[2] - a[1]});
    }

    private static String upsideDown(String p) {
        return moved(p, a -> new int[] {a[2] - a[0], a[1]});
    }

    // Maps and grids

    /** Name to {column, row}. */
    private static Map<String, int[]> places(String alt) {
        Map<String, int[]> out = new LinkedHashMap<>();
        Matcher m = Pattern.compile("([a-z]+(?: [A-D])?) at column (\\d+), row (\\d+)").matcher(alt);
        while (m.find()) {
            out.put(m.group(1), new int[] {Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))});
        }
        return out;
    }

    /** One step towards {@code direction} when north is on the given side of the page. */
    private static int[] step(int direction, String northSide) {
        int side = (List.of("top", "right", "bottom", "left").indexOf(northSide) + direction + 4) % 4;
        return new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}[side];
    }

    private static String nameAt(Map<String, int[]> places, int x, int y) {
        return places.entrySet().stream().filter(e -> e.getValue()[0] == x && e.getValue()[1] == y)
            .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private static String streets(String s, String alt, List<String> options, String where) {
        if (alt.isEmpty()) {
            int k = s.contains("'s right") ? 1 : s.contains("behind ") ? 2 : 3;
            assertThat(s).as(where).contains("rising sun");
            return DIRECTIONS.get((1 + k) % 4);
        }
        String north = first(Pattern.compile("north is at the (\\w+)"), alt);
        Map<String, int[]> places = places(alt.replaceAll(" A thick route.*", ""));
        if (s.contains("In which direction")) {
            int[] b = places.get(first(Pattern.compile("is the (\\w+) from"), s));
            int[] a = places.get(first(Pattern.compile("from the (\\w+)\\?"), s));
            int[] go = {Integer.signum(b[0] - a[0]), Integer.signum(b[1] - a[1])};
            assertThat(go[0] == 0 ^ go[1] == 0).as("on one street: " + where).isTrue();
            return DIRECTIONS.stream().filter(d -> {
                int[] st = step(DIRECTIONS.indexOf(d), north);
                return st[0] == go[0] && st[1] == go[1];
            }).findFirst().orElseThrow();
        }
        if (s.contains("get to first")) {
            int[] at = places.get(first(Pattern.compile("from the (\\w+)\\."), s)).clone();
            int[] st = step(DIRECTIONS.indexOf(first(DIRECTION, s)), north);
            for (int i = 0; i < 5; i++) {
                at[0] += st[0];
                at[1] += st[1];
                if (nameAt(places, at[0], at[1]) != null) {
                    return "the " + nameAt(places, at[0], at[1]);
                }
            }
            throw new AssertionError("nothing that way: " + where);
        }
        if (s.startsWith("Start at")) {
            int[] at = places.get(first(Pattern.compile("^Start at the (\\w+)"), s)).clone();
            int dir = DIRECTIONS.indexOf(first(DIRECTION, s));
            Matcher m = Pattern.compile("(?:turn (left|right) and walk|Walk) (\\d) blocks?").matcher(s);
            while (m.find()) {
                dir = Math.floorMod(dir + (m.group(1) == null ? 0 : m.group(1).equals("right") ? 1 : -1), 4);
                int[] st = step(dir, north);
                at[0] += st[0] * Integer.parseInt(m.group(2));
                at[1] += st[1] * Integer.parseInt(m.group(2));
            }
            return "the " + nameAt(places, at[0], at[1]);
        }
        if (s.startsWith("The thick line")) {
            List<int[]> route = Pattern.compile("column (\\d+), row (\\d+)").matcher(alt.substring(alt.indexOf("A thick route")))
                .results().map(m -> new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))}).toList();
            assertThat(places.get(first(Pattern.compile("from the (\\w+)"), s))).as(where).isEqualTo(route.get(0));
            assertThat(places.get(first(Pattern.compile("to the (\\w+)"), s))).as(where)
                .isEqualTo(route.get(route.size() - 1));
            StringBuilder said = new StringBuilder();
            int before = -1;
            for (int i = 1; i < route.size(); i++) {
                int dx = Integer.signum(route.get(i)[0] - route.get(i - 1)[0]);
                int dy = Integer.signum(route.get(i)[1] - route.get(i - 1)[1]);
                int dir = IntStream.range(0, 4).filter(k -> step(k, north)[0] == dx && step(k, north)[1] == dy)
                    .findFirst().orElseThrow();
                said.append(i == 1 ? "go " + DIRECTIONS.get(dir) : (dir - before + 4) % 4 == 1 ? ", then turn right"
                    : ", then turn left");
                before = dir;
            }
            return said.toString();
        }
        int[] me = places.get(first(Pattern.compile("You are at the (\\w+)"), s));
        assertThat(places.keySet()).as(where).containsAll(options);
        Function<String, Integer> far = o -> Math.abs(places.get(o)[0] - me[0]) + Math.abs(places.get(o)[1] - me[1]);
        int least = options.stream().map(far).min(Integer::compare).orElseThrow();
        return only(options, o -> far.apply(o) == least, where);
    }

    private static String key(String s, String alt, String where) {
        Map<String, String> names = new LinkedHashMap<>();
        Pattern.compile("a (circle|triangle|square|cross) stands for a (\\w+)").matcher(alt).results()
            .forEach(m -> names.put(m.group(1), m.group(2)));
        assertThat(names).as(where).hasSize(4);
        List<List<String>> rows = Pattern.compile("row \\d: ([a-z, ]+)").matcher(alt).results()
            .map(m -> List.of(m.group(1).split(", "))).toList();
        assertThat(rows).as(where).hasSize(4);
        if (s.contains("How many")) {
            String asked = first(Pattern.compile("How many (\\w+)"), s);
            String mark = names.keySet().stream().filter(k -> asked.equals(names.get(k) + "s")
                || asked.equals(names.get(k) + "es")).findFirst().orElseThrow();
            return Long.toString(rows.stream().flatMap(List::stream).filter(mark::equals).count());
        }
        Matcher m = Pattern.compile("just (\\w+) of the (\\w+)\\?").matcher(s);
        assertThat(m.find()).as(where).isTrue();
        List<int[]> refs = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                if (m.group(2).equals(names.get(rows.get(r).get(c)))) {
                    refs.add(new int[] {r, c});
                }
            }
        }
        assertThat(refs).as("only one: " + where).hasSize(1);
        int[] st = step(DIRECTIONS.indexOf(m.group(1)), "top");
        return "a " + names.get(rows.get(refs.get(0)[0] - st[1]).get(refs.get(0)[1] + st[0]));
    }

    private static String metro(String s, String alt, String where) {
        Map<String, Integer> stops = new LinkedHashMap<>();
        Pattern.compile("the (green|orange|black) line has (\\d) stations?").matcher(alt).results()
            .forEach(m -> stops.put(m.group(1), Integer.parseInt(m.group(2)) + 1));
        assertThat(stops).as(where).hasSize(3);
        assertThat(stops.values()).as("no ties: " + where).doesNotHaveDuplicates();
        int least = stops.values().stream().min(Integer::compare).orElseThrow();
        if (s.contains("Which line")) {
            return "the " + stops.keySet().stream().filter(k -> stops.get(k) == least).findFirst().orElseThrow() + " line";
        }
        String end = first(Pattern.compile("to (\\w+)\\.$"), alt);
        int more = 0;
        if (s.matches(".*to " + end + "( and|\\.).*")) {
            Matcher m = Pattern.compile("with (\\d) stations? in between, to").matcher(alt);
            more = m.find() ? Integer.parseInt(m.group(1)) + 1 : 1;
        }
        if (s.contains("fewest stops")) {
            return Integer.toString(least + more);
        }
        String line = first(Pattern.compile("the (green|orange|black) line"), s);
        if (more > 0) {
            assertThat(alt).as(where).contains("Only the " + line + " line goes on");
        }
        return Integer.toString(stops.get(line) + more);
    }

    private static String grid(String atom, String s, String alt, String where) {
        Map<String, int[]> places = places(alt);
        int size = Integer.parseInt(first(Pattern.compile("numbered 0 to (\\d+)"), alt));
        assertThat(size).as(where).isLessThanOrEqualTo(12);
        return switch (atom) {
            case "read-position" -> {
                Matcher m = POSITION.matcher(s);
                assertThat(m.find()).as(where).isTrue();
                yield "the " + nameAt(places, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            }
            case "write-position" -> {
                int[] p = places.get(first(Pattern.compile("position of the (\\w+)"), s));
                yield "(" + p[0] + ", " + p[1] + ")";
            }
            case "across-then-up" -> {
                int[] p = places.get(first(Pattern.compile("walk to the (\\w+)"), s));
                yield Integer.toString(p[s.contains("do you go across") ? 0 : 1]);
            }
            case "grid-route" -> {
                int[] ant = places.get("ant").clone();
                if (s.contains("sugar")) {
                    int h = places.get("sugar")[0] - ant[0];
                    int v = places.get("sugar")[1] - ant[1];
                    yield Math.abs(h) + " cm " + (h > 0 ? "east" : "west") + ", then " + Math.abs(v) + " cm "
                        + (v > 0 ? "north" : "south");
                }
                assertThat(s).as(where).contains("(" + ant[0] + ", " + ant[1] + ")");
                Matcher m = Pattern.compile("(\\d+) cm (north|east|south|west)").matcher(s);
                while (m.find()) {
                    int[] st = step(DIRECTIONS.indexOf(m.group(2)), "top");
                    ant[0] += st[0] * Integer.parseInt(m.group(1));
                    ant[1] += st[1] * Integer.parseInt(m.group(1));
                }
                assertThat(ant).as("stays on the grid: " + where).satisfies(a -> assertThat(a[0]).isBetween(0, size))
                    .satisfies(a -> assertThat(a[1]).isBetween(0, size));
                yield "(" + ant[0] + ", " + ant[1] + ")";
            }
            default -> throw new AssertionError("no solver for " + where);
        };
    }

    // Helpers

    /** The one option that passes; none or two is a broken question. */
    private static String only(List<String> options, Predicate<String> test, String where) {
        List<String> right = options.stream().filter(test).toList();
        assertThat(right).as("exactly one right option: " + where).hasSize(1);
        return right.get(0);
    }

    private static String first(Pattern p, String text) {
        Matcher m = p.matcher(text);
        assertThat(m.find()).as(p + " in " + text).isTrue();
        return m.groupCount() == 1 ? m.group(1) : m.group();
    }

    private static List<Integer> ints(String text) {
        return Pattern.compile("\\d+").matcher(text).results().map(m -> Integer.parseInt(m.group())).toList();
    }

    private static double value(String fraction) {
        String[] f = fraction.split("/");
        return Double.parseDouble(f[0]) / Double.parseDouble(f[1]);
    }

    /** Whole words only; a letter or a digit on its own must match its case (A, not "a"). */
    private static boolean revealed(String text, String answer) {
        boolean one = answer.length() == 1;
        return Pattern.compile("(^|[^\\p{L}\\p{N}/])" + Pattern.quote(one ? answer : answer.toLowerCase())
            + "($|[^\\p{L}\\p{N}/])").matcher(one ? text : text.toLowerCase()).find();
    }
}
