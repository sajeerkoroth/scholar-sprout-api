package org.scholarstride.scholarsprout.content.generator;

import static org.scholarstride.scholarsprout.content.generator.SpellingGenerator.mistakes;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Ask;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Rule;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Word;

/**
 * The five grammar skills of docs#174 (samples: {@code specs/174-english-grammar.md}). Every question is a sentence with a
 * gap; its list entry holds the sentence with the right word in braces, and mostly the wrong ones after it:
 * {@code Yesterday we {went/go/goed} to the park.} The wrong words are written by hand, because only a person can see that
 * a sentence has one right answer ("Every day she walked to school" is good English too). The content repo's
 * {@code WORD_RULES} checks the same rules before a release.
 */
final class GrammarRules {

    /** By the word list's name. */
    static final Map<String, Rule> ALL = Map.of("articles", new Articles(), "plurals", new Plurals(), "pronouns", new Pronouns(),
        "tenses", new Tenses(), "agreement", new Agreement());

    private GrammarRules() {
    }

    /** A sentence with a gap. {@code before} and {@code after} are the text around it, {@code words} what stood in it. */
    private record Gap(String before, List<String> words, String after) {

        private static final Pattern ENTRY = Pattern.compile("([^{}]*)\\{([A-Za-z' /]+)\\}([^{}]*[.?!])");

        static Gap of(String entry, int words) {
            Matcher m = ENTRY.matcher(entry);
            if (m.matches()) {
                List<String> all = List.of(m.group(2).split("/", -1));
                if (all.size() == words && Set.copyOf(all).size() == words && all.stream().noneMatch(String::isBlank)) {
                    return new Gap(m.group(1), all, m.group(3));
                }
            }
            throw new IllegalArgumentException("not a sentence with " + words + " word(s) in braces: " + entry);
        }

        String answer() {
            return words.get(0);
        }

        /** The wrong words with their tags. */
        Map<String, String> wrong(BiFunction<String, Integer, String> tag) {
            Map<String, String> m = new LinkedHashMap<>();
            for (int i = 1; i < words.size(); i++) {
                m.put(words.get(i), tag.apply(words.get(i), i));
            }
            return m;
        }
    }

    /** A skill whose question is its sentence with "___" in the gap, read aloud as "blank". */
    private abstract static class GapRule implements Rule {

        private final String id;
        private final String skill;

        GapRule(String id, String skill) {
            this.id = id;
            this.skill = skill;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String skill() {
            return skill;
        }

        @Override
        public boolean dictation() {
            return false;
        }

        abstract String stem(Word word);

        /** The right word as it stands in the sentence, where it may have a capital. */
        private static String shown(Word word) {
            Matcher m = Gap.ENTRY.matcher(word.entry());
            return m.matches() ? m.group(2).split("/")[0] : word.answer();
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            String stem = stem(word);
            return new Ask(stem, stem.replace("___", "blank"), shown(word), word.options(), word.hint(), word.explanation());
        }

        static Word word(String entry, String answer, Map<String, String> wrong, boolean easy, String hint, String explanation) {
            return new Word(entry, answer, wrong, wrong.size(), easy, hint, explanation);
        }

        static String gapped(Word word) {
            return word.entry().replaceFirst("\\{[^{}]+\\}", "___");
        }
    }

    /** a, an, the: {@code We waited for {an} hour.} */
    private static final class Articles extends GapRule {

        private static final Pattern NEXT = Pattern.compile(" ([A-Za-z]+)([^ .?!]*).*");
        private static final Pattern SILENT_H = Pattern.compile("(?i)(hour|honest).*");
        /** Written with a vowel, said with y or w. */
        private static final Pattern NOT_A_VOWEL_SOUND = Pattern.compile("(?i)(uni|use|eu).*|one");

        Articles() {
            super("article-sentences", "E.GRAM.ARTICLES");
        }

