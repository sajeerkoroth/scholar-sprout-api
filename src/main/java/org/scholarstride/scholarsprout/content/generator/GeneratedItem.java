package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;

import org.scholarstride.scholarsprout.content.diagram.Diagram;

/**
 * An item in the common envelope (design doc, Item spec), built by a generator.
 * Generated items are never stored: an attempt keeps only {@link #generator()} and rebuilds the item.
 * {@code atom} is the smallest thing the item tests, for mastery per atom (docs#32): a fact as shown ({@code 7x8};
 * {@code 8x7} is its own atom) or a word ({@code rain}). It is metadata, not part of what the child sees.
 * {@code diagram} is a picture drawn by code (docs#61), shown with the stem; null when the item has none.
 */
public record GeneratedItem(
    String type,
    String skill,
    int difficulty,
    String stem,
    String stemAudio,
    Body body,
    String hint,
    String explanation,
    GeneratorRef generator,
    String atom,
    Diagram diagram) {

    /** An item without a diagram. */
    public GeneratedItem(String type, String skill, int difficulty, String stem, String stemAudio, Body body,
                         String hint, String explanation, GeneratorRef generator, String atom) {
        this(type, skill, difficulty, stem, stemAudio, body, hint, explanation, generator, atom, null);
    }

    /** Which generator, version, seed and parameters produced this item. */
    public record GeneratorRef(String id, int version, long seed, Map<String, String> params) {
    }

    /** Type-specific body. Only the shapes the pilot generators need. */
    public sealed interface Body permits Mcq, NumberAnswer, Dictation, FillBlank {
    }

    /** MCQ: exactly one correct option; every other option carries an error tag. */
    public record Mcq(List<Option> options) implements Body {
    }

    public record Option(String text, boolean correct, String errorTag) {
    }

    /** NUMBER: typed answer; known wrong answers map to error tags. */
    public record NumberAnswer(int answer, Map<String, String> errorTags) implements Body {
    }

    /** DICTATION: hear a word, type it; known misspellings map to error tags. */
    public record Dictation(String word, String tts, Map<String, String> errorTags) implements Body {
    }

    /** FILL_BLANK: read a sentence with a gap, type the missing word; known mistakes map to error tags. */
    public record FillBlank(String word, Map<String, String> errorTags) implements Body {
    }
}
