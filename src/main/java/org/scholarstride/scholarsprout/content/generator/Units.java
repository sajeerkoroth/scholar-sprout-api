package org.scholarstride.scholarsprout.content.generator;

import java.util.List;

/**
 * Units of length, weight and capacity for the Grade 5 measurement chapters (NCERT.MM5.C05, C08, docs#60), and how
 * amounts in them are written: {@code 6 m 34 cm}, {@code 5 kg 50 g}, {@code 3 tonnes}.
 */
final class Units {

    /** A big unit and the small unit it is made of: {@code factor} small units make one big unit. */
    record Pair(String atom, String big, String small, int factor, Kind kind) {

        /** An amount of {@code total} small units in both units, such as {@code 6 m 34 cm}, {@code 6 m} or {@code 34 cm}. */
        String mixed(int total) {
            return Units.mixed(total / factor, big, total % factor, small);
        }
    }

    enum Kind { LENGTH, WEIGHT, CAPACITY }

    static final Pair MM_CM = new Pair("mm-cm", "cm", "mm", 10, Kind.LENGTH);
    static final Pair CM_M = new Pair("cm-m", "m", "cm", 100, Kind.LENGTH);
    static final Pair M_KM = new Pair("m-km", "km", "m", 1000, Kind.LENGTH);
    static final Pair KG_G = new Pair("kg-g", "kg", "g", 1000, Kind.WEIGHT);
    static final Pair G_MG = new Pair("g-mg", "g", "mg", 1000, Kind.WEIGHT);
    static final Pair L_ML = new Pair("l-ml", "l", "ml", 1000, Kind.CAPACITY);

    /** The pairs that are written mixed in the chapters (quintals and tonnes are only converted, never mixed). */
    static final List<Pair> MIXED = List.of(MM_CM, CM_M, M_KM, KG_G, G_MG, L_ML);

    /** The other numbers of small units a child might wrongly put in a big unit. */
    static List<Integer> wrongFactors(int factor) {
        return List.of(10, 100, 1000).stream().filter(f -> f != factor).toList();
    }

    /** {@code 6 m 34 cm}; a zero part is left out ({@code 6 m}, {@code 34 cm}). */
    static String mixed(int big, String bigUnit, int small, String smallUnit) {
        if (big == 0) {
            return ChapterGenerator.n(small) + " " + smallUnit;
        }
        return small == 0 ? ChapterGenerator.n(big) + " " + bigUnit
            : ChapterGenerator.n(big) + " " + bigUnit + " " + ChapterGenerator.n(small) + " " + smallUnit;
    }

    /** {@code 1 tonne}, {@code 3 tonnes}, {@code 4 quintals}; other units have no plural. */
    static String amount(int n, String unit) {
        boolean word = unit.equals("tonne") || unit.equals("quintal");
        return ChapterGenerator.n(n) + " " + unit + (word && n != 1 ? "s" : "");
    }

    /** A unit's name in words, plural: {@code grams} for {@code g}. */
    static String name(String unit) {
        return switch (unit) {
            case "mm" -> "millimetres";
            case "cm" -> "centimetres";
            case "m" -> "metres";
            case "km" -> "kilometres";
            case "mg" -> "milligrams";
            case "g" -> "grams";
            case "kg" -> "kilograms";
            case "ml" -> "millilitres";
            case "l" -> "litres";
            default -> throw new IllegalArgumentException("no name for unit " + unit);
        };
    }

    private Units() {
    }
}
