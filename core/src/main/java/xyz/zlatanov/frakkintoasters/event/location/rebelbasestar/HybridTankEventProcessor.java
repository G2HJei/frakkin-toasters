package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class HybridTankEventProcessor extends LocationActionProcessor<HybridTankEvent> {

    static final int CARDS = 5;

    public static boolean canAct(GameView game, PlayerView player) {
        return RebelBasestarCost.canPay(player) && game.decks().crisisCardsLeft() > 0;
    }

    // The top 5 Crisis Cards, or fewer when the deck holds fewer.
    public static List<CrisisCard> top(GameView game) {
        List<CrisisCard> cards = game.decks().<CrisisCard>deck(DeckId.CRISIS).cards();
        return List.copyOf(cards.subList(0, Math.min(CARDS, cards.size())));
    }

    @Override
    protected boolean isValidAction() {
        return RebelBasestarCost.canPay(player, event.superCrisisCard());
    }

    @Override
    protected Followup act() {
        RebelBasestarCost.pay(ops, player, event.superCrisisCard());
        ops.player(player.number()).see(DeckId.CRISIS, ops.lookAtTop(DeckId.CRISIS, CARDS));
        return single(new PlayerDecisionEvent<>(player.number(), ReorderTopCrisisCardsEvent.class));
    }
}
