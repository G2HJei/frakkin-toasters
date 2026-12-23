package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaDrawAndResolveCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaPlaySuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CylonFleetEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HubDestroyedEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetLookAtTopCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetLookAtTopDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.ResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.BreedersCanyonCylonEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.OccupationAuthorityCylonEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DetainHumanEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A revealed Cylon's turn (agents/bots.md, "Policies"): he goes to the Cylon location whose action hurts the humans most and
 * takes it. "Caprica" plays his worst Super Crisis Card, or draws two Crisis Cards; the "Cylon Fleet" activates the
 * ships of the type that does the most harm, or launches from the basestars; the "Resurrection Ship" draws a Super
 * Crisis Card when he has none; the "Human Fleet" looks at a deck. Earth's "Hub Destroyed" counts its Super Crisis Card
 * and its "Cylon Fleet" against the cards it costs. On New Caprica's board (rule 9.8) "Occupation Authority" activates the
 * occupation forces toward the ships, "Breeder's Canyon" draws a Crisis Card, the "Shipyard" looks at a ship, and the
 * detain sends a human where an occupation force stands to "Detention" or the "Medical Center".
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
    // "Breeder's Canyon": a Crisis Card, and while Galactica is away the Prepare for Jump step it skips, which a jump
    // icon brings about one time in two
    private static final double CRISIS        = 0.8;
    private static final double JUMP_ICON     = 0.5;
    // the "Shipyard"'s look puts a costly ship where the occupation forces take it first
    private static final double SHIP_LOOK     = 0.15;
    // the occupation forces and their supply (rule A2.5.11)
    private static final int    FORCES        = 4;
    // the detain's roll: 1 to 3 "Detention", 4 to 7 the "Medical Center" (FAQ errata)
    private static final double DETENTION     = 3 / 8.0;
    private static final double MEDICAL       = 4 / 8.0;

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
        val action = Asked.of(situation, ActionEvent.class);
        if (action != null) {
            return act(situation, outcomes, action);
        }
        val move = Asked.of(situation, MoveEvent.class);
        if (move != null) {
            return move(situation, outcomes, move);
        }
        return Optional.empty();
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
        return asked.propose(best, String.format(Locale.ROOT, "%s, %.1f", best.getClass().getSimpleName(), most));
    }

    // To the Cylon location that does the most harm, or stay where he is.
    private static Optional<Proposal> move(Situation situation, Outcomes outcomes, Asked asked) {
        val here = situation.me().location();
        Location best = here;
        double most = here == null ? Double.NEGATIVE_INFINITY : location(situation, outcomes, here);
        for (val location : List.of(Location.CAPRICA, Location.CYLON_FLEET, Location.HUMAN_FLEET,
                Location.RESURRECTION_SHIP, Location.HUB_DESTROYED, Location.OCCUPATION_AUTHORITY,
                Location.BREEDERS_CANYON, Location.SHIPYARD)) {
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
            return asked.propose(new MoveEvent(situation.seat(), best, null), reason);
        }
        val stay = Asked.noOp(situation);
        if (stay != null) {
            return Optional.of(new Proposal(new BotMove.Choose(stay, null), "stays: " + reason));
        }
        return Optional.empty();
    }

    // What the best action at the location does to the humans.
    static double location(Situation situation, Outcomes outcomes, Location location) {
        return switch (location) {
            case CAPRICA -> Math.max(CRISES, heldSuperCrisis(situation, outcomes));
            case CYLON_FLEET -> fleet(outcomes);
            case HUMAN_FLEET -> LOOK;
            case RESURRECTION_SHIP -> resurrection(situation, outcomes);
            case HUB_DESTROYED -> hubDestroyed(situation, outcomes);
            case OCCUPATION_AUTHORITY -> Math.max(occupationAuthority(outcomes), detain(situation, outcomes, location));
            case BREEDERS_CANYON -> Math.max(breedersCanyon(outcomes), detain(situation, outcomes, location));
            case SHIPYARD -> Math.max(SHIP_LOOK, detain(situation, outcomes, location));
            default -> 0;
        };
    }

    // What an action does to the humans; NaN for one the policy doesn't weigh.
    static double harm(Situation situation, Outcomes outcomes, Event event) {
        return switch (event) {
            case CapricaPlaySuperCrisisCardEvent e -> outcomes.value() - outcomes.superCrisis(e.superCrisisCard());
            case CapricaDrawAndResolveCrisisCardsEvent ignored -> CRISES;
            case CylonFleetEvent e -> fleet(outcomes, e.typeToActivate());
            case ResurrectionShipEvent ignored -> resurrection(situation, outcomes);
            case HumanFleetLookAtTopCrisisCardEvent ignored -> LOOK;
            case HumanFleetLookAtTopDestinationCardEvent ignored -> LOOK;
            case HubDestroyedEvent ignored -> hubDestroyed(situation, outcomes);
            case OccupationAuthorityCylonEvent ignored -> occupationAuthority(outcomes);
            case BreedersCanyonCylonEvent ignored -> breedersCanyon(outcomes);
            case ShipyardCylonEvent ignored -> SHIP_LOOK;
            case DetainHumanEvent e -> detain(outcomes, e.targetPlayerNumber());
            default -> Double.NaN;
        };
    }

    // "Occupation Authority": one token activated, the one that harms the humans most, or one placed on a board without
    // any; then one more placed there.
    static double occupationAuthority(Outcomes outcomes) {
        val occupation = outcomes.position().occupation();
        if (occupation == null) {
            return 0;
        }
        if (occupation.authority() + occupation.canyon() + occupation.shipyard() == 0) {
            return -outcomes.gain(occupation.withForces(2, 0, 0), Effect.NONE);
        }
        return Stream.of(Location.OCCUPATION_AUTHORITY, Location.BREEDERS_CANYON, Location.SHIPYARD)
                .mapToDouble(location -> occupationAuthority(outcomes, location))
                .filter(harm -> !Double.isNaN(harm))
                .max().orElse(0);
    }

    /**
     * What the location does with the token of a space activated (rule 8.6.1.2): it goes a step toward the "Shipyard", or
     * leaves it and destroys a ship, a Locked one first; then one more is placed from the supply. NaN without a token.
     */
    static double occupationAuthority(Outcomes outcomes, Location activated) {
        val occupation = outcomes.position().occupation();
        int authority = occupation.authority();
        int canyon = occupation.canyon();
        int shipyard = occupation.shipyard();
        int locked = occupation.locked();
        int prepared = occupation.prepared();
        switch (activated) {
            case OCCUPATION_AUTHORITY -> {
                authority--;
                canyon++;
            }
            case BREEDERS_CANYON -> {
                canyon--;
                shipyard++;
            }
            default -> {
                shipyard--;
                if (locked > 0) {
                    locked--;
                } else if (prepared > 0) {
                    prepared--;
                }
            }
        }
        if (authority < 0 || canyon < 0 || shipyard < 0) {
            return Double.NaN;
        }
        if (authority + canyon + shipyard < FORCES) {
            authority++;
        }
        val lost = occupation.locked() - locked + occupation.prepared() - prepared;
        return -outcomes.gain(occupation.withForces(authority, canyon, shipyard).withShips(locked, prepared), PositionValue.CARGO.times(lost));
    }

    // "Breeder's Canyon": a Crisis Card resolved as "Caprica"'s, and the Prepare for Jump step skipped.
    private static double breedersCanyon(Outcomes outcomes) {
        val occupation = outcomes.position().occupation();
        val delay = occupation != null && occupation.away() ? JUMP_ICON * Math.max(0, outcomes.gain(Measure.JUMP, 1)) : 0;
        return CRISIS + delay;
    }

    // The best detain at the location: a human there, while an occupation force stands there too (rule 14.4.6).
    private static double detain(Situation situation, Outcomes outcomes, Location location) {
        val newCaprica = situation.projection().newCaprica();
        if (newCaprica == null || newCaprica.occupationForces().stream()
                .noneMatch(forces -> forces.location() == location && forces.count() > 0)) {
            return 0;
        }
        return situation.projection().players().stream()
                .filter(player -> player.location() == location && player.number() != situation.seat()
                        && !player.revealedCylon())
                .mapToDouble(player -> detain(outcomes, player.number()))
                .max().orElse(0);
    }

    // What the detain's roll does to the humans: "Detention" as good as the "Brig" on a Cylon, the "Medical Center" as
    // "Sickbay".
    private static double detain(Outcomes outcomes, int target) {
        val detention = outcomes.value(Effect.of(Map.of(Measure.BRIG, 1)), target);
        val medical = outcomes.value(Effect.of(Map.of(Measure.SICKBAY, 1)), target);
        val now = outcomes.value();
        return now - (DETENTION * detention + MEDICAL * medical + (1 - DETENTION - MEDICAL) * now);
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
    static double fleet(Outcomes outcomes, ShipType type) {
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
                .anyMatch(deck -> deck.size() > 0 || deck.discarded());
    }
}
