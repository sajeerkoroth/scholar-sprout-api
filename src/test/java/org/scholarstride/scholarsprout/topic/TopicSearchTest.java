package org.scholarstride.scholarsprout.topic;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What children type finds the topic they mean (docs#190). */
class TopicSearchTest {

    static final Map<String, TopicSearch.Entry> TOPICS = new LinkedHashMap<>();

    static {
        topic("clock", "Clock: o'clock and half past", "time", "tell the time");
        topic("tables69", "Tables of 6, 7, 8 and 9", "times tables", "multiply", "7 times table");
        topic("tables34", "Tables of 3 and 4", "times tables", "multiply", "3 times table");
        topic("fractions", "Compare and order fractions", "bigger fraction");
        topic("carry", "Add 2-digit numbers with carrying", "addition", "plus", "carry over");
        topic("borrow", "Subtract 2-digit numbers with borrowing", "subtraction", "minus", "take away");
        topic("divide", "Sharing and grouping equally", "divide", "division");
        topic("money", "Totals, bills and change", "money", "shopping");
        topic("measure", "Measure length in cm and m with a ruler", "how long");
        topic("shapes3d", "3D shapes; faces, edges, corners", "solid shapes");
        topic("symmetry", "Line symmetry", "mirror");
        topic("articles", "a, an, the", "articles", "grammar");
        topic("nouns", "Naming words; common and proper nouns", "grammar");
        topic("water", "Water: sources, uses, dissolving, the water cycle", "rain");
        topic("weather", "Weather, seasons and climate", "wind");
        topic("food", "Food groups and a balanced meal", "healthy");
    }

    static void topic(String name, String title, String... words) {
        TOPICS.put(name, TopicSearch.Entry.of(title, List.of(words)));
    }

    static List<String> find(String typed) {
        TopicSearch.Query query = TopicSearch.query(typed);
        Map<String, Double> scores = new LinkedHashMap<>();
        TOPICS.forEach((name, t) -> {
            OptionalDouble score = TopicSearch.score(query, t);
            score.ifPresent(s -> scores.put(name, s));
        });
        double lowest = TopicSearch.lowest(scores.values().stream().mapToDouble(x -> x).max().orElse(0));
        return scores.entrySet().stream().filter(e -> e.getValue() >= lowest)
            .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).map(Map.Entry::getKey).toList();
    }

    @ParameterizedTest
    @CsvSource({
        "clock, clock", "CLOCK, clock", "o'clock, clock", "how to tell the time, clock", "clo, clock",
        "7 times table, tables69", "times table of 7, tables69", "7x8, tables69", "3 × 4, tables34",
        "12-5, borrow", "12 + 5, carry", "minus, borrow", "take away, borrow", "carry over, carry",
        "adding, carry", "3d shapes, shapes3d", "a an the, articles",
    })
    void childrensWordsFindTheTopic(String typed, String topic) {
        assertThat(find(typed)).first().isEqualTo(topic);
    }

    @ParameterizedTest
    @CsvSource({
        "clok, clock", "tyme, clock", "tabels, tables69", "maltiply, tables69", "fracshun, fractions",
        "frakshuns, fractions", "adishun, carry", "subtrakshun, borrow", "devide, divide", "divishun, divide", "muny, money",
        "mesuring, measure", "simetry, symmetry", "nowns, nouns", "watr, water", "wether, weather", "fud, food",
    })
    void misspeltWordsFindTheTopic(String typed, String topic) {
        assertThat(find(typed)).first().isEqualTo(topic);
    }

    @Test
    void aWordSpelledRightBringsNoGuesses() {
        assertThat(find("water")).containsExactly("water");
        assertThat(find("money")).containsExactly("money");
    }

    @Test
    void aTopicThatFitsEverythingHidesThoseThatFitAPart() {
        assertThat(find("borrowing numbers")).containsExactly("borrow");
        assertThat(find("purple shapes")).containsExactly("shapes3d");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dinosaurs", "zzz", "?!", "😀", " ", "घड़ी", "''"})
    void nothingFitsNonsenseOrOtherScripts(String typed) {
        assertThat(find(typed)).isEmpty();
    }
}
