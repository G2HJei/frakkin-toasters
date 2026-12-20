package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PutBack;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class GasCloudEventProcessor extends EventProcessor<GasCloudEvent> {

    private static final int CARDS = 3;

    @Override
    protected boolean isValid() {
        return game.playerNumber(game.admiral()) == event.playerNumber();
    }

    @Override
    public Followup process() {
        // The cards are in no pile until the Admiral puts them back. Fewer are drawn when the deck has fewer left. At the
        // jump that begins the New Caprica phase they come from the set-aside New Caprica deck (rule A2.3.14.1).
        val deckId = game.crisisDeckToLookAt();
        val deck = game.decks().deck(deckId);
        val cards = new ArrayList<CrisisCard>();
        for (int i = 0; i < CARDS && deck.size() + deck.discardSize() > 0; i++) {
            cards.add(ops.player(event.playerNumber()).drawCrisisCard(deckId));
        }
        ops.player(event.playerNumber()).see(deckId, cards);
        // An Admiral with "Delusional Intuition" drew Crisis Cards: a Skill Card of any type, once for the draw.
        val intuition = !cards.isEmpty() && DelusionalIntuitionEventProcessor.canUse(game, player)
                ? single(new DelusionalIntuitionEvent(event.playerNumber()))
                : NONE;
        return allOf(intuition, PutBack.options(cards, (top, bottom) -> new PlaceCrisisCardsEvent(event.playerNumber(), top, bottom)));
    }
}
