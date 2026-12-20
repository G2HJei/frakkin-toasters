package xyz.zlatanov.frakkintoasters.event.action.character;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.action.GrantEvent.Grant.ACTION;
import static xyz.zlatanov.frakkintoasters.event.action.GrantEvent.GrantedBy.METICULOUS;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.NEW_CAPRICA;


public class MeticulousEventProcessor extends EventProcessor<MeticulousEvent> {

    /**
     * @return where an Infiltrating Aaron Doral may go with "Meticulous": a Cylon location in play, or while Galactica is
     * away another New Caprica one (FAQ). Not a hazardous one, as the "Resurrection Ship" (or "Hub Destroyed"), which no
     * card sends him to then (FAQ)
     */
    public static List<Location> destinations(GameView game, PlayerView player) {
        return Arrays.stream(Location.values())
                .filter(location -> game.galacticaAway() ? location.area() == NEW_CAPRICA
                        : location.isCylonLocation() && !location.isSpaceLocation())
                .filter(location -> game.inPlay(location) && !location.isHazardousLocation())
                .filter(location -> !game.locate(player.character()).equals(Optional.of(location)))
                .toList();
    }

    @Override
    protected boolean isValid() {
        return player.isInfiltrating() && event.location() != null
                && (event.location() == game.resurrectionLocation()
                || destinations(game, player).contains(event.location())
                && CharacterAbilities.canUseMiracle(game, player, CharacterAbility.METICULOUS));
    }

    @Override
    public Followup process() {
        val meticulous = event.location() != game.resurrectionLocation();
        if (meticulous) {
            ops.player(event.playerNumber()).useAbility(CharacterAbility.METICULOUS);
        }
        val discard = ReturnToResurrectionShipEventProcessor.returnAsAction(game, ops, player, event.location());
        return allOf(discard, meticulous ? single(new GrantEvent(event.playerNumber(), ACTION, METICULOUS)) : NONE);
    }
}
