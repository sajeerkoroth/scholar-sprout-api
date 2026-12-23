package org.scholarstride.scholarsprout.content.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** The thermometer and the protractor (chapters CORDOVA.MME5.C10 and C11). */
class MeasureDiagramsTest {

    @Test
    void altTextCountsMarksAndNeverSaysTheReading() {
        assertThat(MeasureDiagrams.thermometer(10, 40, 2, 26).alt()).isEqualTo("A thermometer in degrees Celsius, numbered "
            + "every 10 degrees from 10 to 40, with a mark every 2 degrees. The liquid ends 3 marks above 20.");
        assertThat(MeasureDiagrams.thermometer(20, 40, 1, 30).alt()).endsWith("a mark every degree. The liquid ends 10 marks above 20.");
        assertThat(MeasureDiagrams.protractor(70, false, false, false).alt()).isEqualTo("An angle on a half-circle protractor "
            + "with a mark every 10 degrees. One arm points right along the flat edge. The other arm is 7 marks round from it.");
        assertThat(MeasureDiagrams.protractor(125, true, true, true).alt()).contains("two rows of numbers")
            .contains("points left").endsWith("25 marks round from it.");
    }

    @Test
    void theLiquidAndTheArmAreDrawnAtTheReading() {
        // 26 of 10 to 40 is 16/30 up a tube of 200 from 230: 230 - 106.67 = 123.33.
        assertThat(MeasureDiagrams.thermometer(10, 40, 2, 26).svg()).contains("<rect x=\"138\" y=\"123.33\"");
        // 60 degrees from the right and from the left end mirror each other: 180 ± 55, 170 − 95.26.
        assertThat(MeasureDiagrams.protractor(60, false, false, false).svg()).contains("x2=\"235\" y2=\"74.74\" stroke=\"#2a9d8f\"");
        assertThat(MeasureDiagrams.protractor(60, true, false, false).svg()).contains("x2=\"125\" y2=\"74.74\" stroke=\"#2a9d8f\"");
    }

    @Test
    void theTwoRowsOfNumbersDoNotRunTogether() {
        Pattern text = Pattern.compile("<text x=\"([\\d.]+)\" y=\"([\\d.]+)\"[^>]*>(\\d+)</text>");
        List<MatchResult> labels = text.matcher(MeasureDiagrams.protractor(100, true, true, true).svg()).results().toList();
        assertThat(labels).hasSize(14);
        // Size 16 digits are about 9 wide and 12 high. Each pair must be clear of the other by 4 across or 2 down.
        for (int i = 0; i < labels.size(); i++) {
            for (int j = i + 1; j < labels.size(); j++) {
                MatchResult a = labels.get(i);
                MatchResult b = labels.get(j);
                double across = Math.abs(Double.parseDouble(a.group(1)) - Double.parseDouble(b.group(1)))
                    - 4.5 * (a.group(3).length() + b.group(3).length());
                double down = Math.abs(Double.parseDouble(a.group(2)) - Double.parseDouble(b.group(2))) - 12;
                assertThat(across >= 4 || down >= 2).as(a.group(3) + " and " + b.group(3)).isTrue();
            }
        }
    }

    @Test
    void readingsThatCannotBeReadAreRefused() {
        List<Runnable> bad = List.of(() -> MeasureDiagrams.thermometer(0, 50, 5, 23), () -> MeasureDiagrams.thermometer(0, 50, 1, 20),
            () -> MeasureDiagrams.thermometer(20, 40, 1, 20), () -> MeasureDiagrams.thermometer(20, 40, 1, 41),
            () -> MeasureDiagrams.thermometer(-10, 10, 1, 5), () -> MeasureDiagrams.thermometer(20, 40, 4, 24),
            () -> MeasureDiagrams.protractor(45, false, false, false), () -> MeasureDiagrams.protractor(180, false, false, true),
            () -> MeasureDiagrams.protractor(0, false, false, true));
        for (Runnable r : bad) {
            assertThatThrownBy(r::run).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
