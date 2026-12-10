package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaDrawAndResolveCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaPlaySuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CylonFleetEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HubDestroyedEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetLookAtTopCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetLookAtTopDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.ResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A revealed Cylon's turn (bots plan, "The turn"): he goes to the Cylon location whose action hurts the humans most and
 * takes it. "Caprica" plays his worst Super Crisis Card, or draws two Crisis Cards; the "Cylon Fleet" activates the
 * ships of the type that does the most harm, or launches from the basestars; the "Resurrection Ship" draws a Super
 * Crisis Card when he has none; the "Human Fleet" looks at a deck. Earth's "Hub Destroyed" counts its Super Crisis Card
 * and its "Cylon Fleet" against the cards it costs.
 */
public final class RevealedCylonPolicy implements Policy {

    public static final String NAME = "cylon turn";

    // what the worse of two Crisis Cards does to the humans, about a section's effect
    private static final double CRISES        = 1.2;
    // what a ship's activation does: a raider's attack, a heavy raider's boarding, a basestar's attack on Galactica
    private static final double RAIDER        = 0.25;
    private static final double HEAVY_RAIDER  = 0.6;
    private static final double CENTURIONS    = 0.8;
    private static final double BASESTAR      = 1;
    // the raiders' attacks count more with civilian ships to hit
    private static final double CIVILIANS     = 1.5;
    // a basestar's launch: 2 raiders and a heavy raider
    private static final double LAUNCH        = 2 * 0.15 + 0.3;
    // a Super Crisis Card drawn for later is worth part of one played now
    private static final double LATER         = 0.6;
    // what the "Human Fleet"'s look and its 2 Skill Cards do
    private static final double LOOK          = 0.4;
    // what "Hub Destroyed"'s 3 Skill Cards are worth to him
    private static final double HUB_CARDS     = 0.6;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        if (situation.side() != Side.REVEALED_CYLON) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val action = asked(situation, ActionEvent.class);
        if (action != null) {
            return act(situation, outcomes, action);
        }
        val move = asked(situation, MoveEvent.class);
        if (move != null) {
            return move(situation, outcomes, move);
        }
        return Optional.empty();
    }

    private record Asked(Integer option, LegalAnswers answers) {
    }

    // The decision the seat is asked, or the option of its choice that asks it.
    private static Asked asked(Situation situation, Class<? extends Event> action) {
        if (situation.decide() != null) {
            return situation.decide().action() == action ? new Asked(null, situation.decide().answers()) : null;
        }
        if (situation.choose() == null) {
            return null;
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.choose().options().get(option) instanceof Followup.Single(PlayerDecisionEvent<?> decision)
                    && decision.action() == action && !situation.dead(option)) {
                val answers = situation.optionAnswers(option);
                if (answers.isPresent()) {
                    return new Asked(option, answers.get());
                }
            }
        }
        return null;
    }

    private static Optional<Proposal> act(Situation situation, Outcomes outcomes, Asked asked) {
        Event best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (val event : asked.answers().events()) {
            val harm = harm(situation, outcomes, event) + outcomes.noise();
            if (!Double.isNaN(harm) && harm > most) {
                most = harm;
                best = event;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        val reason = String.format(Locale.ROOT, "%s, %.1f", best.getClass().getSimpleName(), most);
        val move = asked.option() == null ? new BotMove.Submit(best) : new BotMove.Choose(asked.option(), best);
        return Optional.of(new Proposal(move, reason));
    }

    // To the Cylon location that does the most harm, or stay where he is.
    private static Optional<Proposal> move(Situation situation, Outcomes outcomes, Asked asked) {
        val here = situation.me().location();
        Location best = here;
        double most = here == null ? Double.NEGATIVE_INFINITY : location(situation, outcomes, here);
        for (val location : List.of(Location.CAPRICA, Location.CYLON_FLEET, Location.HUMAN_FLEET,
                Location.RESURRECTION_SHIP, Location.HUB_DESTROYED)) {
            if (location == here || !asked.answers().covers(new MoveEvent(situation.seat(), location, null))) {
                continue;
            }
            val harm = location(situation, outcomes, location);
            if (harm > most) {
                most = harm;
                best = location;
            }
        }
        val reason = String.format(Locale.ROOT, "%s, %.1f", best, most);
        if (best != here) {
            val event = new MoveEvent(situation.seat(), best, null);
            val move = asked.option() == null ? new BotMove.Submit(event) : new BotMove.Choose(asked.option(), event);
            return Optional.of(new Proposal(move, reason));
        }
        if (situation.choose() == null) {
            return Optional.empty();
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.choose().options().get(option) instanceof Followup.Single(NoOpEvent ignored)) {
                return Optional.of(new Proposal(new BotMove.Choose(option, null), "stays: " + reason));
            }
        }
        return Optional.empty();
    }

    // What the best action at the location does to the humans.
    private static double location(Situation situation, Outcomes outcomes, Location location) {
        return switch (location) {
            case CAPRICA -> Math.max(CRISES, heldSuperCrisis(situation, outcomes));
            case CYLON_FLEET -> fleet(outcomes);
            case HUMAN_FLEET -> LOOK;
            case RESURRECTION_SHIP -> resurrection(situation, outcomes);
            case HUB_DESTROYED -> hubDestroyed(situation, outcomes);
            default -> 0;
        };
    }

    // What an action does to the humans; NaN for one the policy doesn't weigh.
    private static double harm(Situation situation, Outcomes outcomes, Event event) {
        return switch (event) {
            case CapricaPlaySuperCrisisCardEvent e -> outcomes.value() - outcomes.superCrisis(e.superCrisisCard());
            case CapricaDrawAndResolveCrisisCardsEvent ignored -> CRISES;
            case CylonFleetEvent e -> fleet(outcomes, e.typeToActivate());
            case ResurrectionShipEvent ignored -> resurrection(situation, outcomes);
            case HumanFleetLookAtTopCrisisCardEvent ignored -> LOOK;
            case HumanFleetLookAtTopDestinationCardEvent ignored -> LOOK;
            case HubDestroyedEvent ignored -> hubDestroyed(situation, outcomes);
            default -> Double.NaN;
        };
    }

    private static double heldSuperCrisis(Situation situation, Outcomes outcomes) {
        val held = situation.me().superCrisisCards().cards();
        if (held == null || held.isEmpty()) {
            return 0;
        }
        double most = 0;
        for (val card : held) {
            most = Math.max(most, outcomes.value() - outcomes.superCrisis(card));
        }
        return most;
    }

    private static double fleet(Outcomes outcomes) {
        double most = fleet(outcomes, null);
        for (val type : List.of(ShipType.RAIDER, ShipType.HEAVY_RAIDER, ShipType.BASESTAR)) {
            most = Math.max(most, fleet(outcomes, type));
        }
        return most;
    }

    /**
     * What activating the ships of a type does, or with {@code null} the basestars' launch.
     */
    private static double fleet(Outcomes outcomes, ShipType type) {
        val position = outcomes.position();
        val basestars = position.level(Measure.BASESTARS);
        if (type == null) {
            return basestars * LAUNCH;
        }
        return switch (type) {
            case RAIDER -> position.level(Measure.RAIDERS) * RAIDER * (position.civiliansInSpace() > 0 ? CIVILIANS : 1);
            case HEAVY_RAIDER -> position.level(Measure.HEAVY_RAIDERS) * HEAVY_RAIDER
                    + (position.level(Measure.CENTURIONS) > 0 ? CENTURIONS : 0);
            case BASESTAR -> basestars * BASESTAR;
            default -> 0;
        };
    }

    // A Super Crisis Card for later, when he holds none and the deck has one.
    private static double resurrection(Situation situation, Outcomes outcomes) {
        val held = situation.me().superCrisisCards().count();
        return held == 0 && superCrisisLeft(situation) ? LATER * outcomes.superCrisisWorth() : 0;
    }

    private static double hubDestroyed(Situation situation, Outcomes outcomes) {
        val card = superCrisisLeft(situation) ? outcomes.superCrisisWorth() : 0;
        return situation.me().skillCards().count() < 3 ? 0 : card + fleet(outcomes) - HUB_CARDS;
    }

    private static boolean superCrisisLeft(Situation situation) {
        return situation.projection().decks().stream()
                .filter(deck -> deck.deck() == DeckId.SUPER_CRISIS)
                .anyMatch(deck -> deck.size() + deck.discardSize() > 0);
    }
}
