package org.scholarstride.scholarsprout.content.generator;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Base for the Exam Prep chapter-skill generators (docs#59). Each skill has named atoms (one kind of question, such
 * as {@code carry-ten}); the difficulty picks an atom and its number range unless the request names one with
 * {@code atom=...} (Power-ups, docs#37). The limits come from the chapter intent cards in content
 * {@code chapters/maths/}, which state them in words, so each generator writes them out as code and the self-test
 * checks them. When several chapters of one grade map a skill with different limits, {@code chapters=...} keeps an
 * item inside the scope of the chapters named (docs#102, {@link #chapterAtoms}). A change in output for the same
 * request needs a new {@link #version()}.
 */
abstract class ChapterGenerator implements ItemGenerator {

    /** Tries at an atom that suits the difficulty before any atom of the chosen chapters will do. */
    private static final int ATOM_TRIES = 200;

    private final String id;
    private final Map<String, List<String>> atoms;
    private final Map<String, String> labels;

    /**
     * @param labels every atom in plain words for children and parents (Power-up messages say "let's make
     *               carrying a ten super strong!"), never the atom code itself
     */
    protected ChapterGenerator(String id, Map<String, List<String>> atomsBySkill, Map<String, String> labels) {
        this.id = id;
        this.atoms = Map.copyOf(atomsBySkill);
        this.labels = Map.copyOf(labels);
        for (List<String> list : atomsBySkill.values()) {
            for (String atom : list) {
                if (!labels.containsKey(atom)) {
                    throw new IllegalStateException(id + ": atom " + atom + " has no label");
                }
            }
        }
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public Set<String> skills() {
        return atoms.keySet();
    }

    /** The atom in plain words, such as {@code carrying a ten}; null for an atom this generator does not make. */
    public String label(String atom) {
        return labels.get(atom);
    }

    /** The atoms this generator makes for {@code skill}. */
    public List<String> atoms(String skill) {
        List<String> list = atoms.get(skill);
        if (list == null) {
            throw new IllegalArgumentException(id + " does not serve " + skill);
        }
        return list;
    }

    /**
     * The grades whose chapter limits this generator has for {@code skill}, lowest first, when there are two or more
     * (docs#60: {@code M.ADDSUB.MISSING} has Grade 2 and Grade 5 limits). Empty, the default, means one set of
     * limits and no {@code grade} param. A request without {@code grade} gets the lowest grade's limits, so items
     * served before a skill had two grades rebuild unchanged.
     */
    public List<Integer> grades(String skill) {
        return List.of();
    }

    /** The atoms this generator makes for {@code skill} with {@code grade}'s limits; by default the same for all. */
    public List<String> atoms(String skill, int grade) {
        return atoms(skill);
    }

    @Override
    public boolean usesGrade(String skill) {
        return grades(skill).size() > 1;
    }

    /** The highest of the skill's grades not above the child's, else the lowest; stored only when not the lowest. */
    @Override
    public Map<String, String> paramsFor(String skill, int childGrade) {
        List<Integer> grades = grades(skill);
        if (grades.size() < 2) {
            return Map.of();
        }
        int band = grades.get(0);
        for (int g : grades) {
            if (g <= childGrade) {
                band = g;
            }
        }
        return band == grades.get(0) ? Map.of() : Map.of("grade", Integer.toString(band));
    }

    /**
     * The atoms each chapter's scope covers, by chapter code, for a skill that several chapters of one grade map
     * (docs#102). Empty, the default, means the skill has no limits per chapter. A chapter that covers only part of an
     * atom (some units, stories or numbers) names the atom here, and {@code question} looks at the
     * {@link ChapterLimits}.
     */
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of();
    }

    /** The atoms of {@code chapters} together, or null when there are no limits for them. */
    private Set<String> atomsOf(String skill, Collection<String> chapters) {
        Map<String, List<String>> decided = chapterAtoms(skill);
        if (chapters.isEmpty() || !decided.keySet().containsAll(chapters)) {
            return null;
        }
        Set<String> atoms = new HashSet<>();
        chapters.forEach(c -> atoms.addAll(decided.get(c)));
        return atoms;
    }

    @Override
    public boolean inScope(String skill, String atom, Collection<String> chapters) {
        Set<String> scope = atomsOf(skill, chapters);
        return scope == null || scope.contains(atom);
    }

    /**
     * Stores the chapters, even when they are all the skill has: without them an item may go past every card. A child
     * who moved up a grade may keep a chapter of the earlier one; its atoms then come with that grade's limits, not
     * the child's.
     */
    @Override
    public Map<String, String> paramsFor(String skill, int childGrade, Collection<String> chapters) {
        Map<String, String> params = new HashMap<>(paramsFor(skill, childGrade));
        Set<String> scope = atomsOf(skill, chapters);
        if (scope == null) {
            return Map.copyOf(params);
        }
        if (usesGrade(skill) && atoms(skill, bandOf(skill, params)).stream().noneMatch(scope::contains)) {
            params.remove("grade");
            for (int grade : grades(skill)) {
                if (atoms(skill, grade).stream().anyMatch(scope::contains)) {
                    params.putAll(paramsFor(skill, grade));
                    break;
                }
            }
        }
        params.put(CHAPTERS, String.join(",", new TreeSet<>(chapters)));
        return Map.copyOf(params);
    }

    private int bandOf(String skill, Map<String, String> params) {
        return gradeOf(new GenRequest(0, skill, 1, params));
    }

    /** The grade whose limits a request gets: its {@code grade} param, else the lowest; 0 for a one-grade skill. */
    final int gradeOf(GenRequest req) {
        List<Integer> grades = grades(req.skill());
        if (grades.isEmpty()) {
            return 0;
        }
        String given = req.params().get("grade");
        if (given == null) {
            return grades.get(0);
        }
        int grade;
        try {
            grade = Integer.parseInt(given);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("grade " + given + " is not a number");
        }
        if (!grades.contains(grade)) {
            throw new IllegalArgumentException(req.skill() + " has no grade " + grade + " limits, only " + grades);
        }
        return grade;
    }

    @Override
    public final GeneratedItem generate(GenRequest req) {
        int grade = gradeOf(req);
        ChapterLimits limits = limitsOf(req);
        List<String> known = atoms(req.skill(), grade);
        if (!limits.none()) {
            Set<String> scope = atomsOf(req.skill(), limits.chapters());
            known = known.stream().filter(scope::contains).toList();
            if (known.isEmpty()) {
                throw new IllegalArgumentException(req.skill() + " has nothing for " + limits.chapters());
            }
        }
        SplittableRandom rng = new SplittableRandom(req.seed());
        String atom = req.params().get("atom");
        if (atom == null) {
            atom = pickAtom(req.skill(), grade, req.difficulty(), rng);
            if (!limits.none()) {
                for (int i = 1; i < ATOM_TRIES && !known.contains(atom); i++) {
                    atom = pickAtom(req.skill(), grade, req.difficulty(), rng);
                }
                if (!known.contains(atom)) { // the chapters have no atom that opens at this difficulty
                    atom = pick(rng, known);
                }
            }
        } else if (!known.contains(atom)) {
            throw new IllegalArgumentException("atom " + atom + " is not one of " + req.skill() + "'s " + known);
        }
        return question(req.skill(), grade, atom, req.difficulty(), limits, rng).toItem(this, req, rng);
    }

    private ChapterLimits limitsOf(GenRequest req) {
        String given = req.params().get(CHAPTERS);
        if (given == null) {
            return ChapterLimits.NONE;
        }
        Set<String> chapters = Set.copyOf(List.of(given.split(",")));
        if (!chapterAtoms(req.skill()).keySet().containsAll(chapters)) {
            throw new IllegalArgumentException(req.skill() + " has no limits for all of the chapters " + given);
        }
        return new ChapterLimits(chapters);
    }

    /** The atom a request with no {@code atom} param gets at this difficulty. */
    protected abstract String pickAtom(String skill, int difficulty, SplittableRandom rng);

    protected abstract Question question(String skill, String atom, int difficulty, SplittableRandom rng);

    /** As {@link #pickAtom(String, int, SplittableRandom)} with a grade's limits; generators with grades override. */
    protected String pickAtom(String skill, int grade, int difficulty, SplittableRandom rng) {
        return pickAtom(skill, difficulty, rng);
    }

    /** As {@link #question(String, String, int, SplittableRandom)} with a grade's limits. */
    protected Question question(String skill, int grade, String atom, int difficulty, SplittableRandom rng) {
        return question(skill, atom, difficulty, rng);
    }

    /**
     * As {@link #question(String, int, String, int, SplittableRandom)} inside chapter limits; generators override it
     * for atoms that a chapter covers only in part.
     */
    protected Question question(String skill, int grade, String atom, int difficulty, ChapterLimits limits,
                                SplittableRandom rng) {
        return question(skill, grade, atom, difficulty, rng);
    }

    // Helpers shared by the generators.

    /** A whole number from {@code from} to {@code to}, both included. */
    static int between(SplittableRandom rng, int from, int to) {
        return from + rng.nextInt(to - from + 1);
    }

    static <T> T pick(SplittableRandom rng, List<T> list) {
        return list.get(rng.nextInt(list.size()));
    }

    /** A whole number as children see it in Grade 5: 45,678 (Indian grouping; below 1,000 unchanged). */
    static String n(int number) {
        return Diagrams.grouped(number);
    }

    /** {@code 1 ten}, {@code 3 tens}. */
    static String count(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }
}