        @Override
        public Word word(String entry) {
            Gap gap = Gap.of(entry, 1);
            Matcher m = NEXT.matcher(gap.after());
            if (!m.matches()) {
                throw new IllegalArgumentException("no word after the gap: " + entry);
            }
            String next = m.group(1);
            boolean capital = Character.isUpperCase(gap.answer().charAt(0));
            String answer = gap.answer().toLowerCase(Locale.ROOT);
            if (answer.equals("the")) {
                boolean again = gap.before().endsWith(". ");
                return word(entry, answer, mistakes(answer, capital ? "A" : "a", ErrorTags.ARTICLE_THE_MISSED,
                    capital ? "An" : "an", ErrorTags.ARTICLE_THE_MISSED), false,
                    "Could it be any one, or do we know just which one it is?",
                    again ? "We know which " + next + " now, so we say the."
                        : next.equals("Ganga") ? "We say the before the name of a river."
                        : "There is only one like this, so we say the.");
            }
            boolean silent = SILENT_H.matcher(next).matches();
            boolean vowelLetter = "aeiou".indexOf(Character.toLowerCase(next.charAt(0))) >= 0;
            boolean disguised = NOT_A_VOWEL_SOUND.matcher(next).matches();
            boolean an = silent || vowelLetter && !disguised;
            if (!gap.answer().equals(an ? "an" : "a")) {
                throw new IllegalArgumentException("a or an does not fit the next sound: " + entry);
            }
            String why = silent ? "The h in " + next + " is silent, so it starts with a vowel sound. We say an."
                : disguised ? SpellingRules.cap(next) + " starts with a " + (next.equals("one") ? "w" : "y")
                    + " sound, so we say a."
                : SpellingRules.cap(next) + (an ? " starts with a vowel sound, so we say an."
                    : " does not start with a vowel sound, so we say a.");
            return word(entry, answer, Map.of(an ? "a" : "an", silent || disguised ? ErrorTags.ARTICLE_BY_LETTER
                : ErrorTags.ARTICLE_A_AN), !silent && !disguised,
                "Say the very next word aloud. Listen to its first sound, not its first letter.", why);
        }

        /** The easiest questions are a or an by the plain rule; the hardest are the, and words that sound unlike they look. */
        @Override
        public boolean suits(Word word, int difficulty) {
            return difficulty == 1 ? word.easy() : difficulty < 4 || !word.easy();
        }

        @Override
        String stem(Word word) {
            return gapped(word);
        }
    }

    /** One and many: {@code leaf=leaves/leafs/leafes}. */
    private static final class Plurals extends GapRule {

        private static final Pattern ENTRY = Pattern.compile("([a-z]+)=([a-z]+)/([a-z]+)/([a-z]+)");

        Plurals() {
            super("plural-words", "E.GRAM.PLURALS");
        }

        private static Matcher parts(String entry) {
            Matcher m = ENTRY.matcher(entry);
            if (!m.matches() || Set.copyOf(Arrays.asList(m.group(2), m.group(3), m.group(4))).size() < 3) {
                throw new IllegalArgumentException("not a one=many/mistake/mistake entry: " + entry);
            }
            return m;
        }

        @Override
        public Word word(String entry) {
            Matcher m = parts(entry);
            String one = m.group(1);
            String many = m.group(2);
            Map<String, String> wrong = mistakes(many, m.group(3), tag(one, many, m.group(3)), m.group(4),
                tag(one, many, m.group(4)));
            String name = SpellingRules.cap(one);
            String why = one.equals(many) ? name + " stays the same for one or many."
                : many.endsWith("ves") ? "The f changes to v, and it ends in es: " + many + "."
                : many.equals(one + "es") ? name + " takes es: " + many + "."
                : many.equals(one + "s") ? "We just add s: " + many + "."
                : name + " changes to " + many + ".";
            return word(entry, many, wrong, many.equals(one + "s") || wrong.containsValue(ErrorTags.PLURAL_DOUBLE),
                "Some words change inside, some change their ending, and some stay the same.", why);
        }

