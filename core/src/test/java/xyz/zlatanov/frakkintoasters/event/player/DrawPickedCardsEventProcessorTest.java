package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.LEADERSHIP;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TACTICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;

class DrawPickedCardsEventProcessorTest extends EventTestHarness<DrawPickedCardsEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(SAUL_TIGH);
        ops.changeStep(ACTION);
        game.turn().currentPlayerNumber(2);
    }

    // Player 3 has his cards already.
    @Test
    void whoStillWaitsDrawsOneAfterTheOtherFromTheCurrentPlayerOn() {
        owe(1, false, POLITICS, POLITICS);
        owe(2, false, LEADERSHIP, TACTICS);
        ops.pickDraw(3, List.of(TACTICS, TACTICS));

        execute(new DrawPickedCardsEvent());

        assertFollowup(all(new DrawSkillCardsEvent(2, Map.of(LEADERSHIP, 1, TACTICS, 1)), new DrawPickedCardsEvent()));
        assertEquals(Set.of(1), game.turn().owedDraws().keySet());
    }

    @Test
    void onceEveryoneHasHisCardsThePicksAreForgotten() {
        ops.pickDraw(1, List.of(POLITICS, POLITICS));

        execute(new DrawPickedCardsEvent());

        assertFollowup(Followup.NONE);
        assertEquals(Map.of(), game.turn().pickedDraws());
    }

    // The deck has 1 of the 2 cards he picked: he picks both again, of what is left.
    @Test
    void whoseCardsRanOutPicksAgain() {
        politicsDeck(1);
        owe(1, false, POLITICS, POLITICS);

        execute(new DrawPickedCardsEvent());

        assertFollowup(all(new PlayerDecisionEvent<>(1, DrawSkillCardsEvent.class, DRAW_EXACTLY_2), new DrawPickedCardsEvent()));
    }

    @Test
    void whoMayDrawMayLeaveItAsHePicksAgain() {
        politicsDeck(1);
        owe(1, true, POLITICS, POLITICS);

        execute(new DrawPickedCardsEvent());

        assertFollowup(allOf(optional(1, new PlayerDecisionEvent<>(1, DrawSkillCardsEvent.class, DRAW_EXACTLY_2)),
                single(new DrawPickedCardsEvent())));
    }

    @Test
    void nobodyPicksAgainFromEmptyDecks() {
        politicsDeck(0);
        leadershipDeck.clear();
        owe(1, true, POLITICS, POLITICS);

        execute(new DrawPickedCardsEvent());

        assertFollowup(single(new DrawPickedCardsEvent()));
    }

    private void owe(int player, boolean optional, SkillCardColor... picked) {
        ops.oweDraw(player, new OwedDraw(picked.length, optional));
        ops.pickDraw(player, List.of(picked));
    }

    private void politicsDeck(int cards) {
        politicsDeck.clear();
        for (int i = 0; i < cards; i++) {
            politicsDeck.nextCard(new SkillCard(1, CONSOLIDATE_POWER));
        }
    }
}
