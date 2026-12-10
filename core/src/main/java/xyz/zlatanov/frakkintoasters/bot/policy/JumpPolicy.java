package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceDestinationCardsEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.GasGiantEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ReturnAssaultRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * The jump and the looks at a deck (bots plan, "Crisis Cards and choices"): the Admiral's destination by its effect
 * and distance (the effect table's rows), the risks of "Cylon Refinery", "Icy Moon" and "Tylium Planet" by their odds,
 * "Gas Giant"'s viper for fuel, the deck a look goes to, and the order a look leaves the Crisis or Destination Cards
 * in: the humans' best on top. Each is picked for the seat's side ({@link Scored#best}), so a hidden Cylon Admiral
 * jumps where it costs the humans a little more than it needs to, never to the worst.
 */
public final class JumpPolicy implements Policy {

    public static final String NAME = "jump";

    private static final Set<Class<? extends Event>> CHOICES = Set.of(ChooseDestinationEvent.class, GasGiantEvent.class,
            RiskShipsEvent.class, ReturnAssaultRaptorEvent.class, LookAtTopCardEvent.class, PlaceCrisisCardsEvent.class,
            PlaceDestinationCardsEvent.class);

    // what a look at the top card is worth, by the deck: a crisis to prepare for, a destination for the Admiral
    private static final double LOOK_CRISIS      = 0.3;
    private static final double LOOK_DESTINATION = 0.2;
    private static final double LOOK_OTHER       = 0.1;
    // the cards on top are drawn first: each later one counts less
    private static final double LATER            = 0.6;
    // an assault raptor flown home lands safe; one that stays in its area is ready, and in reach of the raiders
    private static final double RAPTOR_HOME      = 0.05;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val choose = situation.choose();
        if (choose == null) {
            return Optional.empty();
        }
        val events = new HashMap<Integer, Event>();
        for (int at = 0; at < choose.options().size(); at++) {
            if (situation.dead(at)) {
                continue;
            }
            switch (choose.options().get(at)) {
                case Followup.Single(NoOpEvent event) -> events.put(at, event);
                case Followup.Single(Event event) when CHOICES.contains(event.getClass()) -> events.put(at, event);
                default -> {
                    return Optional.empty();
                }
            }
        }
        if (events.values().stream().allMatch(NoOpEvent.class::isInstance)) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        for (val entry : events.entrySet()) {
            scored.add(Scored.option(entry.getKey(), value(situation, outcomes, entry.getValue())));
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(
                events.get(best.option()).getClass().getSimpleName().replace("Event", "")));
    }

    private static double value(Situation situation, Outcomes outcomes, Event event) {
        val weights = situation.tuning().value();
        return switch (event) {
            case NoOpEvent ignored -> 0;
            case ChooseDestinationEvent choice -> outcomes.destination(choice.chosen());
            // "Gas Giant": a viper of the "Reserves" for 1 fuel
            case GasGiantEvent ignored -> outcomes.gain(Measure.FUEL, 1) - weights.viper();
            case RiskShipsEvent risk -> risk(situation, outcomes, risk.risk());
            case ReturnAssaultRaptorEvent ignored -> RAPTOR_HOME;
            case LookAtTopCardEvent look -> switch (look.deck()) {
                case CRISIS -> LOOK_CRISIS;
                case DESTINATION -> LOOK_DESTINATION;
                default -> LOOK_OTHER;
            };
            case PlaceCrisisCardsEvent place -> ordered(place.top(), outcomes::crisis);
            case PlaceDestinationCardsEvent place -> ordered(place.top(), outcomes::destination);
            default -> Double.NaN;
        };
    }

    // the die's roll of the target or more gains the reward, else the ships are lost (damaged vipers, a raptor destroyed)
    private static double risk(Situation situation, Outcomes outcomes, RiskShipsEvent.Risk risk) {
        val chance = (9 - risk.target()) / 8.0;
        val reward = outcomes.gain(ActionValues.measure(risk.reward()), risk.amount());
        val ships = risk.count() * (risk.vipers() ? situation.tuning().value().viper() : situation.tuning().value().raptor());
        return chance * reward - (1 - chance) * ships;
    }

    // the cards left on top, the first drawn counting most; those to the bottom are gone for a while
    private static <C> double ordered(List<C> top, ToDoubleFunction<C> value) {
        double total = 0;
        double weight = 1;
        for (val card : top == null ? List.<C>of() : top) {
            total += weight * value.applyAsDouble(card);
            weight *= LATER;
        }
        return total;
    }
}
