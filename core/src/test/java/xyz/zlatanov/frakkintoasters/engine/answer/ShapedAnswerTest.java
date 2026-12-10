package xyz.zlatanov.frakkintoasters.engine.answer;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.DestroyRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class ShapedAnswerTest {

    private static final SkillCard ONE   = new SkillCard(1, CONSOLIDATE_POWER);
    private static final SkillCard TWO   = new SkillCard(2, EXECUTIVE_ORDER);
    private static final SkillCard THREE = new SkillCard(3, STRATEGIC_PLANNING);

    private static final ShapedAnswer CARDS = new ShapedAnswer(new PlayCardsIntoSkillCheckEvent(1, List.of(ONE)),
            new Pick.SkillCardPick("skillCards", List.of(ONE, TWO, THREE), 1, 2, false, 0));

    @Test
    void theElementsAtThePositionsGoIntoTheComponentInTheirOrder() {
        assertEquals(new PlayCardsIntoSkillCheckEvent(1, List.of(THREE, ONE)), CARDS.fill(List.of(2, 0)));
        assertEquals(new PlayCardsIntoSkillCheckEvent(1, List.of(TWO)), CARDS.fill(List.of(1)));
    }

    @Test
    void positionsThatDontFitThePickFillNothing() {
        assertNull(CARDS.fill(List.of()), "fewer than its min");
        assertNull(CARDS.fill(List.of(0, 1, 2)), "more than its max");
        assertNull(CARDS.fill(List.of(0, 0)), "a position twice");
        assertNull(CARDS.fill(List.of(3)), "out of the pick");
    }

    // A move's discard is a pick of one card.
    @Test
    void aComponentThatHoldsOneElementTakesOnePosition() {
        val move = new ShapedAnswer(new MoveEvent(1, Location.ARMORY, ONE),
                new Pick.SkillCardPick("discardCard", List.of(ONE, TWO), 1, 1, false, 0));

        assertEquals(new MoveEvent(1, Location.ARMORY, TWO), move.fill(List.of(1)));
        assertNull(move.fill(List.of(0, 1)));
    }

    @Test
    void aSetComponentGetsASet() {
        val raiders = new ShapedAnswer(new DestroyRaidersEvent(Set.of(7)), new Pick.ShipPick("shipIds", List.of(7, 8, 9), 1, 3));

        val filled = (DestroyRaidersEvent) raiders.fill(List.of(1, 2));

        assertEquals(new LinkedHashSet<>(List.of(8, 9)), filled.shipIds());
    }
}
