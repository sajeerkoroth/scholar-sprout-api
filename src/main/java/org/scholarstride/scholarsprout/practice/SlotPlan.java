package org.scholarstride.scholarsprout.practice;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.scholarstride.scholarsprout.mastery.Forgetting;

/**
 * Planned slots of a session (docs#35), stored in learner.practice_session.slot_plan: per slot from 0 either
 * {@code ROLE:skill_code} or {@code ""} for the session's own turn-taking. A slot past the end, or a planned skill
 * with nothing left to serve, falls back to turn-taking as a PRACTICE item. An entry may name one fact of the skill
 * ({@code ROLE:skill_code@atom}, docs#64); when that fact cannot be made, any item of the skill is served.
 * An entry of a lesson's check may name a written question instead ({@code ROLE:skill_code#id/version}, docs#184).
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

    /** A written question, with the version that was newest when the plan was made. */
    record Written(UUID id, int version) {
    }

    /** One planned slot; {@code hintFirst} opens the item with its hint shown (refresher, Power-up start). */
    record Planned(Role role, String skillCode, String atom, boolean hintFirst, Written written) {

        Planned(Role role, String skillCode, String atom, boolean hintFirst) {
            this(role, skillCode, atom, hintFirst, null);
        }

        Planned(Role role, String skillCode, boolean hintFirst) {
            this(role, skillCode, null, hintFirst);
        }

        String encode() {
            return role.name() + (hintFirst ? "+HINT" : "") + ":" + skillCode + (atom == null ? "" : "@" + atom)
                + (written == null ? "" : "#" + written.id() + "/" + written.version());
        }

        static Optional<Planned> decode(String entry) {
            if (entry == null || entry.isEmpty()) {
                return Optional.empty();
            }
            int colon = entry.indexOf(':');
            String head = entry.substring(0, colon);
            boolean hint = head.endsWith("+HINT");
            Role role = Role.valueOf(hint ? head.substring(0, head.length() - 5) : head);
            String skill = entry.substring(colon + 1);
            int at = skill.indexOf('@');
            int hash = skill.indexOf('#');
            if (at < 0 && hash >= 0) {
                int slash = skill.indexOf('/', hash);
                return Optional.of(new Planned(role, skill.substring(0, hash), null, hint, new Written(
                    UUID.fromString(skill.substring(hash + 1, slash)), Integer.parseInt(skill.substring(slash + 1)))));
            }
            return Optional.of(at < 0 ? new Planned(role, skill, hint)
                : new Planned(role, skill.substring(0, at), skill.substring(at + 1), hint));
        }
    }

    static final String TURN = "";

    /** Whether an entry can name this atom: plans are stored and read back as a comma-separated list. */
    static boolean storable(String atom) {
        return !atom.contains(",");
    }

    /**
     * A slot for a skill as the child stands on it: a skill that needs a review gets one ({@code earlier} counts its
     * slots before this one), a Rusty one opening with the hint; any other slot is ordinary practice.
     */
    static Planned forState(Forgetting.State state, String skill, String atom, int earlier) {
        Role role = earlier >= Forgetting.SKILL_REVIEW_ITEMS ? Role.PRACTICE : switch (state) {
            case DUE -> Role.REVIEW;
            case RUSTY, RELEARNING -> Role.REFRESHER;
            case NEW, LEARNING, MASTERED -> Role.PRACTICE;
        };
        return new Planned(role, skill, atom, role == Role.REFRESHER && earlier == 0);
    }

    private SlotPlan() {
    }

    /** The written questions a plan names, as "id/version". */
    static List<String> written(List<String> plan) {
        return plan == null ? List.of() : plan.stream().map(Planned::decode).flatMap(Optional::stream)
            .map(Planned::written).filter(Objects::nonNull).map(w -> w.id() + "/" + w.version()).toList();
    }

    /** The planned slot, if any. */
    static Optional<Planned> at(List<String> plan, int slot) {
        return plan == null || slot >= plan.size() ? Optional.empty() : Planned.decode(plan.get(slot));
    }

    /**
     * The turn index of a slot: how many turn-taking slots come before it, so planned slots do not skip a skill. A plan
     * with no turn-taking slot (a Mix that follows a book, docs#122) counts Power-up slots instead: when the Power-up is
     * over, the slots it leaves take turns rather than all asking the first skill.
     */
    static int turn(List<String> plan, int slot) {
        if (plan == null) {
            return slot;
        }
        boolean noTurns = plan.stream().noneMatch(String::isEmpty);
        int planned = 0;
        for (int i = 0; i < Math.min(slot, plan.size()); i++) {
            if (noTurns ? !plan.get(i).startsWith(Role.POWER_UP.name()) : !plan.get(i).isEmpty()) {
                planned++;
            }
        }
        return slot - planned;
    }
}
