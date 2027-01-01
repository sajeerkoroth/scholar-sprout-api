package org.scholarstride.scholarsprout.practice;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.scholarstride.scholarsprout.mastery.Forgetting.State;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mastery.Mastery.Rating;
import org.scholarstride.scholarsprout.reward.Rewards;
import org.scholarstride.scholarsprout.reward.Rewards.Earned;
import org.springframework.stereotype.Component;

/**
 * The questions of a Proof Round (docs#160): new ones on the skills, and where they name one the facts, that earned points
 * in the week, drawn at random so they cannot be prepared for, and up to two on mastered skills the week did not touch.
 */
@Component
class ProofPlan {

    static final int OLDER = 2;

    /** Empty when the content has no questions left on the week's skills. */
    record Plan(List<String> skills, List<String> slotPlan) {
    }

    private final PracticeItems items;
    private final Mastery mastery;

    ProofPlan(PracticeItems items, Mastery mastery) {
        this.items = items;
        this.mastery = mastery;
    }

    Plan plan(String childSub, int grade, List<Earned> earned) {
        return plan(childSub, grade, earned, ThreadLocalRandom.current());
    }

    Plan plan(String childSub, int grade, List<Earned> earned, Random random) {
        Map<String, List<String>> atoms = new LinkedHashMap<>();
        Set<String> playable = Set.copyOf(items.playableAmong(earned.stream().map(Earned::skillCode).distinct().toList()));
        earned.stream().filter(e -> playable.contains(e.skillCode())).forEach(e -> {
            List<String> ofSkill = atoms.computeIfAbsent(e.skillCode(), k -> new ArrayList<>());
            if (e.atom() != null && SlotPlan.storable(e.atom())) {
                ofSkill.add(e.atom());
            }
        });
        List<String> week = new ArrayList<>(atoms.keySet());
        Collections.shuffle(week, random);
        atoms.values().forEach(a -> Collections.shuffle(a, random));

        Instant now = mastery.now();
        List<String> older = new ArrayList<>(items.playableAmong(mastery.skills(childSub).stream()
            .filter(r -> r.state(now) == State.MASTERED || r.state(now) == State.DUE).map(Rating::skillCode)
            .filter(s -> !atoms.containsKey(s)).toList()));
        Collections.shuffle(older, random);
        older = older.subList(0, Math.min(OLDER, older.size()));

        // Written questions run out, so a skill gets no more slots than it has; the older skills never fill the gap.
        int wanted = Rewards.proofQuestions(grade);
        Map<String, Integer> left = new LinkedHashMap<>();
        week.forEach(s -> left.put(s, items.sessionCapacity(s).orElse(wanted)));
        int ofWeek = Math.min(wanted - older.size(), left.values().stream().mapToInt(Integer::intValue).sum());
        if (ofWeek == 0) {
            return new Plan(List.of(), List.of());
        }
        List<SlotPlan.Planned> planned = new ArrayList<>();
        for (int round = 0; planned.size() < ofWeek; round++) {
            for (String skill : week) {
                if (planned.size() < ofWeek && left.merge(skill, -1, Integer::sum) >= 0) {
                    List<String> facts = atoms.get(skill);
                    String fact = facts.isEmpty() ? null : facts.get(round % facts.size());
                    planned.add(new SlotPlan.Planned(SlotPlan.Role.PRACTICE, skill, fact, false));
                }
            }
        }
        older.forEach(s -> planned.add(new SlotPlan.Planned(SlotPlan.Role.PRACTICE, s, false)));
        Set<String> skills = new LinkedHashSet<>(week);
        skills.addAll(older);
        Collections.shuffle(planned, random);
        return new Plan(List.copyOf(skills), planned.stream().map(SlotPlan.Planned::encode).toList());
    }
}
