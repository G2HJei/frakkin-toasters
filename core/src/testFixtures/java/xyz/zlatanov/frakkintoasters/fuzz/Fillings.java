package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.Event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * The ways to fill a shaped answer's pick: equal cards count as one, and the order only where the pick is ordered. They
 * double with every card of a hand, so over the cap it is a sample, its sizes by turns.
 *
 * @param events   not judged yet: a rule that reads the picked cards may refuse one
 * @param complete whether these are all the ways
 */
record Fillings(List<Event> events, boolean complete) {

    // How many draws a sample may take per filling it looks for: most draws of a small size were drawn before.
    private static final int DRAWS = 4;

    static Fillings of(ShapedAnswer shape, int cap, Random random) {
        val search = new Search(shape.pick(), cap);
        search.extend(new ArrayList<>(), 0);
        val complete = search.found.size() <= cap;
        val ways = complete ? search.found : sample(search, cap, random);
        return new Fillings(ways.stream().map(shape::fill).filter(Objects::nonNull).toList(), complete);
    }

    private static List<List<Integer>> sample(Search search, int cap, Random random) {
        val ways = new LinkedHashSet<List<Integer>>();
        val sizes = search.max - search.min + 1;
        for (int draw = 0; draw < cap * DRAWS && ways.size() < cap; draw++) {
            val places = new ArrayList<>(IntStream.range(0, search.positions.size()).boxed().toList());
            Collections.shuffle(places, random);
            ways.add(search.canonical(places.subList(0, search.min + draw % sizes)));
        }
        return List.copyOf(ways);
    }

    // Finds the ways one past the cap at the most, so a hand of 20 cards isn't listed to be thrown away.
    private static final class Search {

        final List<List<Integer>> found = new ArrayList<>();
        // the elements' positions, equal elements beside each other
        final List<Integer>       positions;
        final int                 min;
        final int                 max;
        private final Pick        pick;
        private final int         cap;

        Search(Pick pick, int cap) {
            this.pick = pick;
            this.cap = cap;
            val groups = new LinkedHashMap<Object, List<Integer>>();
            for (int i = 0; i < pick.elements().size(); i++) {
                groups.computeIfAbsent(pick.elements().get(i), ignored -> new ArrayList<>()).add(i);
            }
            positions = groups.values().stream().flatMap(List::stream).toList();
            min = pick.min();
            max = Math.min(pick.max(), positions.size());
        }

        void extend(List<Integer> chosen, int from) {
            if (chosen.size() >= min && chosen.size() <= max) {
                found.add(List.copyOf(chosen));
            }
            if (chosen.size() >= max) {
                return;
            }
            val tried = new HashSet<>();
            for (int place = pick.ordered() ? 0 : from; place < positions.size() && found.size() <= cap; place++) {
                val position = positions.get(place);
                if (chosen.contains(position) || !tried.add(pick.elements().get(position))) {
                    continue;
                }
                chosen.add(position);
                extend(chosen, place + 1);
                chosen.removeLast();
            }
        }

        // The way as extend() finds it: the first of the equal elements stand for the others.
        List<Integer> canonical(List<Integer> places) {
            val order = pick.ordered() ? places : places.stream().sorted().toList();
            val result = new ArrayList<Integer>();
            for (val place : order) {
                val element = pick.elements().get(positions.get(place));
                result.add(positions.stream()
                        .filter(position -> pick.elements().get(position).equals(element) && !result.contains(position))
                        .findFirst()
                        .orElseThrow());
            }
            return result;
        }
    }
}
