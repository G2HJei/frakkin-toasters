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
import xyz.zlatanov.frakkintoasters.event.crossroads.ScanRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamagePilesEvent;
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
import java.util.Set;
import java.util.function.Function;

/**
 * The choices of combat (agents/bots.md, "Policies"): where a civilian ship is placed and which one is lost, which ship takes
 * a hit, which viper a raider attacks or is damaged, which area's raiders activate first, where a civilian ship moves,
 * "Escort" and the nuke's basestar. Each is scored by what it costs the humans, read from the board ({@link Board}),
 * and scored for the seat's side ({@link Scored#proposals}).
 */
public final class CombatPolicy implements Policy {

    public static final String NAME = "combat";

    private static final Set<Class<? extends Event>> CHOICES = Set.of(ActivateRaiderAreaEvent.class,
            DamageGalacticaEvent.class, DamagePegasusEvent.class, DestroyCivilianShipEvent.class, EscortEvent.class,
            DamageChosenViperEvent.class, AttackViperEvent.class, MoveCivilianShipEvent.class, NukeBasestarEvent.class,
            ScanRaidersEvent.class, CylonPowerDamagePilesEvent.class);
    private static final Set<Class<? extends Event>> EXCUSABLE = Set.of(ScanRaidersEvent.class,
            CylonPowerDamagePilesEvent.class);

    // an unseen civilian ship: the deck's 12 ships hold 12 population, 1 fuel and 1 morale
    private static final Cargo   AVERAGE_CARGO  = new Cargo(0, 0, 1);
    private static final double  AVERAGE_OTHER  = 1 / 12.0;
    // a viper already in space, where it is needed, over one of the "Reserves"
    private static final double  IN_SPACE       = 0.3;
    // a raider's attack on a viper: a hit on a Mark II at 5+, on a Mark VII at 6+; a piloted viper's pilot goes to
    // "Sickbay"
    private static final double  HIT_MARK_II    = 4 / 8.0;
    private static final double  HIT_MARK_VII   = 3 / 8.0;
    private static final double  PILOT_HIT      = 0.6;
    // where the CAG places a civilian ship the raiders reach alike, the best first: 1 to 4, then 5-6 and 7-8, where the
    // placement die puts twice the Cylon Fleet board's ships and whose ships an empty supply moves to the main board
    // first (rules 11.4.1.1, 11.4.1.2)
    private static final List<Location> PLACING_ORDER = List.of(Location.GALACTICA_SPACE_1,
            Location.GALACTICA_SPACE_2, Location.GALACTICA_SPACE_3, Location.GALACTICA_SPACE_4,
            Location.GALACTICA_SPACE_5_6, Location.GALACTICA_SPACE_7_8);
    private static final double  PLACING_STEP   = 0.01;
    private static final double  PEGASUS_TOKEN  = 0.5;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            return decide.action() == PlaceCivilianShipEvent.class ? place(situation, decide.answers().events())
                    : List.of();
        }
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
        val board = Board.of(situation.projection(), situation.tuning().value());
        val scored = new ArrayList<Scored>();
        for (val entry : events.entrySet()) {
            scored.add(entry.getValue() instanceof NoOpEvent ? Scored.pass(entry.getKey())
                    : Scored.option(entry.getKey(), value(situation, outcomes, board, entry.getValue()))
                    .own(-Miracles.keep(outcomes, entry.getValue())));
        }
        final Function<Scored, String> reason =
                each -> events.get(each.option()).getClass().getSimpleName().replace("Event", "");
        return events.values().stream().anyMatch(event -> EXCUSABLE.contains(event.getClass()))
                ? Scored.excusable(situation, outcomes, scored, reason) : Scored.proposals(situation, scored, reason);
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
                    - (board.ship(escort.viperId()).isPresent() ? IN_SPACE : 0);
            case DamageChosenViperEvent damage -> -viperWorth(situation, board, damage.humanFighterId());
            case AttackViperEvent attack -> -attacked(situation, board, attack.humanFighterId());
            case MoveCivilianShipEvent move -> board.ship(move.civilianShipId())
                    .map(ship -> board.moveCivilian(ship, move.location())).orElse(0.0);
            case NukeBasestarEvent nuke -> board.ship(nuke.basestarId()).map(board::kill).orElse(0.0);
            // "Scanned": a raider off the board, the one that threatens the civilian ships most
            case ScanRaidersEvent scan -> raiderGone(board, scan.area());
            // Pegasus' tokens cost the humans less than Galactica's; a revealed Cylon picks Galactica's
            case CylonPowerDamagePilesEvent piles -> piles.pegasusTokens() * PEGASUS_TOKEN;
            default -> Double.NaN;
        };
    }

    private static double raiderGone(Board board, Location area) {
        return board.areas().contains(area) ? board.danger(area) - board.dangerWithout(area) : 0;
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

    // The civilian ship goes where the raiders reach it least, furthest from them (Board.raiderReach), and between
    // areas they reach alike, in the CAG's order.
    private static List<Proposal> place(Situation situation, List<Event> events) {
        val board = Board.of(situation.projection(), situation.tuning().value());
        val scored = new ArrayList<Scored>();
        for (val event : events) {
            if (event instanceof PlaceCivilianShipEvent place && place.location() != null) {
                val order = PLACING_ORDER.indexOf(place.location());
                scored.add(Scored.submit(place, -board.civilianThreat() * board.raiderReach(place.location())
                        + (order < 0 ? 0 : PLACING_STEP * (PLACING_ORDER.size() - 1 - order))
                        - 0.3 * board.count(place.location(), ShipType.HEAVY_RAIDER)
                        - 0.2 * board.count(place.location(), ShipType.BASESTAR)
                        + 0.1 * board.fighters(place.location())
                        - 0.15 * board.count(place.location(), ShipType.CIVILIAN)));
            }
        }
        return Scored.proposals(situation, scored, each -> "places a civilian ship");
    }
}
