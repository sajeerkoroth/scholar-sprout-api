package org.scholarstride.scholarsprout.content.generator;

import static java.util.Map.entry;
import static org.scholarstride.scholarsprout.content.generator.SpellingGenerator.draw;
import static org.scholarstride.scholarsprout.content.generator.SpellingGenerator.mistakes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Ask;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Rule;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Word;

/**
 * The eight spelling skills of docs#173 (samples: {@code specs/173-english-spelling.md}): for each, what an entry of its
 * word list must look like and the mistakes children make with it. The content repo's {@code WORD_RULES} checks the same
 * rules before a release.
 */
final class SpellingRules {

    /** By the word list's name. */
    static final Map<String, Rule> ALL = Map.of("ck_k", new CkK(), "y_end", new YEnd(), "soft_c", new SoftC(),
        "double", new DoubleLetters(), "suffix", new Suffix(), "homophones", new Homophones(), "silent", new Silent(),
        "prefix", new Prefix());

    /** Mistakes that are words themselves (or read like one): recognised when typed, never shown as a wrong option. */
    static final Set<String> NOT_SHOWN = Set.of("rise", "prise", "mic", "dic", "lase", "diner", "nob", "nock", "sac", "roc",
        "sic", "chic", "pic", "cloc", "bloc", "marc", "parc", "disc", "sync", "bel", "clim", "com");

    private SpellingRules() {
    }

    private static final String WHICH_SPELLING = "Which spelling is right?";
    private static final String WHICH_WORD = "Which word is spelt right?";

    /** A skill about one letter pattern: pick the spelling of the word heard, or the one word of several spelt right. */
    private abstract static class PatternRule implements Rule {

        private final String id;
        private final String skill;
        private final Pattern rule;
        private final int easyLength;

        PatternRule(String id, String skill, String rule, int easyLength) {
            this.id = id;
            this.skill = skill;
            this.rule = Pattern.compile(rule);
            this.easyLength = easyLength;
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
        public Word word(String w) {
            if (!w.matches("[a-z]+") || !rule.matcher(w).find()) {
                throw new IllegalArgumentException("not a word for " + skill + ": " + w);
            }
            Map<String, String> shown = new LinkedHashMap<>();
            Map<String, String> typed = new LinkedHashMap<>();
            wrong(w).forEach((x, tag) -> (NOT_SHOWN.contains(x) ? typed : shown).put(x, tag));
            int offered = shown.size();
            shown.putAll(typed);
            return new Word(w, w, shown, offered, w.length() <= easyLength, hint(w), explanation(w));
        }

        abstract Map<String, String> wrong(String w);

        abstract String hint(String w);

        abstract String explanation(String w);

        /** Fewest wrong spellings that make "Which spelling is right?" a fair question at difficulty 1 and 2. */
        int enough(int difficulty) {
            return 2;
        }

        boolean lineUp(Word word, int difficulty, int roll) {
            return difficulty == 3 || word.offered() < enough(difficulty);
        }

        @Override
        public List<Word> others(Word word, List<Word> all, int difficulty, int roll, SplittableRandom rng) {
            return lineUp(word, difficulty, roll) ? draw(all.stream()
                .filter(w -> w.offered() > 0 && !w.answer().equals(word.answer())).toList(), difficulty < 3 ? 2 : 3, rng)
                : List.of();
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            if (!lineUp(word, difficulty, roll)) {
                return new Ask(WHICH_SPELLING, word.answer(), word.answer(), word.options(), word.hint(),
                    word.explanation());
            }
            List<Option> wrong = new ArrayList<>();
            for (Word other : others) {
                List<Option> options = other.options();
                wrong.add(options.get(rng.nextInt(options.size())));
            }
            return new Ask(WHICH_WORD, null, word.answer(), wrong, word.hint(), word.explanation());
        }
    }

    /** ck straight after a short vowel (duck), k after any other sound (milk, book). */
    private static final class CkK extends PatternRule {

