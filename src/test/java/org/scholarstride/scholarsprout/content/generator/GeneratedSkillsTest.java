package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

/**
 * {@code generated-skills.txt} lists the skills the app makes questions for. The content repo's {@code book-report}
 * reads it to show which skills of a textbook have none yet (docs#116), so it must match the generators.
 */
class GeneratedSkillsTest {

    @Test
    void theListMatchesTheGenerators() throws IOException {
        TreeSet<String> skills = new TreeSet<>();
        GeneratorRegistry.CHAPTER_GENERATORS.forEach(g -> skills.addAll(g.skills()));
        skills.addAll(TimesTablesGenerator.FACTS_3_4.skills());
        skills.addAll(TimesTablesGenerator.FACTS_2_5_10.skills());
        skills.add(MulFacts69Generator.SKILL);
        skills.add(AiAyWordGenerator.SKILL);
        skills.add(VowelTeamWordGenerator.SKILL);
        skills.addAll(SpellingGenerator.SOURCES.keySet());
        try (var in = getClass().getResourceAsStream("/chapters/generated-skills.txt")) {
            List<String> listed = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
            assertThat(listed).as("src/test/resources/chapters/generated-skills.txt, one code a line, sorted")
                .containsExactlyElementsOf(skills);
        }
    }
}
