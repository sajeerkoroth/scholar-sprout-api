package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;

/**
 * Items stored before docs#102 have no {@code chapters} param and must rebuild exactly as they were served. The
 * digests were taken from the code before that change. A digest that changes means the output for existing requests
 * changed, which needs a new generator version.
 */
class ChapterScopeGoldenTest {

    static final Map<String, String> BEFORE = Map.ofEntries(
        Map.entry("M.ADD.MENTAL", "16064237b81b016d"),
        Map.entry("M.ADDSUB.WORD1", "2ecb99a953ec476a"),
        Map.entry("M.ADDSUB.WORD2", "0390aef4eb40ebe3"),
        Map.entry("M.ALG.GROW", "2109f3f90f15d348"),
        Map.entry("M.GEO.LINES", "3decf8c041e1a410"),
        Map.entry("M.GEO.SHAPES3D", "35e0a6dbfc5275e2"),
        Map.entry("M.MEAS.CONVERT", "d75fb10838d594a9"),
        Map.entry("M.MUL.CONCEPT", "541e35dba2af5c21"),
        Map.entry("M.MULDIV.WORD", "e559a8bb8aed7f23"),
        Map.entry("M.NUM.COMPARE100", "b86bf15e4747abac"),
        Map.entry("M.NUM.ESTIMATE", "4982b81632b97757"),
        Map.entry("M.NUM.FACTORS", "f3baab0a0ea5a521"),
        Map.entry("M.NUM.PV100", "3ef202edcccca07a"),
        Map.entry("M.TIME.CALENDAR", "9851e33e5575e539"));

    @Test
    void itemsWithoutChaptersAreAsTheyWereBeforeChapterLimits() throws Exception {
        Map<String, String> now = new TreeMap<>();
        for (ChapterGenerator g : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String skill : g.skills()) {
                if (BEFORE.containsKey(skill)) {
                    now.put(skill, digest(g, skill));
                }
            }
        }
        assertThat(now).isEqualTo(new TreeMap<>(BEFORE));
    }

    /** Every difficulty with 100 seeds, each atom with 10, and the higher grade's limits where there are two. */
    private static String digest(ChapterGenerator g, String skill) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        List<Map<String, String>> grades = g.usesGrade(skill) ? List.of(Map.of(), Map.of("grade", "5")) : List.of(Map.of());
        for (Map<String, String> grade : grades) {
            int band = grade.isEmpty() ? g.usesGrade(skill) ? g.grades(skill).get(0) : 0 : 5;
            for (int d = 1; d <= 5; d++) {
                for (long seed = 0; seed < 100; seed++) {
                    add(sha, g.generate(new GenRequest(seed * 7919 + d, skill, d, grade)));
                }
                for (String atom : g.atoms(skill, band)) {
                    Map<String, String> params = new TreeMap<>(grade);
                    params.put("atom", atom);
                    for (long seed = 0; seed < 10; seed++) {
                        add(sha, g.generate(new GenRequest(seed * 104729 + d, skill, d, params)));
                    }
                }
            }
        }
        return HexFormat.of().formatHex(sha.digest()).substring(0, 16);
    }

    private static void add(MessageDigest sha, GeneratedItem i) {
        String body = switch (i.body()) {
            case Mcq m -> m.options().toString();
            case NumberAnswer n -> n.answer() + new TreeMap<>(n.errorTags()).toString();
            case GeneratedItem.Dictation w -> w.word();
            case GeneratedItem.FillBlank w -> w.word();
        };
        sha.update(String.join("|", i.type(), i.stem(), i.stemAudio(), body, i.hint(), i.explanation(), i.atom(),
            Integer.toString(i.generator().version()), String.valueOf(i.diagram())).getBytes(StandardCharsets.UTF_8));
    }
}