        private static String tag(String one, String many, String wrong) {
            return wrong.equals(many + "s") ? ErrorTags.PLURAL_DOUBLE
                : one.matches(".*fe?") ? ErrorTags.PLURAL_F_VES
                : one.endsWith("o") ? ErrorTags.PLURAL_O_ES
                : one.endsWith("y") ? (wrong.endsWith("ies") ? ErrorTags.SUFFIX_Y_CHANGED : ErrorTags.SUFFIX_S_ES)
                : ErrorTags.PLURAL_REGULAR;
        }

        @Override
        public boolean typed(Word word, int difficulty) {
            return difficulty >= 4;
        }

        @Override
        String stem(Word word) {
            return "One " + parts(word.entry()).group(1) + ", many ___";
        }
    }

    /** he, she, it, they, we and their forms after the verb: {@code Please help {him/he/her}.} */
    private static final class Pronouns extends GapRule {

        private static final List<String> DOES = List.of("i", "he", "she", "it", "we", "they");
        private static final List<String> AFTER = List.of("me", "him", "her", "it", "us", "them");
        private static final Set<String> MANY = Set.of("we", "they", "us", "them");
        private static final Map<String, String> MEANS = Map.of("she", "We use she for a girl or a woman.",
            "he", "We use he for a boy or a man.", "it", "We use it for one thing.",
            "they", "We use they for more than one person or thing.", "we", "Other people and I together are we.",
            "i", "We use I, not me, for the one the sentence is about.");

        Pronouns() {
            super("pronoun-sentences", "E.GRAM.PRONOUNS");
        }

        @Override
        public Word word(String entry) {
            Gap gap = Gap.of(entry, 3);
            String answer = gap.answer().toLowerCase(Locale.ROOT);
            if (!DOES.contains(answer) && !AFTER.contains(answer)) {
                throw new IllegalArgumentException("not a pronoun this skill asks for: " + entry);
            }
            String why = MEANS.containsKey(answer) ? MEANS.get(answer)
                : "Here " + name(DOES.get(AFTER.indexOf(answer))) + " changes to " + answer + ".";
            return word(entry, name(answer), gap.wrong((w, i) -> tag(answer, w.toLowerCase(Locale.ROOT))),
                Character.isUpperCase(gap.answer().charAt(0)) && !answer.equals("i"),
                "Who or what does the gap stand for? Then say the whole sentence and listen.", why);
        }

        private static String name(String pronoun) {
            return pronoun.equals("i") ? "I" : pronoun;
        }

        private static String tag(String answer, String wrong) {
            boolean sameForm = DOES.contains(answer) && DOES.contains(wrong) || AFTER.contains(answer) && AFTER.contains(wrong);
            return !sameForm ? ErrorTags.PRONOUN_FORM
                : MANY.contains(answer) != MANY.contains(wrong) ? ErrorTags.PRONOUN_NUMBER : ErrorTags.PRONOUN_WHO;
        }

        /** The hardest are the forms after a verb, and "My friend and I". */
        @Override
        public boolean suits(Word word, int difficulty) {
            return difficulty <= 2 ? word.easy() : difficulty == 3 || !word.easy();
        }

        @Override
        String stem(Word word) {
            return gapped(word);
        }
    }

    /** Past, every day and still to come, told by the time word the sentence opens with. */
    private static final class Tenses extends GapRule {

        private static final Pattern PAST = Pattern.compile("(Yesterday|Last [A-Za-z]+) .*");
        private static final Pattern ALWAYS = Pattern.compile("Every [A-Za-z]+ .*");
        private static final Pattern TO_COME = Pattern.compile("(Tomorrow|Next [A-Za-z]+) .*");

        Tenses() {
            super("tense-sentences", "E.GRAM.TENSES");
        }

