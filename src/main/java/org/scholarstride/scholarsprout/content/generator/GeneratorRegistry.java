package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.scholarstride.scholarsprout.content.pack.ContentPackImported;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds the generator for a skill. Spelling generators are built from the word lists of the active content pack
 * and rebuilt after every import.
 */
@Component
public class GeneratorRegistry {

    private static final Logger log = LoggerFactory.getLogger(GeneratorRegistry.class);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ItemGenerator mulFacts = new MulFacts69Generator();
    private final Map<String, Optional<ItemGenerator>> cache = new ConcurrentHashMap<>();

    GeneratorRegistry(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Optional<ItemGenerator> forSkill(String skill) {
        if (MulFacts69Generator.SKILL.equals(skill)) {
            return Optional.of(mulFacts);
        }
        if (TimesTablesGenerator.FACTS_3_4.skills().contains(skill)) {
            return Optional.of(TimesTablesGenerator.FACTS_3_4);
        }
        if (TimesTablesGenerator.FACTS_2_5_10.skills().contains(skill)) {
            return Optional.of(TimesTablesGenerator.FACTS_2_5_10);
        }
        if (AiAyWordGenerator.SKILL.equals(skill)) {
            return cache.computeIfAbsent(skill, s -> wordGenerator(s, "ai_ay", AiAyWordGenerator::new));
        }
        if (VowelTeamWordGenerator.SKILL.equals(skill)) {
            return cache.computeIfAbsent(skill, s -> wordGenerator(s, "vowel_teams", VowelTeamWordGenerator::new));
        }
        return Optional.empty();
    }

    /**
     * A word generator from the active pack's list, or empty (the skill is not playable) when the list is missing or
     * the generator rejects it. A bad list must cost only its own skill, never every request that lists skills.
     */
    private Optional<ItemGenerator> wordGenerator(String skill, String list,
                                                  Function<List<String>, ItemGenerator> build) {
        try {
            return words(list).map(build);
        } catch (IllegalArgumentException e) {
            log.error("Word list {} is not usable, so {} is not playable: {}", list, skill, e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<List<String>> words(String name) {
        return jdbc.sql("SELECT words::text FROM content.wordlist WHERE name = ?").param(name)
            .query(String.class).optional()
            .map(text -> json.readValue(text, new TypeReference<List<String>>() { }));
    }

    @EventListener
    void onImport(ContentPackImported event) {
        cache.clear();
    }
}
