package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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
 * Self-test for the Grade 5 shape skills (docs#60): for every skill and difficulty 1,000 items, and for every atom at
 * every difficulty 200 more. Each item is solved again from its stem and its picture's alt text by solvers written apart
 * from the generators, and checked against the Maths Mela 5 card (content {@code chapters/maths/NCERT.MM5.C07}): no
 * degrees, area or perimeter, no shape names beyond 8 sides. {@code M.GEO.COMPOSE} is checked with its Grade 2 limits
 * too; the Grade 2 limits of {@code M.GEO.SHAPES3D} and {@code M.ALG.REPEAT} stay in {@link ChapterGeneratorSelfTest}.
 */
class Grade5ShapesSelfTest {

    /** The skills only this test checks. */
    static final Set<String> OWN_SKILLS = Set.of("M.GEO.CLASSIFY2D", "M.GEO.TILING", "M.GEO.COMPOSE", "M.GEO.CIRCLE",
        "M.GEO.NETS");
    static final Set<String> SKILLS = Stream.concat(OWN_SKILLS.stream(), Stream.of("M.GEO.SHAPES3D", "M.ALG.REPEAT"))
        .collect(Collectors.toUnmodifiableSet());
    /** Each of these atoms is one shape, so its answer is always the same. */
    static final Set<String> ONE_ANSWER = Set.of("kite", "parallelogram", "rectangle", "rhombus", "square");

    // The test's own facts, not read from the generators.
    static final Map<String, Integer> SIDES = Map.of("triangle", 3, "square", 4, "rectangle", 4, "pentagon", 5, "hexagon", 6,
        "octagon", 8);
    static final Map<String, int[]> SOLIDS = Map.of("cube", new int[] {6, 12, 8}, "cuboid", new int[] {6, 12, 8},
        "icosahedron", new int[] {20, 30, 12}, "dodecahedron", new int[] {12, 30, 20});
    static final Map<String, String> JOINED = Map.ofEntries(
        Map.entry("Two equal triangles, each with 3 equal sides, joined along one whole side", "rhombus 4"),
        Map.entry("Three equal triangles, each with 3 equal sides, joined in a row", "none 4"),
        Map.entry("Four equal triangles, each with 3 equal sides, joined in a straight row", "parallelogram 4"),
        Map.entry("Four equal triangles, each with 3 equal sides: one upside down", "triangle 3"),
        Map.entry("Six equal triangles, each with 3 equal sides", "none 5"),
        Map.entry("Two equal triangles, each with a right angle and 2 equal sides, joined along their longest", "square 4"),
        Map.entry("Two equal triangles, each with a right angle and 2 equal sides, joined along a shorter side with their "
            + "right angles together", "triangle 3"),
        Map.entry("Two equal triangles, each with a right angle and 2 equal sides, joined along a shorter side with their "
            + "right angles at opposite", "parallelogram 4"),
        Map.entry("Two equal triangles, each with a right angle and 3 different sides, joined along their longest sides, one "
            + "turned", "rectangle 4"),
        Map.entry("Two equal triangles, each with a right angle and 3 different sides, joined along their longest sides, one "
            + "flipped", "kite 4"),
        Map.entry("Four equal triangles, each with a right angle and 3 different sides", "rhombus 4"),
        Map.entry("Four equal triangles, each with a right angle and 2 equal sides", "square 4"),
        Map.entry("Two equal triangles make a square, and a smaller triangle", "none 5"),
        Map.entry("Two equal squares side by side", "rectangle 4"),
        Map.entry("Two equal rectangles, each twice as long as it is wide", "square 4"));

    record Case(ChapterGenerator gen, String skill, int grade) {

        Map<String, String> params(String atom) {
            Map<String, String> p = new HashMap<>();
            if (grade == 5 && !gen.grades(skill).isEmpty()) {
                p.put("grade", "5");
            }
            if (atom != null) {
                p.put("atom", atom);
            }
            return p;
        }

        List<String> atoms() {
            return gen.grades(skill).isEmpty() ? gen.atoms(skill) : gen.atoms(skill, grade);
        }

        @Override
        public String toString() {
            return skill + " grade " + grade;
        }
    }

    static List<Case> skillCases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream().filter(SKILLS::contains)
            .flatMap(s -> s.equals("M.GEO.COMPOSE") ? Stream.of(new Case(g, s, 2), new Case(g, s, 5))
                : Stream.of(new Case(g, s, 5)))).toList();
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.atoms().stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    @Test
    void everySkillIsServed() {
        assertThat(skillCases().stream().map(Case::skill).collect(Collectors.toSet())).isEqualTo(SKILLS);
    }

    @Test
    void childrenGetTheirGradesLimits() {
        for (Case c : skillCases()) {
            if (!c.gen().grades(c.skill()).isEmpty()) {
                assertThat(c.gen().paramsFor(c.skill(), 2)).as(c.toString()).isEmpty();
                assertThat(c.gen().paramsFor(c.skill(), 4)).as(c.toString()).isEmpty();
                assertThat(c.gen().paramsFor(c.skill(), 5)).as(c.toString()).isEqualTo(Map.of("grade", "5"));
            }
        }
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        Set<String> questions = new HashSet<>();
        for (long seed = 0; seed < 1000; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty, c.params(null)));
            questions.add(item.stem() + (item.diagram() == null ? "" : item.diagram().svg()));
        }
        assertThat(questions).as("variety").hasSizeGreaterThan(100);
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        Set<String> answers = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty, c.params(atom)));
            assertThat(item.atom()).isEqualTo(atom);
            answers.add(item.body() instanceof Mcq m ? m.options().stream().filter(Option::correct).findFirst()
                .orElseThrow().text() : ((NumberAnswer) item.body()).answer() + "");
        }
        if (!ONE_ANSWER.contains(atom)) {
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
        assertThat(c.atoms()).as(where).contains(item.atom());
        List<String> texts = new ArrayList<>(List.of(item.stem(), item.hint(), item.explanation()));
        if (item.body() instanceof Mcq m) {
            m.options().forEach(o -> texts.add(o.text()));
        }
        for (String text : texts) {
            assertThat(text).as(where).isNotBlank().doesNotContain("..").doesNotContain("  ").doesNotContain("null");
            assertThat(text).as("out of scope: " + where).doesNotContainPattern("(?i)degree|°|\\barea\\b|perimeter|radius|"
                + "heptagon|nonagon|decagon|trapezium|\\b(he|she|his|her)\\b|[−-]\\d|(?-i:\\ba [oie])");
            if (c.grade() == 2) {
                assertThat(text).as("Grade 2 words: " + where).doesNotContainPattern(
                    "(?i)rhombus|parallelogram|kite|pentagon|hexagon|angle\\b(?<!triangle)(?<!rectangle)|tangram|×|÷");
            }
        }

        String answer = solve(item, where);
        assertThat(revealed(item.hint(), answer)).as("hint gives away " + answer + ": " + item.hint() + where).isFalse();
        assertThat(revealed(item.explanation(), answer)).as("explanation reaches " + answer + ": " + item.explanation()
            + where).isTrue();
        checkSums(item.explanation(), where);
        switch (item.body()) {
            case Mcq mcq -> {
                assertThat(mcq.options().size()).as(where).isBetween(3, d == 1 ? 3 : 4);
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                assertThat(mcq.options().stream().map(Option::text)).as(where).doesNotHaveDuplicates();
                mcq.options().stream().filter(o -> !o.correct()).forEach(o ->
                    assertThat(o.errorTag()).as(where).isIn(ErrorTags.ALL));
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

    private static final Pattern SUM = Pattern.compile("(\\d+(?: (?:edges |sides )?[+−×÷] \\d+)+) = (\\d+)");

    /** Every calculation in an explanation is right (one kind of sign in each). */
    private static void checkSums(String text, String where) {
        Matcher m = SUM.matcher(text);
        while (m.find()) {
            List<Integer> n = ints(m.group(1));
            int total = n.get(0);
            for (int i = 1; i < n.size(); i++) {
                String s = m.group(1);
                total = s.contains("+") ? total + n.get(i) : s.contains("−") ? total - n.get(i)
                    : s.contains("×") ? total * n.get(i) : total / n.get(i);
            }
            assertThat(total).as(m.group() + " in " + where).isEqualTo(Integer.parseInt(m.group(2)));
        }
    }

    private static String solve(GeneratedItem item, String where) {
        String s = item.stem();
        String alt = item.diagram() == null ? "" : item.diagram().alt();
        List<String> options = item.body() instanceof Mcq m ? m.options().stream().map(Option::text).toList() : List.of();
        return switch (item.atom()) {
            case "triangle-by-sides" -> triangle(ints(alt.isEmpty() ? s : alt), where);
            case "equal-angles" -> equalAngles(alt, where);
            case "kite", "parallelogram", "rectangle", "rhombus", "square" -> {
                String got = quadrilateral(alt);
                assertThat(got).as("the atom names the answer: " + where).isEqualTo(item.atom());
                yield got;
            }
            case "shape-from-clues" -> clues(s, where);
            case "tiles-at-point" -> Integer.toString(tilesThatFill(alt, first("How many regular (\\w+?)s will", s), where));
            case "gap-or-no-gap" -> gap(s, alt, options, where);
            case "continue-tiling" -> tiling(s, alt, where);
            case "join-two", "name-joined" -> {
                String name = joined(alt).split(" ")[0];
                assertThat(name).as(where).isNotEqualTo("none");
                yield name;
            }
            case "joined-sides" -> {
                String word = first("^(\\w+) equal", alt);
                int pieces = alt.contains("one more") ? 7 : alt.contains("roof") ? 3
                    : Map.of("Two", 2, "Three", 3, "Four", 4).get(word);
                assertThat(s).as(where).contains("joins " + pieces + " triangle");
                yield joined(alt).split(" ")[1];
            }
            case "cut-shape" -> s.contains("one corner to the opposite corner") ? "2 triangles"
                : s.contains("as long as two equal squares") ? "2 squares" : "2 rectangles";
            case "count-pieces" -> {
                List<Integer> n = ints(alt);
                boolean corners = alt.contains("into two triangles");
                assertThat(s).as(where).contains(corners ? "small triangles are" : "small squares are");
                int count = n.get(0) * n.get(1) * (corners ? 2 : 1);
                assertThat(count).as("Grade 2 counts to 12: " + where).isBetween(2, 12);
                yield Integer.toString(count);
            }
            case "tangram-pieces" -> {
                String asked = s.substring(s.indexOf("cover "));
                // Quarter-cell areas of the standard set: the whole is 16 small triangles.
                int total = 0;
                total += asked.contains("the square") ? 2 : 0;
                total += asked.contains("the parallelogram") ? 2 : 0;
                total += asked.contains("the medium triangle") ? 2 : 0;
                total += asked.contains("one large triangle") ? 4 : 0;
                yield Integer.toString(total);
            }
            case "pieces-to-fill" -> {
                List<Integer> n = ints(alt);
                yield Integer.toString(alt.startsWith("A large triangle") ? n.get(0) * n.get(0) : 2 * n.get(0) * n.get(1));
            }
            case "find-diameter" -> "line " + first("Line ([A-D]) goes from edge to edge through the centre", alt);
            case "opposite-point", "join-diameters", "square-diameter" -> circle(item.atom(), s, alt, options, where);
            case "cube-net" -> {
                Map<String, Set<List<Integer>>> patterns = new HashMap<>();
                Matcher m = Pattern.compile("Pattern ([A-D])\\. ((?:Row \\d: [^.]*\\. ?)+)").matcher(alt);
                while (m.find()) {
                    patterns.put("pattern " + m.group(1), squares(m.group(2)).keySet());
                }
                assertThat(patterns.keySet()).as(where).containsExactlyInAnyOrderElementsOf(options);
                boolean not = s.contains("does not");
                yield only(options, o -> normals(patterns.get(o)).values().stream().distinct().count() == 6 != not, where);
            }
            case "opposite-face", "cube-view" -> {
                Map<List<Integer>, String> letters = squares(alt);
                Map<List<Integer>, List<Integer>> normals = normals(letters.keySet());
                Map<String, String> opposite = new HashMap<>();
                normals.forEach((a, na) -> normals.forEach((b, nb) -> {
                    if (IntStream.range(0, 3).allMatch(i -> na.get(i) == -nb.get(i))) {
                        opposite.put(letters.get(a), letters.get(b));
                    }
                }));
                assertThat(opposite).as(where).hasSize(6);
                yield item.atom().equals("opposite-face") ? opposite.get(first("opposite ([P-U])\\?", s))
                    : only(options, o -> opposite.get(o.substring(0, 1)).equals(o.substring(o.length() - 1)), where);
            }
            case "count-cubes" -> {
                List<List<Integer>> rows = piles(alt);
                int total = rows.stream().flatMap(List::stream).mapToInt(i -> i).sum();
                boolean full = rows.stream().flatMap(List::stream).distinct().count() == 1;
                if (s.contains("solid block")) {
                    assertThat(full).as(where).isTrue();
                }
                assertThat(total).as(where).isLessThanOrEqualTo(64);
                yield Integer.toString(total);
            }
            case "painted-cube" -> painted(s, alt, where);
            case "solid-from-net" -> {
                List<Integer> n = ints(s);
                yield s.contains("equal square") ? "cube" : s.contains("rectangle") ? "cuboid"
                    : s.contains("triangle") && n.get(0) == 20 ? "icosahedron"
                    : s.contains("pentagon") && n.get(0) == 12 ? "dodecahedron" : "none";
            }
            case "solid-faces", "solid-edges", "solid-vertices" -> solid(item.atom(), s, where);
            case "weave-rule", "weave-missing", "weave-row", "weave-count" -> weave(item.atom(), s, alt, where);
            default -> throw new AssertionError("no solver for " + where);
        };
    }

    // Triangles and quadrilaterals

    private static String triangle(List<Integer> sides, String where) {
        assertThat(sides).as(where).hasSize(3);
        List<Integer> up = sides.stream().sorted().toList();
        assertThat(up.get(0) + up.get(1)).as("a real triangle: " + where).isGreaterThan(up.get(2));
        return List.of("equilateral", "isosceles", "scalene").get((int) sides.stream().distinct().count() - 1);
    }

    private static String equalAngles(String alt, String where) {
        List<Integer> n = ints(alt);
        triangle(n, where);
        // PQ, QR, RP: the angle at a corner faces the side that does not touch it.
        Map<String, Integer> facing = Map.of("P", n.get(1), "Q", n.get(2), "R", n.get(0));
        List<String> equal = Stream.of("P", "Q", "R").filter(a -> Stream.of("P", "Q", "R")
            .anyMatch(b -> !a.equals(b) && facing.get(a).equals(facing.get(b)))).toList();
        return equal.isEmpty() ? "no two angles" : equal.size() == 3 ? "all three angles"
            : "the angles at " + equal.get(0) + " and " + equal.get(1);
    }

    private static String quadrilateral(String alt) {
        boolean right = alt.contains("Every corner is a right angle");
        assertThat(right || alt.contains("No corner is a right angle")).isTrue();
        return alt.contains("All the sides are equal") ? right ? "square" : "rhombus"
            : alt.contains("Two sides next to each other are equal") ? "kite" : right ? "rectangle" : "parallelogram";
    }

    private static String clues(String s, String where) {
        String clue = first("\"(.*)\"", s);
        if (clue.startsWith("I have 3")) {
            return (clue.contains("Just 2") ? "isosceles" : clue.contains("different") ? "scalene" : "equilateral")
                + " triangle";
        }
        boolean right = clue.contains("right angle") && !clue.matches(".*(no right angles|[Nn]one of my corners).*");
        boolean all = clue.matches(".*(All 4 of my sides are equal|4 equal sides|just as long as).*");
        boolean pairs = clue.matches(".*(Two sides next to each other|Two short equal sides meet).*");
        assertThat(right && pairs).as(where).isFalse();
        return pairs ? "kite" : all ? right ? "square" : "rhombus" : right ? "rectangle" : "parallelogram";
    }

    // Tilings

    /** The angle at the corner of a regular shape, in degrees. */
    private static double corner(String shape) {
        return 180.0 - 360.0 / SIDES.get(shape);
    }

    private static double left(String alt) {
        Matcher m = Pattern.compile("(\\d) (\\w+?)s?(?=,| and|\\.)").matcher(alt.substring(alt.indexOf("point:")));
        double left = 360;
        int found = 0;
        while (m.find()) {
            left -= Integer.parseInt(m.group(1)) * corner(m.group(2));
            found++;
        }
        assertThat(found).as(alt).isPositive();
        return left;
    }

    private static int tilesThatFill(String alt, String shape, String where) {
        double n = left(alt) / corner(shape);
        assertThat(Math.abs(n - Math.round(n))).as("fills exactly: " + where).isLessThan(1e-9);
        assertThat(n).as(where).isGreaterThan(0.5);
        return (int) Math.round(n);
    }

    private static String gap(String s, String alt, List<String> options, String where) {
        if (alt.isEmpty()) {
            boolean gaps = s.contains("leave gaps");
            return only(options, o -> {
                double round = 360 / corner(first("regular (\\w+)s", o));
                return Math.abs(round - Math.round(round)) > 1e-9 == gaps;
            }, where);
        }
        String shape = first("puts regular (\\w+?)s round", s);
        double n = left(alt) / corner(shape);
        if (n < 0.999) {
            return "No, the gap is too small";
        }
        int more = tilesThatFill(alt, shape, where);
        assertThat(more).as(where).isBetween(1, 2);
        return more == 1 ? "Yes, one more fits exactly" : "Yes, two more fit exactly";
    }

    private static String tiling(String s, String alt, String where) {
        List<String> most = shapes(alt.substring(alt.indexOf("Round most"), alt.indexOf("Round the marked")));
        List<String> marked = shapes(alt.substring(alt.indexOf("Round the marked")));
        assertThat(most.stream().mapToDouble(Grade5ShapesSelfTest::corner).sum()).as("closes round a point: " + where)
            .isBetween(359.999, 360.001);
        if (s.startsWith("How many") || s.contains("How many regular")) {
            assertThat(marked).as(where).hasSameElementsAs(most).hasSameSizeAs(most);
            String shape = first("How many regular (\\w+?)s meet", s);
            return Long.toString(marked.stream().filter(shape::equals).count());
        }
        List<String> missing = new ArrayList<>(most);
        marked.forEach(missing::remove);
        assertThat(missing).as(where).hasSize(1);
        assertThat(alt).as(where).contains("a tile with a question mark");
        return "regular " + missing.get(0);
    }

    private static List<String> shapes(String text) {
        return Pattern.compile("triangle|square|hexagon|octagon").matcher(text).results().map(m -> m.group()).toList();
    }

    // Pieces

    private static String joined(String alt) {
        List<String> fits = JOINED.entrySet().stream().filter(e -> alt.startsWith(e.getKey())).map(Map.Entry::getValue)
            .toList();
        assertThat(fits).as(alt).hasSize(1);
        return fits.get(0);
    }

    // Circles

    private static String circle(String atom, String s, String alt, List<String> options, String where) {
        if (alt.isEmpty()) {
            return s.contains("do not cross at right angles") ? "rectangle" : "square";
        }
        int points = ints(alt).get(0);
        assertThat(points).as(where).isIn(8, 12);
        Matcher lines = Pattern.compile("from (\\d+) to (\\d+)").matcher(alt);
        List<int[]> drawn = new ArrayList<>();
        while (lines.find()) {
            drawn.add(new int[] {Integer.parseInt(lines.group(1)), Integer.parseInt(lines.group(2))});
        }
        for (int[] l : drawn) {
            assertThat(Math.abs(l[0] - l[1])).as("a diameter: " + where).isEqualTo(points / 2);
            assertThat(s).as(where).contains("from " + l[0] + " to " + l[1]);
        }
        return switch (atom) {
            case "opposite-point" -> {
                int from = Integer.parseInt(first("starts at point (\\d+)", s));
                yield Integer.toString(from > points / 2 ? from - points / 2 : from + points / 2);
            }
            case "join-diameters" -> sides(drawn.get(0), drawn.get(1), points);
            default -> only(options, o -> {
                List<Integer> n = ints(o);
                assertThat(Math.abs(n.get(0) - n.get(1))).as("a diameter: " + where).isEqualTo(points / 2);
                return sides(drawn.get(0), new int[] {n.get(0), n.get(1)}, points).equals("square");
            }, where);
        };
    }

    private static String sides(int[] a, int[] b, int points) {
        List<Integer> round = new ArrayList<>(new TreeSet<>(List.of(a[0], a[1], b[0], b[1])));
        assertThat(round).hasSize(4);
        return round.get(1) - round.get(0) == points / 4 && round.get(2) - round.get(1) == points / 4 ? "square"
            : "rectangle";
    }

    // Nets and cubes

    /** The squares of a pattern as {row, column}, with the letter on each (or nothing). */
    private static Map<List<Integer>, String> squares(String text) {
        Map<List<Integer>, String> squares = new HashMap<>();
        Matcher row = Pattern.compile("Row (\\d): ([^.]*)\\.").matcher(text);
        while (row.find()) {
            Matcher sq = Pattern.compile("(?:([P-U]) in )?column (\\d)").matcher(row.group(2));
            while (sq.find()) {
                squares.put(List.of(Integer.parseInt(row.group(1)), Integer.parseInt(sq.group(2))),
                    sq.group(1) == null ? "" : sq.group(1));
            }
        }
        assertThat(squares).as(text).hasSize(6);
        return squares;
    }

    /**
     * Folds in space: every square carries the directions "right along the paper", "down the paper" and "out of the
     * paper"; crossing an edge folds the paper a quarter turn about that edge.
     */
    private static Map<List<Integer>, List<Integer>> normals(Set<List<Integer>> squares) {
        Map<List<Integer>, List<Integer>> out = new HashMap<>();
        walk(squares, squares.iterator().next(), new int[] {1, 0, 0}, new int[] {0, 1, 0}, out);
        assertThat(out).as("one piece").hasSize(6);
        return out;
    }

    private static void walk(Set<List<Integer>> squares, List<Integer> at, int[] right, int[] down,
                             Map<List<Integer>, List<Integer>> out) {
        if (!squares.contains(at) || out.containsKey(at)) {
            return;
        }
        int[] n = {right[1] * down[2] - right[2] * down[1], right[2] * down[0] - right[0] * down[2],
            right[0] * down[1] - right[1] * down[0]};
        out.put(at, List.of(n[0], n[1], n[2]));
        int[] back = Arrays.stream(n).map(i -> -i).toArray();
        walk(squares, List.of(at.get(0), at.get(1) + 1), back, down, out);
        walk(squares, List.of(at.get(0), at.get(1) - 1), n, down, out);
        walk(squares, List.of(at.get(0) + 1, at.get(1)), right, back, out);
        walk(squares, List.of(at.get(0) - 1, at.get(1)), right, n, out);
    }

    /** All patterns of 6 joined squares, grown one square at a time: 35 of them, of which 11 are nets of a cube. */
    @Test
    void thePatternsAreRealNetsAndRealDecoys() {
        Set<Set<List<Integer>>> shapes = Set.of(Set.of(List.of(0, 0)));
        for (int size = 2; size <= 6; size++) {
            shapes = shapes.stream().flatMap(p -> p.stream().flatMap(q -> Stream.of(List.of(q.get(0) + 1, q.get(1)),
                List.of(q.get(0) - 1, q.get(1)), List.of(q.get(0), q.get(1) + 1), List.of(q.get(0), q.get(1) - 1)))
                .filter(q -> !p.contains(q)).map(q -> {
                    Set<List<Integer>> bigger = new HashSet<>(p);
                    bigger.add(q);
                    return sameWayRound(bigger);
                })).collect(Collectors.toSet());
        }
        assertThat(shapes).hasSize(35);
        Set<Set<List<Integer>>> nets = shapes.stream()
            .filter(p -> normals(p).values().stream().distinct().count() == 6).collect(Collectors.toSet());
        assertThat(nets).hasSize(11);
        assertThat(CubeNetsGenerator.NETS.stream().map(Grade5ShapesSelfTest::cells)).hasSize(11)
            .containsExactlyInAnyOrderElementsOf(nets);
        Set<Set<List<Integer>>> decoys = CubeNetsGenerator.NOT_NETS.stream().map(Grade5ShapesSelfTest::cells)
            .collect(Collectors.toSet());
        assertThat(decoys).hasSize(CubeNetsGenerator.NOT_NETS.size()).isSubsetOf(shapes).doesNotContainAnyElementsOf(nets);
    }

    private static Set<List<Integer>> cells(String net) {
        String[] rows = net.split("/");
        Set<List<Integer>> cells = new HashSet<>();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) != '0') {
                    cells.add(List.of(r, c));
                }
            }
        }
        return sameWayRound(cells);
    }

    /** One of the 8 ways round a pattern can lie, always the same one, moved to the corner. */
    private static Set<List<Integer>> sameWayRound(Set<List<Integer>> cells) {
        List<List<Integer>> best = null;
        Set<List<Integer>> now = cells;
        for (int i = 0; i < 8; i++) {
            boolean flip = i == 4;
            now = now.stream().map(p -> flip ? List.of(p.get(0), -p.get(1)) : List.of(p.get(1), -p.get(0)))
                .collect(Collectors.toSet());
            int r0 = now.stream().mapToInt(p -> p.get(0)).min().orElseThrow();
            int c0 = now.stream().mapToInt(p -> p.get(1)).min().orElseThrow();
            List<List<Integer>> sorted = now.stream().map(p -> List.of(p.get(0) - r0, p.get(1) - c0))
                .sorted(java.util.Comparator.comparing(Object::toString)).toList();
            if (best == null || sorted.toString().compareTo(best.toString()) < 0) {
                best = sorted;
            }
        }
        return new HashSet<>(best);
    }

    private static List<List<Integer>> piles(String alt) {
        return Pattern.compile("Row \\d: ([\\d, ]+)\\.").matcher(alt).results().map(m -> ints(m.group(1))).toList();
    }

    /** Builds the 27 small cubes and counts the faces of each that are on the outside. */
    private static String painted(String s, String alt, String where) {
        assertThat(piles(alt)).as(where).isEqualTo(List.of(List.of(3, 3, 3), List.of(3, 3, 3), List.of(3, 3, 3)));
        int[] cubesWith = new int[7];
        for (int i = 0; i < 27; i++) {
            int faces = 0;
            for (int p : new int[] {i % 3, i / 3 % 3, i / 9}) {
                faces += p == 1 ? 0 : 1;
            }
            cubesWith[faces]++;
        }
        Matcher m = Pattern.compile("exactly (\\d)").matcher(s);
        return Integer.toString(m.find() ? cubesWith[Integer.parseInt(m.group(1))] : s.contains("no paint") ? cubesWith[0]
            : s.contains("some paint") ? 27 - cubesWith[0] : cubesWith[1] + 2 * cubesWith[2] + 3 * cubesWith[3]);
    }

    private static String solid(String atom, String s, String where) {
        String name = first("(cube|cuboid|icosahedron|dodecahedron)", s);
        int[] fev = SOLIDS.get(name);
        String face = first("(square|triangle|rectangle|pentagon)", s);
        assertThat(face).as(where).isEqualTo(Map.of("cube", "square", "cuboid", "rectangle", "icosahedron", "triangle",
            "dodecahedron", "pentagon").get(name));
        List<Integer> given = ints(s);
        assertThat(fev[0] - fev[1] + fev[2]).as("Euler").isEqualTo(2);
        if (atom.equals("solid-vertices")) {
            assertThat(given).as(where).isEqualTo(List.of(fev[0], fev[0] * SIDES.get(face) / fev[2]));
            return Integer.toString(fev[2]);
        }
        boolean fromEdges = s.contains("edges, and every face");
        assertThat(given).as(where).isEqualTo(List.of(fev[fromEdges ? 1 : 0]));
        return Integer.toString(fev[atom.equals("solid-faces") ? 0 : 1]);
    }

    // Weaving

    private static String weave(String atom, String s, String alt, String where) {
        Pattern rule = Pattern.compile("(\\d) over, (\\d) under");
        List<List<String>> rows = Pattern.compile("Row \\d: ([^.]*)\\.").matcher(alt).results()
            .map(m -> List.of(m.group(1).split(", "))).toList();
        return switch (atom) {
            case "weave-rule" -> {
                List<String> row = rows.get(Integer.parseInt(first("row (\\d) repeat", s)) - 1);
                int over = row.indexOf("under");
                int unit = over + row.subList(over, row.size()).indexOf("over");
                assertThat(row.size()).as("the rule is seen twice: " + where).isGreaterThanOrEqualTo(2 * unit);
                for (int i = 0; i < row.size(); i++) {
                    assertThat(row.get(i)).as(where).isEqualTo(row.get(i % unit));
                }
                yield over + " over, " + (unit - over) + " under";
            }
            case "weave-missing" -> {
                assertThat(rows).as(where).hasSize(4);
                int r = IntStream.range(0, 4).filter(i -> rows.get(i).contains("question mark")).findFirst().orElseThrow();
                int at = rows.get(r).indexOf("question mark");
                assertThat(r).as(where).isGreaterThanOrEqualTo(2);
                for (int i = 0; i < rows.get(r).size(); i++) {
                    if (i != at && i != at + 1) {
                        assertThat(rows.get(r).get(i)).as(where).isEqualTo(rows.get(r - 2).get(i));
                    }
                }
                yield rows.get(r - 2).get(at) + ", " + rows.get(r - 2).get(at + 1);
            }
            case "weave-row" -> {
                List<String> rules = rule.matcher(s).results().map(m -> m.group()).toList();
                assertThat(rules).as(where).hasSize(2).doesNotHaveDuplicates();
                yield rules.get(Integer.parseInt(first("for row (\\d+)", s)) % 2 == 1 ? 0 : 1);
            }
            default -> {
                Matcher m = rule.matcher(s);
                assertThat(m.find()).as(where).isTrue();
                int over = Integer.parseInt(m.group(1));
                int unit = over + Integer.parseInt(m.group(2));
                int strips = Integer.parseInt(first("crosses (\\d+) strips", s));
                assertThat(strips % unit).as("whole repeats: " + where).isZero();
                long count = IntStream.range(0, strips).filter(i -> i % unit < over == s.contains("it go over")).count();
                yield Long.toString(count);
            }
        };
    }

    // Helpers

    /** The one option that passes; none or two is a broken question. */
    private static String only(List<String> options, Predicate<String> test, String where) {
        List<String> right = options.stream().filter(test).toList();
        assertThat(right).as("exactly one right option: " + where).hasSize(1);
        return right.get(0);
    }

    private static String first(String pattern, String text) {
        Matcher m = Pattern.compile(pattern).matcher(text);
        assertThat(m.find()).as(pattern + " in " + text).isTrue();
        return m.group(1);
    }

    private static List<Integer> ints(String text) {
        return Pattern.compile("\\d+").matcher(text).results().map(m -> Integer.parseInt(m.group())).toList();
    }

    /** Whole words only; a letter on its own must match its case. */
    private static boolean revealed(String text, String answer) {
        boolean one = answer.length() == 1;
        return Pattern.compile("(^|[^\\p{L}\\p{N}])" + Pattern.quote(one ? answer : answer.toLowerCase())
            + "($|[^\\p{L}\\p{N}])").matcher(one ? text : text.toLowerCase()).find();
    }
}
