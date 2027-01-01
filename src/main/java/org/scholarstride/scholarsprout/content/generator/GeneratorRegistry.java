package org.scholarstride.scholarsprout.content.generator;

import java.util.Collection;
import java.util.HashMap;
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

    /** Exam Prep chapter-skill generators (docs#59, docs#60), one per skill. */
    static final List<ChapterGenerator> CHAPTER_GENERATORS = List.of(new PlaceValue100Generator(),
        new Compare100Generator(), new OrdinalGenerator(), new SkipCountGenerator(), new MentalJumpGenerator(),
        new TwoDigitAddSubGenerator(), new MissingNumberGenerator(), new AddSubStoryGenerator(), new MoneyGenerator(),
        new MulDivConceptGenerator(), new TimeGenerator(), new MeasureGenerator(), new PatternGenerator(),
        new SolidsGenerator(), new FlatShapesGenerator(), new DirectionsGenerator(), new DataGenerator(),
        new PlaceValue10kGenerator(), new RoundingGenerator(), new BigAddSubGenerator(), new EstimateGenerator(),
        new EvenOddGenerator(), new AddSubWord2Generator(), new LengthGenerator(), new ConvertGenerator(),
        new WeightCapacityGenerator(), new AreaPerimeterGenerator(), new ElapsedTimeGenerator(),
        new MulDivWordGenerator(), new MultiplyGenerator(), new DivideGenerator(), new FactorsGenerator(),
        new FractionsGenerator(), new GraphGenerator(), new TurnsGenerator(), new SymmetryGenerator(),
        new MapsGenerator(), new ClassifyShapesGenerator(), new TilingGenerator(), new ComposeGenerator(),
        new CircleGenerator(), new CubeNetsGenerator(), new NumberSentenceGenerator(),
        new DecimalsGenerator(), new DecimalMoneyGenerator(), new PercentGenerator(),
        new LargeNumbersGenerator(), new TemperatureGenerator(), new AngleMeasureGenerator(), new VolumeGenerator(),
        new HcfLcmGenerator(), new FractionSumsGenerator(), new OrderOfOperationsGenerator(),
        new FractionDivisionGenerator());
    /**
     * Advanced questions (docs#131) by chapter code. Kept apart from {@link #forSkill}, so no other practice serves them.
     */
    static final Map<String, ChapterGenerator> ADVANCED =
        Map.of("CORDOVA.MME5.C09", new AdvancedMeasurementGenerator(),
            "CORDOVA.MME5.C12", new AdvancedPerimeterAreaVolumeGenerator(),
            "CORDOVA.MME5.C13", new AdvancedSymmetryPatternsGenerator(),
            "CORDOVA.MME5.C14", new AdvancedDataGenerator());
    private static final Map<String, ItemGenerator> BY_SKILL = bySkill(CHAPTER_GENERATORS);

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
        ItemGenerator chapter = BY_SKILL.get(skill);
        if (chapter != null) {
            return Optional.of(chapter);
        }
        if (AiAyWordGenerator.SKILL.equals(skill)) {
            return cache.computeIfAbsent(skill, s -> wordGenerator(s, "ai_ay", AiAyWordGenerator::new));
        }
        if (VowelTeamWordGenerator.SKILL.equals(skill)) {
            return cache.computeIfAbsent(skill, s -> wordGenerator(s, "vowel_teams", VowelTeamWordGenerator::new));
        }
        SpellingGenerator.Source spelling = SpellingGenerator.SOURCES.get(skill);
        if (spelling != null) {
            return cache.computeIfAbsent(skill, s -> wordGenerator(s, spelling.list(), spelling.build()));
        }
        return Optional.empty();
    }

    /** The generator that made an item of {@code skill}, an advanced one included; the caller checks its version. */
    public Optional<ItemGenerator> made(String generatorId, String skill) {
        return ADVANCED.values().stream().filter(g -> g.id().equals(generatorId) && g.skills().contains(skill))
            .map(ItemGenerator.class::cast).findFirst()
            .or(() -> forSkill(skill).filter(g -> g.id().equals(generatorId)));
    }

    /** One kind of advanced question: an atom of a skill. */
    public record AdvancedKind(String skill, String atom) {
    }

    /** The kinds of advanced question a chapter has on these skills, in a fixed order; none for most chapters. */
    public List<AdvancedKind> advancedKinds(String chapterCode, Collection<String> skills) {
        ChapterGenerator g = ADVANCED.get(chapterCode);
        return g == null ? List.of() : skills.stream().filter(g.skills()::contains).sorted()
            .flatMap(s -> g.atoms(s).stream().map(a -> new AdvancedKind(s, a))).toList();
    }

    /** The generator of a chapter's advanced questions. */
    public Optional<ItemGenerator> advanced(String chapterCode) {
        return Optional.ofNullable(ADVANCED.get(chapterCode));
    }

    /**
     * A chapter-skill atom in plain words (docs#59), such as {@code carrying a ten} for {@code carry-2d+1d}, or empty
     * when the skill's generator does not label its atoms (times-table facts and words are shown as they are).
     */
    public static Optional<String> atomLabel(String skill, String atom) {
        return BY_SKILL.get(skill) instanceof ChapterGenerator g ? Optional.ofNullable(g.label(atom)) : Optional.empty();
    }

    private static Map<String, ItemGenerator> bySkill(List<? extends ItemGenerator> generators) {
        Map<String, ItemGenerator> map = new HashMap<>();
        for (ItemGenerator g : generators) {
            for (String skill : g.skills()) {
                if (map.put(skill, g) != null) {
                    throw new IllegalStateException("two generators serve " + skill);
                }
            }
        }
        return Map.copyOf(map);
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
