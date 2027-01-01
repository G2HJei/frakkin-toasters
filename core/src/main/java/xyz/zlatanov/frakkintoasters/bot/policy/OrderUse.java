package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise.Kind;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommunicationsEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.WeaponsControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * What the seat would do with an "Executive Order" (agents/bots.md, "Talk"): its two best actions where it stands, by the
 * cards it holds too, which nobody else sees.
 *
 * @param promise the better one, as it tells the table
 * @param worth   both together, to the humans
 */
record OrderUse(Promise promise, double worth) {

    private static final int ACTIONS = 2;

    // `counts` is what it is worth to him as he decides, which on an order isn't all the same (ActionValues.guarding)
    private record Act(Promise promise, double worth, double counts) {

        private Act(Promise promise, double worth) {
            this(promise, worth, worth);
        }
    }

    static Optional<OrderUse> of(Situation situation, Outcomes outcomes) {
        val me = situation.me();
        val here = me.location();
        if (here == null || here == Location.BRIG || here == Location.DETENTION || me.skillCards().cards() == null) {
            return Optional.empty();
        }
        val values = new ActionValues(situation, outcomes);
        val acts = new ArrayList<Act>();
        if (ActionValues.sickbay(here)) {
            // he moves out and acts there
            acts.add(new Act(new Promise(here == Location.MEDICAL_CENTER ? Kind.LEAVE_MEDICAL_CENTER : Kind.LEAVE_SICKBAY),
                    values.rescued(here)));
        } else {
            val there = act(values, me);
            acts.addAll(Collections.nCopies(ActionValues.onceATurn(here) ? 1 : ACTIONS, there));
        }
        // a second nuke would find nothing left where the first one went
        val nukes = launchesNukes(me, situation, values) ? situation.projection().nukes() : 0;
        values.board().areas().stream().map(values::nuke).sorted(Comparator.reverseOrder()).limit(nukes)
                .forEach(worth -> acts.add(new Act(new Promise(Kind.ATTACK), worth)));
        for (val card : me.skillCards().cards()) {
            acts.add(new Act(new Promise(card.type() == SkillCardType.MAXIMUM_FIREPOWER ? Kind.ATTACK : Kind.PLAY_CARD),
                    values.action(card)));
        }
        val best = acts.stream().filter(act -> act.worth() > 0)
                .sorted(Comparator.comparingDouble((Act act) -> -act.counts())).limit(ACTIONS).toList();
        return best.isEmpty() ? Optional.empty()
                : Optional.of(new OrderUse(best.getFirst().promise(), best.stream().mapToDouble(Act::worth).sum()));
    }

    // what he does where he stands, its promise null for nothing he could name
    private static Act act(ActionValues values, PlayerProjection me) {
        val here = me.location();
        val worth = values.location(here, me);
        val fighter = values.board().piloted(me.character());
        if (fighter.isPresent()) {
            return flight(values, fighter.get(), worth);
        }
        val promise = switch (here) {
            case WEAPONS_CONTROL -> new Promise(Kind.ATTACK);
            case COMMAND -> commanded(values).map(Promise::new).orElse(new Promise(Kind.USE_LOCATION, here));
            default -> new Promise(Kind.USE_LOCATION, here);
        };
        return new Act(promise, worth, values.guarding(here, worth));
    }

    // What "Command" has an unmanned fighter do where it is, empty where none has anything to escort or to attack.
    private static Optional<Kind> commanded(ActionValues values) {
        val vipers = values.board().unmanned();
        return best(vipers.stream().mapToDouble(viper -> escort(values, viper, viper.location())).max().orElse(0),
                vipers.stream().mapToDouble(viper -> attack(values, viper, viper.location())).max().orElse(0));
    }

    private static Optional<Kind> best(double escort, double attack) {
        return escort <= 0 && attack <= 0 ? Optional.empty() : Optional.of(escort >= attack ? Kind.ESCORT : Kind.ATTACK);
    }

