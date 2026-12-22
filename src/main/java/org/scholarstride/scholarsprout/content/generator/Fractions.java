package org.scholarstride.scholarsprout.content.generator;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fractions as Grade 5 children see them in text (docs#60, owner's call): {@code 3/4}, and a mixed number as
 * {@code 2 1/4}. Read aloud as words: {@code 3 quarters}, {@code 2 and 1 quarter}, {@code how many twelfths} for
 * {@code ?/12}. A stem must never put a whole number and a space just before a fraction unless it means a mixed number.
 */
final class Fractions {

    /** A fraction {@code n/d} with whole numbers; never reduced, since 2/4 and 1/2 are written differently. */
    record F(int n, int d) {

        F {
            if (n < 0 || d < 1) {
                throw new IllegalArgumentException("not a fraction: " + n + "/" + d);
            }
        }

        String text() {
            return n + "/" + d;
        }

        /** Negative, zero or positive as this is less than, equal to or more than {@code o}. */
        int compareTo(F o) {
            return Long.compare((long) n * o.d, (long) o.n * d);
        }

        boolean sameValue(F o) {
            return compareTo(o) == 0;
        }
    }

    /** Names of the parts, one and many. Denominators without a name are read as "5 over 24". */
    private static final Map<Integer, String[]> NAMES = Map.ofEntries(
        Map.entry(2, new String[] {"half", "halves"}), Map.entry(3, new String[] {"third", "thirds"}),
        Map.entry(4, new String[] {"quarter", "quarters"}), Map.entry(5, new String[] {"fifth", "fifths"}),
        Map.entry(6, new String[] {"sixth", "sixths"}), Map.entry(7, new String[] {"seventh", "sevenths"}),
        Map.entry(8, new String[] {"eighth", "eighths"}), Map.entry(9, new String[] {"ninth", "ninths"}),
        Map.entry(10, new String[] {"tenth", "tenths"}), Map.entry(11, new String[] {"eleventh", "elevenths"}),
        Map.entry(12, new String[] {"twelfth", "twelfths"}), Map.entry(100, new String[] {"hundredth", "hundredths"}));

    /** An optional whole number and space (a mixed number), then a fraction; {@code ?} for a missing term. */
    private static final Pattern FRACTION =
        Pattern.compile("(?<![\\d/])(?:(\\d+) )?(\\d+|\\?)/(\\d+|\\?)(?![\\d/])");

    private Fractions() {
    }

    static String text(int n, int d) {
        return n + "/" + d;
    }

    /** {@code 2 1/4}. */
    static String mixed(int whole, int n, int d) {
        return whole + " " + n + "/" + d;
    }

    /** {@code n/d} as a mixed number, or a whole number when it divides exactly; n/d below 1 is unchanged. */
    static String asMixed(int n, int d) {
        if (n < d) {
            return text(n, d);
        }
        return n % d == 0 ? Integer.toString(n / d) : mixed(n / d, n % d, d);
    }

    /** The name of {@code d}ths: {@code quarter}, {@code quarters}; null when the denominator has no name. */
    static String name(int d, boolean many) {
        String[] names = NAMES.get(d);
        return names == null ? null : names[many ? 1 : 0];
    }

    static boolean hasFraction(String text) {
        return FRACTION.matcher(text).find();
    }

    /** Every fraction in {@code text} as words, for reading aloud. */
    static String spoken(String text) {
        Matcher m = FRACTION.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String n = m.group(2);
            String d = m.group(3);
            String words;
            if (d.equals("?")) {
                words = n + " over what";
            } else {
                int den = Integer.parseInt(d);
                String many = name(den, true);
                if (n.equals("?")) {
                    words = many == null ? "how many over " + den : "how many " + many;
                } else if (many == null) {
                    words = n + " over " + den;
                } else {
                    words = n + " " + name(den, !n.equals("1"));
                }
            }
            if (m.group(1) != null) {
                words = m.group(1) + " and " + words;
            }
            m.appendReplacement(out, Matcher.quoteReplacement(words));
        }
        m.appendTail(out);
        return out.toString();
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
