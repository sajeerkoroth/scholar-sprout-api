package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * {@code M.NUM.HCFLCM}, HCF and LCM by name for Grade 5 (chapter CORDOVA.MME5.C04, docs#117). The book finds them with
 * prime factors and by division, so the hints and explanations do too. Scope: numbers up to 300 and LCMs up to 720, no
 * prime factor above 13. Atoms: {@code hcf-of-two}, {@code lcm-of-two}, {@code hcf-from-primes} and
 * {@code lcm-from-primes} (the prime factors are given), {@code hcf-division} (the next step of the long division),
 * {@code hcf-story} (equal bags with nothing left over), {@code lcm-story} (two bells ringing together again) and, from
 * difficulty 4, {@code hcf-of-three} and {@code lcm-of-three}.
 */
final class HcfLcmGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.HCFLCM";
    private static final int BIGGEST_PRIME = 13;
    private static final String HCF = "highest common factor (HCF)";
    private static final String LCM = "lowest common multiple (LCM)";
    private static final String HCF_HINT = "Write each number as a product of primes. Multiply the primes they all share.";
    private static final String LCM_HINT = "Write each number as a product of primes. Take each prime as many times as it "
        + "appears in the number that has the most of it, then multiply.";
    private static final List<String[]> PAIRS = List.of(new String[] {"red beads", "blue beads"},
        new String[] {"pencils", "erasers"}, new String[] {"toffees", "biscuits"}, new String[] {"apples", "oranges"});

    HcfLcmGenerator() {
        super("hcf-lcm", Map.of(SKILL,
            List.of("hcf-of-two", "lcm-of-two", "hcf-from-primes", "lcm-from-primes", "hcf-division", "hcf-story",
                "lcm-story", "hcf-of-three", "lcm-of-three")),
            Map.of("hcf-of-two", "finding the highest common factor",
                "lcm-of-two", "finding the lowest common multiple",
                "hcf-from-primes", "the highest common factor from prime factors",
                "lcm-from-primes", "the lowest common multiple from prime factors",
                "hcf-division", "the highest common factor by division",
                "hcf-story", "making the most equal groups",
                "lcm-story", "things that happen together again",
                "hcf-of-three", "the highest common factor of three numbers",
                "lcm-of-three", "the lowest common multiple of three numbers"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? atoms(skill).subList(0, 4) : d <= 3 ? atoms(skill).subList(0, 7) : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "hcf-of-two" -> hcf(atom, d, 2, rng);
            case "hcf-of-three" -> hcf(atom, d, 3, rng);
            case "lcm-of-two" -> lcm(atom, d, 2, rng);
            case "lcm-of-three" -> lcm(atom, d, 3, rng);
            case "hcf-from-primes" -> fromPrimes(atom, true, d, rng);
            case "lcm-from-primes" -> fromPrimes(atom, false, d, rng);
            case "hcf-division" -> divisionStep(d, rng);
            case "hcf-story" -> hcfStory(d, rng);
            default -> lcmStory(d, rng);
        };
    }

    // The numbers.

    private static int hcfOf(List<Integer> numbers) {
        return numbers.stream().reduce(FactorsGenerator::gcd).orElseThrow();
    }

    private static int lcmOf(List<Integer> numbers) {
        return numbers.stream().reduce(FactorsGenerator::firstCommonMultiple).orElseThrow();
    }

    /** The prime factors of {@code n}, smallest first and repeated: 12 gives 2, 2, 3. */
    private static List<Integer> primesOf(int n) {
        List<Integer> out = new ArrayList<>();
        int rest = n;
        for (int p = 2; rest > 1; p++) {
            while (rest % p == 0) {
                out.add(p);
                rest /= p;
            }
        }
        return out;
    }

    private static boolean friendly(List<Integer> numbers) {
        return numbers.stream().allMatch(x -> primesOf(x).getLast() <= BIGGEST_PRIME);
    }

    /**
     * Different numbers, smallest first, with an HCF of 2 or more. To difficulty 3 the HCF is smaller than every number;
     * from 4 it may be the smallest number itself (12 and 36).
     */
    private static List<Integer> forHcf(int d, int count, SplittableRandom rng) {
        int top = List.of(40, 100, 150, 300, 300).get(d - 1);
        int most = List.of(8, 12, 20, 30, 45).get(d - 1);
        while (true) {
            int h = between(rng, 2, most);
            List<Integer> numbers = IntStream.range(0, count).map(i -> h * between(rng, d <= 3 ? 2 : 1, top / h)).boxed()
                .distinct().sorted().toList();
            if (numbers.size() == count && hcfOf(numbers) == h && friendly(numbers)) {
                return numbers;
            }
        }
    }

    /** Different numbers, smallest first; from difficulty 2 multiplying them does not give the LCM. */
    private static List<Integer> forLcm(int d, int count, SplittableRandom rng) {
        int most = List.of(60, 120, 240, 480, 720).get(d - 1);
        int top = count == 3 ? List.of(12, 12, 20, 30, 40).get(d - 1) : List.of(10, 20, 40, 60, 90).get(d - 1);
        while (true) {
            List<Integer> numbers = IntStream.range(0, count).map(i -> between(rng, d <= 2 ? 2 : 4, top)).boxed()
                .distinct().sorted().toList();
            if (numbers.size() < count || !friendly(numbers)) {
                continue;
            }
            int l = lcmOf(numbers);
            boolean biggest = l == numbers.getLast(); // 4 and 12: nothing to work out
            if (l <= most && !biggest && (d == 1 || l < product(numbers))) {
                return numbers;
            }
        }
    }

    private static int product(List<Integer> numbers) {
        return numbers.stream().reduce(1, (a, b) -> a * b);
    }

    // The working, as the book sets it out.

    private static String list(List<Integer> numbers) {
        return numbers.stream().limit(numbers.size() - 1L).map(String::valueOf).collect(Collectors.joining(", "))
            + (numbers.size() > 1 ? " and " : "") + numbers.getLast();
    }

    private static String times(List<Integer> numbers) {
        return numbers.stream().map(String::valueOf).collect(Collectors.joining(" × "));
    }

    /** {@code 12 = 2 × 2 × 3. 7 is a prime number. } */
    private static String primeLines(List<Integer> numbers) {
        return numbers.stream().map(x -> {
            List<Integer> p = primesOf(x);
            return p.size() == 1 ? x + " is a prime number. " : x + " = " + times(p) + ". ";
        }).collect(Collectors.joining());
    }

    /** {@code 2 × 3 = 6}, or just {@code 2} for one factor. */
    private static String multiplied(List<Integer> factors, int answer) {
        return factors.size() == 1 ? Integer.toString(answer) : times(factors) + " = " + answer;
    }

    private static String hcfByPrimes(List<Integer> numbers, int answer) {
        return primeLines(numbers) + "The primes in " + (numbers.size() == 2 ? "both" : "all three") + " give "
            + multiplied(primesOf(answer), answer) + ".";
    }

    private static String lcmByPrimes(List<Integer> numbers, int answer) {
        return primeLines(numbers) + "Each prime as many times as it appears most gives "
            + multiplied(primesOf(answer), answer) + ".";
    }

    /** Long division: the divisor is divided by the remainder until nothing is left. */
    private static String hcfByDivision(int small, int big, int answer) {
        StringBuilder out = new StringBuilder();
        int a = big;
        int b = small;
        while (a % b != 0) {
            out.append(a).append(" ÷ ").append(b).append(" = ").append(a / b).append(" remainder ").append(a % b).append(". ");
            int r = a % b;
            a = b;
            b = r;
        }
        return out + "" + a + " ÷ " + b + " = " + a / b + " with nothing left. The last number you divided by is the HCF: "
            + answer + ".";
    }

    /** Dividing both numbers by primes that fit both, then multiplying the divisors and what is left. */
    private static String lcmByDivision(int small, int big, int answer) {
        StringBuilder out = new StringBuilder();
        int a = small;
        int b = big;
        List<Integer> all = new ArrayList<>();
        for (int p : primesOf(FactorsGenerator.gcd(small, big))) {
            a /= p;
            b /= p;
            all.add(p);
            out.append("Divide both by ").append(p).append(": ").append(a).append(" and ").append(b).append(". ");
        }
        all.add(a);
        all.add(b);
        return out + "No prime divides both now. Multiply the divisors and the numbers left: " + times(all) + " = " + answer
            + ".";
    }

    // The questions.

    private static Mistakes hcfMistakes(List<Integer> numbers, int answer) {
        Mistakes m = new Mistakes(answer, 1, 999);
        List<Integer> smaller = FactorsGenerator.factorsOf(answer);
        m.add(smaller.get(smaller.size() - 2), ErrorTags.COMMON_FACTOR_NOT_HIGHEST);
        for (int x : numbers) {
            List<Integer> own = FactorsGenerator.factorsOf(x);
            m.add(own.get(own.size() - 2), ErrorTags.FACTOR_OF_ONE_ONLY);
        }
        return m.add(lcmOf(numbers), ErrorTags.HCF_LCM_MIXED);
    }

    private static Mistakes lcmMistakes(List<Integer> numbers, int answer) {
        return new Mistakes(answer, 1, 99_999).add(product(numbers), ErrorTags.PRODUCT_NOT_FIRST_COMMON)
            .add(hcfOf(numbers), ErrorTags.HCF_LCM_MIXED).add(2 * answer, ErrorTags.COMMON_MULTIPLE_NOT_LOWEST)
            .add(numbers.stream().mapToInt(Integer::intValue).sum(), ErrorTags.ADD_NOT_MULTIPLY);
    }

    private static Question hcf(String atom, int d, int count, SplittableRandom rng) {
        List<Integer> numbers = forHcf(d, count, rng);
        int answer = hcfOf(numbers);
        boolean divide = count == 2 && d >= 2 && rng.nextBoolean();
        return Question.number(atom, "What is the " + HCF + " of " + list(numbers) + "?", answer,
            hcfMistakes(numbers, answer), divide ? "Divide the bigger number by the smaller. Then divide the divisor by the "
                + "remainder, again and again, until nothing is left." : HCF_HINT,
            divide ? hcfByDivision(numbers.get(0), numbers.get(1), answer) : hcfByPrimes(numbers, answer));
    }

    private static Question lcm(String atom, int d, int count, SplittableRandom rng) {
        List<Integer> numbers = forLcm(d, count, rng);
        int answer = lcmOf(numbers);
        boolean divide = count == 2 && d >= 2 && rng.nextBoolean();
        return Question.number(atom, "What is the " + LCM + " of " + list(numbers) + "?", answer,
            lcmMistakes(numbers, answer), divide ? "Divide both numbers by a prime that fits both, as long as you can. Then "
                + "multiply all the divisors and the two numbers left." : LCM_HINT,
            divide ? lcmByDivision(numbers.get(0), numbers.get(1), answer) : lcmByPrimes(numbers, answer));
    }

    private static Question fromPrimes(String atom, boolean hcf, int d, SplittableRandom rng) {
        List<Integer> numbers;
        do {
            numbers = hcf ? forHcf(d, 2, rng) : forLcm(d, 2, rng);
        } while (numbers.stream().anyMatch(FactorsGenerator::prime));
        int answer = hcf ? hcfOf(numbers) : lcmOf(numbers);
        int a = numbers.get(0);
        int b = numbers.get(1);
        return Question.number(atom, "As products of primes, " + a + " is " + times(primesOf(a)) + " and " + b + " is "
                + times(primesOf(b)) + ". What is their " + (hcf ? HCF : LCM) + "?", answer,
            hcf ? hcfMistakes(numbers, answer) : lcmMistakes(numbers, answer),
            hcf ? "Which primes are in both products? Multiply those." : "Take each prime as many times as it appears in the "
                + "product that has the most of it, then multiply.",
            hcf ? hcfByPrimes(numbers, answer) : lcmByPrimes(numbers, answer));
    }

    private static Question divisionStep(int d, SplittableRandom rng) {
        List<Integer> numbers;
        do {
            numbers = forHcf(d, 2, rng);
        } while (numbers.get(1) % numbers.get(0) == 0);
        int small = numbers.get(0);
        int big = numbers.get(1);
        int answer = big % small;
        Mistakes m = new Mistakes(answer, 1, 999).add(big / small, ErrorTags.QUOTIENT_FOR_REMAINDER)
            .add(big - small, ErrorTags.REMAINDER_NOT_LESS);
        return Question.number("hcf-division", "To find the HCF of " + small + " and " + big + " by long division, you first "
                + "divide " + big + " by " + small + ". Which number do you divide " + small + " by next?", answer, m,
            "The next divisor is the remainder of the first division.",
            "The first remainder is the next divisor, " + answer + ". "
                + hcfByDivision(small, big, hcfOf(numbers)));
    }

    private static Question hcfStory(int d, SplittableRandom rng) {
        List<Integer> numbers = forHcf(d, 2, rng);
        int answer = hcfOf(numbers);
        String[] things = pick(rng, PAIRS);
        return Question.number("hcf-story", "There are " + numbers.get(0) + " " + things[0] + " and " + numbers.get(1) + " "
                + things[1] + ". They are packed into bags that are all the same, with nothing left over. What is the largest "
                + "number of bags?", answer, hcfMistakes(numbers, answer),
            "The number of bags must divide both numbers exactly. Find the highest common factor.",
            hcfByPrimes(numbers, answer) + " So there are " + answer + " bags, each with "
                + some(numbers.get(0) / answer, things[0]) + " and " + some(numbers.get(1) / answer, things[1]) + ".");
    }

    /** {@code 1 pencil}, {@code 3 pencils}. */
    private static String some(int n, String things) {
        return count(n, things.substring(0, things.length() - 1), things);
    }

    private static Question lcmStory(int d, SplittableRandom rng) {
        List<Integer> numbers = forLcm(d, 2, rng);
        int answer = lcmOf(numbers);
        return Question.number("lcm-story", "One bell rings every " + numbers.get(0) + " minutes and another every "
                + numbers.get(1) + " minutes. They ring together now. After how many minutes will they next ring together?",
            answer, lcmMistakes(numbers, answer), "Find the lowest common multiple of the two numbers of minutes.",
            lcmByPrimes(numbers, answer) + " So they ring together after " + answer + " minutes.");
    }
}
