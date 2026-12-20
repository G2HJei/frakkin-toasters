package xyz.zlatanov.frakkintoasters.event.action.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.officials.BrigTitles;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class CoupEventProcessor extends CharacterActionEventProcessor<CoupEvent> {

    @Override
    public CharacterAbility ability() {
        return CharacterAbility.COUP;
    }

    // Out of the "Brig" he has to be able to hold the title; from the "Brig" or "Detention" he moves out first.
    public static boolean canUse(GameView game, PlayerView player) {
        return game.imprisoned(player)
                ? player.isHuman() && player.character() != game.admiral()
                : MakeAdmiralEventProcessor.canBecomeAdmiral(game, player.character());
    }

    @Override
    protected boolean isValidUse() {
        return canUse(game, player);
    }

    @Override
    protected Followup resolve() {
        val prisoner = game.imprisoned(player);
        if (prisoner) {
            // without the discard of a move to another area (FAQ)
            ops.player(event.playerNumber()).moveTo(game.galacticaAway() ? Location.RESISTANCE_HQ : Location.COMMAND);
        }
        ops.titles().assignAdmiral(player.character());
        // Leaving the "Brig" may hand him the CAG title too, when everyone else is there.
        return prisoner ? BrigTitles.afterLeaving(game) : NONE;
    }
}
