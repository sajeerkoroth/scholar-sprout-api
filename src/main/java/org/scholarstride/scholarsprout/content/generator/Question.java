package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagram;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.GeneratorRef;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * One question a {@link ChapterGenerator} made, before the difficulty picks its format.
 * <ul>
 *   <li>A number question (answer is a whole number): MCQ with 3 options at difficulty 1, MCQ with 4 at 2,
 *       typed NUMBER from 3. Options of 1,000 and up show digit grouping (45,678, docs#60); a typed answer may
 *       be grouped or not.</li>
 *   <li>A choice question (answer is words, a list or one of the numbers shown): always MCQ, 3 options at
 *       difficulty 1 and up to 4 from 2. When the question itself names the choices ({@link #offerAll}), every
 *       one of them is an option at every difficulty.</li>
 * </ul>
 * {@code audio} is the stem as read aloud when {@link #spoken} would not read it right; null otherwise.
 */
record Question(String atom, String stem, String hint, String explanation, Diagram diagram,
                int answer, Map<Integer, String> mistakes, int specific,
                String choice, Map<String, String> wrong, boolean offerAll, String audio) {

    static Question number(String atom, String stem, int answer, Mistakes mistakes, String hint, String explanation) {
        return new Question(atom, stem, hint, explanation, null, answer, mistakes.all(), mistakes.specificCount(),
            null, Map.of(), false, null);
    }

    /** @param wrong wrong options with their error tags, in the order they should be preferred */
    static Question choice(String atom, String stem, String answer, Map<String, String> wrong, String hint,
                           String explanation) {
        Map<String, String> copy = new LinkedHashMap<>(wrong);
        copy.remove(answer);
        return new Question(atom, stem, hint, explanation, null, 0, Map.of(), 0, answer, copy, false, null);
    }

    Question withDiagram(Diagram picture) {
        return new Question(atom, stem, hint, explanation, picture, answer, mistakes, specific, choice, wrong, offerAll,
            audio);
    }

    /** For a stem that names its choices ("Which is even: 87; 23; 16 or 43?"): offers them all, never only three. */
    Question offeringAll() {
        return new Question(atom, stem, hint, explanation, diagram, answer, mistakes, specific, choice, wrong, true, audio);
    }

    /** For a stem with a sum on both sides of the equals sign (7 × 6 = ? + 17): the words to read aloud. */
    Question readAs(String words) {
        return new Question(atom, stem, hint, explanation, diagram, answer, mistakes, specific, choice, wrong, offerAll,
            words);
    }

    GeneratedItem toItem(ItemGenerator gen, GenRequest req, SplittableRandom rng) {
        int d = req.difficulty();
        GeneratedItem.Body body;
        String type;
        if (choice != null) {
            List<String> pool = new ArrayList<>(wrong.keySet());
            MulFacts69Generator.shuffle(pool, rng);
            int count = offerAll ? 1 + pool.size() : Math.min(d == 1 ? 3 : 4, 1 + pool.size());
            if (count < 3) {
                throw new IllegalStateException(gen.id() + ": " + atom + " has fewer than 2 wrong options");
            }
            List<Option> options = new ArrayList<>();
            options.add(new Option(choice, true, null));
            for (String w : pool.subList(0, count - 1)) {
                options.add(new Option(w, false, wrong.get(w)));
            }
            MulFacts69Generator.shuffle(options, rng);
            body = new Mcq(List.copyOf(options));
            type = "MCQ";
        } else if (d <= 2) {
            List<Integer> keys = new ArrayList<>(mistakes.keySet());
            List<Integer> own = new ArrayList<>(keys.subList(0, specific));
            List<Integer> fillers = new ArrayList<>(keys.subList(specific, keys.size()));
            MulFacts69Generator.shuffle(own, rng);
            MulFacts69Generator.shuffle(fillers, rng);
            own.addAll(fillers);
            int count = d == 1 ? 3 : 4;
            if (own.size() < count - 1) {
                throw new IllegalStateException(gen.id() + ": " + atom + " has too few wrong answers for " + stem);
            }
            List<Option> options = new ArrayList<>();
            options.add(new Option(Diagrams.grouped(answer), true, null));
            for (int w : own.subList(0, count - 1)) {
                options.add(new Option(Diagrams.grouped(w), false, mistakes.get(w)));
            }
            MulFacts69Generator.shuffle(options, rng);
            body = new Mcq(List.copyOf(options));
            type = "MCQ";
        } else {
            Map<String, String> tags = new LinkedHashMap<>();
            mistakes.forEach((w, tag) -> tags.put(Integer.toString(w), tag));
            body = new NumberAnswer(answer, Map.copyOf(tags));
            type = "NUMBER";
        }
        return new GeneratedItem(type, req.skill(), d, stem, "tts:" + (audio == null ? spoken(stem) : audio), body, hint, explanation,
            new GeneratorRef(gen.id(), gen.version(), req.seed(), req.params()), atom, diagram);
    }

    /**
     * The stem as it is read aloud: signs as words, ₹12.50 as rupees and paise, a ₹10 note as "10 rupee note", and
     * fractions as words (3/4 as "3 quarters", docs#60).
     */
    static String spoken(String stem) {
        boolean fractions = Fractions.hasFraction(stem);
        String text = fractions ? Fractions.spoken(stem) : stem;
        text = text.replace(" + ", " plus ").replace(" − ", " minus ").replace(" × ", " times ").replace(" = ?", " equals what?")
            .replaceAll("₹(\\d+(?:,\\d+)*)(?= (?:note|coin)s?\\b)", "$1 rupee")
            .replaceAll("₹1\\.0?(\\d+)", "1 rupee $1 paise").replaceAll("₹1(?![,.]?\\d)", "1 rupee")
            .replaceAll("₹(\\d+(?:,\\d+)*)\\.0?(\\d+)", "$1 rupees $2 paise").replaceAll("₹(\\d+(?:,\\d+)*)", "$1 rupees")
            .replaceAll("(\\d)%", "$1 percent")
            .replace(" °C", " degrees Celsius").replace("°C", " degrees Celsius").replace("°", " degrees");
        return fractions ? text.replace(" = ", " equals ").replace(" > ", " is more than ").replace(" < ", " is less than ")
            : text;
    }
}