        CkK() {
            super("ck-k-words", "E.SPELL.CK_K", "^(?=[^k]*k[^k]*$)(.*((^|[^aeiou]|qu)[aeiou]ck)|.*([aeiou]{2}|[^aeiouc])k)", 4);
        }

        @Override
        Map<String, String> wrong(String w) {
            boolean ck = w.contains("ck");
            int at = w.indexOf(ck ? "ck" : "k");
            String before = w.substring(0, at);
            String after = w.substring(at + (ck ? 2 : 1));
            return ck ? mistakes(w, before + "k" + after, ErrorTags.CK_K_SWAP, before + "c" + after, ErrorTags.CK_K_SWAP,
                before + "kk" + after, ErrorTags.CK_K_SWAP)
                : mistakes(w, before + "ck" + after, ErrorTags.CK_K_SWAP, before + "c" + after, ErrorTags.CK_K_SWAP,
                before + "kk" + after, ErrorTags.CK_K_SWAP);
        }

        @Override
        String hint(String w) {
            return "We write ck straight after a short vowel sound, and k after other sounds.";
        }

        @Override
        String explanation(String w) {
            int at = w.indexOf('k');
            return cap(w) + (w.contains("ck") ? " has a short vowel just before the k sound, so we write ck."
                : "aeiou".indexOf(w.charAt(at - 1)) >= 0 ? " has two vowels together before the k sound, so we write k."
                : " has another consonant before the k sound, so we write k.");
        }
    }

    /** Final y: long i in fly, long e in happy. */
    private static final class YEnd extends PatternRule {

        /** One beat, or re- before one: the y says long i. */
        private static final Pattern LONG_I = Pattern.compile("(re)?[^aeiou]+");

        YEnd() {
            super("y-end-words", "E.SPELL.Y_END", "[^aeiouy]y$", 4);
        }

        private static boolean longI(String w) {
            return LONG_I.matcher(w).matches();
        }

        @Override
        Map<String, String> wrong(String w) {
            String stem = w.substring(0, w.length() - 1);
            return longI(w)
                ? mistakes(w, stem + "ie", ErrorTags.Y_END_SPELLING, stem + "igh", ErrorTags.Y_END_SPELLING)
                : mistakes(w, stem + "ee", ErrorTags.Y_END_SPELLING, stem + "ie", ErrorTags.Y_END_SPELLING);
        }

        @Override
        String hint(String w) {
            return "Listen to the end of the word. One letter can say long i or long e there.";
        }

        @Override
        String explanation(String w) {
            return cap(w) + " ends with a long " + (longI(w) ? "i" : "e") + " sound, and we write it with y.";
        }

        /** Difficulty 3 also asks about the sound of the y. */
        private boolean sound(int difficulty, int roll) {
            return difficulty == 3 && roll == 1;
        }

        @Override
        public List<Word> others(Word word, List<Word> all, int difficulty, int roll, SplittableRandom rng) {
            if (!sound(difficulty, roll)) {
                return super.others(word, all, difficulty, roll, rng);
            }
            List<Word> same = all.stream().filter(w -> longI(w.answer()) == longI(word.answer())
                && !w.answer().equals(word.answer())).toList();
            List<Word> different = all.stream().filter(w -> longI(w.answer()) != longI(word.answer())).toList();
            List<Word> others = new ArrayList<>(draw(same, 1, rng));
            others.addAll(draw(different, 3, rng));
            return others;
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            if (!sound(difficulty, roll)) {
                return super.ask(word, others, difficulty, roll, rng);
            }
            String answer = others.get(0).answer();
            String sound = longI(word.answer()) ? "long i" : "long e";
            return new Ask("The y in \"" + word.answer() + "\" sounds like the y in which word?", null, answer,
                others.stream().skip(1).map(w -> new Option(w.answer(), false, ErrorTags.Y_SOUND_MIXED)).toList(),
                "Say each word slowly and listen to its last sound.",
                "The y says " + sound + " in both " + word.answer() + " and " + answer + ".");
        }
    }

    /** c before e, i or y says s. */
    private static final class SoftC extends PatternRule {

        SoftC() {
            super("soft-c-words", "E.SPELL.SOFT_C", "c[eiy]", 4);
        }

