package org.scholarstride.scholarsprout.practice;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
 * grades; nothing that only later chapters teach. With a book but no current chapter, any skill of the book. Each subject
 * keeps the number of places its open skills would have had without a book.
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
     * The skill of each of {@code places} practice slots.
     *
     * @param skills the skills to choose from, all allowed, sorted by code
     * @param open   the skills there would be without any book: they decide how many places each subject gets
     */
    static List<String> fill(int places, List<String> skills, Collection<String> open, Map<String, Scope> scopes,
                             LocalDate day) {
        // Subjects with no book stay one list, taking turns as they always have.
        Map<String, List<String>> groups = new LinkedHashMap<>();
        skills.forEach(s -> groups.computeIfAbsent(group(s, scopes), g -> new ArrayList<>()).add(s));
        if (places == 0 || groups.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> weights = new HashMap<>();
        open.forEach(s -> weights.merge(group(s, scopes), 1, Integer::sum));
        int[] shares = ExamQuest.shares(places,
            groups.keySet().stream().mapToDouble(g -> weights.getOrDefault(g, 1)).toArray());
        List<List<String>> parts = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, List<String>> group : groups.entrySet()) {
            int share = shares[i++];
            Scope scope = scopes.get(group.getKey());
            parts.add(scope == null ? cycle(DailyMix.rotatedForDay(group.getValue(), day), share)
                : pick(share, group.getValue(), scope, day));
        }
        return spread(parts);
    }

    private static String group(String skill, Map<String, Scope> scopes) {
        String subject = SkillCatalog.subject(skill);
        return scopes.containsKey(subject) ? subject : "";
    }

    /** One subject's places: up to half from the current chapter, no more than one review's worth for each skill. */
    static List<String> pick(int places, List<String> skills, Scope scope, LocalDate day) {
        List<String> current = DailyMix.rotatedForDay(skills.stream().filter(scope.current()::contains).toList(), day);
        List<String> others = new ArrayList<>(
            DailyMix.rotatedForDay(skills.stream().filter(scope.earlier()::contains).toList(), day));
        others.addAll(DailyMix.rotatedForDay(skills.stream().filter(scope.lower()::contains).toList(), day));
        int fromCurrent = others.isEmpty() ? places
            : Math.min(places == 1 ? 1 : places / 2, current.size() * ExamQuest.ITEMS_PER_SKILL);
        return current.isEmpty() ? cycle(others, places)
            : spread(List.of(cycle(current, fromCurrent), cycle(others, places - fromCurrent)));
    }

    private static List<String> cycle(List<String> skills, int count) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(skills.get(i % skills.size()));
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
