package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/**
 * How atoms reach children and parents (docs#59 review): facts as shown with a times sign, chapter-skill atoms in
 * plain words, and never a chapter atom's code or an English answer word on the child's screen.
 */
class AtomWordsTest {

    @Test
    void factsKeepTheirFormWithATimesSign() {
        assertThat(MasteryController.atomWords("M.MUL.FACTS.6-9", "7x8")).contains("7×8");
        assertThat(PowerUps.childText("M.MUL.FACTS.6-9", "Tables 6 to 9", List.of("7x8", "8x7")))
            .isEqualTo("Power-up: let's make 7×8, 8×7 super strong!");
    }

    @Test
    void chapterAtomsAreShownInPlainWords() {
        assertThat(MasteryController.atomWords("M.ADD.2D.CARRY", "carry-2d+1d")).contains("carrying a ten");
        String child = PowerUps.childText("M.ADD.2D.CARRY", "Adding with carrying", List.of("carry-2d+2d"));
        assertThat(child).isEqualTo("Power-up: let's make carrying a ten when adding 2-digit numbers super strong!")
            .doesNotContain("carry-2d");
        assertThat(PowerUps.parentAtoms("M.NUM.SKIP", List.of("skip-5", "count-back")))
            .containsExactly("counting in 5s", "counting back");
    }

    @Test
    void englishWordsAndUnknownAtomsFallBackToTheSkill() {
        assertThat(MasteryController.atomWords("E.SPELL.AI_AY", "rain")).isEmpty();
        assertThat(PowerUps.childText("E.SPELL.AI_AY", "ai and ay", List.of("rain")))
            .isEqualTo("Power-up: a few warm-up steps to make ai and ay stronger.");
        assertThat(MasteryController.atomWords("M.ADD.2D.CARRY", "not-an-atom")).isEqualTo(Optional.empty());
        assertThat(PowerUps.childText("M.ADD.2D.CARRY", "Adding with carrying", List.of("carry-2d+1d", "not-an-atom")))
            .isEqualTo("Power-up: a few warm-up steps to make Adding with carrying stronger.");
        assertThat(PowerUps.parentAtoms("E.SPELL.AI_AY", List.of("rain"))).containsExactly("rain");
    }
}
