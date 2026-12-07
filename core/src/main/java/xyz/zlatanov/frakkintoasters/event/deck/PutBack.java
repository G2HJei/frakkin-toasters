package xyz.zlatanov.frakkintoasters.event.deck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BiFunction;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;

/**
 * Cards a player looked at and puts back, each on top of its deck or at the bottom, in the order he likes: one choice
 * of every way to place them, all of them at once.
 */
public final class PutBack {

    private PutBack() {
    }

    /**
     * @param place the event that places them: the cards on top, the first highest, and the ones at the bottom
     * @return a choice of every placement, once each where cards are equal; nothing for no cards
     */
    public static <T> Followup options(List<T> cards, BiFunction<List<T>, List<T>, Event> place) {
        if (cards.isEmpty()) {
            return NONE;
        }
        val placements = new LinkedHashSet<Event>();
        // each card on top or at the bottom, by a bit of the mask: all on top first
        for (int mask = 0; mask < 1 << cards.size(); mask++) {
            val top = new ArrayList<T>();
            val bottom = new ArrayList<T>();
            for (int at = 0; at < cards.size(); at++) {
                ((mask & 1 << at) == 0 ? top : bottom).add(cards.get(at));
            }
            for (val topOrder : orders(top)) {
                for (val bottomOrder : orders(bottom)) {
                    placements.add(place.apply(topOrder, bottomOrder));
                }
            }
        }
        return one(placements.toArray(Event[]::new));
    }

    private static <T> List<List<T>> orders(List<T> cards) {
        if (cards.isEmpty()) {
            return List.of(List.of());
        }
        val orders = new ArrayList<List<T>>();
        for (int first = 0; first < cards.size(); first++) {
            val rest = new ArrayList<>(cards);
            val card = rest.remove(first);
            for (val order : orders(rest)) {
                val whole = new ArrayList<T>();
                whole.add(card);
                whole.addAll(order);
                orders.add(List.copyOf(whole));
            }
        }
        return orders;
    }
}
