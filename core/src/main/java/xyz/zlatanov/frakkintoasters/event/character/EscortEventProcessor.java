package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.AlikeShips;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ESCORT;

public class EscortEventProcessor extends EventProcessor<EscortEvent> {

    /**
     * @return the vipers "Escort" may destroy: undamaged ones, in the "Reserves" or in space, the first of each kind
     * (`AlikeShips`). A Mark VII is a viper, and an assault raptor counts as one (rule 11.3.2.2)
     */
    public static List<Integer> vipers(GameView game) {
        val galactica = game.boards().galactica();
        val vipers = Stream.concat(galactica.reserves().stream().filter(HumanFighterView.class::isInstance).map(HumanFighterView.class::cast),
                galactica.shipsInSpace(HumanFighterView.class).stream()).toList();
        return AlikeShips.firstOfEachKind(game, vipers).stream().map(Ship::id).toList();
    }

    public static Followup offer(GameView game, int civilianShipId) {
        val vipers = vipers(game);
        if (vipers.isEmpty()) {
            return NONE;
        }
        return game.players().stream()
                .filter(player -> CharacterAbilities.canUseMiracle(game, player, ESCORT))
                .findFirst()
                .map(hotDog -> {
                    val options = new ArrayList<Event>();
                    vipers.forEach(viperId -> options.add(new EscortEvent(hotDog.number(), civilianShipId, viperId)));
                    options.add(new DestroyCivilianShipEvent(civilianShipId, true)); // names nobody: he chooses
                    return one(options.toArray(Event[]::new));
                })
                .orElse(NONE);
    }

    @Override
    protected boolean isValid() {
        return CharacterAbilities.canUseMiracle(game, player, ESCORT)
                && galacticaBoard.shipsInSpace(CivilianShip.class).stream().anyMatch(s -> s.id() == event.civilianShipId())
                && vipers(game).contains(event.viperId());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).useAbility(ESCORT);
        ops.ship(event.viperId()).destroy();
        ops.ship(event.civilianShipId()).escort();
        return NONE;
    }
}
