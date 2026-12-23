package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.QUORUM;

public class ConsiderQuorumCardsEventProcessor extends EventProcessor<ConsiderQuorumCardsEvent> {

    static final int CARDS = 3;

    static List<QuorumCard> top(GameView game) {
        val deck = game.decks().<QuorumCard>deck(QUORUM).cards();
        return List.copyOf(deck.subList(0, Math.min(CARDS, deck.size())));
    }

    @Override
    protected boolean isValid() {
        return player.isHuman();
    }

    // One option per card he can play and order of the others at the bottom; with none to play, every order of all of
    // them at the bottom.
    @Override
    public Followup process() {
        List<QuorumCard> top = ops.lookAtTop(QUORUM, CARDS);
        if (top.isEmpty()) {
            return NONE;
        }
        ops.player(player.number()).see(QUORUM, top);
        val options = new ArrayList<Event>();
        top.stream().distinct().filter(card -> QuorumCardPlays.canPlay(game, player, card)).forEach(card -> {
            val rest = new ArrayList<>(top);
            rest.remove(card);
            orders(rest).forEach(order -> options.add(new TakeQuorumCardEvent(player.number(), card, order)));
        });
        if (options.isEmpty()) {
            orders(top).forEach(order -> options.add(new TakeQuorumCardEvent(player.number(), null, order)));
        }
        return one(options.stream().distinct().toArray(Event[]::new));
    }

    static List<List<QuorumCard>> orders(List<QuorumCard> cards) {
        if (cards.size() <= 1) {
            return List.of(List.copyOf(cards));
        }
        val orders = new ArrayList<List<QuorumCard>>();
        for (int i = 0; i < cards.size(); i++) {
            val rest = new ArrayList<>(cards);
            val first = rest.remove(i);
            for (val order : orders(rest)) {
                val list = new ArrayList<QuorumCard>();
                list.add(first);
                list.addAll(order);
                orders.add(List.copyOf(list));
            }
        }
        return orders;
    }
}
