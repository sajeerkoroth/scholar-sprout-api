package org.scholarstride.scholarsprout.practice;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import org.scholarstride.scholarsprout.book.ChildBooks;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Chapter;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.MappedChapter;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.MappedSkill;
import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * How a child's textbooks steer the new and in-progress part of the Daily Mix (docs#122). In a subject with a book, that
 * part takes at most half its places from the current chapter, then skills of earlier chapters, then skills of lower
 * grades; nothing that only later chapters teach. With a book but no current chapter, any skill of the book. How many
 * places each subject gets does not depend on the book ({@link MixShares}).
 */
@Component
class BookMix {

    /** What one subject's book allows, in order of preference; {@code current} is empty when no chapter is set. */
    record Scope(Set<String> current, Set<String> earlier, Set<String> lower) {

        boolean allows(String skill) {
            return current.contains(skill) || earlier.contains(skill) || lower.contains(skill);
        }
    }

    private final ChildBooks books;
    private final ChapterCatalog catalog;
    private final JdbcClient jdbc;

    BookMix(ChildBooks books, ChapterCatalog catalog, JdbcClient jdbc) {
        this.books = books;
        this.catalog = catalog;
        this.jdbc = jdbc;
    }

    /** The scope of each subject the child follows a book in, by subject as in the skill codes; empty with no book. */
    Map<String, Scope> scopes(String childSub, int grade) {
        Map<String, Scope> scopes = new LinkedHashMap<>();
        for (ChildBooks.Following book : books.all(childSub)) {
            Map<String, MappedChapter> mapped = catalog.mapped(book.chapters().stream().map(Chapter::code).toList());
            Set<String> current = new LinkedHashSet<>();
            Set<String> earlier = new LinkedHashSet<>();
            Set<String> taught = new LinkedHashSet<>();
            for (MappedChapter c : mapped.values()) {
                List<String> skills = c.skills().stream().map(MappedSkill::code).toList();
                taught.addAll(skills);
                if (book.current() == null || c.chapter().number() < book.current().number()) {
                    earlier.addAll(skills);
                } else if (c.chapter().code().equals(book.current().code())) {
                    current.addAll(skills);
                }
            }
            earlier.removeAll(current);
            Set<String> lower = new LinkedHashSet<>();
            if (book.current() != null) {
                jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade < ? ORDER BY code").param(grade)
                    .query(String.class).list().stream()
                    .filter(s -> SkillCatalog.subject(s).equals(book.subject().name()) && !taught.contains(s))
                    .forEach(lower::add);
            }
            scopes.put(book.subject().name(), new Scope(current, earlier, lower));
        }
        return scopes;
    }

    /** Whether the child's books let this skill be given as new practice. */
    static boolean allows(Map<String, Scope> scopes, String skill) {
        Scope scope = scopes.get(SkillCatalog.subject(skill));
        return scope == null || scope.allows(skill);
    }

    /**
     * The skill of each of {@code places} practice slots: shared between the subjects (docs#172), and in a subject with a
     * book as the book says; the skills of any other subject take turns.
     *
     * @param skills   the skills to choose from, all allowed, sorted by code
     * @param capacity how many items a Mix can ask of a skill: a few when it has only written questions
     */
    static List<String> fill(int places, List<String> skills, Map<String, Scope> scopes, MixShares shares, LocalDate day,
                             ToIntFunction<String> capacity) {
        Map<String, List<String>> subjects = new LinkedHashMap<>();
        skills.forEach(s -> subjects.computeIfAbsent(SkillCatalog.subject(s), g -> new ArrayList<>()).add(s));
        Map<String, Integer> most = new LinkedHashMap<>();
        subjects.forEach((subject, its) -> most.put(subject,
            its.stream().mapToInt(s -> Math.min(ExamQuest.ITEMS_PER_SKILL, capacity.applyAsInt(s))).sum()));
        List<List<String>> parts = new ArrayList<>();
        shares.places(places, most).forEach((subject, share) -> {
            Scope scope = scopes.get(subject);
            parts.add(scope == null ? cycle(DailyMix.rotatedForDay(subjects.get(subject), day), share, capacity)
                : pick(share, subjects.get(subject), scope, day, capacity));
        });
        return spread(parts);
    }

    /** One subject's places: up to half from the current chapter, no more than one review's worth for each skill. */
    static List<String> pick(int places, List<String> skills, Scope scope, LocalDate day, ToIntFunction<String> capacity) {
        List<String> current = DailyMix.rotatedForDay(skills.stream().filter(scope.current()::contains).toList(), day);
        List<String> others = new ArrayList<>(
            DailyMix.rotatedForDay(skills.stream().filter(scope.earlier()::contains).toList(), day));
        others.addAll(DailyMix.rotatedForDay(skills.stream().filter(scope.lower()::contains).toList(), day));
        int fromCurrent = others.isEmpty() ? places
            : Math.min(places == 1 ? 1 : places / 2, current.size() * ExamQuest.ITEMS_PER_SKILL);
        return current.isEmpty() ? cycle(others, places, capacity)
            : spread(List.of(cycle(current, fromCurrent, capacity), cycle(others, places - fromCurrent, capacity)));
    }

    /** The skills in turn; one that has given all its items is passed over while another has some left. */
    private static List<String> cycle(List<String> skills, int count, ToIntFunction<String> capacity) {
        List<String> out = new ArrayList<>();
        for (int round = 0; out.size() < count; round++) {
            int turn = round;
            List<String> left = skills.stream().filter(s -> capacity.applyAsInt(s) > turn).toList();
            (left.isEmpty() ? skills : left).stream().limit(count - out.size()).forEach(out::add);
        }
        return out;
    }

    /** The lists merged into one, each spread evenly over it and kept in its own order. */
    static List<String> spread(List<List<String>> lists) {
        record At(double place, String skill) {
        }
        List<At> all = new ArrayList<>();
        for (List<String> list : lists) {
            for (int i = 0; i < list.size(); i++) {
                all.add(new At((i + 0.5) / list.size(), list.get(i)));
            }
        }
        return all.stream().sorted(Comparator.comparingDouble(At::place)).map(At::skill).toList(); // a stable sort
    }
}
