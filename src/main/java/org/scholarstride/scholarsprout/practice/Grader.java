package org.scholarstride.scholarsprout.practice;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Grades a raw response on the server (design doc, Item spec: grading and normalisation). Normalisation: trim,
 * collapse repeated spaces, unify curly and straight quotes; text is case-insensitive unless the item sets
 * {@code caseSensitive}; digit grouping in numbers is ignored (1,00,000 = 100,000 = 100000).
 * A wrong answer with no known mistake pattern is tagged {@value #UNCLASSIFIED}.
 */
final class Grader {

    /** In the content repo's schemas/error-tags.yaml. */
    static final String UNCLASSIFIED = "UNCLASSIFIED";

    record Grade(boolean correct, String errorTag) {
    }

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern GROUPING = Pattern.compile("(?<=\\d)[,\\s'_\\u00A0\\u202F](?=\\d)");
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");

    private Grader() {
    }

    static Grade grade(PracticeItem item, String response) {
        return switch (item.type()) {
            case "MCQ" -> mcq(item, response);
            case "NUMBER" -> number(item, response);
            case "DICTATION", "FILL_BLANK" -> text(item, item.word(), response);
            default -> throw new IllegalStateException("cannot grade " + item.type());
        };
    }

    static String normalise(String s) {
        String t = s.replace('‘', '\'').replace('’', '\'').replace('“', '"').replace('”', '"');
        return SPACES.matcher(t.strip()).replaceAll(" ");
    }

    private static Grade mcq(PracticeItem item, String response) {
        String id = normalise(response);
        PracticeItem.Choice choice = item.choices().stream().filter(c -> c.id().equals(id)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not one of the served options"));
        if (choice.correct()) {
            return new Grade(true, null);
        }
        return new Grade(false, choice.errorTag() != null ? choice.errorTag() : UNCLASSIFIED);
    }

    private static Grade number(PracticeItem item, String response) {
        BigDecimal given = parseNumber(response);
        BigDecimal answer = new BigDecimal(item.numberAnswer());
        if (given != null && given.compareTo(answer) == 0) {
            return new Grade(true, null);
        }
        String key = given == null ? null : given.stripTrailingZeros().toPlainString();
        String tag = key == null ? null : item.errorTags().get(key);
        return new Grade(false, tag != null ? tag : UNCLASSIFIED);
    }

    /** The number in a typed answer, or null when it is not a plain number. */
    static BigDecimal parseNumber(String response) {
        String s = normalise(response).replace('−', '-');
        s = GROUPING.matcher(s).replaceAll("");
        return NUMBER.matcher(s).matches() ? new BigDecimal(s) : null;
    }

    private static Grade text(PracticeItem item, String expected, String response) {
        String given = normalise(response);
        String want = normalise(expected);
        if (!item.caseSensitive()) {
            given = given.toLowerCase(Locale.ROOT);
            want = want.toLowerCase(Locale.ROOT);
        }
        if (given.equals(want)) {
            return new Grade(true, null);
        }
        String tag = item.errorTags().get(given);
        return new Grade(false, tag != null ? tag : UNCLASSIFIED);
    }
}
