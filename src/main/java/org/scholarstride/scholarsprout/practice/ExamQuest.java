package org.scholarstride.scholarsprout.practice;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.exam.ExamPace;
import org.scholarstride.scholarsprout.exam.ExamSeasons.QuestSubject;
import org.scholarstride.scholarsprout.mastery.Forgetting;
import org.scholarstride.scholarsprout.mastery.Forgetting.State;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mastery.Mastery.Rating;
import org.scholarstride.scholarsprout.points.Points;
import org.springframework.stereotype.Component;

/**
 * Plans the day's exam quest (docs#64): which skills and facts fill its slots, and how many items it has. Only skills
 * of the chosen chapters are planned, and only facts inside those chapters' scope (docs#102), so nothing else can be
 * served.
 * <ul>
 *   <li>Phases per exam, by days left: LEARNING; REVISION in the last {@value ExamPace#REVISION_PERCENT}% of the days since the
 *       subject joined the season (or as soon as every skill is mastered); EXAM_EVE the day before; WARM_UP on the day. An exam
 *       today, else an exam tomorrow, takes the whole quest; otherwise subjects share it by work left ÷ days left.</li>
 *   <li>Learning: every day starts enough new skills, in chapter order, to have started them all before revision; the
 *       other places go to started skills, the most forgotten first.</li>
 *   <li>Revision: the skills with the lowest expected recall on the exam date first; skills never started come last.
 *       Practice raises that recall, so the next day moves on to other skills.</li>
 *   <li>Exam eve: the weakest facts (atoms), then the weakest skills. Warm-up: {@value #WARM_UP_ITEMS} items of the
 *       strongest skills.</li>
 *   <li>Length: {@value #JUNIOR_MINUTES} minutes for Junior grades, {@value #EXPLORER_MINUTES} for the rest, divided by
 *       the child's median answer time plus {@value #BETWEEN_ITEMS_MS} ms for the feedback.</li>
 * </ul>
 */
@Component
class ExamQuest {

    /** Matches {@code QuestPhase} in the contract. */
    enum Phase { LEARNING, REVISION, EXAM_EVE, WARM_UP }

    static final int WARM_UP_ITEMS = 5;
    static final int JUNIOR_MINUTES = 20;
    static final int EXPLORER_MINUTES = 30;
    /** Reading the feedback and moving on, which the server-timed answer does not include. */
    static final long BETWEEN_ITEMS_MS = 10_000;
    /** Answer times before the child has any; with the feedback they match the Daily Mix's 40 and 35 s an item. */
    static final long JUNIOR_ANSWER_MS = 30_000;
    static final long EXPLORER_ANSWER_MS = 25_000;
    static final int MIN_ITEMS = 10;
    static final int JUNIOR_MAX_ITEMS = 40;
    static final int EXPLORER_MAX_ITEMS = 60;
    /** Items a skill gets in a quest when there is a choice: enough for one review. */
    static final int ITEMS_PER_SKILL = Forgetting.SKILL_REVIEW_ITEMS;
    /** A subject with everything mastered still gets this much of a skill's work, so it is kept fresh. */
    private static final double MIN_WORK = 0.5;

    /** A quest about to start. {@code slotPlan} has one entry per item. */
    record Plan(Phase phase, List<String> skills, int itemCount, List<String> slotPlan) {
    }

    /** What one slot practises; {@code atom} is null for any item of the skill. */
    private record Target(String skill, String atom) {
    }

    private final PracticeItems items;
    private final Mastery mastery;

    ExamQuest(PracticeItems items, Mastery mastery) {
        this.items = items;
        this.mastery = mastery;
    }

