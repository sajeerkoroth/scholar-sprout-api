package org.scholarstride.scholarsprout.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.scholarstride.scholarsprout.mastery.EloRule;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * STUDENT only (SecurityConfig). Contract: getMyMastery (docs#33). Every playable skill up to the child's grade,
 * plus any other skill they have answered; atoms only for practised skills. Until the forgetting model (docs#34)
 * a skill is NEW before its first counted answer and LEARNING after it.
 * Atoms are listed for maths skills only: a maths atom names the fact (7x8), never its answer, but an English
 * atom is the word, which is the answer to a dictation or spelling item, so it never leaves the server.
 */
@RestController
@RequestMapping("/api/v1")
class MasteryController {

    /** Matches {@code MasteryState} in the OpenAPI contract. */
    enum MasteryState { NEW, LEARNING, MASTERED, DUE, RUSTY, RELEARNING }

    /** Matches {@code AtomMastery}. */
    record AtomMastery(String atom, int mastery) {
    }

    /** Matches {@code SkillMastery}. */
    record SkillMastery(String skillCode, int mastery, MasteryState state, List<AtomMastery> atoms) {
    }

    /** Matches {@code MasteryOverview}. */
    record MasteryOverview(List<SkillMastery> skills) {
    }

    private final JdbcClient jdbc;
    private final PracticeItems items;
    private final Mastery mastery;

    MasteryController(JdbcClient jdbc, PracticeItems items, Mastery mastery) {
        this.jdbc = jdbc;
        this.items = items;
        this.mastery = mastery;
    }

    @GetMapping("/me/mastery")
    MasteryOverview myMastery(@AuthenticationPrincipal Jwt jwt) {
        String childSub = jwt.getSubject();
        int grade = jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
        List<String> inGrade = jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade <= ? ORDER BY code")
            .param(grade).query(String.class).list();

        Map<String, Mastery.Rating> rated = new TreeMap<>();
        mastery.skills(childSub).forEach(r -> rated.put(r.skillCode(), r));
        Map<String, List<AtomMastery>> atoms = new TreeMap<>();
        for (Mastery.Rating a : mastery.atoms(childSub)) {
            if (!showsAtoms(a.skillCode())) {
                continue;
            }
            atoms.computeIfAbsent(a.skillCode(), k -> new ArrayList<>()).add(new AtomMastery(a.atom(), a.display()));
        }

        TreeSet<String> codes = new TreeSet<>(items.playableAmong(inGrade));
        codes.addAll(rated.keySet());
        List<SkillMastery> skills = codes.stream().map(code -> {
            Mastery.Rating r = rated.get(code);
            boolean practised = r != null && r.attempts() > 0;
            return new SkillMastery(code, r == null ? EloRule.display(EloRule.START) : r.display(),
                practised ? MasteryState.LEARNING : MasteryState.NEW, atoms.getOrDefault(code, List.of()));
        }).toList();
        return new MasteryOverview(skills);
    }

    /** Whether a skill's atoms may be shown to the child: maths facts only (the code's subject letter is M). */
    static boolean showsAtoms(String skillCode) {
        return skillCode.startsWith("M.");
    }
}
