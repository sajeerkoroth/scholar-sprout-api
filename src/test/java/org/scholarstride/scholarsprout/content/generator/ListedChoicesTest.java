package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/** A question that names its choices offers every one of them: a child must be able to pick any number they read. */
class ListedChoicesTest {

    /** "Which number is even: 87; 23; 16 or 43?" */
    private static final Pattern NUMBERS = Pattern.compile("^Which number is [^:?]+: (.+)\\?$");
    /** Options at difficulty 1 for the questions whose stem or picture names four choices. */
    static final Map<String, Integer> NAMED = Map.of("compare-ones", 4, "compare-5digit", 4, "odd-or-even", 4,
        "choose-unit", 4, "fewest-stops", 4);

    /** The number of options an item has at difficulty 1: 3, or as many as its question names. */
    static int atDifficulty1(String atom) {
        return NAMED.getOrDefault(atom, 3);
    }

    @Test
    void everyNumberInTheQuestionIsAnOption() {
        int found = 0;
        for (ChapterGenerator gen : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String skill : gen.skills()) {
                List<Integer> grades = gen.grades(skill).isEmpty() ? List.of(0) : gen.grades(skill);
                for (int grade : grades) {
                    for (int d = 1; d <= 5; d++) {
                        for (long seed = 0; seed < 300; seed++) {
                            Map<String, String> params = new HashMap<>();
                            if (grade != grades.get(0)) {
                                params.put("grade", Integer.toString(grade));
                            }
                            GeneratedItem item = gen.generate(new GenRequest(seed * 6151 + d, skill, d, params));
                            if (!(item.body() instanceof Mcq mcq)) {
                                continue;
                            }
                            List<String> options = mcq.options().stream().map(Option::text).toList();
                            Matcher m = NUMBERS.matcher(item.stem());
                            if (m.matches()) {
                                found++;
                                assertThat(options).as(item.stem()).contains(m.group(1).split("; | or |, "));
                            }
                            if (item.stem().endsWith("a few minutes, hours, days or months?")) {
                                assertThat(options).as(item.stem()).containsExactlyInAnyOrder("minutes", "hours", "days",
                                    "months");
                            }
                            if (item.stem().endsWith("Which line has the fewest stops?")) {
                                assertThat(options).as(item.stem()).hasSize(4);
                            }
                        }
                    }
                }
            }
        }
        assertThat(found).isGreaterThan(1000);
    }
}
