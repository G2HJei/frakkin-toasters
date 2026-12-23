package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class DiscardPickedCardsEventProcessorTest extends EventTestHarness<DiscardPickedCardsEvent> {

    @Test
    void thePickedCardsAreDiscardedFromTheCurrentPlayerOn() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        game.turn().currentPlayerNumber(2);
        ops.pickDiscard(1, List.of(new SkillCard(1, REPAIR)));
        ops.pickDiscard(2, List.of(new SkillCard(2, REPAIR)));

        execute(new DiscardPickedCardsEvent());

        assertFollowup(all(new DiscardSkillCardsEvent(2, List.of(new SkillCard(2, REPAIR))),
                new DiscardSkillCardsEvent(1, List.of(new SkillCard(1, REPAIR)))));
        assertEquals(Map.of(), game.turn().pickedDiscards());
    }
}
