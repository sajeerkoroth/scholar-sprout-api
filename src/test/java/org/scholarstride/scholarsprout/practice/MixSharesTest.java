package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.practice.BookMix.Scope;

/** The subjects' shares of the Daily Mix (docs#172). */
class MixSharesTest {

    static final MixShares DEFAULT = new MixShares(50, 30, 20);
    static final LocalDate DAY = LocalDate.of(2026, 12, 16);

    private static Map<String, Integer> places(MixShares shares, int places, int english, int maths, int science) {
        Map<String, Integer> skills = new LinkedHashMap<>();
        Map.of("ENGLISH", english, "MATHS", maths, "SCIENCE", science).entrySet().stream().sorted(Map.Entry.comparingByKey())
            .filter(e -> e.getValue() > 0).forEach(e -> skills.put(e.getKey(), e.getValue() * ExamQuest.ITEMS_PER_SKILL));
        return shares.places(places, skills);
    }

    @Test
    void threeSubjectsGetTheAgreedShares() {
        assertThat(places(DEFAULT, 30, 15, 70, 12)).isEqualTo(Map.of("MATHS", 15, "ENGLISH", 9, "SCIENCE", 6));
        assertThat(places(DEFAULT, 15, 15, 30, 12)).containsEntry("SCIENCE", 3)
            .satisfies(m -> assertThat(m.get("MATHS")).isBetween(7, 8)).satisfies(m -> assertThat(m.get("ENGLISH")).isBetween(4, 5));
    }

    @Test
    void aSubjectWithNothingToAskGivesItsShareToTheOthers() {
        assertThat(places(DEFAULT, 16, 15, 70, 0)).isEqualTo(Map.of("MATHS", 10, "ENGLISH", 6));
        assertThat(places(DEFAULT, 30, 0, 70, 0)).isEqualTo(Map.of("MATHS", 30));
    }

    @Test
    void aSubjectWithFewSkillsTakesThreeItemsASkillAndNoMore() {
        assertThat(places(DEFAULT, 30, 1, 70, 0)).isEqualTo(Map.of("MATHS", 27, "ENGLISH", 3));
        assertThat(places(DEFAULT, 30, 1, 70, 1)).isEqualTo(Map.of("MATHS", 24, "ENGLISH", 3, "SCIENCE", 3));
        // All of them have few: the Mix is still full.
        assertThat(places(DEFAULT, 30, 1, 2, 1).values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(30);
    }

    @Test
    void everyMixIsFilledAndNoSubjectIsLeftOut() {
        for (int places = 0; places <= 30; places++) {
            for (int english = 0; english <= 4; english++) {
                for (int maths = 1; maths <= 5; maths++) {
                    for (int science = 0; science <= 4; science++) {
                        Map<String, Integer> got = places(DEFAULT, places, english, maths, science);
                        assertThat(got.values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(places);
                        if (places >= 3) {
                            assertThat(got.values()).allMatch(n -> n > 0);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theSharesCanBeChanged() {
        assertThat(places(new MixShares(1, 1, 1), 30, 20, 20, 20)).isEqualTo(Map.of("MATHS", 10, "ENGLISH", 10, "SCIENCE", 10));
        assertThat(places(new MixShares(70, 30, 0), 30, 20, 20, 20)).isEqualTo(Map.of("MATHS", 21, "ENGLISH", 9, "SCIENCE", 0));
        assertThat(places(new MixShares(70, 30, 0), 5, 0, 0, 2)).isEqualTo(Map.of("SCIENCE", 5));
        assertThatThrownBy(() -> new MixShares(0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MixShares(50, -1, 20)).isInstanceOf(IllegalArgumentException.class);
    }

    /** Science skills have only a few written questions: no slot is planned that cannot be served. */
    @Test
    void aSkillIsNotPlannedMoreOftenThanItHasQuestions() {
        List<String> skills = Stream.concat(IntStream.range(10, 40).mapToObj(i -> "M." + i), Stream.of("S.A", "S.B")).toList();
        Map<String, Integer> has = Map.of("S.A", 1, "S.B", 2);
        List<String> mix = BookMix.fill(30, skills, Map.of(), DEFAULT, DAY, s -> has.getOrDefault(s, 99));
        assertThat(mix).hasSize(30);
        assertThat(mix.stream().filter(s -> s.startsWith("S."))).containsExactlyInAnyOrder("S.A", "S.B", "S.B");
    }

    @Test
    void theSkillsOfASubjectTakeTurnsAndItsBookStillDecidesWhich() {
        List<String> skills = Stream.of("E.", "M.", "S.").flatMap(s -> IntStream.range(10, 30).mapToObj(i -> s + i)).toList();
        Map<String, Scope> scopes = Map.of("ENGLISH", new Scope(java.util.Set.of("E.10", "E.11"), java.util.Set.of("E.12", "E.13",
            "E.14", "E.15"), java.util.Set.of()));
        List<String> allowed = skills.stream().filter(s -> BookMix.allows(scopes, s)).toList();
        List<String> mix = BookMix.fill(30, allowed, scopes, DEFAULT, DAY, s -> 99);
        assertThat(mix.stream().collect(Collectors.groupingBy(SkillCatalog::subject, Collectors.counting())))
            .isEqualTo(Map.of("MATHS", 15L, "ENGLISH", 9L, "SCIENCE", 6L));
        assertThat(mix.stream().filter(s -> s.startsWith("M.") || s.startsWith("S."))).doesNotHaveDuplicates();
        assertThat(mix.stream().filter(s -> List.of("E.10", "E.11").contains(s))).hasSize(4);
        // Spread out: never more than three of one subject in a row.
        assertThat(mix.stream().map(SkillCatalog::subject).collect(Collectors.joining(" "))).doesNotContain("MATHS MATHS MATHS MATHS");
    }
}
