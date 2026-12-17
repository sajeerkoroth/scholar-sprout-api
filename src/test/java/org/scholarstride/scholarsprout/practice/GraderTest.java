package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

/** Normalisation rules from the design doc's Item spec. */
class GraderTest {

    static PracticeItem number(String answer, Map<String, String> tags) {
        return new PracticeItem(null, "NUMBER", "M.X", 3, "?", null, null, List.of(), answer, null, false, tags, "h", "e", null);
    }

    static PracticeItem dictation(String word, boolean caseSensitive) {
        return new PracticeItem(null, "DICTATION", "E.X", 4, "?", null, word, List.of(), null, word, caseSensitive,
            Map.of("rayn", "AI_AY_SWAP"), "h", "e", null);
    }

    @Test
    void numbersIgnoreSpacesAndDigitGrouping() {
        PracticeItem lakh = number("100000", Map.of());
        for (String r : List.of("100000", " 100000 ", "1,00,000", "100,000", "100 000", "100000.0")) {
            assertThat(Grader.grade(lakh, r).correct()).as(r).isTrue();
        }
        assertThat(Grader.parseNumber("−5")).isEqualByComparingTo(new BigDecimal("-5"));
        assertThat(Grader.parseNumber("forty")).isNull();
    }

    @Test
    void knownWrongNumbersGetTheirTagAndOthersAreUnclassified() {
        PracticeItem item = number("56", Map.of("48", "NEIGHBOUR_FACT"));
        assertThat(Grader.grade(item, " 48 ")).isEqualTo(new Grader.Grade(false, "NEIGHBOUR_FACT"));
        assertThat(Grader.grade(item, "47")).isEqualTo(new Grader.Grade(false, Grader.UNCLASSIFIED));
        assertThat(Grader.grade(item, "")).isEqualTo(new Grader.Grade(false, Grader.UNCLASSIFIED));
    }

    @Test
    void textIsTrimmedCollapsedAndCaseInsensitiveUnlessTheItemSaysSo() {
        assertThat(Grader.grade(dictation("rain", false), "  RAIN ").correct()).isTrue();
        assertThat(Grader.grade(dictation("rain", false), "Rayn")).isEqualTo(new Grader.Grade(false, "AI_AY_SWAP"));
        assertThat(Grader.grade(dictation("Delhi", true), "delhi").correct()).isFalse();
        assertThat(Grader.normalise("it’s   a  “day”")).isEqualTo("it's a \"day\"");
    }

    @Test
    void mcqTakesOnlyServedOptionIds() {
        PracticeItem mcq = new PracticeItem(null, "MCQ", "M.X", 1, "?", null, null,
            List.of(new PracticeItem.Choice("0", "42", true, null), new PracticeItem.Choice("1", "48", false, "OFF_BY_ONE_GROUP")),
            null, null, false, Map.of(), "h", "e", null);
        assertThat(Grader.grade(mcq, " 0 ").correct()).isTrue();
        assertThat(Grader.grade(mcq, "1")).isEqualTo(new Grader.Grade(false, "OFF_BY_ONE_GROUP"));
        assertThatThrownBy(() -> Grader.grade(mcq, "42")).isInstanceOf(ResponseStatusException.class);
    }
}
