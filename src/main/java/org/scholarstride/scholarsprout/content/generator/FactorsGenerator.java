package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * Factors, multiples, primes and divisibility from Maths Mela 5 chapter 13, Animal Jumps (NCERT.MM5.C13), and the
 * mystery-number clues of chapter 6 (NCERT.MM5.C06 O11) (docs#60). Scope from the cards: numbers up to 100; factor,
 * multiple, common factor, common multiple and prime are named, but never HCF or LCM, prime factor trees, or
 * divisibility by 3, 4, 6 or 9.
 * <ul>
 *   <li>{@code M.NUM.FACTORS}: {@code list-factors} (how many factors; the biggest factor below the number),
 *       {@code is-multiple} (which is a multiple; from difficulty 3 which sentence is true),
 *       {@code common-multiples} (where a rabbit and a frog first land together), {@code common-factors} (a factor
 *       of both; from difficulty 3 how many common factors), {@code repeat-every-n-days} (a tiger and a panther
 *       hunting) and {@code mystery-number} (three clues, one 2-digit number).</li>
 *   <li>{@code M.ENR.PRIMES}: {@code name-primes} (which is prime; from difficulty 3 also how many primes lie
 *       between two tens).</li>
 *   <li>{@code M.NUM.DIVRULES}: {@code div-by-2}, {@code div-by-5}, {@code div-by-10} (from difficulty 3 also
 *       divisible by both 2 and 5).</li>
 * </ul>
 * Not generated (new UI): choosing all the factors of a number, and tapping jumps on a number line.
 */
final class FactorsGenerator extends ChapterGenerator {

    static final String FACTORS = "M.NUM.FACTORS";
    static final String PRIMES = "M.ENR.PRIMES";
    static final String RULES = "M.NUM.DIVRULES";
    static final int MAX = 100;

    /** Two animals that jump in equal steps, and two that hunt every few days. */
    private static final List<String[]> JUMPERS = List.of(new String[] {"rabbit", "frog"},
        new String[] {"kangaroo", "grasshopper"}, new String[] {"squirrel", "deer"});
    private static final List<String[]> HUNTERS = List.of(new String[] {"tiger", "panther"},
        new String[] {"lion", "leopard"}, new String[] {"wolf", "fox"});

    FactorsGenerator() {
        super("factors", Map.of(
            FACTORS, List.of("list-factors", "is-multiple", "common-multiples", "common-factors",
                "repeat-every-n-days", "mystery-number"),
            PRIMES, List.of("name-primes"),
            RULES, List.of("div-by-2", "div-by-5", "div-by-10")), Map.ofEntries(
            Map.entry("list-factors", "finding all the factors"),
            Map.entry("is-multiple", "factors and multiples"),
            Map.entry("common-multiples", "common multiples"),
            Map.entry("common-factors", "common factors"),
            Map.entry("repeat-every-n-days", "things that repeat every few days"),
            Map.entry("mystery-number", "mystery-number clues"),
            Map.entry("name-primes", "prime numbers"),
            Map.entry("div-by-2", "dividing by 2"),
            Map.entry("div-by-5", "dividing by 5"),
            Map.entry("div-by-10", "dividing by 10")));
    }

    /** C06 has only the clue puzzles about multiples; factors themselves are chapter 13 (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return skill.equals(FACTORS) ? Map.of("NCERT.MM5.C06", List.of("mystery-number"),
            "NCERT.MM5.C13", List.of("list-factors", "is-multiple", "common-multiples", "common-factors",
                "repeat-every-n-days")) : Map.of();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case FACTORS -> switch (d) {
                case 1 -> pick(rng, List.of("list-factors", "is-multiple", "common-multiples"));
                case 2 -> pick(rng, List.of("list-factors", "is-multiple", "common-multiples", "common-factors",
                    "mystery-number"));
                default -> pick(rng, atoms(skill));
            };
            case PRIMES -> "name-primes";
            default -> d == 1 ? pick(rng, List.of("div-by-2", "div-by-10")) : pick(rng, atoms(skill));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "list-factors" -> listFactors(d, rng);
            case "is-multiple" -> isMultiple(d, rng);
            case "common-multiples" -> commonMultiples(d, rng);
            case "common-factors" -> commonFactors(d, rng);
            case "repeat-every-n-days" -> repeat(d, rng);
            case "mystery-number" -> mystery(d, rng);
            case "name-primes" -> primes(d, rng);
            case "div-by-2" -> rule(atom, 2, d, rng);
            case "div-by-5" -> rule(atom, 5, d, rng);
            default -> rule(atom, 10, d, rng);
        };
    }

    // The arithmetic of factors, up to 100.

    static List<Integer> factorsOf(int n) {
        return IntStream.rangeClosed(1, n).filter(f -> n % f == 0).boxed().toList();
    }

    static boolean prime(int n) {
        return factorsOf(n).size() == 2;
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static int firstCommonMultiple(int a, int b) {
        return a / gcd(a, b) * b;
    }

    private static String list(List<Integer> numbers) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < numbers.size(); i++) {
            out.append(i == 0 ? "" : i == numbers.size() - 1 ? " and " : ", ").append(numbers.get(i));
        }
        return out.toString();
    }

    // M.NUM.FACTORS

    private static Question listFactors(int d, SplittableRandom rng) {
        int top = d == 1 ? 30 : d == 2 ? 60 : MAX;
        int n;
        do {
            n = between(rng, 6, top);
        } while (factorsOf(n).size() < 4);
        List<Integer> f = factorsOf(n);
        if (rng.nextBoolean()) {
            int count = f.size();
            Mistakes m = new Mistakes(count, 1, MAX).add(count - 1, ErrorTags.FACTOR_PAIR_MISSED)
                .add(count - 2, ErrorTags.FACTOR_PAIR_MISSED).add((count + 1) / 2, ErrorTags.FACTOR_PAIR_MISSED);
            return Question.number("list-factors", "How many factors does " + n + " have?", count, m,
                "Find the pairs of numbers that multiply to make " + n + ". Remember 1 and " + n + " too.",
                "The factors of " + n + " are " + list(f) + ".");
        }
        int answer = f.get(f.size() - 2);
        Mistakes m = new Mistakes(answer, 1, MAX).add(n * 2, ErrorTags.FACTOR_MULTIPLE_MIXED);
        if (f.size() > 4) {
            m.add(f.get(f.size() - 3), ErrorTags.FACTOR_PAIR_MISSED);
        }
        return Question.number("list-factors", "What is the biggest factor of " + n + " that is smaller than " + n
                + "?", answer, m, "Its partner in the pair is the smallest factor bigger than 1.",
            "The factors of " + n + " are " + list(f) + ".");
    }

    private static Question isMultiple(int d, SplittableRandom rng) {
        if (d >= 3 && rng.nextBoolean()) {
            int a = between(rng, 3, 12);
            int b = a * between(rng, 3, MAX / a);
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(b + " is a factor of " + a, ErrorTags.FACTOR_MULTIPLE_MIXED);
            wrong.put(a + " is a multiple of " + b, ErrorTags.FACTOR_MULTIPLE_MIXED);
            String answer = rng.nextBoolean() ? a + " is a factor of " + b : b + " is a multiple of " + a;
            return Question.choice("is-multiple", "Which sentence is true?", answer, wrong,
                "A factor fits into a number exactly; a multiple is a factor times a counting number.",
                b + " = " + a + " × " + b / a + ", so " + a + " is a factor of " + b + " and " + b
                    + " is a multiple of " + a + ".");
        }
        int base = d == 1 ? pick(rng, List.of(4, 6, 8, 10)) : pick(rng, List.of(4, 6, 8, 9, 10, 12, 14, 15));
        int answer = base * between(rng, 2, MAX / base);
        Map<String, String> wrong = new LinkedHashMap<>();
        List<Integer> small = factorsOf(base).stream().filter(f -> f > 1 && f < base).toList();
        wrong.put(Integer.toString(pick(rng, small)), ErrorTags.FACTOR_MULTIPLE_MIXED);
        int off = answer + (answer < MAX ? 1 : -1);
        wrong.put(Integer.toString(off), ErrorTags.OFF_BY_ONE);
        int other = base + (rng.nextBoolean() ? 1 : -1);
        for (int k = 2; k * other <= MAX; k++) {
            if (k * other % base != 0 && k * other != off) {
                wrong.put(Integer.toString(k * other), ErrorTags.WRONG_STEP);
                break;
            }
        }
        return Question.choice("is-multiple", "Which of these is a multiple of " + base + "?",
            Integer.toString(answer), wrong, "Skip-count in " + base + "s, or check which number " + base
                + " fits into exactly.",
            answer + " = " + base + " × " + answer / base + ", so it is a multiple of " + base + ".");
    }

    /** Two step sizes whose first common multiple is at most {@code most}, and not just their product from 2. */
    private static int[] pair(int d, int most, SplittableRandom rng) {
        int a;
        int b;
        do {
            a = between(rng, 2, d == 1 ? 5 : 10);
            b = between(rng, a + 1, d == 1 ? 6 : 12);
        } while (firstCommonMultiple(a, b) > most || (d >= 2 && gcd(a, b) == 1) || b % a == 0);
        return new int[] {a, b};
    }

    private static Question commonMultiples(int d, SplittableRandom rng) {
        int[] p = pair(d, MAX, rng);
        String[] who = pick(rng, JUMPERS);
        int answer = firstCommonMultiple(p[0], p[1]);
        Mistakes m = new Mistakes(answer, 1, MAX).add(p[0] * p[1], ErrorTags.PRODUCT_NOT_FIRST_COMMON)
            .add(p[0] + p[1], ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("common-multiples", "A " + who[0] + " jumps " + p[0] + " steps at a time and a "
                + who[1] + " jumps " + p[1] + " steps at a time, both starting at 0. On which number do they first "
                + "both land?", answer, m, "List the multiples of " + p[1] + " and check which is also a multiple of "
                + p[0] + ".", "The " + multiplesUpTo(p[0], answer) + "; " + multiplesUpTo(p[1], answer) + ". The first number "
                + "in both lists is " + answer + ".");
    }

    private static String multiplesUpTo(int step, int end) {
        List<Integer> out = new ArrayList<>();
        for (int x = step; x <= end; x += step) {
            out.add(x);
        }
        return "multiples of " + step + ": " + list(out);
    }

    private static Question commonFactors(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            a = between(rng, 8, d == 1 ? 40 : MAX - 1);
            b = between(rng, a + 1, d == 1 ? 48 : MAX);
        } while (gcd(a, b) < 2 || only(a, b).size() < 2 || only(b, a).isEmpty());
        int ca = a;
        int cb = b;
        List<Integer> common = factorsOf(a).stream().filter(f -> cb % f == 0).toList();
        if (d >= 3 && rng.nextBoolean()) {
            int count = common.size();
            Mistakes m = new Mistakes(count, 1, MAX).add(count - 1, ErrorTags.FACTOR_PAIR_MISSED)
                .add(factorsOf(a).size(), ErrorTags.FACTOR_OF_ONE_ONLY)
                .add(factorsOf(b).size(), ErrorTags.FACTOR_OF_ONE_ONLY);
            return Question.number("common-factors", "How many common factors do " + a + " and " + b + " have?",
                count, m, "List the factors of each number and count the ones in both lists. Is 1 one of them?",
                "The common factors of " + a + " and " + b + " are " + list(common) + ".");
        }
        int answer = pick(rng, common.subList(1, common.size()));
        Map<String, String> wrong = new LinkedHashMap<>();
        List<Integer> aOnly = only(a, b);
        List<Integer> bOnly = only(b, a);
        wrong.put(Integer.toString(pick(rng, aOnly)), ErrorTags.FACTOR_OF_ONE_ONLY);
        wrong.put(Integer.toString(pick(rng, bOnly)), ErrorTags.FACTOR_OF_ONE_ONLY);
        int multiple = firstCommonMultiple(a, b);
        if (multiple <= MAX) {
            wrong.put(Integer.toString(multiple), ErrorTags.FACTOR_MULTIPLE_MIXED);
        } else {
            wrong.putIfAbsent(Integer.toString(pick(rng, aOnly)), ErrorTags.FACTOR_OF_ONE_ONLY);
        }
        return Question.choice("common-factors", "Which number is a factor of both " + ca + " and " + cb + "?",
            Integer.toString(answer), wrong, "A common factor fits exactly into each of the two numbers.",
            ca + " = " + answer + " × " + ca / answer + " and " + cb + " = " + answer + " × " + cb / answer + ".");
    }

    /** Factors of {@code a} above 1 that are not factors of {@code b}. */
    private static List<Integer> only(int a, int b) {
        return factorsOf(a).stream().filter(f -> f > 1 && b % f != 0).toList();
    }

    private static Question repeat(int d, SplittableRandom rng) {
        int[] p = pair(Math.max(d, 2), 60, rng);
        String[] who = pick(rng, HUNTERS);
        int answer = firstCommonMultiple(p[0], p[1]);
        Mistakes m = new Mistakes(answer, 1, MAX).add(p[0] * p[1], ErrorTags.PRODUCT_NOT_FIRST_COMMON)
            .add(p[0] + p[1], ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("repeat-every-n-days", "A " + who[0] + " hunts every " + p[0] + " days and a "
                + who[1] + " every " + p[1] + " days. Both hunted today. In how many days will they next hunt on the "
                + "same day?", answer, m, "Find the first number that is a multiple of both " + p[0] + " and "
                + p[1] + ".", "The " + multiplesUpTo(p[0], answer) + "; " + multiplesUpTo(p[1], answer) + ". So in " + answer
                + " days.");
    }

    /** A clue about a 2-digit number, in words, and the rule it states. */
    private record Clue(String words, IntPredicate holds) {
    }

    private static Question mystery(int d, SplittableRandom rng) {
        while (true) {
            int step = between(rng, 3, d <= 2 ? 6 : 9);
            int x = step * between(rng, (10 + step - 1) / step, 99 / step);
            int sum = x / 10 + x % 10;
            boolean even = x % 2 == 0;
            List<Clue> clues = List.of(
                new Clue("I am a multiple of " + step + ".", y -> y % step == 0),
                new Clue(even ? "I am even." : "I am odd.", y -> y % 2 == (even ? 0 : 1)),
                new Clue("My digits add up to " + sum + ".", y -> y / 10 + y % 10 == sum));
            List<Integer> fits = IntStream.rangeClosed(10, 99).filter(y -> clues.stream()
                .allMatch(c -> c.holds().test(y))).boxed().toList();
            if (fits.size() != 1) {
                continue;
            }
            List<Integer> near = IntStream.rangeClosed(10, 99).filter(y -> y != x && clues.stream()
                .filter(c -> c.holds().test(y)).count() == 2).boxed().toList();
            if (near.size() < 3) {
                continue;
            }
            List<Integer> shuffled = new ArrayList<>(near);
            MulFacts69Generator.shuffle(shuffled, rng);
            Map<String, String> wrong = new LinkedHashMap<>();
            for (int y : shuffled.subList(0, 3)) {
                wrong.put(Integer.toString(y), ErrorTags.NOT_ALL_CLUES);
            }
            StringBuilder stem = new StringBuilder("I am a 2-digit number.");
            clues.forEach(c -> stem.append(' ').append(c.words()));
            stem.append(" Which number am I?");
            return Question.choice("mystery-number", stem.toString(), Integer.toString(x), wrong,
                "Check every clue for each number, not just one or two.",
                x + " = " + step + " × " + x / step + ", it is " + (even ? "even" : "odd") + ", and " + x / 10 + " + "
                    + x % 10 + " = " + sum + ".");
        }
    }

    // M.ENR.PRIMES

    private static Question primes(int d, SplittableRandom rng) {
        if (d >= 3 && rng.nextInt(3) == 0) {
            int from = 10 * between(rng, 1, 9);
            List<Integer> found = IntStream.range(from + 1, from + 10).filter(FactorsGenerator::prime).boxed().toList();
            int count = found.size();
            Mistakes m = new Mistakes(count, 0, 10).add(5, ErrorTags.ODD_MEANS_PRIME);
            return Question.number("name-primes", "How many prime numbers are there between " + from + " and "
                    + (from + 10) + "?", count, m, "A prime number has exactly two factors. Check each odd number.",
                "The prime numbers between " + from + " and " + (from + 10) + " are " + list(found) + ".");
        }
        int top = d == 1 ? 20 : d == 2 ? 50 : MAX;
        int topCopy = top;
        List<Integer> primes = IntStream.rangeClosed(2, top).filter(FactorsGenerator::prime).boxed().toList();
        List<Integer> oddComposites = IntStream.rangeClosed(9, topCopy).filter(y -> y % 2 == 1 && !prime(y))
            .boxed().toList();
        int answer = pick(rng, d == 1 ? primes : primes.subList(4, primes.size()));
        List<Integer> traps = new ArrayList<>(oddComposites);
        MulFacts69Generator.shuffle(traps, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int y : traps.subList(0, Math.min(traps.size(), d <= 3 ? 2 : 3))) {
            wrong.put(Integer.toString(y), ErrorTags.ODD_MEANS_PRIME);
        }
        if (d <= 3) {
            wrong.put("1", ErrorTags.ONE_IS_PRIME);
        }
        return Question.choice("name-primes", "Which of these is a prime number?", Integer.toString(answer), wrong,
            "A prime number has exactly two factors: 1 and itself.",
            answer + " has only two factors, 1 and " + answer + ". Each other number has more factors, or only one.");
    }

    // M.NUM.DIVRULES

    private static Question rule(String atom, int by, int d, SplittableRandom rng) {
        boolean both = by == 10 && d >= 3 && rng.nextBoolean();
        int answer = by * between(rng, by == 10 && !both ? 1 : 2, MAX / by);
        Map<String, String> wrong = new LinkedHashMap<>();
        List<Integer> candidates = IntStream.rangeClosed(11, 99).filter(y -> y % by != 0).boxed().toList();
        IntPredicate trap = switch (by) {
            case 2 -> y -> y % 10 == 5 || y / 10 % 2 == 0;
            case 5 -> y -> y / 10 == 5 || y % 10 % 2 == 0;
            default -> y -> y % 5 == 0 || y / 10 == 0 || y % 2 == 0;
        };
        String tag = by == 2 ? ErrorTags.PARITY_MIXED : ErrorTags.DIV_RULE_MIXED;
        List<Integer> traps = new ArrayList<>(candidates.stream().filter(trap::test).toList());
        MulFacts69Generator.shuffle(traps, rng);
        if (by == 10) {
            // One that ends in 5 first: the commonest slip.
            traps.stream().filter(y -> y % 10 == 5).findFirst()
                .ifPresent(y -> wrong.put(Integer.toString(y), tag));
            if (both) {
                traps.stream().filter(y -> y % 2 == 0).findFirst().ifPresent(y -> wrong.put(Integer.toString(y), tag));
            }
        }
        for (int y : traps) {
            if (wrong.size() >= 3) {
                break;
            }
            wrong.putIfAbsent(Integer.toString(y), tag);
        }
        String rule = switch (by) {
            case 2 -> "A number is divisible by 2 when its ones digit is 0, 2, 4, 6 or 8.";
            case 5 -> "A number is divisible by 5 when its ones digit is 0 or 5.";
            default -> "A number is divisible by 10 when its ones digit is 0.";
        };
        String stem = both ? "Which number is divisible by both 2 and 5?" : "Which number is divisible by " + by + "?";
        return Question.choice(atom, stem, Integer.toString(answer), wrong,
            both ? "Being divisible by both 2 and 5 is the same as being divisible by 10." : "Look at the ones digit.",
            rule + " " + answer + " = " + by + " × " + answer / by + ".");
    }
}
