package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.EventSources;
import xyz.zlatanov.frakkintoasters.event.action.character.AbusePowerChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedLocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.QuarantineChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ReorderTopQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.character.DutifulEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerIntoCheckEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;

import java.util.Optional;
import java.util.Set;

/**
 * What the once-per-game abilities cost to use: what a good use of each brings, more than that at the start of the game,
 * where a better one is still likely to come, and next to nothing at its end, where the miracle token is worth nothing.
 */
final class Miracles {

    private static final double START = 1.3;
    private static final double END   = 0.1;
    // the steps after a use, which has paid for them
    private static final Set<Class<? extends Event>> STEPS = Set.of(FastLearnerIntoCheckEvent.class,
            SkilledPoliticianChoiceEvent.class, AbusePowerChoiceEvent.class, QuarantineChoiceEvent.class,
            OrganizedLocationEvent.class, ReorderTopQuorumCardsEvent.class);

    // the abilities that take a card of the player's hand
    private static final Set<Class<? extends Event>> PAID = Set.of(DutifulEvent.class, PoliticallyAdroitEvent.class);

    private Miracles() {
    }

    /**
     * What the event's use of a once-per-game ability costs its player, 0 for any other event.
     */
    static double keep(Outcomes outcomes, Event event) {
        return ability(event)
                .filter(CharacterAbility::isMiracle)
                .map(ability -> keep(outcomes, ability))
                .orElse(0.0);
    }

    /**
     * Whether the event uses an ability that costs its player nothing: no card and no once-per-game use.
     */
    static boolean free(Event event) {
        return !PAID.contains(event.getClass())
                && ability(event).filter(ability -> !ability.isMiracle()).isPresent();
    }

    // by the event's own source, then by its name
    private static Optional<CharacterAbility> ability(Event event) {
        if (STEPS.contains(event.getClass())) {
            return Optional.empty();
        }
        val source = EventSources.usedWith(event.getClass());
        return source.isPresent() && source.get() instanceof CharacterAbility used ? Optional.of(used)
                : ActionValues.byName(CharacterAbility.class, event);
    }

    static double keep(Outcomes outcomes, CharacterAbility ability) {
        return goodUse(ability) * (START - (START - END) * outcomes.lateness());
    }

    /**
     * What a good use of the ability brings its side, in resources at 8.
     */
    static double goodUse(CharacterAbility ability) {
        return switch (ability) {
            // a jump at once, a check's or a crisis's result, 2 of a resource
            case BLIND_JUMP, BROADCAST, MYSTERIOUS_INTUITION -> 2;
            case SECRET_DESTINY, CHOOSE_A_DIFFERENT_PATH, MORAL_COMPASS, NO_ONE_GETS_LEFT_BEHIND, CAG, SACRIFICE,
                 DISCHARGE_OF_A_FIREARM, DONT_TRUST_ANYONE -> 1.2;
            // the actions of three locations
            case ORGANIZED -> 2.5;
            // a few cards or actions, a title, a player out of the "Brig"
            case RESOLUTE, FAST_LEARNER, LONGSHOT, COMMAND_AUTHORITY, SKILLED_POLITICIAN, COUP,
                 DECLARE_MARTIAL_LAW, ATTORNEY, HUMAN_DELUSION, MODIFICATIONS, METICULOUS, AGGRESSIVE_TACTICS,
                 UNCONVENTIONAL_TACTICS, CRYPTIC_MESSAGE -> 0.8;
            case ESCORT, BLIND_DEVOTION, MANIPULATIVE, ABUSE_POWER, QUARANTINE -> 0.5;
            // what a look tells is worth the most early
            case CYLON_DETECTOR, INFLUENTIAL -> 0.2;
            default -> {
                val tokens = ability.miracleTokens();
                yield tokens * 0.6;
            }
        };
    }
}
