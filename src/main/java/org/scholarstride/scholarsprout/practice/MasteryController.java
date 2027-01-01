package org.scholarstride.scholarsprout.practice;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry;
import org.scholarstride.scholarsprout.mastery.EloRule;
import org.scholarstride.scholarsprout.mastery.Forgetting;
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
 * plus any other skill they have answered; atoms only for practised skills. States and the next review date come
 * from the forgetting model (docs#34) on the server clock.
 * Atoms are listed for maths facts only: a maths fact atom (7x8) never names its answer, but an English atom is the
 * word, which is the answer to a dictation or spelling item, so it never leaves the server. Chapter-skill atoms
 * (docs#59, such as {@code carry-2d+1d}) are internal codes, so they are not listed either.
 */
@RestController
@RequestMapping("/api/v1")
class MasteryController {

    /** Matches {@code AtomMastery}. */
    record AtomMastery(String atom, int mastery) {
    }

    /** Matches {@code SkillMastery}. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SkillMastery(String skillCode, int mastery, Forgetting.State state, Instant nextReviewAt,
                        boolean playable, List<AtomMastery> atoms) {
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
            if (!showsAtoms(a.skillCode()) || !FACT.matcher(a.atom()).matches()) {
                continue;
            }
            atoms.computeIfAbsent(a.skillCode(), k -> new ArrayList<>()).add(new AtomMastery(a.atom(), a.display()));
        }

        Instant now = mastery.now();
        TreeSet<String> codes = new TreeSet<>(items.playableAmong(inGrade));
        codes.addAll(rated.keySet());
        Set<String> playable = Set.copyOf(items.playableAmong(List.copyOf(codes)));
        List<SkillMastery> skills = codes.stream().map(code -> {
            Mastery.Rating r = rated.get(code);
            if (r == null || r.attempts() == 0) {
                return new SkillMastery(code, r == null ? EloRule.display(EloRule.START) : r.display(),
                    Forgetting.State.NEW, null, playable.contains(code), atoms.getOrDefault(code, List.of()));
            }
            return new SkillMastery(code, r.display(), r.state(now), r.memory().dueAt(),
                playable.contains(code), atoms.getOrDefault(code, List.of()));
        }).toList();
        return new MasteryOverview(skills);
    }

    /** A fact as shown, such as 7x8: the only atoms the contract lists. */
    static final Pattern FACT = Pattern.compile("\\d{1,3}x\\d{1,3}");

    /** Whether a skill's atoms may be shown to the child: maths facts only (the code's subject letter is M). */
    static boolean showsAtoms(String skillCode) {
        return skillCode.startsWith("M.");
    }

    /**
     * An atom as a child or parent may read it: a fact with a times sign (7×8), a chapter atom in plain words
     * (docs#59: "carrying a ten", never the code {@code carry-2d+1d}), or empty when it may not be shown.
     */
    static Optional<String> atomWords(String skillCode, String atom) {
        if (!showsAtoms(skillCode)) {
            return Optional.empty();
        }
        if (FACT.matcher(atom).matches()) {
            return Optional.of(atom.replace('x', '×'));
        }
        return GeneratorRegistry.atomLabel(skillCode, atom);
    }
}
