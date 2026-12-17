package org.scholarstride.scholarsprout.practice;

import java.util.List;
import java.util.Optional;

/**
 * Planned slots of a session (docs#35), stored in learner.practice_session.slot_plan: per slot from 0 either
 * {@code ROLE:skill_code} or {@code ""} for the session's own turn-taking. A slot past the end, or a planned skill
 * with nothing left to serve, falls back to turn-taking as a PRACTICE item.
 */
final class SlotPlan {

    /** Why an item was served; stored on the attempt (learner.attempt.role). */
    enum Role {
        PRACTICE, REVIEW, REFRESHER, HIDDEN_CHECK, POWER_UP, PLACEMENT;

        /** Items that earn review points (4 first try, DECISIONS, M4 mastery). */
        boolean isReview() {
            return this == REVIEW || this == REFRESHER || this == HIDDEN_CHECK;
        }

        /** The role the child is shown: a hidden check looks like any other item. */
        Role shown() {
            return this == HIDDEN_CHECK ? PRACTICE : this;
        }
    }

    /** One planned slot; {@code hintFirst} opens the item with its hint shown (refresher, Power-up start). */
    record Planned(Role role, String skillCode, boolean hintFirst) {

        String encode() {
            return role.name() + (hintFirst ? "+HINT" : "") + ":" + skillCode;
        }

        static Optional<Planned> decode(String entry) {
            if (entry == null || entry.isEmpty()) {
                return Optional.empty();
            }
            int colon = entry.indexOf(':');
            String head = entry.substring(0, colon);
            boolean hint = head.endsWith("+HINT");
            Role role = Role.valueOf(hint ? head.substring(0, head.length() - 5) : head);
            return Optional.of(new Planned(role, entry.substring(colon + 1), hint));
        }
    }

    static final String TURN = "";

    private SlotPlan() {
    }

    /** The planned slot, if any. */
    static Optional<Planned> at(List<String> plan, int slot) {
        return plan == null || slot >= plan.size() ? Optional.empty() : Planned.decode(plan.get(slot));
    }

    /** The turn index of a slot: how many turn-taking slots come before it, so planned slots do not skip a skill. */
    static int turn(List<String> plan, int slot) {
        if (plan == null) {
            return slot;
        }
        int planned = 0;
        for (int i = 0; i < Math.min(slot, plan.size()); i++) {
            if (!plan.get(i).isEmpty()) {
                planned++;
            }
        }
        return slot - planned;
    }
}
