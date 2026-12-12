package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllySkip;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Objects;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;

public class DrawAllyEventProcessor extends EventProcessor<DrawAllyEvent> {

    /**
     * Draws until an ally fits and places it; the others leave the game. An empty deck draws nothing.
     *
     * @param drawnBy the player who puts his token on it, null at setup and in a sandbox
     */
    public static Optional<AllyCard> drawFitting(GameView game, GameOps ops, Integer drawnBy) {
        while (!game.decks().deck(ALLY).isEmpty()) {
            val card = ops.allies().draw();
            val skip = skip(game, card);
            if (skip.isPresent()) {
                ops.allies().skip(card, skip.get());
            } else {
                ops.allies().place(card, drawnBy);
                return Optional.of(card);
            }
        }
        return Optional.empty();
    }

    // A character a player has, in any version, or one executed, or a location out of play (rule 8.3.6.1; choices.md).
    // At setup the chosen characters are the ones skipped (rule A3.10).
    static Optional<AllySkip> skip(GameView game, AllyCard card) {
        if (game.players().stream().map(p -> p.character()).filter(Objects::nonNull).anyMatch(card.characters()::contains)) {
            return Optional.of(AllySkip.CHARACTER_IN_PLAY);
        }
        if (card.characters().stream().anyMatch(game.removedComponents()::contains)) {
            return Optional.of(AllySkip.CHARACTER_EXECUTED);
        }
        if (!game.inPlay(card.location()) || game.isDestroyed(card.location())) {
            return Optional.of(AllySkip.LOCATION_GONE);
        }
        return Optional.empty();
    }

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    @Override
    public Followup process() {
        val card = drawFitting(game, ops, player.number());
        if (card.isEmpty()) {
            return NONE;
        }
        // a drawer between two characters, executed while another execution goes on, has no token to choose
        if (event.ownToken() && player.character() != null && !player.trauma().isEmpty()) {
            return single(new PlayerDecisionEvent<>(player.number(), PlaceTraumaOnAllyEvent.class));
        }
        ops.trauma().placeOnAlly(card.get());
        return NONE;
    }
}
