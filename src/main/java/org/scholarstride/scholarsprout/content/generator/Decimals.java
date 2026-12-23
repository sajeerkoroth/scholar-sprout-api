package org.scholarstride.scholarsprout.content.generator;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Decimals with up to two places, kept as whole hundredths (or paise) so no sum is ever rounded. A decimal answer is
 * always offered as options: the child's keypad has no decimal point.
 */
final class Decimals {

    private Decimals() {
    }

    /** The shortest way to write {@code hundredths}: 240 as 2.4, 235 as 2.35, 200 as 2. */
    static String text(int hundredths) {
        return hundredths % 100 == 0 ? Integer.toString(hundredths / 100)
            : hundredths % 10 == 0 ? hundredths / 100 + "." + hundredths / 10 % 10 : places2(hundredths);
    }

    /** With two places: 240 as 2.40. */
    static String places2(int hundredths) {
        return hundredths / 100 + "." + hundredths / 10 % 10 + hundredths % 10;
    }

    /** Paise as rupees with two places: ₹1,250.05. */
    static String rupees(int paise) {
        return "₹" + ChapterGenerator.n(paise / 100) + "." + paise / 10 % 10 + paise % 10;
    }

    /** The value of a number as written, whatever its unit, ₹ sign, commas or closing zeros. */
    static BigDecimal value(String text) {
        return new BigDecimal(text.replaceAll("[^\\d.]", ""));
    }

    /** Adds a wrong option unless it has the value of the answer or of an option already there (0.5 and 0.50). */
    static void wrong(Map<String, String> wrong, String answer, String option, String tag) {
        BigDecimal v = value(option);
        if (v.signum() > 0 && v.compareTo(value(answer)) != 0
            && wrong.keySet().stream().noneMatch(o -> value(o).compareTo(v) == 0)) {
            wrong.put(option, tag);
        }
    }
}