        @Override
        Map<String, String> wrong(String w) {
            Matcher m = Pattern.compile("c[eiy]").matcher(w);
            m.find();
            String before = w.substring(0, m.start());
            char next = w.charAt(m.start() + 1);
            String rest = w.substring(m.start() + 2);
            String letter = next == 'e' ? (rest.isEmpty() ? "" : "i") : next == 'i' ? "e" : "i";
            return mistakes(w, before + "s" + next + rest, ErrorTags.SOFT_C_AS_S,
                before + "c" + letter + rest, ErrorTags.SOFT_C_LETTER_AFTER,
                before + "ss" + next + rest, ErrorTags.SOFT_C_AS_S);
        }

        @Override
        String hint(String w) {
            return "One letter can sound like s when e, i or y comes after it.";
        }

        @Override
        String explanation(String w) {
            Matcher m = Pattern.compile("c([eiy])").matcher(w);
            m.find();
            return "In " + w + " the s sound is written with c, because c before " + m.group(1) + " sounds like s.";
        }
    }

    /** One double consonant: rabbit, grass. */
    private static final class DoubleLetters extends PatternRule {

        private static final Pattern TWICE = Pattern.compile("([^aeiou])\\1");

        DoubleLetters() {
            super("double-letter-words", "E.SPELL.DOUBLE", "^(?!.*([^aeiou])\\1.*([^aeiou])\\2).*([^aeiou])\\3", 4);
        }

        @Override
        Map<String, String> wrong(String w) {
            return mistakes(w, TWICE.matcher(w).replaceFirst("$1"), ErrorTags.DOUBLE_MISSED);
        }

        /** There is one natural mistake, so the easiest questions have two choices. */
        @Override
        int enough(int difficulty) {
            return difficulty == 1 ? 1 : 2;
        }

        @Override
        String hint(String w) {
            return "One of its sounds is written with two of the same, side by side.";
        }

        @Override
        String explanation(String w) {
            Matcher m = TWICE.matcher(w);
            m.find();
            return cap(w) + " is written with " + m.group() + ".";
        }
    }

    /** Letters we write and do not say: knife, lamb, castle. */
    private static final class Silent extends PatternRule {

        /** Where a silent letter stands, and which letter of the match it is. */
        private static final Map<Pattern, Integer> PLACES = Map.ofEntries(entry(Pattern.compile("^kn"), 0),
            entry(Pattern.compile("^wr"), 0), entry(Pattern.compile("^gh"), 1), entry(Pattern.compile("mb$"), 1),
            entry(Pattern.compile("mn$"), 1), entry(Pattern.compile("lf$"), 0), entry(Pattern.compile("stle$"), 1),
            entry(Pattern.compile("sten$"), 1), entry(Pattern.compile("^isl"), 1), entry(Pattern.compile("^hon"), 0),
            entry(Pattern.compile("^answ"), 3), entry(Pattern.compile("^sci"), 1));

        Silent() {
            super("silent-letter-words", "E.SPELL.SILENT", "[a-z]", 5);
        }

        private static int place(String w) {
            int at = -1;
            for (Map.Entry<Pattern, Integer> e : PLACES.entrySet()) {
                Matcher m = e.getKey().matcher(w);
                if (m.find()) {
                    if (at >= 0) {
                        throw new IllegalArgumentException("two silent letters in " + w);
                    }
                    at = m.start() + e.getValue();
                }
            }
            if (at < 0) {
                throw new IllegalArgumentException("no silent letter known in " + w);
            }
            return at;
        }

        @Override
        Map<String, String> wrong(String w) {
            int at = place(w);
            return mistakes(w, w.substring(0, at) + w.substring(at + 1), ErrorTags.SILENT_DROPPED);
        }

        @Override
        String hint(String w) {
            return "Say the word slowly. Which letter do you see but not hear?";
        }

        @Override
        String explanation(String w) {
            return cap(w) + " has a silent " + w.charAt(place(w)) + ". We write it but do not say it.";
        }

