package xyz.zlatanov.frakkintoasters.event.crossroads;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.Game;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.TESTIMONY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;

class CrossroadsTargetEventProcessorTest extends EventTestHarness<CrossroadsTargetEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(3).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LAURA_ROSLIN);
    }

    // "That player draws 2 Skill Cards and must draw 2 trauma tokens": the cards come from his skill set, as of any draw
    // that doesn't say otherwise (rule A2.1.1.4).
    @Test
    void testimonysPlayerDrawsFromHisSkillSet() {
        execute(new CrossroadsTargetEvent(1, TESTIMONY, ANTAGONISTIC, 2));

        assertFollowup(all(new PlayerDecisionEvent<>(2, DrawSkillCardsEvent.class, DRAW_EXACTLY_2), new DrawTraumaEvent(2, 2)));
    }

    @Test
    void testimonyNamesAnotherPlayer() {
        assertInvalid(new CrossroadsTargetEvent(1, TESTIMONY, ANTAGONISTIC, 1));
    }
}
