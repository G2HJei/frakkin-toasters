package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.ActivateOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveToGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceLockedShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.ResistanceBombingsPassEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.CivilianShipStack;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * New Caprica's decisions (rule 14), first policies that read the board as the seat sees it: the Admiral's order to
 * leave, the evacuation's launch area, preparing or evacuating, the moves off the planet, the occupation force
 * destroyed, the Admiral's pass of "Resistance Bombings", and a Cylon's look at a Locked ship. The location actions
 * themselves are {@link ActionValues}', the sends to "Detention" and the "Medical Center" {@link TargetPolicy}'s.
 */
public final class NewCapricaPolicy implements Policy {

    public static final String NAME = "new caprica";

    // the resources by Resource's order, before the ships' cargo that reads them
    private static final int FUEL       = Resource.FUEL.ordinal();
    private static final int MORALE     = Resource.MORALE.ordinal();
    private static final int POPULATION = Resource.POPULATION.ordinal();

    /**
     * The civilian ships' cargo, by resource, the deck's 12 (AllCardsProvider.civilianShipsDeck): the ships of the
     * stacks the seat hasn't seen are some of them.
     */
    private static final int[][] SHIPS = {cargo(0, 0, 0), cargo(0, 0, 0), cargo(0, 0, 2), cargo(0, 0, 2),
            cargo(0, 0, 1), cargo(0, 0, 1), cargo(0, 0, 1), cargo(0, 0, 1), cargo(0, 0, 1), cargo(0, 0, 1),
            cargo(0, 1, 1), cargo(1, 0, 1)};
    private static final double  AVERAGE_CARGO    = 14 / 12.0;
    // the "You Are Not a Cylon" cards (LoyaltyDeckOps.createNotACylon): with their option, 2 Personal Goals on each
    // resource
    private static final double  PLAIN_CARDS      = 18;
    private static final double  PERSONAL_GOALS   = 8;
    private static final double  FINAL_FIVE       = 5;
    private static final double  GOALS_A_RESOURCE = 2;
    // a human Admiral orders once the chance of losing at the order is at most SAFE, as waiting risks more, or at most
    // GAMBLE once a resource is this low
    private static final double  SAFE             = 0.1;
    private static final int     LOW              = 2;
    private static final double  GAMBLE           = 0.35;
    // a Cylon Admiral orders once the order more likely than not costs the humans the game
    private static final double  LIKELY           = 0.5;
    // executing a revealed Cylon sends him to the "Resurrection Ship": a few of his actions lost
    private static final double  CYLON_EXECUTED   = 0.4;
    // among tokens equally worth destroying, the one furthest along the track
    private static final double  ALONG            = 0.001;
    private static final String  ORDERS           = "orders Galactica to leave New Caprica";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val order = order(situation);
        if (order.isPresent()) {
            return order;
        }
        if (situation.decide() != null && situation.decide().action() == MoveFromDetentionEvent.class) {
            val outcomes = new Outcomes(situation);
            val values = new ActionValues(situation, outcomes);
            val scored = situation.decide().answers().events().stream()
                    .map(event -> Scored.submit(event, values.of(event)))
                    .toList();
            return Scored.best(situation, outcomes, scored).map(best -> best.proposal("out of Detention to"));
        }
        if (situation.choose() == null) {
            return Optional.empty();
        }
        val moveAboard = moveToGalactica(situation);
        if (moveAboard.isPresent()) {
            return moveAboard;
        }
        val events = singleEvents(situation);
        if (events.isEmpty()) {
            return Optional.empty();
        }
        if (events.stream().allMatch(event -> event instanceof EvacuateCivilianShipEvent
                || event instanceof PrepareCivilianShipEvent)) {
            val outcomes = new Outcomes(situation);
            val values = new ActionValues(situation, outcomes);
            return pick(situation, outcomes, events, values::of, "the ship's best way off the planet");
        }
        if (events.stream().allMatch(ActivateOccupationForceEvent.class::isInstance)) {
            val outcomes = new Outcomes(situation);
            return pick(situation, outcomes, events,
                    event -> -RevealedCylonPolicy.occupationAuthority(outcomes, ((ActivateOccupationForceEvent) event).location()),
                    "the occupation force that costs the fleet most");
        }
        if (events.stream().allMatch(DestroyOccupationForceEvent.class::isInstance)) {
            val outcomes = new Outcomes(situation);
            val values = new ActionValues(situation, outcomes);
            return pick(situation, outcomes, events, event -> {
                val location = ((DestroyOccupationForceEvent) event).location();
                return values.forceGone(location) + ALONG * along(situation, location);
            }, "the occupation force furthest toward the ships");
        }
        if (events.stream().allMatch(event -> event instanceof ResistanceBombingsPassEvent
                || event instanceof NoOpEvent)) {
            val outcomes = new Outcomes(situation);
            val values = new ActionValues(situation, outcomes);
            return pick(situation, outcomes, events, event -> bombings(situation, outcomes, values, event),
                    "Resistance Bombings' pass");
        }
        if (events.stream().allMatch(PlaceLockedShipEvent.class::isInstance)) {
            return Optional.of(placeLocked(situation, events));
        }
        return Optional.empty();
    }

    // The order when it is listed, in the Action step's decision or in the decision of an option that asks it, and the
    // Admiral gives it now.
    private static Optional<Proposal> order(Situation situation) {
        if (situation.decide() != null) {
            return orderIn(situation.decide().answers())
                    .filter(event -> leaves(situation))
                    .map(event -> new Proposal(new BotMove.Submit(event), ORDERS));
        }
        if (situation.choose() == null) {
            return Optional.empty();
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            val answers = situation.optionAnswers(option);
            if (answers.isPresent() && orderIn(answers.get()).isPresent()) {
                val chosen = option;
                return orderIn(answers.get())
                        .filter(event -> leaves(situation))
                        .map(event -> new Proposal(new BotMove.Choose(chosen, event), ORDERS));
            }
        }
        return Optional.empty();
    }

    private static Optional<Event> orderIn(LegalAnswers answers) {
        return answers.events().stream().filter(OrderGalacticaToLeaveEvent.class::isInstance).findFirst();
    }

    /**
     * Whether the Admiral orders Galactica to leave now (rule 14.6): a human one when what stays behind hardly costs the
     * game, as waiting only risks it, or when a resource is low and the order likely wins; a Cylon one as soon as it
     * more likely than not costs the game.
     */
    static boolean leaves(Situation situation) {
        val chance = losingChance(situation);
        if (situation.playing().cylon()) {
            return chance >= LIKELY;
        }
        return chance <= SAFE || chance <= GAMBLE && lowest(situation) <= LOW;
    }

    /**
     * The chance that the order empties a resource: the ships of both stacks destroyed with their cargo, those the seat
     * hasn't seen any of the deck's it hasn't, 1 morale for each human executed on the planet, and then the unrevealed
     * Personal Goals (rule 16.2), the seat's own as it holds them and each card of the others by their share of the
     * "You Are Not a Cylon" cards.
     */
    static double losingChance(Situation situation) {
        val newCaprica = situation.projection().newCaprica();
        if (newCaprica == null || newCaprica.step() != NewCapricaStep.GALACTICA_IN_ORBIT) {
            return 1;
        }
        val galactica = situation.projection().galactica();
        val left = new int[]{galactica.fuel(), galactica.food(), galactica.morale(), galactica.population()};
        val pool = new ArrayList<int[]>(List.of(SHIPS));
        var unseen = 0;
        for (val stack : List.of(newCaprica.lockedShips(), newCaprica.preparedShips())) {
            val known = known(stack);
            unseen += Math.max(0, stack.size() - known.size());
            for (val ship : known) {
                val cargo = cargo(ship.cargo().fuel(), ship.cargo().morale(), ship.cargo().population());
                spend(left, cargo, 1);
                pool.stream().filter(candidate -> Arrays.equals(candidate, cargo)).findFirst().ifPresent(pool::remove);
            }
        }
        var unknownCards = 0;
        for (val player : situation.projection().players()) {
            if (player.revealedCylon() || player.eliminated() || player.character() == null) {
                continue;
            }
            if (Position.human(player) && onNewCaprica(player)) {
                left[MORALE]--;
            }
            val cards = player.loyaltyCards().cards();
            if (cards == null) {
                unknownCards += player.loyaltyCards().count();
                continue;
            }
            for (val card : cards) {
                if (card.personalGoalResource() != null) {
                    left[card.personalGoalResource().ordinal()]--;
                }
            }
        }
        val survives = new double[2];
        drawn(pool, 0, Math.min(unseen, pool.size()), left, unknownCards,
                goalOnResource(situation.projection().options()), survives);
        return survives[1] == 0 ? 1 : 1 - survives[0] / survives[1];
    }

    private static int[] cargo(int fuel, int morale, int population) {
        val cargo = new int[4];
        cargo[FUEL] = fuel;
        cargo[MORALE] = morale;
        cargo[POPULATION] = population;
        return cargo;
    }

    private static void spend(int[] left, int[] cargo, int sign) {
        for (int i = 0; i < left.length; i++) {
            left[i] -= sign * cargo[i];
        }
    }

    // Every way to draw the unseen ships from the pool: survives[0] adds up the chance that the Personal Goals leave
    // every resource above 0 after each, survives[1] counts them.
    private static void drawn(List<int[]> pool, int from, int toDraw, int[] left, int unknownCards, double goal,
                              double[] survives) {
        if (toDraw == 0) {
            var chance = 1.0;
            for (val level : left) {
                chance *= atMost(unknownCards, level - 1, goal);
            }
            survives[0] += chance;
            survives[1]++;
            return;
        }
        for (int i = from; i <= pool.size() - toDraw; i++) {
            spend(left, pool.get(i), 1);
            drawn(pool, i + 1, toDraw - 1, left, unknownCards, goal, survives);
            spend(left, pool.get(i), -1);
        }
    }

    // The chance that a "You Are Not a Cylon" card is a Personal Goal on a given resource.
    private static double goalOnResource(GameOptions options) {
        return options.personalGoals()
                ? GOALS_A_RESOURCE / (PLAIN_CARDS + PERSONAL_GOALS + (options.finalFive() ? FINAL_FIVE : 0))
                : 0;
    }

    // The chance that at most so many of the cards are Personal Goals on one resource.
    private static double atMost(int cards, int most, double goal) {
        if (most < 0) {
            return 0;
        }
        double chance = 0;
        double term = Math.pow(1 - goal, cards);
        for (int k = 0; k <= Math.min(most, cards); k++) {
            chance += term;
            term *= (cards - k) / (k + 1.0) * goal / (1 - goal);
        }
        return Math.min(1, chance);
    }

    private static List<ShipProjection> known(CivilianShipStack stack) {
        val ships = stack.ships() != null ? stack.ships() : stack.known();
        return ships.stream().filter(ship -> ship.cargo() != null).toList();
    }

    private static int lowest(Situation situation) {
        val resources = situation.projection().galactica();
        return Math.min(Math.min(resources.fuel(), resources.food()),
                Math.min(resources.morale(), resources.population()));
    }

    private static boolean onNewCaprica(PlayerProjection player) {
        return player.location() != null && LocationsArea.NEW_CAPRICA.locations().contains(player.location());
    }

    // The "Shipyard"'s move aboard after an evacuation, or staying: by where it lands and what staying behind costs.
    private static Optional<Proposal> moveToGalactica(Situation situation) {
        val asked = Asked.of(situation, MoveToGalacticaEvent.class);
        val stay = Asked.noOp(situation);
        if (asked == null || stay == null || asked.answers().events().isEmpty()) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val values = new ActionValues(situation, outcomes);
        val scored = new ArrayList<Scored>();
        scored.add(Scored.option(stay, 0));
        for (val event : asked.answers().events()) {
            scored.add(new Scored(asked.option(), event, values.of(event)));
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal("aboard Galactica or not"));
    }

    // The location's place on the occupation forces' track, which the projection lists in its order.
    private static int along(Situation situation, Location location) {
        val track = situation.projection().newCaprica().occupationForces();
        for (int place = 0; place < track.size(); place++) {
            if (track.get(place).location() == location) {
                return place;
            }
        }
        return 0;
    }

    // "Resistance Bombings"' pass (rule A2.3.11.1): 1 morale for a revealed Cylon executed or for 2 occupation forces
    // destroyed, the furthest along first.
    private static double bombings(Situation situation, Outcomes outcomes, ActionValues values, Event event) {
        if (!(event instanceof ResistanceBombingsPassEvent pass)) {
            return 0;
        }
        val morale = outcomes.gain(Measure.MORALE, -1);
        if (pass.targetPlayerNumber() != null) {
            return morale + CYLON_EXECUTED * (2 * outcomes.cylon(pass.targetPlayerNumber()) - 1);
        }
        return morale + values.forcesGone(2);
    }

    // "Shipyard"'s Cylon Action (rule 9.8): the ship looked at goes on top of the Locked stack, where an occupation
    // force leaving the "Shipyard" destroys it first, when it costs more than the average one; else to the bottom.
    private static Proposal placeLocked(Situation situation, List<Event> events) {
        val cylon = situation.playing().cylon();
        int best = 0;
        double most = Double.NEGATIVE_INFINITY;
        for (int option = 0; option < events.size(); option++) {
            val place = (PlaceLockedShipEvent) events.get(option);
            val top = place.top() != null;
            val ship = top ? place.top() : place.bottom();
            val dear = cost(ship) - AVERAGE_CARGO;
            val value = (top ? dear : -dear) * (cylon ? 1 : -1);
            if (value > most) {
                best = option;
                most = value;
            }
        }
        return new Proposal(new BotMove.Choose(best, null), "puts the ship where it serves its side");
    }

    private static double cost(CivilianShip ship) {
        return ship == null ? 0 : ship.fuelCost() + ship.moraleCost() + ship.populationCost();
    }

    private static Optional<Proposal> pick(Situation situation, Outcomes outcomes, List<Event> events,
                                           ToDoubleFunction<Event> score, String reason) {
        val scored = new ArrayList<Scored>();
        for (int option = 0; option < events.size(); option++) {
            if (!situation.dead(option)) {
                scored.add(Scored.option(option, score.applyAsDouble(events.get(option))));
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(reason));
    }

    // The events of a choice's options, each a single one; empty for anything else.
    private static List<Event> singleEvents(Situation situation) {
        val events = new ArrayList<Event>();
        for (val option : situation.choose().options()) {
            if (!(option instanceof Followup.Single(Event event))) {
                return List.of();
            }
            events.add(event);
        }
        return events;
    }
}
