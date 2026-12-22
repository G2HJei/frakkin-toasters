package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick.QuorumCardPick;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick.SkillCardPick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.action.character.ReorderTopQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class FillingsTest {

    private static final SkillCard ONE = new SkillCard(1, REPAIR);
    private static final SkillCard TWO = new SkillCard(2, REPAIR);

    // The equal cards don't lie beside each other in the hand.
    @Test
    void equalCardsAreOneWay() {
        val fillings = Fillings.of(cards(List.of(ONE, TWO, ONE), 1, 2), 10, new Random(1));

        assertTrue(fillings.complete());
        assertEquals(4, fillings.events().size());
        assertEquals(Set.of(List.of(ONE), List.of(TWO), List.of(ONE, ONE), List.of(ONE, TWO)), picked(fillings));
    }

    @Test
    void anOrderedPickTakesEveryOrder() {
        val top = Arrays.asList(QuorumCard.values()).subList(0, 3);
        val shape = new ShapedAnswer(new ReorderTopQuorumCardsEvent(1, top), new QuorumCardPick("order", top, 3, 3, true));

        val fillings = Fillings.of(shape, 6, new Random(1));

        assertTrue(fillings.complete());
        assertEquals(6, new HashSet<>(fillings.events()).size());
    }

    @Test
    void overTheCapItIsASampleOfEverySize() {
        val hand = IntStream.rangeClosed(1, 20).mapToObj(value -> new SkillCard(value, REPAIR)).toList();

        val fillings = Fillings.of(cards(hand, 1, 20), 40, new Random(1));

        assertFalse(fillings.complete());
        assertEquals(40, new HashSet<>(fillings.events()).size());
        assertEquals(IntStream.rangeClosed(1, 20).boxed().collect(Collectors.toSet()),
                picked(fillings).stream().map(List::size).collect(Collectors.toSet()));
        assertEquals(fillings, Fillings.of(cards(hand, 1, 20), 40, new Random(1)), "the same random, the same sample");
    }

    private static ShapedAnswer cards(List<SkillCard> hand, int min, int max) {
        return new ShapedAnswer(new PlayCardsIntoSkillCheckEvent(1, hand.subList(0, min)),
                new SkillCardPick("skillCards", hand, min, max, false, 0));
    }

    private static Set<List<SkillCard>> picked(Fillings fillings) {
        return fillings.events().stream()
                .map(event -> ((PlayCardsIntoSkillCheckEvent) event).skillCards())
                .collect(Collectors.toSet());
    }
}
