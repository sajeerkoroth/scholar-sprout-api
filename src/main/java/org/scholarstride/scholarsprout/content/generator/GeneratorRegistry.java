package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.scholarstride.scholarsprout.content.pack.ContentPackImported;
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
        if (AiAyWordGenerator.SKILL.equals(skill)) {
            return cache.computeIfAbsent(skill, s -> words("ai_ay").map(AiAyWordGenerator::new));
        }
        return Optional.empty();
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
