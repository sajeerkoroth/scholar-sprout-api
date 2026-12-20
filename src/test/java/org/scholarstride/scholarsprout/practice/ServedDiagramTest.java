package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.diagram.Diagram;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A generated item's diagram reaches the child with the stem (docs#61); its answers still do not. */
class ServedDiagramTest {

    static final JsonMapper JSON = JsonMapper.builder().build();

    static PracticeItem mcq(Diagram diagram) {
        return new PracticeItem(null, "MCQ", "M.X", 2, "What part is shaded?", null, null,
            List.of(new PracticeItem.Choice("0", "1/4", true, null),
                new PracticeItem.Choice("1", "1/3", false, "SOME_TAG")),
            null, null, false, Map.of(), "Count the parts.", "4 equal parts, 1 shaded.", "1/4", diagram);
    }

    @Test
    void theDiagramIsServedWithTheStem() {
        Diagram strip = Diagrams.fractionStrip(4, 1);
        JsonNode served = JSON.valueToTree(mcq(strip).served(0, false));
        assertThat(served.path("stem").path("diagram").path("svg").asString()).isEqualTo(strip.svg());
        assertThat(served.path("stem").path("diagram").path("alt").asString()).isEqualTo(strip.alt());
        assertThat(served.path("stem").has("media")).isFalse();
        String text = served.toString();
        assertThat(text).doesNotContain("correct").doesNotContain("SOME_TAG").doesNotContain("errorTag")
            .doesNotContain("4 equal parts, 1 shaded");
    }

    @Test
    void anItemWithoutADiagramHasNoDiagramField() {
        JsonNode served = JSON.valueToTree(mcq(null).served(0, false));
        assertThat(served.path("stem").has("diagram")).isFalse();
        assertThat(served.path("stem").path("text").asString()).isEqualTo("What part is shaded?");
    }
}