        @Override
        public Word word(String entry) {
            Gap gap = Gap.of(entry, 3);
            String answer = gap.answer();
            String base = base(entry, gap);
            Matcher past = PAST.matcher(entry);
            Matcher toCome = TO_COME.matcher(entry);
            String why;
            if (past.matches()) {
                why = past.group(1) + " is in the past. " + SpellingRules.cap(base) + " changes to " + answer + ".";
            } else if (toCome.matches()) {
                why = toCome.group(1) + " is still to come, so we use will: " + answer + ".";
            } else {
                why = "This is about one person or thing, so " + base + " changes to " + answer + ".";
            }
            boolean regular = answer.endsWith("ed");
            return word(entry, answer, gap.wrong((w, i) -> tag(past.matches(), toCome.matches(), base, w)),
                regular || toCome.matches(), "Look at the time words at the start. Is it over, does it happen again and again, "
                    + "or is it still to come?", why);
        }

        private static String tag(boolean past, boolean toCome, String base, String wrong) {
            return wrong.endsWith("ing") && !wrong.equals(base) ? ErrorTags.TENSE_FORM
                : past && wrong.equals(base) || toCome ? ErrorTags.TENSE_TIME_WORD
                : past ? ErrorTags.TENSE_REGULAR_PAST : ErrorTags.TENSE_FORM;
        }

        /** The plain verb, shown after the sentence. */
        private static String base(String entry, Gap gap) {
            if (TO_COME.matcher(entry).matches() && gap.answer().startsWith("will ")) {
                return gap.answer().substring("will ".length());
            }
            if (PAST.matcher(entry).matches() && !gap.answer().contains(" ")
                || ALWAYS.matcher(entry).matches() && gap.answer().endsWith("s")) {
                return gap.words().get(1);
            }
            throw new IllegalArgumentException("the verb does not fit the time word: " + entry);
        }

        private static boolean past(Word word) {
            return PAST.matcher(word.entry()).matches();
        }

        /** Only the past is typed: after "Every day she" more than one form is good English. */
        @Override
        public boolean typed(Word word, int difficulty) {
            return difficulty >= 4 && past(word);
        }

        @Override
        public boolean suits(Word word, int difficulty) {
            return difficulty == 1 ? word.easy() : difficulty < 4 || past(word);
        }

        @Override
        String stem(Word word) {
            return gapped(word) + " (" + base(word.entry(), Gap.of(word.entry(), 3)) + ")";
        }
    }

    /** The verb goes with who the sentence is about: {@code The basket of eggs {is/are} heavy.} */
    private static final class Agreement extends GapRule {

        private static final Pattern WORD_BETWEEN = Pattern.compile(".* (of|in|on) .*");

        Agreement() {
            super("agreement-sentences", "E.GRAM.AGREEMENT");
        }

        @Override
        public Word word(String entry) {
            Gap gap = Gap.of(entry, 2);
            String answer = gap.answer();
            String who = gap.before().strip();
            if (who.isEmpty()) {
                throw new IllegalArgumentException("nobody before the gap: " + entry);
            }
            boolean between = WORD_BETWEEN.matcher(gap.before()).matches();
            String about = between ? who.replaceFirst(" (of|in|on) .*", "") : who;
            return word(entry, answer, gap.wrong((w, i) -> between ? ErrorTags.AGREEMENT_NEAREST_WORD
                : ErrorTags.AGREEMENT_NUMBER), who.split(" ").length <= 2,
                "Find the one or the many that the sentence tells about. The word next to the gap may mislead you.",
                "The sentence tells about \"" + about + "\". We say: " + about + " " + answer + ".");
        }

        @Override
        public boolean suits(Word word, int difficulty) {
            return difficulty == 1 ? word.easy() : difficulty < 4 || !word.easy();
        }

        @Override
        String stem(Word word) {
            return gapped(word);
        }
    }
}
