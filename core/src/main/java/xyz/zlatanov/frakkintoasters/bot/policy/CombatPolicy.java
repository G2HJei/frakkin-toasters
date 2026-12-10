package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.event.AttackViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.MoveCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.character.EscortEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaiderAreaEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageChosenViperEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamagePegasusEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Cargo;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The choices of combat (agents/bots.md, "Policies"): where a civilian ship is placed and which one is lost, which ship takes
 * a hit, which viper a raider attacks or is damaged, which area's raiders activate first, where a civilian ship moves,
 * "Escort" and the nuke's basestar. Each is scored by what it costs the humans, read from the board ({@link Board}),
 * and picked for the seat's side ({@link Scored#best}).
 */
public final class CombatPolicy implements Policy {

    public static final String NAME = "combat";

    private static final Set<Class<? extends Event>> CHOICES = Set.of(ActivateRaiderAreaEvent.class,
            DamageGalacticaEvent.class, DamagePegasusEvent.class, DestroyCivilianShipEvent.class, EscortEvent.class,
            DamageChosenViperEvent.class, AttackViperEvent.class, MoveCivilianShipEvent.class, NukeBasestarEvent.class);

    // an unseen civilian ship: the deck's 12 ships hold 12 population, 1 fuel and 1 morale
    private static final Cargo   AVERAGE_CARGO  = new Cargo(0, 0, 1);
    private static final double  AVERAGE_OTHER  = 1 / 12.0;
    // "Escort" is once per game, and its viper is destroyed
    private static final double  MIRACLE        = 0.6;
    // a viper already in space, where it is needed, over one of the "Reserves"
    private static final double  IN_SPACE       = 0.3;
    // a raider's attack on a viper: a hit on a Mark II at 5+, on a Mark VII at 6+; a piloted viper's pilot goes to
    // "Sickbay"
    private static final double  HIT_MARK_II    = 4 / 8.0;
    private static final double  HIT_MARK_VII   = 3 / 8.0;
    private static final double  PILOT_HIT      = 0.6;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            return decide.action() == PlaceCivilianShipEvent.class ? place(situation, decide.answers().events())
                    : Optional.empty();
        }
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
        val board = Board.of(situation.projection(), situation.tuning().value());
        val scored = new ArrayList<Scored>();
        for (val entry : events.entrySet()) {
            scored.add(Scored.option(entry.getKey(), value(situation, outcomes, board, entry.getValue())));
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(
                events.get(best.option()).getClass().getSimpleName().replace("Event", "")));
    }

    private static double value(Situation situation, Outcomes outcomes, Board board, Event event) {
        return switch (event) {
            case NoOpEvent ignored -> 0;
            // the area whose raiders threaten least goes first: those moving on into an area still to come don't act
            // there again
            case ActivateRaiderAreaEvent area -> -board.danger(area.area());
            case DamageGalacticaEvent ignored -> outcomes.gain(Measure.GALACTICA_DAMAGE, 1);
            case DamagePegasusEvent ignored -> outcomes.gain(Measure.PEGASUS_DAMAGE, 1);
            case DestroyCivilianShipEvent destroy -> -lost(outcomes, board.ship(destroy.shipId()).orElse(null));
            case EscortEvent escort -> -situation.tuning().value().viper()
                    - (board.ship(escort.viperId()).isPresent() ? IN_SPACE : 0) - MIRACLE;
            case DamageChosenViperEvent damage -> -viperWorth(situation, board, damage.humanFighterId());
            case AttackViperEvent attack -> -attacked(situation, board, attack.humanFighterId());
            case MoveCivilianShipEvent move -> civilianThreat(board, move.location())
                    - board.ship(move.civilianShipId()).map(ship -> civilianThreat(board, ship.location())).orElse(0.0);
            case NukeBasestarEvent nuke -> board.ship(nuke.basestarId()).map(board::kill).orElse(0.0);
            default -> Double.NaN;
        };
    }

    /**
     * What losing the civilian ship costs the humans: its cargo, or the average one when the seat hasn't seen it.
     */
    static double lost(Outcomes outcomes, ShipProjection ship) {
        val cargo = ship == null || ship.cargo() == null ? AVERAGE_CARGO : ship.cargo();
        val other = ship == null || ship.cargo() == null ? AVERAGE_OTHER : 0;
        return -outcomes.gain(Effect.of(Map.of(Measure.FUEL, -(cargo.fuel() + other),
                Measure.MORALE, -(cargo.morale() + other), Measure.POPULATION, -cargo.population(),
                Measure.CIVILIAN_SHIPS, -1)));
    }

    // what the raiders beside it that no fighter holds off do to the ship: the more of them, the likelier its loss
    private static double civilianThreat(Board board, Location area) {
        return area == null ? 0 : -board.civilianThreat() * board.looseRaiders(area);
    }

    // the viper as a fighter, its pilot sent to "Sickbay" if it has one
    private static double viperWorth(Situation situation, Board board, int fighterId) {
        val viper = board.ship(fighterId).orElse(null);
        if (viper == null) {
            return situation.tuning().value().viper();
        }
        val near = viper.location() == null ? 0 : board.danger(viper.location()) * 0.2;
        return situation.tuning().value().viper() + near + (viper.pilot() == null ? 0 : PILOT_HIT);
    }

    private static double attacked(Situation situation, Board board, int fighterId) {
        val viper = board.ship(fighterId).orElse(null);
        val hit = viper != null && viper.type() == ShipType.VIPER_MARK_VII ? HIT_MARK_VII : HIT_MARK_II;
        return hit * viperWorth(situation, board, fighterId);
    }

    // The civilian ship goes where the raiders threaten it least, far from them.
    private static Optional<Proposal> place(Situation situation, List<Event> events) {
        val outcomes = new Outcomes(situation);
        val board = Board.of(situation.projection(), situation.tuning().value());
        val scored = new ArrayList<Scored>();
        for (val event : events) {
            if (event instanceof PlaceCivilianShipEvent place && place.location() != null) {
                scored.add(Scored.submit(place, civilianThreat(board, place.location())
                        - 0.3 * board.count(place.location(), ShipType.HEAVY_RAIDER)
                        - 0.2 * board.count(place.location(), ShipType.BASESTAR)
                        + 0.1 * board.fighters(place.location())
                        - 0.15 * board.count(place.location(), ShipType.CIVILIAN)));
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal("places a civilian ship"));
    }
}
