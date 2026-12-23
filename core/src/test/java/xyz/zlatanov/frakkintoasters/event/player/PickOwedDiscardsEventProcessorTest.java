package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_1;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class PickOwedDiscardsEventProcessorTest extends EventTestHarness<PickOwedDiscardsEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(KARA_STARBUCK_THRACE);
        player(1).gainSkillCards(new SkillCard(1, REPAIR), new SkillCard(2, REPAIR));
        player(2).gainSkillCards(new SkillCard(3, REPAIR), new SkillCard(4, REPAIR));
        game.turn().currentPlayerNumber(2);
    }

    @Test
    void everyoneWhoOwesADiscardPicksAtOnce() {
        ops.oweDiscard(1, 1); // "For Love" made it smaller
        ops.oweDiscard(2, 2);

        execute(new PickOwedDiscardsEvent());

        assertFollowup(all(new SimultaneousDecisionsEvent(List.of(
                        new PlayerDecisionEvent<>(2, PickDiscardEvent.class, DISCARD_EXACTLY_2),
                        new PlayerDecisionEvent<>(1, PickDiscardEvent.class, DISCARD_EXACTLY_1))),
                new DiscardPickedCardsEvent()));
        assertEquals(Map.of(), game.turn().owedDiscards());
    }

    // Nobody waits for him, so his discard is no secret.
    @Test
    void theOnlyOneJustDiscards() {
        ops.oweDiscard(1, 1);
        ops.oweDiscard(3, 1); // without a card

        execute(new PickOwedDiscardsEvent());

        assertFollowup(discard(1, 1));
    }

    @Test
    void nobodyOwesOne() {
        execute(new PickOwedDiscardsEvent());
    }
}