        /**
         * Consonants of the word that are clearly heard, so they are wrong answers. Left out: a letter that is also the
         * silent one, letters that share a sound (th, wh, ck, ng, a double letter) and an r with no vowel after it.
         */
        private static List<String> heard(String w) {
            int at = place(w);
            String rest = w.substring(0, at) + "-" + w.substring(at + 1);
            rest = rest.replaceAll("th|wh|ck|ng|([^aeiou])\\1|r(?![aeiouy])", "-");
            return rest.chars().mapToObj(c -> String.valueOf((char) c)).distinct()
                .filter(c -> "bcdfghjklmnprstvwz".contains(c)).toList();
        }

        private static boolean letterFits(String w) {
            char silent = w.charAt(place(w));
            return w.indexOf(silent) == w.lastIndexOf(silent) && heard(w).size() >= 2;
        }

        @Override
        boolean lineUp(Word word, int difficulty, int roll) {
            return difficulty == 3 || !letterFits(word.answer());
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            String w = word.answer();
            if (lineUp(word, difficulty, roll)) {
                Ask ask = super.ask(word, others, difficulty, roll, rng);
                return new Ask(ask.stem(), ask.spoken(), ask.answer(), ask.wrong(),
                    "Every word here has a letter we do not say. Look for the word where nothing is missing.",
                    ask.explanation());
            }
            return new Ask("Which letter is silent in \"" + w + "\"?", null, String.valueOf(w.charAt(place(w))),
                heard(w).stream().map(c -> new Option(c, false, ErrorTags.SILENT_LETTER_MIXED)).toList(), word.hint(),
                word.explanation());
        }
    }

    /** Adding -ing, -ed, -s: {@code run+ing}. */
    private static final class Suffix implements Rule {

        private static final Pattern ENTRY = Pattern.compile("([a-z]{2,})\\+(ing|ed|s)");
        /** Short vowel and one consonant at the end of a one-beat word: the consonant doubles. */
        private static final Pattern DOUBLES = Pattern.compile("[^aeiou]*[aeiou][^aeiouwxy]");
        private static final Pattern VOWEL_Y = Pattern.compile(".*[aeiou]y");
        private static final Pattern HISSES = Pattern.compile(".*(s|x|z|ch|sh)");
        private static final Pattern SAYS_T = Pattern.compile(".*(p|k|f|s|x|ch|sh|pe|ke|fe|ce|se)");

        @Override
        public String id() {
            return "word-ending-words";
        }

        @Override
        public String skill() {
            return "E.SPELL.SUFFIX";
        }

