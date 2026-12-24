package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MAY_DRAW_2;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LOUANNE_KAT_KATRAINE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TACTICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;

class PickDrawEventProcessorTest extends EventTestHarness<PickDrawEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LOUANNE_KAT_KATRAINE);
        ops.changeStep(ACTION);
        ops.oweDraw(1, new OwedDraw(2, false));
        ops.oweDraw(2, new OwedDraw(2, false));
    }

    @Test
    void whoPicksGetsHisCardsAtOnceWhileTheDecksHoldEnoughForEveryone() {
        tacticsDeck(3);

        execute(new PickDrawEvent(1, Map.of(TACTICS, 1, PILOTING, 1), DRAW_EXACTLY_2));

        assertEquals(Map.of(1, List.of(TACTICS, PILOTING)), game.turn().pickedDraws());
        assertEquals(Set.of(2), game.turn().owedDraws().keySet());
        assertEquals(2, player(1).skillCards().size());
        assertEquals(2, game.decks().skillCardsLeft(TACTICS));
    }

    // Player 2 may draw 2 Tactics yet, and 2 are left.
    @Test
    void theCardsStayInTheirDecksWhereOneMayRunOut() {
        tacticsDeck(2);

        execute(new PickDrawEvent(1, Map.of(TACTICS, 1, PILOTING, 1), DRAW_EXACTLY_2));

        assertEquals(Map.of(1, List.of(TACTICS, PILOTING)), game.turn().pickedDraws());
        assertEquals(Set.of(1, 2), game.turn().owedDraws().keySet());
        assertSkillCards(1);
        assertEquals(2, game.decks().skillCardsLeft(TACTICS));
    }

    // The discard pile is shuffled into the deck when it runs out, so its cards count.
    @Test
    void theDiscardPileCounts() {
        tacticsDeck(2);
        tacticsDeck.discard(new SkillCard(2, LAUNCH_SCOUT));

        execute(new PickDrawEvent(1, Map.of(TACTICS, 1, PILOTING, 1), DRAW_EXACTLY_2));

        assertEquals(2, player(1).skillCards().size());
    }

    // Neither of the others can draw Politics, so nobody can take the last card from him.
    @Test
    void onlyWhoCanDrawAColorCountsForIt() {
        player(3).character(LEE_APOLLO_ADAMA);
        ops.oweDraw(3, new OwedDraw(2, false));
        politicsDeck.clear();
        politicsDeck.nextCard(new SkillCard(1, CONSOLIDATE_POWER));

        execute(new PickDrawEvent(3, Map.of(POLITICS, 1, PILOTING, 1), DRAW_EXACTLY_2));

        assertEquals(2, player(3).skillCards().size());
    }

    @Test
    void onlyTheColorsOfTheSkillSet() {
        assertInvalid(new PickDrawEvent(1, Map.of(TREACHERY, 2), DRAW_EXACTLY_2));
    }

    @Test
    void whoMustDrawPicksSomething() {
        assertInvalid(new PickDrawEvent(1, Map.of(), DRAW_EXACTLY_2));
    }

    @Test
    void whoMustDrawPicksAllHisCards() {
        assertInvalid(new PickDrawEvent(1, Map.of(TACTICS, 1), DRAW_EXACTLY_2));
    }

    @Test
    void whoMayDrawCanPickNothing() {
        execute(new PickDrawEvent(1, Map.of(), MAY_DRAW_2));

        assertEquals(Map.of(1, List.of()), game.turn().pickedDraws());
    }

    // "each human player with less than 5 Skill Cards in his hand may draw 2 Skill Cards": both or none
    @Test
    void whoMayDrawDrawsBothOrNone() {
        assertInvalid(new PickDrawEvent(1, Map.of(TACTICS, 1), MAY_DRAW_2));
    }

    // Who gets the last card is settled in turn order, once both have picked.
    @Test
    void aPickReservesNoCards() {
        tacticsDeck(1);
        ops.pickDraw(1, List.of(TACTICS, PILOTING));

        execute(new PickDrawEvent(2, Map.of(TACTICS, 1, PILOTING, 1), DRAW_EXACTLY_2));

        assertSkillCards(2);
        assertEquals(Set.of(1, 2), game.turn().owedDraws().keySet());
    }

    @Test
    void nobodyPicksMoreThanADeckHolds() {
        tacticsDeck(1);

        assertInvalid(new PickDrawEvent(2, Map.of(TACTICS, 2), DRAW_EXACTLY_2));
    }

    private void tacticsDeck(int cards) {
        tacticsDeck.clear();
        for (int i = 0; i < cards; i++) {
            tacticsDeck.nextCard(new SkillCard(1, LAUNCH_SCOUT));
        }
    }
}