    /**
     * The quest for today, or empty when the coming exams have no playable skill.
     *
     * @param length the most items it may have, or null to work it out from the child's answer times
     */
    Optional<Plan> plan(String childSub, int grade, List<QuestSubject> coming, Integer length) {
        List<QuestSubject> subjects = coming.stream().filter(s -> !s.skills().isEmpty()).toList();
        if (subjects.isEmpty()) {
            return Optional.empty();
        }
        Instant now = mastery.now();
        LocalDate today = LocalDate.ofInstant(now, Points.ZONE);
        long nearest = subjects.stream().mapToLong(s -> daysLeft(s, today)).min().orElseThrow();
        if (nearest <= 1) {
            subjects = subjects.stream().filter(s -> daysLeft(s, today) == nearest).toList();
        }
        Map<String, Rating> ratings = mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
            .collect(Collectors.toMap(Rating::skillCode, r -> r));
        Set<String> all = subjects.stream().flatMap(s -> s.skills().stream())
            .collect(Collectors.toCollection(LinkedHashSet::new));
        int count = length != null ? length : nearest == 0 ? capped(WARM_UP_ITEMS, all)
            : capped(itemCount(grade, mastery.medianAnswerMs(childSub, all)), all);

        List<Target> targets;
        Phase phase;
        if (nearest == 0) {
            phase = Phase.WARM_UP;
            targets = cycle(strongest(all, ratings).stream().map(s -> new Target(s, null)).toList(), count);
        } else if (nearest == 1) {
            phase = Phase.EXAM_EVE;
            targets = cycle(weakest(childSub, all, chapters(subjects), ratings, places(count)), count);
        } else {
            QuestSubject first = subjects.stream().min(Comparator.comparing(QuestSubject::examDate)).orElseThrow();
            phase = phase(first, today, ratings, now);
            int[] shares = shares(count, subjects.stream().mapToDouble(s -> work(s, ratings, now)
                / daysLeft(s, today)).toArray());
            targets = new ArrayList<>();
            for (int i = 0; i < shares.length; i++) {
                QuestSubject s = subjects.get(i);
                List<String> skills = phase(s, today, ratings, now) == Phase.LEARNING
                    ? learning(s, today, ratings, now, shares[i]) : revision(s, ratings, shares[i]);
                targets.addAll(cycle(skills.stream().map(c -> new Target(c, null)).toList(), shares[i]));
            }
        }
        // Only the planned skills are served, so they alone decide how many items there can be.
        Set<String> planned = targets.stream().map(Target::skill).collect(Collectors.toCollection(LinkedHashSet::new));
        int fits = capped(count, planned);
        return Optional.of(new Plan(phase, List.copyOf(planned), fits,
            encode(targets.subList(0, fits), ratings, now)));
    }

    // ---- phases -------------------------------------------------------------------------------------------

    private static long daysLeft(QuestSubject s, LocalDate today) {
        return ChronoUnit.DAYS.between(today, s.examDate());
    }

    private static long revisionDays(QuestSubject s) {
        return ExamPace.revisionDays(ChronoUnit.DAYS.between(s.from(), s.examDate()));
    }

    private static Phase phase(QuestSubject s, LocalDate today, Map<String, Rating> ratings, Instant now) {
        boolean allMastered = s.skills().stream().allMatch(c -> state(ratings.get(c), now) == State.MASTERED);
        return allMastered || daysLeft(s, today) <= revisionDays(s) ? Phase.REVISION : Phase.LEARNING;
    }

    /** Skills left to master, each counted by how far it still has to go. */
    private static double work(QuestSubject s, Map<String, Rating> ratings, Instant now) {
        return Math.max(MIN_WORK, s.skills().stream().map(ratings::get).mapToDouble(r -> switch (state(r, now)) {
            case NEW -> 1;
            case MASTERED, DUE -> 0;
            case LEARNING, RUSTY, RELEARNING -> 1 - Math.min(99, r.display()) / 100.0;
        }).sum());
    }

    /** {@code count} split by weight: at least one each while there are enough, the rest by largest remainder. */
    static int[] shares(int count, double[] weights) {
        int[] shares = new int[weights.length];
        double total = 0;
        for (double w : weights) {
            total += w;
        }
        int spare = Math.max(0, count - weights.length);
        double[] remainder = new double[weights.length];
        int given = 0;
        for (int i = 0; i < weights.length; i++) {
            double exact = spare * weights[i] / total;
            shares[i] = (int) exact + (i < count ? 1 : 0);
            remainder[i] = exact - (int) exact;
            given += shares[i];
        }
        for (; given < count; given++) {
            int most = 0;
            for (int i = 1; i < weights.length; i++) {
                if (remainder[i] > remainder[most]) {
                    most = i;
                }
            }
            shares[most]++;
            remainder[most] = -1;
        }
        return shares;
    }

    // ---- skills of the day --------------------------------------------------------------------------------

    /** How many skills (or facts) {@code count} items practise when there is a choice. */
    private static int places(int count) {
        return Math.ceilDiv(count, ITEMS_PER_SKILL);
    }