        @Override
        public Word word(String entry) {
            Matcher m = ENTRY.matcher(entry);
            if (!m.matches()) {
                throw new IllegalArgumentException("not a base+ending entry: " + entry);
            }
            String b = m.group(1);
            String end = m.group(2);
            String cut = b.substring(0, b.length() - 1);
            String last = b.substring(b.length() - 1);
            boolean doubles = DOUBLES.matcher(b).matches();
            boolean e = b.endsWith("e");
            boolean y = b.endsWith("y") && !VOWEL_Y.matcher(b).matches();
            String answer;
            String why;
            Map<String, String> wrong;
            if (end.equals("s")) {
                boolean hisses = HISSES.matcher(b).matches();
                answer = y ? cut + "ies" : hisses ? b + "es" : b + "s";
                why = y ? "The y changes to i, then we add -es" : hisses ? "After s, x, ch or sh we add -es" : "We just add -s";
                wrong = y ? mistakes(answer, b + "s", ErrorTags.SUFFIX_KEPT_Y, b + "es", ErrorTags.SUFFIX_KEPT_Y)
                    : hisses ? mistakes(answer, b + "s", ErrorTags.SUFFIX_S_ES, b + "ies", ErrorTags.SUFFIX_S_ES)
                    : mistakes(answer, b + "es", ErrorTags.SUFFIX_S_ES, b + last + "s", ErrorTags.SUFFIX_EXTRA_DOUBLE);
            } else if (end.equals("ing")) {
                answer = doubles ? b + last + "ing" : e ? cut + "ing" : b + "ing";
                why = doubles ? "Short vowel and one consonant at the end, so we double the " + last
                    : e ? "We drop the e, then add -ing" : "We just add -ing";
                wrong = doubles ? mistakes(answer, b + "ing", ErrorTags.SUFFIX_NOT_DOUBLED, b + "eing", ErrorTags.SUFFIX_KEPT_E)
                    : e ? mistakes(answer, b + "ing", ErrorTags.SUFFIX_KEPT_E, twice(cut) + "ing", ErrorTags.SUFFIX_EXTRA_DOUBLE)
                    : y ? mistakes(answer, cut + "iing", ErrorTags.SUFFIX_Y_CHANGED, cut + "ing", ErrorTags.SUFFIX_Y_CHANGED)
                    : mistakes(answer, b + last + "ing", ErrorTags.SUFFIX_EXTRA_DOUBLE, b + "eing", ErrorTags.SUFFIX_KEPT_E);
            } else {
                answer = doubles ? b + last + "ed" : e ? b + "d" : y ? cut + "ied" : b + "ed";
                why = doubles ? "Short vowel and one consonant at the end, so we double the " + last
                    : e ? "It ends in e already, so we only add d" : y ? "The y changes to i, then we add -ed" : "We just add -ed";
                String heard = (e ? cut : b) + (SAYS_T.matcher(b).matches() ? "t" : "d");
                wrong = doubles ? mistakes(answer, b + "ed", ErrorTags.SUFFIX_NOT_DOUBLED, heard, ErrorTags.SUFFIX_ED_BY_SOUND)
                    : e ? mistakes(answer, b + "ed", ErrorTags.SUFFIX_KEPT_E, twice(cut) + "ed", ErrorTags.SUFFIX_EXTRA_DOUBLE,
                        heard, ErrorTags.SUFFIX_ED_BY_SOUND)
                    : y ? mistakes(answer, b + "ed", ErrorTags.SUFFIX_KEPT_Y, cut + "yied", ErrorTags.SUFFIX_KEPT_Y)
                    : VOWEL_Y.matcher(b).matches() ? mistakes(answer, cut + "ied", ErrorTags.SUFFIX_Y_CHANGED, heard,
                        ErrorTags.SUFFIX_ED_BY_SOUND)
                    : mistakes(answer, heard, ErrorTags.SUFFIX_ED_BY_SOUND, b + last + "ed", ErrorTags.SUFFIX_EXTRA_DOUBLE);
            }
            boolean plain = answer.equals(b + end);
            return new Word(entry, answer, wrong, wrong.size(), plain || end.equals("s"),
                "Does the word change first? It may need a double letter, lose its e, or change y to i.", why + ": " + answer + ".");
        }

        /** {@code hop} to {@code hopp}: only one consonant is ever doubled ({@code danc} to {@code dancc}). */
        private static String twice(String s) {
            return s + s.charAt(s.length() - 1);
        }

        /** Difficulty 3: only words whose spelling changes. */
        @Override
        public boolean suits(Word word, int difficulty) {
            return difficulty == 1 ? word.easy() : difficulty != 3 || !word.answer().equals(word.entry().replace("+", ""));
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            String[] parts = word.entry().split("\\+");
            String stem = parts[1].equals("s") ? "More than one " + parts[0] + ":"
                : "Add -" + parts[1] + " to \"" + parts[0] + "\".";
            return new Ask(stem, null, word.answer(), word.options(), word.hint(), word.explanation());
        }
    }

    /** there, their, they're; to, too, two: a sentence with the answer in braces. */
    private static final class Homophones implements Rule {

        private static final Pattern ENTRY = Pattern.compile("([^{}]*)\\{([^{}]+)\\}([^{}]*[.?!])");
        private static final List<List<String>> GROUPS = List.of(List.of("there", "their", "they're"),
            List.of("to", "too", "two"));
        private static final Map<String, String> MEANS = Map.of(
            "there", "There is for a place, or to say that something is",
            "their", "Their means it belongs to them",
            "they're", "They're is short for they are",
            "to", "To is for where something goes, or before a doing word",
            "too", "Too means also, or more than is good",
            "two", "Two is the number 2");

