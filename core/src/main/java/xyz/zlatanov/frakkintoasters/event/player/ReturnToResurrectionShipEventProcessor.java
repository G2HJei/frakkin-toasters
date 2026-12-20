package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.METICULOUS;

public class ReturnToResurrectionShipEventProcessor extends EventProcessor<ReturnToResurrectionShipEvent> {

    static final int SKILL_CARDS_KEPT_IN_BRIG = 3;

    // "An Infiltrating Cylon Leader may always return", also from the "Brig". Leoben Conoy's "Clouded" still forbids it
    // while another character is there: the return is a move he chooses. Already in the "Medical Center", he doesn't move.
    public static boolean canReturn(GameView game, PlayerView player) {
        val location = game.locate(player.character());
        return player.isInfiltrating() && location.isPresent()
                && (location.get() == game.resurrectionLocation()
                || !CharacterMoves.cloudedBlocks(game, player, game.resurrectionLocation()));
    }

    /**
     * The return action, "Meticulous"'s too: "When using this action in the "Brig" or "Detention", he must discard all
     * but three Skill Cards" (rule 6.2.3.5). Another end of the Infiltration, e.g. "Visions", discards none (FAQ).
     */
    public static Followup returnAsAction(GameView game, GameOps ops, PlayerView player, Location destination) {
        val imprisoned = game.imprisoned(player);
        ops.player(player.number()).endInfiltration(destination);
        return imprisoned && player.skillCards().size() > SKILL_CARDS_KEPT_IN_BRIG
                ? single(ForcedDiscards.downTo(game, player.number(), SKILL_CARDS_KEPT_IN_BRIG)) // "For Love" too (FAQ)
                : NONE;
    }

    @Override
    protected boolean isValid() {
        return canReturn(game, player);
    }

    // Aaron Doral may go to another Cylon location instead, with "Meticulous", or on New Caprica while Galactica is away.
    @Override
    public Followup process() {
        if (CharacterAbilities.canUseMiracle(game, player, METICULOUS)) {
            return one(Stream.concat(Stream.of(game.resurrectionLocation()), MeticulousEventProcessor.destinations(game, player).stream())
                    .map(location -> new MeticulousEvent(player.number(), location))
                    .toArray(Event[]::new));
        }
        return returnAsAction(game, ops, player, game.resurrectionLocation());
    }
}