    // What a pilot does in his area, or in the one next to it where flying there is worth more than that, a promise of null
    // for a flight toward something further away.
    private static Act flight(ActionValues values, ShipProjection fighter, double worth) {
        val here = fighter.location();
        final ToDoubleFunction<Location> flying = to -> values.activation(ViperActivation.move(fighter.id(), to));
        val stays = Math.max(escort(values, fighter, here), attack(values, fighter, here));
        val flies = Board.nextTo(here).stream().max(Comparator.comparingDouble(flying))
                .filter(to -> flying.applyAsDouble(to) > stays);
        val area = flies.orElse(here);
        return new Act(best(escort(values, fighter, area), attack(values, fighter, area)).map(Promise::new).orElse(null),
                worth, flies.map(flying::applyAsDouble).orElse(stays));
    }

    private static double escort(ActionValues values, ShipProjection fighter, Location area) {
        return values.board().civilians().stream().filter(ship -> ship.location() == area)
                .mapToDouble(ship -> values.activation(ViperActivation.escort(fighter.id(), ship.id()))).max().orElse(0);
    }

    private static double attack(ActionValues values, ShipProjection fighter, Location area) {
        return values.cylonShips().filter(ship -> ship.location() == area)
                .mapToDouble(ship -> values.activation(ViperActivation.attack(fighter.id(), ship.id()))).max().orElse(0);
    }

    private static boolean launchesNukes(PlayerProjection player, Situation situation, ActionValues values) {
        return player.character() != null && player.character() == situation.projection().titles().admiral()
                && situation.projection().nukes() > 0 && !values.galacticaAway();
    }

    /**
     * Whether the action is what the promise says.
     */
    static boolean keeps(Promise promise, Event event, Situation situation, ActionValues values) {
        return switch (promise.kind()) {
            case ESCORT -> {
                val activation = ActionValues.activationOf(event);
                yield activation != null && activation.escortCivilianShipId() != null
                        || event instanceof CommunicationsEvent
                        || event instanceof CommandEvent && commanded(values).equals(Optional.of(Kind.ESCORT));
            }
            case ATTACK -> {
                val activation = ActionValues.activationOf(event);
                yield activation != null && activation.attackCylonShipId() != null
                        || event instanceof WeaponsControlEvent || event instanceof MainBatteriesEvent
                        || event instanceof LaunchNukeEvent
                        || event instanceof CommandEvent && commanded(values).equals(Optional.of(Kind.ATTACK))
                        || event instanceof SkillCardEvent card && card.card() != null
                        && card.card().type() == SkillCardType.MAXIMUM_FIREPOWER;
            }
            case PLAY_CARD -> event instanceof SkillCardEvent || event instanceof QuorumCardEvent
                    || event instanceof MutinyCardEvent;
            case USE_LOCATION -> event instanceof LocationEvent used && used.location() == promise.location();
            case LEAVE_SICKBAY, LEAVE_MEDICAL_CENTER -> event instanceof MoveEvent && ActionValues.sickbay(situation.me().location());
        };
    }

    /**
     * Whether the player could keep the promise, as the others see the table.
     */
    static boolean possible(Promise promise, PlayerProjection player, Situation situation, ActionValues values) {
        val here = player.location();
        if (here == null || here == Location.BRIG || here == Location.DETENTION) {
            return false;
        }
        val board = values.board();
        return switch (promise.kind()) {
            case ESCORT -> !board.civilians().isEmpty() && fights(here, player, values);
            case ATTACK -> board.cylonShipCount() > 0 && (fights(here, player, values) || here == Location.WEAPONS_CONTROL
                    || here == Location.MAIN_BATTERIES || here == Location.PEGASUS_CIC
                    || launchesNukes(player, situation, values));
            case PLAY_CARD -> player.skillCards().count() > 0;
            // he may move there first
            case USE_LOCATION -> !values.damaged(promise.location()) && !values.barred(promise.location(), player)
                    && switch (promise.location()) {
                case COMMUNICATIONS -> !board.civilians().isEmpty();
                case WEAPONS_CONTROL, MAIN_BATTERIES, PEGASUS_CIC -> board.cylonShipCount() > 0;
                default -> true;
            };
            case LEAVE_SICKBAY, LEAVE_MEDICAL_CENTER -> ActionValues.sickbay(here);
        };
    }

    // in a fighter or where he launches one, or where the unmanned ones and the civilian ships are sent from
    private static boolean fights(Location here, PlayerProjection player, ActionValues values) {
        return values.board().piloted(player.character()).isPresent()
                || here == Location.COMMAND || here == Location.COMMUNICATIONS
                || here == Location.HANGAR_DECK && values.launches(player.character());
    }
}