    private static List<String> learning(QuestSubject s, LocalDate today, Map<String, Rating> ratings, Instant now,
                                         int count) {
        List<String> fresh = s.skills().stream().filter(c -> !ratings.containsKey(c)).toList();
        List<String> started = s.skills().stream()
            .filter(c -> ratings.containsKey(c) && state(ratings.get(c), now) != State.MASTERED)
            .sorted(Comparator.comparingDouble((String c) -> ratings.get(c).memory().recall(now))
                .thenComparing(Comparator.naturalOrder())).toList();
        int learningDays = (int) Math.max(1, daysLeft(s, today) - revisionDays(s));
        int quota = Math.ceilDiv(fresh.size(), learningDays);
        // Even when many new skills must start, started ones keep a few places.
        int places = Math.min(count, Math.max(places(count), quota + Math.min(started.size(), count / 6)));
        int startedPlaces = Math.min(started.size(), Math.max(places - quota, 0));
        int freshPlaces = Math.min(fresh.size(), places - startedPlaces);
        List<String> skills = new ArrayList<>(started.subList(0, startedPlaces));
        skills.addAll(fresh.subList(0, freshPlaces));
        return skills;
    }

    private static List<String> revision(QuestSubject s, Map<String, Rating> ratings, int count) {
        Instant exam = s.examDate().atStartOfDay(Points.ZONE).toInstant();
        List<String> order = s.skills().stream().sorted(Comparator
            .comparingDouble((String c) -> ratings.containsKey(c) ? ratings.get(c).memory().recall(exam) : 2)).toList();
        return order.subList(0, Math.min(order.size(), places(count)));
    }

    private static List<String> strongest(Set<String> skills, Map<String, Rating> ratings) {
        return skills.stream().sorted(Comparator.comparingDouble(
            (String c) -> ratings.containsKey(c) ? -ratings.get(c).rating() : 0)).limit(WARM_UP_ITEMS).toList();
    }

    /** The chosen chapters that map each skill. */
    static Map<String, List<String>> chapters(List<QuestSubject> subjects) {
        Map<String, List<String>> chapters = new HashMap<>();
        subjects.forEach(s -> chapters.putAll(s.chapters())); // a skill belongs to one subject
        return chapters;
    }

    private List<Target> weakest(String childSub, Set<String> skills, Map<String, List<String>> chapters,
                                 Map<String, Rating> ratings, int wanted) {
        List<Target> targets = new ArrayList<>(mastery.atoms(childSub).stream()
            .filter(a -> a.attempts() > 0 && skills.contains(a.skillCode()) && SlotPlan.storable(a.atom())
                && items.inScope(a.skillCode(), a.atom(), chapters.getOrDefault(a.skillCode(), List.of())))
            .sorted(Comparator.comparingDouble(Rating::rating)).limit(wanted)
            .map(a -> new Target(a.skillCode(), a.atom())).toList());
        Set<String> covered = targets.stream().map(Target::skill).collect(Collectors.toSet());
        skills.stream().filter(c -> !covered.contains(c))
            .sorted(Comparator.comparingDouble(c -> ratings.containsKey(c) ? ratings.get(c).rating() : 0))
            .limit(wanted - targets.size()).forEach(c -> targets.add(new Target(c, null)));
        return targets;
    }

    private static List<Target> cycle(List<Target> targets, int count) {
        List<Target> slots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            slots.add(targets.get(i % targets.size()));
        }
        return slots;
    }

    /** Skills due for review are served as reviews, as in the Daily Mix, for one review's worth of items. */
    private static List<String> encode(List<Target> targets, Map<String, Rating> ratings, Instant now) {
        Map<String, Integer> served = new HashMap<>();
        return targets.stream().map(t -> {
            int earlier = served.merge(t.skill(), 1, Integer::sum) - 1;
            return SlotPlan.forState(state(ratings.get(t.skill()), now), t.skill(), t.atom(), earlier).encode();
        }).toList();
    }

    private static State state(Rating r, Instant now) {
        return r == null ? State.NEW : r.state(now);
    }

    // ---- length -------------------------------------------------------------------------------------------

    static int itemCount(int grade, OptionalLong medianAnswerMs) {
        boolean junior = grade <= DailyMix.JUNIOR_MAX_GRADE;
        long itemMs = medianAnswerMs.orElse(junior ? JUNIOR_ANSWER_MS : EXPLORER_ANSWER_MS) + BETWEEN_ITEMS_MS;
        long fits = (junior ? JUNIOR_MINUTES : EXPLORER_MINUTES) * 60_000L / itemMs;
        return (int) Math.clamp(fits, MIN_ITEMS, junior ? JUNIOR_MAX_ITEMS : EXPLORER_MAX_ITEMS);
    }

    /** Fewer items only when the skills hold fewer than that (static items only). */
    private int capped(int count, Set<String> skills) {
        int capacity = 0;
        for (String skill : skills) {
            Optional<Integer> c = items.sessionCapacity(skill);
            if (c.isEmpty()) {
                return count;
            }
            capacity += c.get();
        }
        return Math.min(count, capacity);
    }
}