        @Override
        public String id() {
            return "homophone-sentences";
        }

        @Override
        public String skill() {
            return "E.SPELL.HOMOPHONES";
        }

        @Override
        public boolean dictation() {
            return false;
        }

        private static Matcher parts(String entry) {
            Matcher m = ENTRY.matcher(entry);
            if (!m.matches()) {
                throw new IllegalArgumentException("not a sentence with one word in braces: " + entry);
            }
            return m;
        }

        private static List<String> group(String answer) {
            return GROUPS.stream().filter(g -> g.contains(answer)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("not one of " + GROUPS + ": " + answer));
        }

        @Override
        public Word word(String entry) {
            String answer = parts(entry).group(2).toLowerCase(Locale.ROOT);
            List<String> group = group(answer);
            Map<String, String> wrong = new LinkedHashMap<>();
            group.stream().filter(w -> !w.equals(answer)).forEach(w -> wrong.put(w, ErrorTags.HOMOPHONE_MIXED));
            return new Word(entry, answer, wrong, wrong.size(), true, group.contains("to")
                ? "Is it a number, does it mean also or more than is good, or is it neither of these?"
                : "Is it a place, something that belongs to them, or two words joined together?", MEANS.get(answer) + ".");
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            Matcher m = parts(word.entry());
            boolean capital = Character.isUpperCase(m.group(2).charAt(0));
            boolean whole = difficulty >= 3 && roll == 1;
            List<Option> wrong = word.wrong().keySet().stream()
                .map(w -> new Option(whole ? m.group(1) + like(w, capital) + m.group(3) : like(w, capital), false,
                    ErrorTags.HOMOPHONE_MIXED)).toList();
            return whole
                ? new Ask("Which sentence is right?", null, m.group(1) + m.group(2) + m.group(3), wrong, word.hint(),
                    word.explanation())
                : new Ask(m.group(1) + "___" + m.group(3), m.group(1) + "blank" + m.group(3), m.group(2), wrong, word.hint(),
                    word.explanation());
        }

        private static String like(String w, boolean capital) {
            return capital ? cap(w) : w;
        }
    }

    /** un-, re-, dis-, pre-: {@code un+happy=not happy}. */
    private static final class Prefix implements Rule {

        private static final Pattern ENTRY = Pattern.compile("(un|re|dis|pre)\\+([a-z]{2,})=([a-z ]{5,})");
        private static final List<String> PREFIXES = List.of("un", "re", "dis", "pre");
        private static final Map<String, String> MEANS = Map.of("un", "not, or the opposite", "re", "again",
            "dis", "not, or the opposite", "pre", "before");

        @Override
        public String id() {
            return "prefix-words";
        }

        @Override
        public String skill() {
            return "E.SPELL.PREFIX";
        }

        @Override
        public Word word(String entry) {
            Matcher m = ENTRY.matcher(entry);
            if (!m.matches()) {
                throw new IllegalArgumentException("not a prefix+base=meaning entry: " + entry);
            }
            Map<String, String> wrong = new LinkedHashMap<>();
            PREFIXES.stream().filter(p -> !p.equals(m.group(1)))
                .forEach(p -> wrong.put(p + m.group(2), ErrorTags.PREFIX_MIXED));
            String answer = m.group(1) + m.group(2);
            return new Word(entry, answer, wrong, wrong.size(), m.group(2).length() <= 5,
                "Look at the start of each word: un- and dis- can mean not, re- means again, pre- means before.",
                cap(m.group(1)) + "- means " + MEANS.get(m.group(1)) + ", so " + answer + " means " + m.group(3) + ".");
        }

        @Override
        public Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng) {
            String meaning = word.entry().substring(word.entry().indexOf('=') + 1);
            return new Ask("Which word means \"" + meaning + "\"?", null, word.answer(), word.options(), word.hint(),
                word.explanation());
        }
    }

    private static String cap(String w) {
        return Character.toUpperCase(w.charAt(0)) + w.substring(1);
    }
}
