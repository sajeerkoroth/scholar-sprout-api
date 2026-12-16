package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.practice.SkillLevels.State;

/** The practise rule (docs#14) on scripted answer sequences: R = right, W = wrong. */
class SkillLevelsTest {

    /** The level after each answer, starting from a new skill. */
    static List<Integer> path(String answers) {
        return path(State.NEW, answers);
    }

    static List<Integer> path(State start, String answers) {
        List<Integer> levels = new ArrayList<>();
        State s = start;
        for (char c : answers.toCharArray()) {
            s = s.after(c == 'R');
            levels.add(s.level());
        }
        return levels;
    }

    static State run(String answers) {
        State s = State.NEW;
        for (char c : answers.toCharArray()) {
            s = s.after(c == 'R');
        }
        return s;
    }

    @Test
    void aNewSkillStartsAtLevelOne() {
        assertThat(State.NEW.level()).isEqualTo(1);
        assertThat(State.NEW.hintNext()).isFalse();
    }

    @Test
    void twoRightInARowMoveUpOne() {
        assertThat(path("RRRRRR")).containsExactly(1, 2, 2, 3, 3, 4);
    }

    @Test
    void levelFiveIsTheTop() {
        assertThat(path("RRRRRRRRRRRR")).containsExactly(1, 2, 2, 3, 3, 4, 4, 5, 5, 5, 5, 5);
        assertThat(run("RRRRRRRRRRRR")).isEqualTo(new State(5, 0, 0, false));
    }

    @Test
    void oneWrongHolds() {
        assertThat(path("RRRRW")).containsExactly(1, 2, 2, 3, 3);
        assertThat(run("RRRRW")).isEqualTo(new State(3, 0, 1, false));
    }

    @Test
    void aWrongBreaksTheRightStreak() {
        // R W R: never two right in a row, so no move.
        assertThat(path("RWRWRW")).containsExactly(1, 1, 1, 1, 1, 1);
    }

    @Test
    void aRightBreaksTheWrongStreak() {
        assertThat(path("RRRRWRWR")).containsExactly(1, 2, 2, 3, 3, 3, 3, 3);
        assertThat(run("RRRRWRWR").hintNext()).isFalse();
    }

    @Test
    void twoWrongInARowMoveDownOneAndShowTheHintNext() {
        assertThat(path("RRRRWW")).containsExactly(1, 2, 2, 3, 3, 2);
        assertThat(run("RRRRWW")).isEqualTo(new State(2, 0, 0, true));
    }

    @Test
    void theHintIsForTheNextItemOnly() {
        assertThat(run("RRRRWWR").hintNext()).isFalse();
        assertThat(run("RRRRWWW").hintNext()).isFalse(); // one wrong after the move holds
        assertThat(run("RRRRWWWW")).isEqualTo(new State(1, 0, 0, true));
    }

    @Test
    void levelOneIsTheBottomButTheHintStillShows() {
        assertThat(path("WWWWWW")).containsExactly(1, 1, 1, 1, 1, 1);
        assertThat(run("WW")).isEqualTo(new State(1, 0, 0, true));
    }

    @Test
    void fromTheTopAllTheWayDown() {
        State top = new State(5, 0, 0, false);
        assertThat(path(top, "WWWWWWWWWW")).containsExactly(5, 4, 4, 3, 3, 2, 2, 1, 1, 1);
    }

    @Test
    void aMixedSession() {
        assertThat(path("RRWRRWWRRRR")).containsExactly(1, 2, 2, 2, 3, 3, 2, 2, 3, 3, 4);
    }
}
