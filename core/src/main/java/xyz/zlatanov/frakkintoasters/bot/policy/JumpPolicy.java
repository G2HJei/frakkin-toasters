package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceDestinationCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceMissionCardsEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.GasGiantEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RagnarAnchorageEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ReturnAssaultRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/**
 * The jump and the looks at a deck (agents/bots.md, "Policies"): the Admiral's destination by its effect
 * and distance (the effect table's rows), the risks of "Cylon Refinery", "Icy Moon" and "Tylium Planet" by their odds,
 * "Gas Giant"'s viper for fuel, the deck a look goes to, and the order a look leaves the Crisis or Destination Cards
 * in: the humans' best on top. Each is scored for the seat's side ({@link Scored#proposals}), so a hidden Cylon
 * Admiral jumps where it costs the humans a little more than it needs to, never to the worst.
 */
public final class JumpPolicy implements Policy {

    public static final String NAME = "jump";

    private static final Set<Class<? extends Event>> CHOICES = Set.of(ChooseDestinationEvent.class, GasGiantEvent.class,
            RiskShipsEvent.class, RagnarAnchorageEvent.class, ReturnAssaultRaptorEvent.class, LookAtTopCardEvent.class,
            PlaceCrisisCardsEvent.class, PlaceDestinationCardsEvent.class, PlaceMissionCardsEvent.class);

