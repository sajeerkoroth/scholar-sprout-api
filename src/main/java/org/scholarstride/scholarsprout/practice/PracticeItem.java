package org.scholarstride.scholarsprout.practice;

import java.util.List;
import java.util.Map;

import org.scholarstride.scholarsprout.content.diagram.Diagram;

/**
 * An item with its answers, for grading on the server. Never serialised to a client: {@link #served(int, boolean)} gives
 * the answer-free view.
 *
 * @param choices      MCQ only, in display order; the option id is its index in the released or generated list
 * @param numberAnswer NUMBER only
 * @param word         DICTATION only
 * @param errorTags    NUMBER and DICTATION: known wrong answers (normalised) and their error tags
 * @param atom         the fact or word the item tests (docs#32); stored on the attempt, never sent to the child.
 *                     Null only for a static item released without one
 * @param diagram      a picture drawn by code for a generated item (docs#61); null when there is none
 */
record PracticeItem(ItemRef ref, String type, String skillCode, int difficulty, String stemText,
                    PracticeApi.MediaRef media, String speak, List<Choice> choices, String numberAnswer,
                    String word, boolean caseSensitive, Map<String, String> errorTags, String hint,
                    String explanation, String atom, Diagram diagram) {

    /** An item without a diagram. */
    PracticeItem(ItemRef ref, String type, String skillCode, int difficulty, String stemText,
                 PracticeApi.MediaRef media, String speak, List<Choice> choices, String numberAnswer,
                 String word, boolean caseSensitive, Map<String, String> errorTags, String hint,
                 String explanation, String atom) {
        this(ref, type, skillCode, difficulty, stemText, media, speak, choices, numberAnswer, word, caseSensitive,
            errorTags, hint, explanation, atom, null);
    }

    record Choice(String id, String text, boolean correct, String errorTag) {
    }

    /** The right answer as text, for feedback after the child has answered. */
    String correctAnswer() {
        return switch (type) {
            case "MCQ" -> choices.stream().filter(Choice::correct).map(Choice::text).findFirst().orElseThrow();
            case "NUMBER" -> numberAnswer;
            case "DICTATION" -> word;
            default -> throw new IllegalStateException("unsupported item type " + type);
        };
    }

    /** What the child sees: no correct flags, answers or error tags; the hint only when it opens shown. */
    PracticeApi.ServedItem served(int slot, boolean showHint) {
        return served(slot, showHint, SlotPlan.Role.PRACTICE);
    }

    /** As {@link #served(int, boolean)}, with the role the child is shown (docs#35). */
    PracticeApi.ServedItem served(int slot, boolean showHint, SlotPlan.Role role) {
        List<PracticeApi.ServedOption> options = "MCQ".equals(type)
            ? choices.stream().map(c -> new PracticeApi.ServedOption(c.id(), c.text())).toList()
            : null;
        return new PracticeApi.ServedItem(slot, type, skillCode, difficulty, new PracticeApi.Stem(stemText, media, diagram),
            speak, options, null, showHint ? hint : null, role.name());
    }
}
