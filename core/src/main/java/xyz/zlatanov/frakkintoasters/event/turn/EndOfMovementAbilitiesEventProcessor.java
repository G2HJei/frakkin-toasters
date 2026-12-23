package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.KLEPTOMANIA;

public class EndOfMovementAbilitiesEventProcessor extends EventProcessor<EndOfMovementAbilitiesEvent> {

    static final int KLEPTOMANIA_DISCARDS = 2;

    /**
     * @return whether an ability of his acts where he stands now
     */
    static boolean act(GameView game, PlayerView player) {
        return PoliticallyAdroitEventProcessor.canGiveToAnyone(game, player) || kleptomaniaActs(game, player);
    }

    @Override
    public Followup process() {
        if (game.turn().endedEarly()) {
            return NONE; // the ally he met first ended it
        }
        val current = game.currentPlayer();
        if (PoliticallyAdroitEventProcessor.canGiveToAnyone(game, current)) {
            // "may": a card for 2 is offered, never forced
            return one(new PlayerDecisionEvent<>(current.number(), PoliticallyAdroitEvent.class), new NoOpEvent(current.number()));
        }
        if (kleptomaniaActs(game, current)) {
            ops.player(current.number()).useAbility(KLEPTOMANIA);
            if (current.skillCards().size() >= KLEPTOMANIA_DISCARDS) {
                // his own sheet's ability, which "For Love" can't make smaller (FAQ)
                return single(ForcedDiscards.ownSheet(game, current.number(), CHOSEN, KLEPTOMANIA_DISCARDS));
            }
            ops.sendToBrigAtEndOfTurn(current.number()); // he can't discard 2
        }
        return NONE;
    }

    private static boolean kleptomaniaActs(GameView game, PlayerView player) {
        val location = game.locate(player.character());
        return player.hasAbility(KLEPTOMANIA) && location.isPresent() && game.players().stream()
                .filter(other -> other.number() != player.number() && other.character() != null)
                .anyMatch(other -> game.locate(other.character()).equals(location));
    }
}