    // what a look at the top card is worth, by the deck: a crisis to prepare for or to put under, a destination for the
    // Admiral once the next jump draws none
    private static final double LOOK_CRISIS      = 0.3;
    private static final double LOOK_DESTINATION = 0.2;
    private static final double LOOK_OTHER       = 0.1;
    // what a Mark VII or an assault raptor is worth more than a plain viper
    private static final double BETTER_FIGHTER   = 0.5;
    // the cards on top are drawn first: each later one counts less
    private static final double LATER            = 0.6;
    // a card the side keeps on top, or puts under, is worth at least this much either way
    private static final double MARGIN           = 0.1;
    // A pilot stays in his assault raptor: ready where the raiders come next, which destroy it only on a 7 or 8, without
    // an action to launch again; flown home he gives up the fighter kept in space. An unmanned one goes to the
    // "Reserves", as the vipers do.
    private static final double RAPTOR_KEPT      = 0.4;
    private static final double RAPTOR_HOME      = 0.05;
    // the distance a human keeps on top: 2 or more, and with 3 left to the final jump only 3, which reaches it
    private static final int    FAR              = 2;
    private static final int    LAST_STRETCH     = 3;
    // The ranks of a Crisis Card a human keeps on top: the distance, the jump icon, a gain of at least GOOD (one and a
    // half resources at 8) whose activation does at most MILD_ACTIVATION (a raider's attack or two).
    private static final double DISTANCE_KEPT    = 3;
    private static final double JUMP_KEPT        = 2;
    private static final double GOOD_KEPT        = 1;
    private static final double GOOD             = 1.5;
    private static final double MILD_ACTIVATION  = 0.5;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val choose = situation.choose();
        if (choose == null) {
            return List.of();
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
                    return List.of();
                }
            }
        }
        if (events.values().stream().allMatch(NoOpEvent.class::isInstance)) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        val looks = new Looks(situation, outcomes);
        for (val entry : events.entrySet()) {
            scored.add(entry.getValue() instanceof NoOpEvent ? Scored.pass(entry.getKey())
                    : Scored.option(entry.getKey(), value(situation, outcomes, looks, entry.getValue())));
        }
        // nobody sees the cards a look puts back, nor the one it looked at
        val unseen = events.values().stream().anyMatch(event -> event instanceof LookAtTopCardEvent
                || event instanceof PlaceCrisisCardsEvent || event instanceof PlaceDestinationCardsEvent
                || event instanceof PlaceMissionCardsEvent);
        final Function<Scored, String> reason =
                each -> events.get(each.option()).getClass().getSimpleName().replace("Event", "");
        return unseen ? Scored.unseen(situation, scored, reason) : Scored.proposals(situation, scored, reason);
    }

    private static double value(Situation situation, Outcomes outcomes, Looks looks, Event event) {
        val weights = situation.tuning().value();
        return switch (event) {
            case NoOpEvent ignored -> 0;
            case ChooseDestinationEvent choice -> outcomes.destination(choice.chosen());
            // "Gas Giant": a viper for 1 fuel, a plain one before a better fighter
            case GasGiantEvent giant -> outcomes.gain(Measure.FUEL, 1) - weights.viper()
                    - (plainViper(situation, giant.viperId()) ? 0 : BETTER_FIGHTER);
            case RiskShipsEvent risk -> risk(situation, outcomes, risk.risk());
            // "Ragnar Anchorage": each ship back in the "Reserves"
            case RagnarAnchorageEvent repair -> repair.vipers() * weights.viper() + repair.raptors() * weights.raptor();
            case ReturnAssaultRaptorEvent home -> piloted(situation, home.shipId()) ? -RAPTOR_KEPT : RAPTOR_HOME;
            case LookAtTopCardEvent look -> looks.look(look.deck());
            case PlaceCrisisCardsEvent place -> ordered(place.top(), looks::crisis);
            case PlaceDestinationCardsEvent place -> ordered(place.top(), looks::destination);
            case PlaceMissionCardsEvent place -> ordered(place.top(), looks::mission);
            default -> Double.NaN;
        };
    }

    private static boolean plainViper(Situation situation, int shipId) {
        return situation.projection().galactica().reserves().stream()
                .anyMatch(ship -> ship.id() == shipId && ship.type() == ShipType.VIPER);
    }

    private static boolean piloted(Situation situation, int shipId) {
        return situation.projection().galactica().ships().stream()
                .anyMatch(ship -> ship.id() == shipId && ship.pilot() != null);
    }

    /**
     * What a look at the top of a deck is worth to the humans, as a human takes it: the Destination deck while the next
     * jump draws from it, its card put under by the distance rule ({@link Looks#keeps}), else the Crisis deck. "Launch
     * Scout" is worth it on the roll that lets it look.
     */
    static double scouting(Situation situation, Outcomes outcomes) {
        val looks = new Looks(situation, outcomes);
        return Math.max(looks.forHumans(DeckId.CRISIS), looks.forHumans(DeckId.DESTINATION));
    }

    /**
     * The looks at the Crisis and Destination decks, read once per answer. A card's value is against what an unseen one
     * would bring: the average Crisis Card, or the average destination of the deck's cards still in it.
     */
    private static final class Looks {

        private final Situation                     situation;
        private final Outcomes                      outcomes;
        private final Map<DestinationCard, Double>  destinations = new EnumMap<>(DestinationCard.class);

        Looks(Situation situation, Outcomes outcomes) {
            this.situation = situation;
            this.outcomes = outcomes;
        }

        // the seat's look: a human's helps the humans, a Cylon's harms them as much
        double look(DeckId deck) {
            val value = forHumans(deck);
            return situation.playing().cylon() ? -value : value;
        }

        // A human looks at the Destination deck while the next jump draws from it: the distance comes first.
        double forHumans(DeckId deck) {
            return switch (deck) {
                case CRISIS -> LOOK_CRISIS;
                case DESTINATION -> jumpDraws() ? LOOK_CRISIS + destinationLook() : LOOK_DESTINATION;
                default -> LOOK_OTHER;
            };
        }

        // after the final jump's distance the next jump draws no Destination Card (rules 12.4.2, 12.4.5)
        private boolean jumpDraws() {
            return left() > 0;
        }

        private int left() {
            return PositionValue.goalDistance(situation.projection().objective()) - situation.projection().distanceTraveled();
        }

        /**
         * Whether a human keeps the destination on top: one that goes 2 or more, and with 3 left to the final jump,
         * only one that goes 3. A Cylon does the opposite.
         */
        boolean keeps(DestinationCard card) {
            val left = left();
            val least = left == LAST_STRETCH ? LAST_STRETCH : Math.min(FAR, Math.max(0, left));
            return card.distance() >= least;
        }

        // The cards the deck still holds: those the fleet jumped to are out.
        private List<DestinationCard> deck() {
            val deck = new ArrayList<DestinationCard>();
            Stream.of(DestinationCard.values()).forEach(card -> deck.addAll(Collections.nCopies(card.copies(), card)));
            situation.projection().destinations().forEach(deck::remove); // one copy for each
            return deck;
        }

        private double value(DestinationCard card) {
            return destinations.computeIfAbsent(card, outcomes::destination);
        }

        // The Admiral draws 2 and jumps to the better one: what the humans gain on average by putting a card under,
        // where the distance rule says so, instead of leaving it to be drawn.
        private double destinationLook() {
            val deck = deck();
            if (deck.size() < 3) {
                return 0;
            }
            double gain = 0;
            for (int i = 0; i < deck.size(); i++) {
                val card = deck.get(i);
                if (keeps(card)) {
                    continue;
                }
                val others = new ArrayList<>(deck);
                others.remove(i);
                double kept = 0;
                double buried = 0;
                int pairs = 0;
                for (int j = 0; j < others.size(); j++) {
                    val first = others.get(j);
                    kept += Math.max(value(card), value(first));
                    for (int k = j + 1; k < others.size(); k++) {
                        buried += Math.max(value(first), value(others.get(k)));
                        pairs++;
                    }
                }
                gain += buried / pairs - kept / (deck.size() - 1);
            }
            return Math.max(0, gain / deck.size());
        }

        // a destination on top against an unseen one: kept or put under by the distance rule
        double destination(DestinationCard card) {
            val deck = deck();
            val average = deck.stream().mapToDouble(this::value).average().orElse(value(card));
            val against = value(card) - average;
            return keeps(card) ? Math.max(against, MARGIN) : Math.min(against, -MARGIN);
        }

        // "The Search for Home" alone stays on top until the fleet has its 2 distance
        double mission(MissionCard card) {
            if (Missions.searching(situation)) {
                return card == MissionCard.THE_SEARCH_FOR_HOME ? DISTANCE_KEPT : -DISTANCE_KEPT;
            }
            return outcomes.prospective(card.skillCheckType(), situation.projection().turn().currentPlayer())
                    - outcomes.value();
        }

        /**
         * A Crisis Card on top, as the humans rank it: first one that brings the fleet distance ("Legendary
         * Discovery"), then one with the jump icon, then one that does the humans good with a mild activation, the
         * better first within each; any other goes under.
         */
        double crisis(CrisisCard card) {
            val effect = outcomes.crisis(card) - outcomes.value();
            val net = effect - activation(card);
            if (card == CrisisCard.LEGENDARY_DISCOVERY) {
                return DISTANCE_KEPT + within(net);
            }
            if (card.prepareForJump()) {
                return JUMP_KEPT + within(net);
            }
            if (effect >= GOOD && activation(card) <= MILD_ACTIVATION) {
                return GOOD_KEPT + within(net);
            }
            return Math.min(-MARGIN, net);
        }

        // the order within a rank, which stays below the next rank up
        private static double within(double net) {
            return Math.clamp(net / 10, -0.45, 0.45);
        }

        // what the card's Cylon activation does by the ships in space (rule 11.5)
        private double activation(CrisisCard card) {
            return RevealedCylonPolicy.fleet(outcomes, switch (card.activation()) {
                case ACTIVATE_RAIDERS -> ShipType.RAIDER;
                case ACTIVATE_HEAVY_RAIDERS -> ShipType.HEAVY_RAIDER;
                case ACTIVATE_BASESTARS -> ShipType.BASESTAR;
                case LAUNCH_RAIDERS -> null;
            });
        }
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
