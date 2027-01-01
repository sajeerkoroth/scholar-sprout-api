package org.scholarstride.scholarsprout.practice;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * How the Daily Mix shares its new practice between subjects (docs#172): each subject's weight, set in
 * {@code application.yml}. Only the subjects with something to ask count, so a subject with nothing gives its share to the
 * others. A subject with weight 0 is asked only when no other has anything.
 */
@ConfigurationProperties(prefix = "scholarsprout.daily-mix.shares")
record MixShares(@DefaultValue("50") int maths, @DefaultValue("30") int english, @DefaultValue("20") int science) {

    MixShares {
        if (maths < 0 || english < 0 || science < 0 || maths + english + science == 0) {
            throw new IllegalArgumentException("Daily Mix shares must be 0 or more, and not all 0");
        }
    }

    int of(String subject) {
        return switch (subject) {
            case "MATHS" -> maths;
            case "ENGLISH" -> english;
            case "SCIENCE" -> science;
            default -> throw new IllegalArgumentException("no Daily Mix share for " + subject);
        };
    }

    /**
     * The places of each subject, in the order given. A subject takes no more than its limit while the others can use the
     * rest, so a subject with one skill does not ask it ten times in a Mix.
     *
     * @param limits the most places for each subject: {@link ExamQuest#ITEMS_PER_SKILL} a skill, fewer when it has fewer items
     */
    Map<String, Integer> places(int places, Map<String, Integer> limits) {
        Map<String, Integer> out = new LinkedHashMap<>();
        limits.keySet().forEach(s -> out.put(s, 0));
        Map<String, Integer> sharing = new LinkedHashMap<>(limits);
        if (sharing.keySet().stream().anyMatch(s -> of(s) > 0)) {
            sharing.keySet().removeIf(s -> of(s) == 0);
        }
        Map<String, Integer> all = Map.copyOf(sharing);
        int left = places;
        while (left > 0 && !sharing.isEmpty()) {
            Map<String, Integer> split = split(left, sharing);
            Map<String, Integer> full = new LinkedHashMap<>();
            split.forEach((s, n) -> {
                if (n > all.get(s)) {
                    full.put(s, all.get(s));
                }
            });
            Map<String, Integer> settled = full.isEmpty() ? split : full;
            out.putAll(settled);
            left -= settled.values().stream().mapToInt(Integer::intValue).sum();
            sharing.keySet().removeAll(settled.keySet());
        }
        if (left > 0) {
            // Every subject is at its limit: too few questions for a whole Mix, so skills come round more often.
            split(left, new LinkedHashMap<>(all)).forEach((s, n) -> out.merge(s, n, Integer::sum));
        }
        return out;
    }

    private Map<String, Integer> split(int places, Map<String, Integer> subjects) {
        int[] shares = ExamQuest.shares(places, subjects.keySet().stream().mapToDouble(s -> Math.max(1, of(s))).toArray());
        Map<String, Integer> out = new LinkedHashMap<>();
        int i = 0;
        for (String s : subjects.keySet()) {
            out.put(s, shares[i++]);
        }
        return out;
    }
}
