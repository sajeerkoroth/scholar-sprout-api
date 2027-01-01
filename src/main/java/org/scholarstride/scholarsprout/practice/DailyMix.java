package org.scholarstride.scholarsprout.practice;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.exam.ExamSeasons;
import org.scholarstride.scholarsprout.mastery.Forgetting;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.points.Points;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Daily Mix (v1 docs#16, v2 docs#35): which skills a child's Mix uses, how many items complete it, which slots are
 * reviews, and the ADMIN focus skills.
 * <ul>
 *   <li>New or in progress (50%, plus enrichment's 20% until enrichment content exists; DECISIONS, M4 mastery):
 *       the child's focus skills when an ADMIN set them (those still active, in grade and playable), otherwise
 *       every active, playable skill at or below the child's grade that is not Mastered, Due, Rusty or
 *       Relearning (all of them when none is left). Sorted by code, then rotated to start at a different skill
 *       each Asia/Qatar day (docs#76), so a list longer than the Mix still gives every skill turns; they take
 *       turns.</li>
 *   <li>Subjects (docs#172): with more than one subject to ask, that share is split between them first
 *       ({@link MixShares}), and the skills of each subject take turns.</li>
 *   <li>Textbooks (docs#122): in a subject with a book, that share follows the book instead ({@link BookMix}).</li>
 *   <li>Reviews (30%, {@value #REVIEW_SHARE_PERCENT}% of the items, when any skill needs one): a Rusty (or
 *       Relearning) skill gets a refresher block first, {@value #REFRESHER_ITEMS} items in a row, the first with
 *       its hint shown (until worked examples exist); then Due skills fill the rest of the share, foundations first
 *       (most dependent skills, then code), spread through the Mix.</li>
 *   <li>Carry-over (docs#64): skills not mastered by their exam open the Mix, up to {@value #CARRY_OVER_ITEMS} items
 *       each and half the Mix in all, least recently practised first, before the reviews above.</li>
 *   <li>Power-ups (docs#37): while one is open, up to {@value PowerUps#MIX_SHARE_PERCENT}% of the items (rounded
 *       down) are Power-up slots, spread over the turn-taking slots.</li>
 *   <li>A skill session gets one hidden check: slot {@value #HIDDEN_CHECK_SLOT} serves the child's most
 *       foundational Due skill of the same subject (docs#152), shown like any other item.</li>
 *   <li>Length, counted in items: {@value #JUNIOR_ITEMS} for Grades 0–3 (Junior, about 10 minutes) and
 *       {@value #EXPLORER_ITEMS} for Grade 4 and up (Explorer, about 15–20 minutes); fewer only when the skills
 *       hold fewer items than that (static-only skills).</li>
 * </ul>
 */
@Component
class DailyMix {

    static final int JUNIOR_ITEMS = 15;
    static final int EXPLORER_ITEMS = 30;
    static final int JUNIOR_MAX_GRADE = 3;
    static final int REVIEW_SHARE_PERCENT = 30;
    static final int REFRESHER_ITEMS = 3;
    static final int HIDDEN_CHECK_SLOT = 3;
    static final int CARRY_OVER_ITEMS = 3;
    /** A Power-up slot names no skill: the open Power-up decides when the item is served. */
    static final String POWER_UP_SKILL = "*";

    /** A Mix about to start: its turn-taking skills in serving order, its length and its planned slots. */
    record Plan(List<String> skills, int itemCount, List<String> slotPlan) {
    }

    private final JdbcClient jdbc;
    private final PracticeItems items;
    private final Mastery mastery;
    private final PowerUps powerUps;
    private final ExamSeasons exams;
    private final BookMix books;
    private final MixShares shares;

    DailyMix(JdbcClient jdbc, PracticeItems items, Mastery mastery, PowerUps powerUps, ExamSeasons exams,
             BookMix books, MixShares shares) {
        this.books = books;
        this.shares = shares;
        this.exams = exams;
        this.jdbc = jdbc;
        this.items = items;
        this.mastery = mastery;
        this.powerUps = powerUps;
    }

    /** The plan for a new Mix, or empty when the child has no playable skill at all. */
    Optional<Plan> plan(String childSub, int grade) {
        List<String> inGrade = items.playableAmong(skillsUpTo(grade));
        if (inGrade.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Forgetting.State> states = states(childSub);
        inGrade.forEach(c -> states.putIfAbsent(c, Forgetting.State.NEW));
        List<String> focus = focusSkills(childSub).stream().filter(inGrade::contains).toList();
        List<String> open = inGrade.stream().filter(c -> !REVIEWED.contains(states.get(c))
            && states.get(c) != Forgetting.State.MASTERED).toList();
        // A child's textbooks decide which new skills may come (docs#122); an ADMIN's focus skills go before them.
        Map<String, BookMix.Scope> scopes = focus.isEmpty() ? books.scopes(childSub, grade) : Map.of();
        List<String> allowed = inGrade.stream().filter(c -> BookMix.allows(scopes, c)).toList();
        List<String> allowedOpen = open.stream().filter(allowed::contains).toList();
        LocalDate today = LocalDate.ofInstant(mastery.now(), Points.ZONE);
        // A subject whose book allows nothing new keeps its places with skills learned before (docs#122).
        Set<String> learnedOut = new HashSet<>(scopes.keySet());
        learnedOut.retainAll(open.stream().map(SkillCatalog::subject).collect(Collectors.toSet()));
        allowedOpen.forEach(c -> learnedOut.remove(SkillCatalog.subject(c)));
        List<String> pool = !focus.isEmpty() ? focus : allowed.stream().filter(c -> allowedOpen.contains(c)
            || learnedOut.contains(SkillCatalog.subject(c)) && states.get(c) == Forgetting.State.MASTERED).toList();
        if (pool.isEmpty()) {
            pool = allowed;
        }
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        List<String> skills = rotatedForDay(pool, today);
        List<String> carried = items.playableAmong(exams.carryOverSkills(childSub));
        List<String> rusty = foundationsFirst(inGrade.stream().filter(c -> !carried.contains(c))
            .filter(c -> states.get(c) == Forgetting.State.RUSTY || states.get(c) == Forgetting.State.RELEARNING)
            .toList());
        List<String> due = foundationsFirst(inGrade.stream().filter(c -> !carried.contains(c))
            .filter(c -> states.get(c) == Forgetting.State.DUE).toList());

        int itemCount = itemCount(grade, skills);
        List<String> plan = new ArrayList<>(Collections.nCopies(itemCount, SlotPlan.TURN));
        int reviews = rusty.isEmpty() && due.isEmpty() ? 0
            : Math.max(1, Math.round(itemCount * REVIEW_SHARE_PERCENT / 100f));
        int lead = Math.min(itemCount / 2, carried.size() * CARRY_OVER_ITEMS);
        for (int i = 0; i < lead; i++) {
            String skill = carried.get(i % carried.size());
            plan.set(i, SlotPlan.forState(states.getOrDefault(skill, Forgetting.State.NEW), skill, null,
                i / carried.size()).encode());
        }
        int pos = lead;
        for (String skill : rusty) {
            if (pos - lead + REFRESHER_ITEMS > Math.max(reviews, REFRESHER_ITEMS) || pos + REFRESHER_ITEMS > itemCount) {
                break;
            }
            for (int i = 0; i < REFRESHER_ITEMS; i++) {
                plan.set(pos++, new SlotPlan.Planned(SlotPlan.Role.REFRESHER, skill, i == 0).encode());
            }
        }
        int left = reviews - (pos - lead);
        if (left > 0 && !due.isEmpty()) {
            int room = itemCount - pos;
            for (int k = 0; k < left && k < room; k++) {
                int at = pos + (int) ((k + 0.5) * room / left);
                plan.set(Math.min(itemCount - 1, at),
                    new SlotPlan.Planned(SlotPlan.Role.REVIEW, due.get(k % due.size()), false).encode());
            }
        }
        if (powerUps.hasOpen(childSub)) {
            // Power-up items (docs#37): at most 30% of the Mix, spread over the slots still taking turns.
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < itemCount; i++) {
                if (plan.get(i).isEmpty()) {
                    free.add(i);
                }
            }
            int share = Math.min(free.size(), itemCount * PowerUps.MIX_SHARE_PERCENT / 100);
            for (int k = 0; k < share; k++) {
                int at = free.get((int) ((k + 0.5) * free.size() / share));
                plan.set(at, new SlotPlan.Planned(SlotPlan.Role.POWER_UP, POWER_UP_SKILL, false).encode());
            }
        }
        boolean moreSubjects = pool.stream().map(SkillCatalog::subject).distinct().count() > 1;
        if (!scopes.isEmpty() || focus.isEmpty() && moreSubjects) {
            Map<String, Integer> capacity = new HashMap<>();
            List<String> turns = BookMix.fill((int) plan.stream().filter(String::isEmpty).count(), pool, scopes, shares,
                today, s -> capacity.computeIfAbsent(s, c -> items.sessionCapacity(c).orElse(Integer.MAX_VALUE)));
            int next = 0;
            for (int i = 0; i < itemCount; i++) {
                if (plan.get(i).isEmpty()) {
                    plan.set(i, new SlotPlan.Planned(SlotPlan.Role.PRACTICE, turns.get(next++), false).encode());
                }
            }
        }
        boolean anyPlanned = plan.stream().anyMatch(e -> !e.isEmpty());
        return Optional.of(new Plan(skills, itemCount, anyPlanned ? List.copyOf(plan) : null));
    }

    /**
     * The hidden check for a new skill session (docs#35): slot {@value #HIDDEN_CHECK_SLOT} serves the most
     * foundational Due skill of the same subject other than the one practised, or null when none is due.
     */
    List<String> hiddenCheck(String childSub, int grade, String skillCode) {
        Optional<String> due = mostFoundationalDue(childSub, grade, List.of(skillCode));
        if (due.isEmpty()) {
            return null;
        }
        List<String> plan = new ArrayList<>(Collections.nCopies(HIDDEN_CHECK_SLOT + 1, SlotPlan.TURN));
        plan.set(HIDDEN_CHECK_SLOT, new SlotPlan.Planned(SlotPlan.Role.HIDDEN_CHECK, due.get(), false).encode());
        return List.copyOf(plan);
    }

    /**
     * The Due skill most others depend on, in the subject of the {@code asked} skills (docs#152) and leaving those out;
     * empty when none is due.
     */
    Optional<String> mostFoundationalDue(String childSub, int grade, List<String> asked) {
        Map<String, Forgetting.State> states = states(childSub);
        Set<String> subjects = asked.stream().map(SkillCatalog::subject).collect(Collectors.toSet());
        return foundationsFirst(items.playableAmong(skillsUpTo(grade)).stream()
            .filter(c -> !asked.contains(c) && subjects.contains(SkillCatalog.subject(c))
                && states.get(c) == Forgetting.State.DUE).toList()).stream().findFirst();
    }

    /**
     * The turn-taking skills starting at index (day number mod size) and wrapping round (docs#76): the same list on
     * the same Asia/Qatar day, one skill further along the next day, so every skill comes first within size days.
     */
    static List<String> rotatedForDay(List<String> skills, LocalDate day) {
        if (skills.size() < 2) {
            return skills;
        }
        int start = (int) Math.floorMod(day.toEpochDay(), (long) skills.size());
        List<String> rotated = new ArrayList<>(skills.subList(start, skills.size()));
        rotated.addAll(skills.subList(0, start));
        return List.copyOf(rotated);
    }

    private static final Set<Forgetting.State> REVIEWED = Set.of(Forgetting.State.DUE, Forgetting.State.RUSTY,
        Forgetting.State.RELEARNING);

    private Map<String, Forgetting.State> states(String childSub) {
        Instant now = mastery.now();
        Map<String, Forgetting.State> states = new HashMap<>();
        mastery.skills(childSub).forEach(r -> states.put(r.skillCode(), r.state(now)));
        return states;
    }

    /** Skills with the most dependent skills first (foundations), then by code. */
    private List<String> foundationsFirst(List<String> codes) {
        if (codes.isEmpty()) {
            return codes;
        }
        Map<String, Long> dependents = new HashMap<>();
        jdbc.sql("SELECT prerequisite_code, count(*) AS n FROM content.skill_prerequisite GROUP BY prerequisite_code")
            .query((rs, i) -> dependents.put(rs.getString(1), rs.getLong(2))).list();
        return codes.stream().sorted(Comparator.comparingLong((String c) -> -dependents.getOrDefault(c, 0L))
            .thenComparing(Comparator.naturalOrder())).toList();
    }

    static int lengthFor(int grade) {
        return grade <= JUNIOR_MAX_GRADE ? JUNIOR_ITEMS : EXPLORER_ITEMS;
    }

    private int itemCount(int grade, List<String> skills) {
        int length = lengthFor(grade);
        long capacity = 0;
        for (String skill : skills) {
            Optional<Integer> c = items.sessionCapacity(skill);
            if (c.isEmpty()) {
                return length;
            }
            capacity += c.get();
        }
        return (int) Math.min(length, capacity);
    }

    /** The child's focus skills, sorted by code; empty when none are set. */
    List<String> focusSkills(String childSub) {
        return jdbc.sql("SELECT skill_code FROM learner.focus_skill WHERE child_sub = ? ORDER BY skill_code")
            .param(childSub).query(String.class).list();
    }

    /**
     * Replaces the child's focus skills; an empty list clears them. Every code must exist, be active, be at or
     * below the child's grade and be playable, otherwise 400 naming each refused code.
     */
    @Transactional
    List<String> setFocusSkills(String childSub, List<String> codes, String adminSub) {
        Integer grade = jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ? FOR UPDATE")
            .param(childSub).query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile for this sub"));
        List<String> wanted = List.copyOf(new TreeSet<>(codes));
        List<String> refused = new ArrayList<>();
        for (String code : wanted) {
            refusal(code, grade).ifPresent(why -> refused.add(code + " (" + why + ")"));
        }
        if (!refused.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Not a focus skill for this child: " + String.join(", ", refused));
        }
        jdbc.sql("DELETE FROM learner.focus_skill WHERE child_sub = ?").param(childSub).update();
        for (String code : wanted) {
            jdbc.sql("INSERT INTO learner.focus_skill (child_sub, skill_code, set_by) VALUES (?, ?, ?)")
                .params(childSub, code, adminSub).update();
        }
        return wanted;
    }

    /** The child's focus skills for an admin; 404 when the child has no profile. */
    @Transactional(readOnly = true)
    List<String> focusSkillsForAdmin(String childSub) {
        if (jdbc.sql("SELECT count(*) FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Long.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile for this sub");
        }
        return focusSkills(childSub);
    }

    private Optional<String> refusal(String code, int grade) {
        Optional<Map<String, Object>> skill = jdbc.sql("SELECT grade, retired FROM content.skill WHERE code = ?")
            .param(code).query().listOfRows().stream().findFirst();
        if (skill.isEmpty()) {
            return Optional.of("unknown");
        }
        if (Boolean.TRUE.equals(skill.get().get("retired"))) {
            return Optional.of("retired");
        }
        if (((Number) skill.get().get("grade")).intValue() > grade) {
            return Optional.of("above the child's grade");
        }
        if (!items.playable(code)) {
            return Optional.of("not playable");
        }
        return Optional.empty();
    }

    private List<String> skillsUpTo(int grade) {
        return jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade <= ? ORDER BY code")
            .param(grade).query(String.class).list();
    }
}
