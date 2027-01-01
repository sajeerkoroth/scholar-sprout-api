package org.scholarstride.scholarsprout.practice;

import java.util.List;
import java.util.Map;
import java.util.Objects;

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
 * @param readOptions  a written question whose answers may be read aloud too (docs#184)
 * @param evidence     a question of a reading story: the sentences that prove the answer (docs#179); sent only after it
 * @param diagram      a picture drawn by code for a generated item (docs#61); null when there is none
 */
record PracticeItem(ItemRef ref, String type, String skillCode, int difficulty, String stemText,
                    PracticeApi.MediaRef media, String speak, List<Choice> choices, String numberAnswer,
                    String word, boolean caseSensitive, Map<String, String> errorTags, String hint,
                    String explanation, String atom, Diagram diagram, boolean readOptions, PracticeApi.PassageEvidence evidence) {

    PracticeItem(ItemRef ref, String type, String skillCode, int difficulty, String stemText,
                 PracticeApi.MediaRef media, String speak, List<Choice> choices, String numberAnswer,
                 String word, boolean caseSensitive, Map<String, String> errorTags, String hint,
                 String explanation, String atom, Diagram diagram) {
        this(ref, type, skillCode, difficulty, stemText, media, speak, choices, numberAnswer, word, caseSensitive,
            errorTags, hint, explanation, atom, diagram, false, null);
    }

    /** An item without a diagram. */
    PracticeItem(ItemRef ref, String type, String skillCode, int difficulty, String stemText,
                 PracticeApi.MediaRef media, String speak, List<Choice> choices, String numberAnswer,
                 String word, boolean caseSensitive, Map<String, String> errorTags, String hint,
                 String explanation, String atom) {
        this(ref, type, skillCode, difficulty, stemText, media, speak, choices, numberAnswer, word, caseSensitive,
            errorTags, hint, explanation, atom, null);
    }

    /** {@code text} is empty when the picture, {@code media}, is the whole answer (docs#184). */
    record Choice(String id, String text, boolean correct, String errorTag, PracticeApi.MediaRef media) {

        Choice(String id, String text, boolean correct, String errorTag) {
            this(id, text, correct, errorTag, null);
        }

        String words() {
            return text.isEmpty() && media != null ? media.alt() : text;
        }
    }

    /** The right answer as text, for feedback after the child has answered. */
    String correctAnswer() {
        return switch (type) {
            case "MCQ" -> choices.stream().filter(Choice::correct).map(Choice::words).findFirst().orElseThrow();
            case "NUMBER" -> numberAnswer;
            case "DICTATION", "FILL_BLANK" -> word;
            default -> throw new IllegalStateException("unsupported item type " + type);
        };
    }

    /** The picture of the right answer, for the same feedback; null when it has none. */
    PracticeApi.MediaRef correctMedia() {
        return choices.stream().filter(Choice::correct).map(Choice::media).filter(Objects::nonNull).findFirst()
            .orElse(null);
    }

    /** What the child sees: no correct flags, answers or error tags; the hint only when it opens shown. */
    PracticeApi.ServedItem served(int slot, boolean showHint) {
        return served(slot, showHint, SlotPlan.Role.PRACTICE);
    }

    /** As {@link #served(int, boolean)}, with the role the child is shown (docs#35). */
    PracticeApi.ServedItem served(int slot, boolean showHint, SlotPlan.Role role) {
        List<PracticeApi.ServedOption> options = "MCQ".equals(type)
            ? choices.stream().map(c -> new PracticeApi.ServedOption(c.id(), c.text(), c.media())).toList()
            : null;
        return new PracticeApi.ServedItem(slot, type, skillCode, difficulty, new PracticeApi.Stem(stemText, media, diagram),
            speak, options, readOptions ? true : null, null, showHint ? hint : null, role.name(), null);
    }
}
