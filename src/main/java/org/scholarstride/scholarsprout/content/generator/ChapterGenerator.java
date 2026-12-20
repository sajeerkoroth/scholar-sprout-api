package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Base for the Exam Prep chapter-skill generators (docs#59). Each skill has named atoms (one kind of question, such
 * as {@code carry-ten}); the difficulty picks an atom and its number range unless the request names one with
 * {@code atom=...} (Power-ups, docs#37). The limits come from the chapter intent cards in content
 * {@code chapters/maths/}, which state them in words, so each generator writes them out as code and the self-test
 * checks them. A change in output for the same request needs a new {@link #version()}.
 */
abstract class ChapterGenerator implements ItemGenerator {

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

    @Override
    public final GeneratedItem generate(GenRequest req) {
        List<String> known = atoms(req.skill());
        SplittableRandom rng = new SplittableRandom(req.seed());
        String atom = req.params().get("atom");
        if (atom == null) {
            atom = pickAtom(req.skill(), req.difficulty(), rng);
        } else if (!known.contains(atom)) {
            throw new IllegalArgumentException("atom " + atom + " is not one of " + req.skill() + "'s " + known);
        }
        return question(req.skill(), atom, req.difficulty(), rng).toItem(this, req, rng);
    }

    /** The atom a request with no {@code atom} param gets at this difficulty. */
    protected abstract String pickAtom(String skill, int difficulty, SplittableRandom rng);

    protected abstract Question question(String skill, String atom, int difficulty, SplittableRandom rng);

    // Helpers shared by the generators.

    /** A whole number from {@code from} to {@code to}, both included. */
    static int between(SplittableRandom rng, int from, int to) {
        return from + rng.nextInt(to - from + 1);
    }

    static <T> T pick(SplittableRandom rng, List<T> list) {
        return list.get(rng.nextInt(list.size()));
    }

    /** {@code 1 ten}, {@code 3 tens}. */
    static String count(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }
}
