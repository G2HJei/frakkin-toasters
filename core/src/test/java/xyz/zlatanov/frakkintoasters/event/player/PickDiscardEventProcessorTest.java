package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class PickDiscardEventProcessorTest extends EventTestHarness<PickDiscardEvent> {

    private final SkillCard politics   = new SkillCard(1, CONSOLIDATE_POWER);
    private final SkillCard leadership = new SkillCard(2, EXECUTIVE_ORDER);
    private final SkillCard bait       = new SkillCard(3, BAIT);

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(1).gainSkillCards(politics, leadership, bait);
    }

    // The others don't see that a card left his hand, and "Bait" brings its Mutiny Card when it is discarded.
    @Test
    void theCardsStayInHandUntilEveryonePicked() {
        execute(new PickDiscardEvent(1, List.of(politics, bait), DISCARD_EXACTLY_2));

        assertSkillCards(1, politics, leadership, bait);
        assertEquals(Map.of(1, List.of(politics, bait)), game.turn().pickedDiscards());
        assertEquals(List.of(), politicsDeck.discardedCards());
    }

    @Test
    void notFewerCardsThanTheDiscardTakes() {
        assertInvalid(new PickDiscardEvent(1, List.of(politics), DISCARD_EXACTLY_2));
    }

    @Test
    void notMoreCardsThanTheDiscardTakes() {
        assertInvalid(new PickDiscardEvent(1, List.of(politics, leadership, bait), DISCARD_EXACTLY_2));
    }
}
