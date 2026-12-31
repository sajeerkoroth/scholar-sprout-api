package org.scholarstride.scholarsprout.practice;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry;
import org.scholarstride.scholarsprout.mastery.EloRule;
import org.scholarstride.scholarsprout.mastery.Forgetting;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Root-cause search and Power-ups (docs#37; design doc, "Weak-point engine"). One open Power-up per child, stored in
 * learner.power_up. The only place that knows these rules.
 * <ul>
 *   <li>Trigger, after a graded practice answer: under {@value #TRIGGER_PERCENT}% right over the last
 *       {@value #TRIGGER_WINDOW} counted answers on a skill, or the skill is Relearning (a Rusty skill failed its
 *       review again).</li>
 *   <li>Error tags first: a tag that names a prerequisite jumps straight to it. No released tag names one yet
 *       ({@link #TAG_PREREQUISITE} is empty), so today the search starts with the skill's weak atoms: atoms with
 *       {@value #WEAK_ATOM_ATTEMPTS}+ counted answers and mastery under {@value #WEAK_ATOM_MASTERY}. When there are
 *       any, the Power-up drills them on the skill itself.</li>
 *   <li>Otherwise it probes the skill's strong, playable prerequisites, most likely first (lowest mastery), with
 *       {@value #PROBE_ITEMS} items each ({@value #PROBE_PASS} right passes). A failure goes down to that skill's own
 *       prerequisites; the first pass stops the search. The lowest failing skill is the root cause (the skill
 *       itself when every probe passes).</li>
 *   <li>Active: practise the chain from the root back up to the skill. A step below the skill is done after
 *       {@value #STEP_ITEMS}+ answers with {@value #STEP_PERCENT}%+ right. Confirmed, and closed, when the skill's
 *       mastery reaches {@value Forgetting#MASTERED}. After {@value #RETURN_BUDGET} Power-up answers back on the
 *       skill without confirming, the next untried strong prerequisite becomes the root.</li>
 *   <li>Items: at most {@value #MIX_SHARE_PERCENT}% of a Daily Mix, normal points (3, or 1 after the hint), the
 *       first item of each step with its hint shown. The child's wording never names a grade.</li>
 * </ul>
 */
@Service
class PowerUps {

    static final int TRIGGER_WINDOW = 8;
    static final int TRIGGER_PERCENT = 60;
    static final int WEAK_ATOM_ATTEMPTS = 2;
    static final int WEAK_ATOM_MASTERY = 50;
    static final int MAX_FOCUS_ATOMS = 4;
    static final int PROBE_ITEMS = 3;
    static final int PROBE_PASS = 2;
    static final int STEP_ITEMS = 5;
    static final int STEP_PERCENT = 80;
    static final int RETURN_BUDGET = 10;
    static final int MIX_SHARE_PERCENT = 30;
    /** Shown to the child for this long after a Power-up is confirmed. */
    static final Duration SHOW_DONE_FOR = Duration.ofDays(3);
    /** Error tags that name a prerequisite skill. None of the released tags does yet (content-v0.3.0). */
    static final Map<String, String> TAG_PREREQUISITE = Map.of();

    /** A row of learner.power_up. */
    record Row(UUID id, String childSub, String skillCode, String status, String probeSkill, int probeAnswers,
               int probeCorrect, List<String> probeQueue, List<String> failedPath, String rootSkill,
               List<String> focusAtoms, List<String> chain, int step, int stepAnswers, int stepCorrect,
               List<String> tried, String childText, Instant createdAt, Instant closedAt) {

        boolean probing() {
            return "PROBING".equals(status);
        }

        boolean onLastStep() {
            return step >= chain.size() - 1;
        }
    }

    /** What the next Power-up item practises; {@code atom} null for any item of the skill. */
    record Target(String skillCode, String atom, boolean hintFirst) {
    }

    /** Matches {@code PowerUp} in the contract. */
    record View(UUID id, String status, String message, int progress) {
    }

    private static final String COLUMNS = """
        id, child_sub, skill_code, status, probe_skill, probe_answers, probe_correct, probe_queue, failed_path,
        root_skill, focus_atoms, chain, step, step_answers, step_correct, tried, child_text, created_at, closed_at
        """;

    private final JdbcClient jdbc;
    private final PracticeItems items;
    private final Mastery mastery;

    PowerUps(JdbcClient jdbc, PracticeItems items, Mastery mastery) {
        this.jdbc = jdbc;
        this.items = items;
        this.mastery = mastery;
    }

    /** The child's open Power-up, locked. */
    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Row> open(String childSub) {
        return jdbc.sql("SELECT " + COLUMNS
                + " FROM learner.power_up WHERE child_sub = ? AND status IN ('PROBING', 'ACTIVE') FOR UPDATE")
            .param(childSub).query(PowerUps::row).optional();
    }

    /** Whether the child has an open Power-up (for the Daily Mix plan). */
    boolean hasOpen(String childSub) {
        return jdbc.sql("SELECT count(*) FROM learner.power_up WHERE child_sub = ? AND status IN ('PROBING', 'ACTIVE')")
            .param(childSub).query(Long.class).single() > 0;
    }

    /** The item the next Power-up slot serves, or empty when no Power-up is open. */
    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Target> target(String childSub) {
        return open(childSub).map(p -> {
            if (p.probing()) {
                return new Target(p.probeSkill(), null, false);
            }
            String skill = p.chain().get(p.step());
            String atom = p.step() == 0 && skill.equals(p.rootSkill()) && !p.focusAtoms().isEmpty()
                ? p.focusAtoms().get(p.stepAnswers() % p.focusAtoms().size()) : null;
            return new Target(skill, atom, p.stepAnswers() == 0);
        });
    }

    /**
     * After a graded answer that was not a Power-up or placement item: confirms the open Power-up when its skill
     * has reached mastery 80, otherwise opens one when this skill triggers it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    void afterPractice(String childSub, String skillCode, String errorTag) {
        Optional<Row> open = open(childSub);
        if (open.isPresent()) {
            confirmIfMastered(open.get());
            return;
        }
        if (!items.playable(skillCode)) { // asked only in a lesson (docs#184): a Power-up could never serve it, nor close
            return;
        }
        Optional<String> trigger = trigger(childSub, skillCode);
        if (trigger.isPresent()) {
            start(childSub, skillCode, trigger.get(), errorTag);
        }
    }

    /** After a graded Power-up item: moves the probe or the chain on. */
    @Transactional(propagation = Propagation.MANDATORY)
    void afterPowerUpAnswer(String childSub, boolean right) {
        Optional<Row> open = open(childSub);
        if (open.isEmpty()) {
            return;
        }
        Row p = open.get();
        if (p.probing()) {
            probeAnswer(p, right);
            return;
        }
        if (confirmIfMastered(p)) {
            return;
        }
        int answers = p.stepAnswers() + 1;
        int correct = p.stepCorrect() + (right ? 1 : 0);
        if (!p.onLastStep()) {
            if (answers >= STEP_ITEMS && correct * 100 >= STEP_PERCENT * answers) {
                jdbc.sql("UPDATE learner.power_up SET step = step + 1, step_answers = 0, step_correct = 0 WHERE id = ?")
                    .param(p.id()).update();
            } else {
                setStep(p, answers, correct);
            }
            return;
        }
        if (answers >= RETURN_BUDGET) {
            Optional<String> next = strongPrerequisites(p.skillCode()).stream()
                .filter(s -> !p.tried().contains(s) && !s.equals(p.rootSkill())).findFirst();
            if (next.isPresent()) {
                List<String> tried = new ArrayList<>(p.tried());
                tried.add(p.rootSkill());
                activate(p.id(), p.skillCode(), next.get(), List.of(), List.of(next.get(), p.skillCode()), tried);
                return;
            }
            answers = 0;
            correct = 0;
        }
        setStep(p, answers, correct);
    }

    /** The child's open Power-up and any confirmed in the last few days, newest first, in plain wording. */
    @Transactional(readOnly = true)
    List<View> views(String childSub) {
        Instant since = mastery.now().minus(SHOW_DONE_FOR);
        return jdbc.sql("SELECT " + COLUMNS + """
                 FROM learner.power_up WHERE child_sub = ?
                  AND (status IN ('PROBING', 'ACTIVE') OR closed_at >= ?) ORDER BY created_at DESC
                """).params(childSub, Timestamp.from(since)).query(PowerUps::row).list().stream()
            .map(p -> new View(p.id(), switch (p.status()) {
                case "PROBING" -> "CHECKING";
                case "ACTIVE" -> "ACTIVE";
                default -> "DONE";
            }, p.childText(), progress(p))).toList();
    }

    // ---- rules -----------------------------------------------------------------------------------------------

    private Optional<String> trigger(String childSub, String skillCode) {
        Optional<Mastery.Rating> rating = mastery.skills(childSub).stream()
            .filter(r -> r.skillCode().equals(skillCode)).findFirst();
        if (rating.isPresent() && rating.get().state(mastery.now()) == Forgetting.State.RELEARNING) {
            return Optional.of("RELEARNING");
        }
        List<Boolean> recent = jdbc.sql("""
                SELECT correct FROM learner.attempt
                WHERE child_sub = ? AND skill_code = ? AND duration_ms >= ? AND role NOT IN ('PLACEMENT', 'POWER_UP')
                  AND NOT advanced
                ORDER BY answered_at DESC, id LIMIT ?
                """).params(childSub, skillCode, EloRule.MIN_ANSWER_MS, TRIGGER_WINDOW).query(Boolean.class).list();
        long right = recent.stream().filter(Boolean::booleanValue).count();
        return recent.size() >= TRIGGER_WINDOW && right * 100 < (long) TRIGGER_PERCENT * recent.size()
            ? Optional.of("LOW_ACCURACY") : Optional.empty();
    }

    private void start(String childSub, String skillCode, String trigger, String errorTag) {
        UUID id = UUID.randomUUID();
        String title = title(skillCode);
        jdbc.sql("""
                INSERT INTO learner.power_up (id, child_sub, skill_code, trigger, status, child_text, parent_text,
                  created_at) VALUES (?, ?, ?, ?, 'PROBING', ?, ?, ?)
                """).params(id, childSub, skillCode, trigger, "A quick Power-up check is ready for you.",
                "Finding what is behind the trouble with " + title + ".", Timestamp.from(mastery.now()))
            .update();
        String tagged = errorTag == null ? null : TAG_PREREQUISITE.get(errorTag);
        if (tagged != null && items.playable(tagged)) {
            activate(id, skillCode, tagged, List.of(), List.of(tagged, skillCode), List.of());
            return;
        }
        List<String> weak = jdbc.sql("""
                SELECT atom FROM learner.atom_mastery
                WHERE child_sub = ? AND skill_code = ? AND attempts >= ? ORDER BY rating, atom
                """).params(childSub, skillCode, WEAK_ATOM_ATTEMPTS).query(String.class).list();
        List<String> focus = new ArrayList<>();
        for (String atom : weak) {
            double rating = jdbc.sql("SELECT rating FROM learner.atom_mastery WHERE child_sub = ? AND skill_code = ? AND atom = ?")
                .params(childSub, skillCode, atom).query(Double.class).single();
            if (EloRule.display(rating) < WEAK_ATOM_MASTERY && focus.size() < MAX_FOCUS_ATOMS) {
                focus.add(atom);
            }
        }
        if (!focus.isEmpty()) {
            activate(id, skillCode, skillCode, focus, List.of(skillCode), List.of());
            return;
        }
        List<String> queue = likelyFirst(childSub, strongPrerequisites(skillCode));
        if (queue.isEmpty()) {
            activate(id, skillCode, skillCode, List.of(), List.of(skillCode), List.of());
            return;
        }
        jdbc.sql("UPDATE learner.power_up SET probe_skill = ?, probe_queue = ?::text[] WHERE id = ?")
            .params(queue.getFirst(), array(queue.subList(1, queue.size())), id).update();
    }

    private void probeAnswer(Row p, boolean right) {
        int answers = p.probeAnswers() + 1;
        int correct = p.probeCorrect() + (right ? 1 : 0);
        if (answers < PROBE_ITEMS) {
            jdbc.sql("UPDATE learner.power_up SET probe_answers = ?, probe_correct = ? WHERE id = ?")
                .params(answers, correct, p.id()).update();
            return;
        }
        List<String> failed = new ArrayList<>(p.failedPath());
        List<String> queue;
        if (correct >= PROBE_PASS) {
            // Passed: below a failure, the search stops (the lowest failing skill is the root); otherwise try the
            // next prerequisite at this level.
            queue = failed.isEmpty() ? p.probeQueue() : List.of();
        } else {
            failed.add(p.probeSkill());
            queue = likelyFirst(p.childSub(), strongPrerequisites(p.probeSkill()));
        }
        if (queue.isEmpty()) {
            String root = failed.isEmpty() ? p.skillCode() : failed.getLast();
            List<String> chain = new ArrayList<>(failed.reversed());
            chain.add(p.skillCode());
            jdbc.sql("UPDATE learner.power_up SET failed_path = ?::text[] WHERE id = ?")
                .params(array(failed), p.id()).update();
            activate(p.id(), p.skillCode(), root, List.of(), chain, p.tried());
            return;
        }
        jdbc.sql("""
                UPDATE learner.power_up SET probe_skill = ?, probe_answers = 0, probe_correct = 0, probe_queue = ?::text[],
                  failed_path = ?::text[] WHERE id = ?
                """).params(queue.getFirst(), array(queue.subList(1, queue.size())), array(failed), p.id()).update();
    }

    private void activate(UUID id, String skillCode, String root, List<String> focus, List<String> chain,
                          List<String> tried) {
        String title = title(skillCode);
        String child = childText(skillCode, title, focus);
        List<String> parentAtoms = parentAtoms(skillCode, focus);
        String parent = !focus.isEmpty()
            ? "Mixing up " + String.join(", ", parentAtoms) + " in " + title + "; a Power-up is practising them."
            : root.equals(skillCode) ? "Struggling with " + title + "; a Power-up is practising it."
            : "A gap in " + title(root) + " is behind the trouble with " + title + "; a Power-up is fixing it first.";
        jdbc.sql("""
                UPDATE learner.power_up SET status = 'ACTIVE', probe_skill = NULL, probe_answers = 0, probe_correct = 0,
                  probe_queue = '{}', root_skill = ?, focus_atoms = ?::text[], chain = ?::text[], step = 0,
                  step_answers = 0, step_correct = 0, tried = ?::text[], child_text = ?, parent_text = ?
                WHERE id = ?
                """).params(root, array(focus), array(chain), array(tried), child, parent, id).update();
    }

    /**
     * The child's Power-up line: the atoms in words a child can read (7×8, "carrying a ten") when every one of them
     * may be shown, otherwise a general line about the skill. A chapter atom's code (docs#59) is never shown.
     */
    static String childText(String skillCode, String title, List<String> focus) {
        List<Optional<String>> shown = focus.stream().map(a -> MasteryController.atomWords(skillCode, a)).toList();
        if (!focus.isEmpty() && shown.stream().allMatch(Optional::isPresent)) {
            return "Power-up: let's make " + String.join(", ", shown.stream().map(Optional::orElseThrow).toList())
                + " super strong!";
        }
        return "Power-up: a few warm-up steps to make " + title + " stronger.";
    }

    /** The atoms as the parent reads them: as practised (7x8, a word), or a chapter atom in plain words. */
    static List<String> parentAtoms(String skillCode, List<String> focus) {
        return focus.stream().map(a -> GeneratorRegistry.atomLabel(skillCode, a).orElse(a)).toList();
    }

    private boolean confirmIfMastered(Row p) {
        boolean mastered = mastery.skills(p.childSub()).stream()
            .anyMatch(r -> r.skillCode().equals(p.skillCode()) && r.display() >= Forgetting.MASTERED);
        if (!mastered) {
            return false;
        }
        jdbc.sql("""
                UPDATE learner.power_up SET status = 'CONFIRMED', closed_at = ?, child_text = ?,
                  parent_text = parent_text || ' Confirmed: back to strong.' WHERE id = ?
                """).params(Timestamp.from(mastery.now()), "Power-up complete! " + title(p.skillCode())
                + " is stronger now.", p.id()).update();
        return true;
    }

    private void setStep(Row p, int answers, int correct) {
        jdbc.sql("UPDATE learner.power_up SET step_answers = ?, step_correct = ? WHERE id = ?")
            .params(answers, correct, p.id()).update();
    }

    private static int progress(Row p) {
        if ("CONFIRMED".equals(p.status())) {
            return 100;
        }
        if (p.probing() || p.chain().isEmpty()) {
            return 0;
        }
        double inStep = Math.min(1.0, p.stepAnswers() / (double) (p.onLastStep() ? RETURN_BUDGET : STEP_ITEMS));
        return (int) Math.min(99, Math.round(100 * (p.step() + inStep) / p.chain().size()));
    }

    /** Strong prerequisites of a skill that are active and playable, by code. */
    private List<String> strongPrerequisites(String skillCode) {
        List<String> codes = jdbc.sql("""
                SELECT p.prerequisite_code FROM content.skill_prerequisite p
                JOIN content.skill s ON s.code = p.prerequisite_code AND NOT s.retired
                WHERE p.skill_code = ? AND p.strength = 'S' ORDER BY p.prerequisite_code
                """).param(skillCode).query(String.class).list();
        return items.playableAmong(codes);
    }

    /** Most likely cause first: lowest mastery (unpractised skills count as the starting rating), then code. */
    private List<String> likelyFirst(String childSub, List<String> codes) {
        Map<String, Double> rating = new HashMap<>();
        mastery.skills(childSub).forEach(r -> rating.put(r.skillCode(), r.rating()));
        return codes.stream().sorted(Comparator.comparingDouble((String c) -> rating.getOrDefault(c, EloRule.START))
            .thenComparing(Comparator.naturalOrder())).toList();
    }

    private String title(String skillCode) {
        return jdbc.sql("SELECT title FROM content.skill WHERE code = ?").param(skillCode).query(String.class)
            .optional().orElse(skillCode);
    }

    private static String array(List<String> values) {
        return "{" + String.join(",", values.stream().map(v -> "\"" + v.replace("\"", "\\\"") + "\"").toList()) + "}";
    }

    private static List<String> list(ResultSet rs, String column) throws SQLException {
        Array a = rs.getArray(column);
        return a == null ? List.of() : Arrays.asList((String[]) a.getArray());
    }

    private static Row row(ResultSet rs, int n) throws SQLException {
        Timestamp closed = rs.getTimestamp("closed_at");
        return new Row(rs.getObject("id", UUID.class), rs.getString("child_sub"), rs.getString("skill_code"),
            rs.getString("status"), rs.getString("probe_skill"), rs.getInt("probe_answers"),
            rs.getInt("probe_correct"), list(rs, "probe_queue"), list(rs, "failed_path"), rs.getString("root_skill"),
            list(rs, "focus_atoms"), list(rs, "chain"), rs.getInt("step"), rs.getInt("step_answers"),
            rs.getInt("step_correct"), list(rs, "tried"), rs.getString("child_text"),
            rs.getTimestamp("created_at").toInstant(), closed == null ? null : closed.toInstant());
    }
}
