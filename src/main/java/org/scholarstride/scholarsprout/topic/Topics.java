package org.scholarstride.scholarsprout.topic;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.mastery.Forgetting;
import org.scholarstride.scholarsprout.mastery.Forgetting.State;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mission.Missions;
import org.scholarstride.scholarsprout.practice.PracticeItems;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Finding a topic and mastering it (docs#190). A topic is a skill as a child sees it, with its lessons and practice. The
 * search itself is {@link TopicSearch}; what a child types is not stored.
 */
@Service
class Topics {

    static final int MOST = 12;
    static final int MOST_FIRST = 3;
    /** What being ready adds to a search score: enough to go before a similar word, not before the exact one. */
    private static final double READY = 0.3;

    /** Matches {@code TopicList} in the OpenAPI contract, as the records below match their names there. */
    record TopicList(List<TopicSummary> topics) {
    }

    record TopicSummary(String skillCode, String title, boolean ready, int mastery, State state) {
    }

    enum Next { LESSON, PRACTISE, COME_BACK, DONE }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Topic(String skillCode, String title, String subject, boolean ready, boolean canPractise, int mastery,
                 State state, Instant nextReviewAt, Next next, List<Missions.MissionSummary> lessons,
                 List<TopicSummary> tryFirst) {
    }

    private record Skill(String code, String title, int grade, List<String> words) {
    }

    private final JdbcClient jdbc;
    private final PracticeItems items;
    private final Mastery mastery;
    private final Missions missions;

    Topics(JdbcClient jdbc, PracticeItems items, Mastery mastery, Missions missions) {
        this.jdbc = jdbc;
        this.items = items;
        this.mastery = mastery;
        this.missions = missions;
    }

    @Transactional(readOnly = true)
    TopicList find(String childSub, String subject, String typed) {
        List<Skill> skills = upTo(grade(childSub)).stream().filter(s -> SkillCatalog.subject(s.code()).equals(subject)).toList();
        Known known = known(childSub, skills.stream().map(Skill::code).toList());
        List<Skill> found = typed == null || typed.isBlank() ? toStartWith(skills, known) : fitting(skills, known, typed);
        return new TopicList(found.stream().limit(MOST).map(known::summary).toList());
    }

    private static List<Skill> toStartWith(List<Skill> skills, Known known) {
        return skills.stream().filter(s -> known.ready(s.code()))
            .sorted(Comparator.comparing((Skill s) -> !known.begun(s.code()))
                .thenComparing(Skill::grade, Comparator.reverseOrder()).thenComparing(Skill::code))
            .toList();
    }

    /** Topics that fit all the child typed; only when there are none, those that fit a part of it. Ready ones go before others that fit about as well. */
    private static List<Skill> fitting(List<Skill> skills, Known known, String typed) {
        TopicSearch.Query query = TopicSearch.query(typed);
        if (query.isEmpty()) {
            return List.of();
        }
        Map<String, Double> scores = new HashMap<>();
        for (Skill s : skills) {
            TopicSearch.score(query, TopicSearch.Entry.of(s.title(), s.words())).ifPresent(x -> scores.put(s.code(), x));
        }
        double lowest = TopicSearch.lowest(scores.values().stream().mapToDouble(x -> x).max().orElse(0));
        return skills.stream().filter(s -> scores.getOrDefault(s.code(), -1.0) >= lowest)
            .sorted(Comparator.comparing((Skill s) -> scores.get(s.code()) + (known.ready(s.code()) ? READY : 0),
                    Comparator.reverseOrder())
                .thenComparing(Skill::grade, Comparator.reverseOrder()).thenComparing(Skill::code))
            .toList();
    }

    @Transactional(readOnly = true)
    Topic topic(String childSub, String code) {
        Map<String, Skill> skills = upTo(grade(childSub)).stream().collect(Collectors.toMap(Skill::code, Function.identity()));
        Skill skill = skills.get(code);
        if (skill == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such topic for this child");
        }
        List<String> before = jdbc.sql("""
                SELECT prerequisite_code FROM content.skill_prerequisite WHERE skill_code = ? AND strength = 'S'
                ORDER BY prerequisite_code
                """).param(code).query(String.class).list();
        Known known = known(childSub, Stream.concat(Stream.of(code), before.stream()).toList());
        List<Missions.MissionSummary> lessons = missions.lessonsOn(childSub, code);
        State state = known.state(code);
        Mastery.Rating rating = known.practised().get(code);
        List<TopicSummary> tryFirst = known.mastered(code) ? List.of() : before.stream()
            .filter(c -> skills.containsKey(c) && known.playable().contains(c) && !known.mastered(c))
            .limit(MOST_FIRST).map(c -> known.summary(skills.get(c))).toList();
        return new Topic(code, skill.title(), SkillCatalog.subject(code), known.ready(code), known.playable().contains(code),
            known.shown(code), state, rating == null ? null : rating.memory().dueAt(),
            next(state, rating, known.playable().contains(code), lessons, known.now()), lessons, tryFirst);
    }

    /** What moves the child on: see {@code Topic.next} in the contract. Null when there is nothing to do yet. */
    static Next next(State state, Mastery.Rating rating, boolean canPractise, List<Missions.MissionSummary> lessons,
                     Instant now) {
        boolean lessonLeft = lessons.stream().anyMatch(l -> !l.done());
        if (!canPractise) {
            return lessons.isEmpty() ? null : lessonLeft ? Next.LESSON : Next.DONE;
        }
        return switch (state) {
            case MASTERED -> Next.DONE;
            case DUE, RUSTY, RELEARNING -> Next.PRACTISE;
            case NEW -> lessonLeft ? Next.LESSON : Next.PRACTISE;
            case LEARNING -> rating.display() >= Forgetting.MASTERED && rating.memory().reviewAnswers() == 0
                && now.isBefore(rating.memory().dueAt()) ? Next.COME_BACK : lessonLeft ? Next.LESSON : Next.PRACTISE;
        };
    }

    /** What the app has for the skills, and how the child stands on them. */
    private record Known(Set<String> playable, Set<String> taught, Map<String, Mastery.Rating> practised, Instant now) {

        boolean ready(String code) {
            return playable.contains(code) || taught.contains(code);
        }

        State state(String code) {
            Mastery.Rating r = practised.get(code);
            return r == null ? State.NEW : r.state(now);
        }

        int shown(String code) {
            Mastery.Rating r = practised.get(code);
            return r == null ? 0 : r.display();
        }

        /** Mastered, also when a review is due. */
        boolean mastered(String code) {
            return state(code) == State.MASTERED || state(code) == State.DUE;
        }

        boolean begun(String code) {
            return practised.containsKey(code) && state(code) != State.MASTERED;
        }

        TopicSummary summary(Skill s) {
            return new TopicSummary(s.code(), s.title(), ready(s.code()), shown(s.code()), state(s.code()));
        }
    }

    private Known known(String childSub, List<String> codes) {
        return new Known(Set.copyOf(items.playableAmong(codes)), missions.skillsTaught(childSub),
            mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
                .collect(Collectors.toMap(Mastery.Rating::skillCode, Function.identity())), mastery.now());
    }

    private List<Skill> upTo(int grade) {
        return jdbc.sql("SELECT code, title, grade, search_words FROM content.skill WHERE NOT retired AND grade <= ? ORDER BY code")
            .param(grade)
            .query((rs, i) -> new Skill(rs.getString("code"), rs.getString("title"), rs.getInt("grade"),
                List.of((String[]) rs.getArray("search_words").getArray())))
            .list();
    }

    private int grade(String childSub) {
        return jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
    }
}
