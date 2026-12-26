package org.scholarstride.scholarsprout.practice;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.exam.ExamProgress.Standing;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mastery.Mastery.Rating;
import org.springframework.stereotype.Component;

/**
 * Plans practice on one textbook chapter (docs#120): {@value #ITEMS} items on its weakest skills, each getting enough
 * for one review ({@link ExamQuest#ITEMS_PER_SKILL}) in turn. As in a skill session, one slot is a hidden check when a
 * skill of the same subject that the practice does not already ask is Due (docs#152).
 */
@Component
class BookPractice {

    static final int ITEMS = 10;

    /** Practice about to start: the chapter's playable skills, weakest first, and one planned slot per item. */
    record Plan(List<String> skills, int itemCount, List<String> slotPlan) {
    }

    private final PracticeItems items;
    private final Mastery mastery;
    private final DailyMix mix;

    BookPractice(PracticeItems items, Mastery mastery, DailyMix mix) {
        this.items = items;
        this.mastery = mastery;
        this.mix = mix;
    }

    /** The plan for a chapter teaching {@code chapterSkills}, or empty when none of them has questions. */
    Optional<Plan> plan(String childSub, int grade, List<String> chapterSkills) {
        Instant now = mastery.now();
        Map<String, Rating> ratings = mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
            .collect(Collectors.toMap(Rating::skillCode, r -> r));
        List<String> skills = items.playableAmong(chapterSkills).stream()
            .sorted(Comparator.comparingInt((String c) -> percent(ratings.get(c), now))).toList();
        if (skills.isEmpty()) {
            return Optional.empty();
        }
        int count = items.capped(ITEMS, new LinkedHashSet<>(skills));
        List<String> asked = skills.subList(0, Math.min(skills.size(), Math.ceilDiv(count, ExamQuest.ITEMS_PER_SKILL)));
        List<String> slots = new ArrayList<>(ExamQuest.encode(ExamQuest.cycle(asked.stream()
            .map(c -> new ExamQuest.Target(c, null)).toList(), count), ratings, now));
        if (count > DailyMix.HIDDEN_CHECK_SLOT) {
            mix.mostFoundationalDue(childSub, grade, asked).ifPresent(due -> slots.set(DailyMix.HIDDEN_CHECK_SLOT,
                new SlotPlan.Planned(SlotPlan.Role.HIDDEN_CHECK, due, false).encode()));
        }
        return Optional.of(new Plan(skills, count, List.copyOf(slots)));
    }

    /** As the child's chapter progress counts it, so "weakest" matches the stars they see. */
    private static int percent(Rating r, Instant now) {
        return r == null ? 0 : new Standing(r.state(now), r.display()).percent();
    }
}
