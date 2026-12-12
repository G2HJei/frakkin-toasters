package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;

public class DealCrossroadsCardsEventProcessor extends EventProcessor<DealCrossroadsCardsEvent> {

    @Override
    protected boolean isValid() {
        return game.crossroads() != null && game.crossroads().cards().isEmpty();
    }

    // The deck was shuffled at setup (choices.md). Each player who holds trauma plays a token, all at once and in
    // secret; one who holds none picks his result at the reveal.
    @Override
    public Followup process() {
        List<PlayerDecisionEvent<?>> picks = new ArrayList<>();
        for (var player : playersFrom(game, game.turn().currentPlayerNumber())) {
            if (game.decks().deck(DeckId.CROSSROADS).isEmpty()) {
                break;
            }
            ops.crossroads().deal(player.number());
            if (!player.trauma().isEmpty()) {
                picks.add(new PlayerDecisionEvent<>(player.number(), PlayCrossroadsTokenEvent.class));
            }
        }
        return picks.isEmpty() ? NONE : simultaneous(picks);
    }
}
