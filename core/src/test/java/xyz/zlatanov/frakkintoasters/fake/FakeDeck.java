package xyz.zlatanov.frakkintoasters.fake;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;

import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedList;

@NoArgsConstructor
public class FakeDeck<T> extends Deck<T> {

    private final Deque<T> nextCards = new LinkedList<>();

    private boolean wasShuffled = false;

    public FakeDeck(Deck<T> delegate) {
        addOnTop(delegate.cards());
    }

    @SafeVarargs
    public final FakeDeck<T> nextCard(T... cards) {
        nextCards.addAll(Arrays.asList(cards));
        return this;
    }

    @Override
    public java.util.List<T> top(int n) {
        for (int i = 0; i < n && !nextCards.isEmpty(); i++) {
            T nextCard = nextCards.removeFirst();
            cards.subList(i, cards.size()).remove(nextCard); // not an equal card placed above it
            cards.add(i, nextCard);
        }
        return super.top(n);
    }

    // The stacked cards are in the pile already, as top() puts them there: one the pile holds moves up, another one is
    // added.
    @Override
    public int size() {
        java.util.List<T> rest = new java.util.ArrayList<>(cards);
        nextCards.forEach(rest::remove);
        return rest.size() + nextCards.size();
    }

    @Override
    public boolean isEmpty() {
        return size() == 0;
    }

    @Override
    public T draw() {
        if (!nextCards.isEmpty()) {
            T nextCard = nextCards.removeFirst();
            cards.remove(nextCard);
            cards.addFirst(nextCard);
        }
        return super.draw();
    }

    @Override
    public Deck<T> setDrawOrder(java.util.List<? extends T> newOrder) {
        wasShuffled = true;
        return super.setDrawOrder(newOrder);
    }

    public FakeDeck<T> clear() {
        while (!cards().isEmpty()) {
            draw();
        }
        return this;
    }

    public boolean wasShuffled() {
        return wasShuffled;
    }
}
