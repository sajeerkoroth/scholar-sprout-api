package org.scholarstride.scholarsprout.content.generator;

import java.util.List;

/**
 * Number names to 99,999 as Maths Mela 5 writes them (docs#60): "forty-five thousand seventy-eight", with no "and"
 * and no lakhs (chapter NCERT.MM5.C01 stops at ten thousands); {@link #lakhs} goes further for other books.
 */
final class NumberWords {

    private static final List<String> ONES = List.of("zero", "one", "two", "three", "four", "five", "six", "seven",
        "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
        "eighteen", "nineteen");
    private static final List<String> TENS = List.of("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy",
        "eighty", "ninety");

    private NumberWords() {
    }

    static String of(int n) {
        if (n < 0 || n > 99_999) {
            throw new IllegalArgumentException("number names go from 0 to 99,999, not " + n);
        }
        if (n == 0) {
            return "zero";
        }
        StringBuilder out = new StringBuilder();
        if (n >= 1000) {
            out.append(below100(n / 1000)).append(" thousand");
        }
        int rest = n % 1000;
        if (rest >= 100) {
            out.append(out.isEmpty() ? "" : " ").append(ONES.get(rest / 100)).append(" hundred");
        }
        if (rest % 100 > 0) {
            out.append(out.isEmpty() ? "" : " ").append(below100(rest % 100));
        }
        return out.toString();
    }

    /** As {@link #of}, with lakhs, to 99,99,999: "four lakh fifty-two thousand six" (chapter CORDOVA.MME5.C01). */
    static String lakhs(int n) {
        if (n < 100_000) {
            return of(n);
        }
        if (n > 9_999_999) {
            throw new IllegalArgumentException("number names go up to 99,99,999, not " + n);
        }
        return below100(n / 100_000) + " lakh" + (n % 100_000 == 0 ? "" : " " + of(n % 100_000));
    }

    private static String below100(int n) {
        if (n < 20) {
            return ONES.get(n);
        }
        return TENS.get(n / 10) + (n % 10 == 0 ? "" : "-" + ONES.get(n % 10));
    }
}
