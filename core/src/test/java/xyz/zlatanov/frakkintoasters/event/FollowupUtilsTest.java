package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeSkillCheckMade;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.MakeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.RevealCardsBeforeSkillCheckEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.POWER_FAILURE;

class FollowupUtilsTest extends TestHarness {

    @BeforeEach
    void setUpCharacters() {
        player(1).character(WILLIAM_ADAMA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void aCrisisSkillCheckIsMadeRightAway() {
        game.startSkillCheck(POWER_FAILURE);
        assertEquals(single(new MakeSkillCheckEvent()), FollowupUtils.beforeSkillCheckFollowups(game));
    }

    // "Political Prowess": "Play before making a skill check triggered by a location." Its interrupt window asks every
    // holder at once.
    @Test
    void anyPlayerMayPlayPoliticalProwessBeforeALocationSkillCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertEquals(
                all(new OpenInterruptWindowEvent(new BeforeSkillCheckMade()), new MakeSkillCheckEvent()),
                FollowupUtils.beforeSkillCheckFollowups(game));
    }

    // Every player at once, from the left of the current player: the reveal settles what they played between them.
    @Test
    void playersPlayCardsBeforeTheCheckAtOnceFromTheLeftOfTheCurrentPlayer() {
        assertEquals(
                all(
                        single(new SimultaneousDecisionsEvent(List.of(
                                new PlayerDecisionEvent<>(2, PlayCardsBeforeSkillCheckEvent.class),
                                new PlayerDecisionEvent<>(3, PlayCardsBeforeSkillCheckEvent.class),
                                new PlayerDecisionEvent<>(1, PlayCardsBeforeSkillCheckEvent.class)))),
                        single(new RevealCardsBeforeSkillCheckEvent())),
                FollowupUtils.playCardsBeforeSkillCheck(game));
    }

    // Revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3).
    @Test
    void revealedCylonsAreNotAskedForCardsBeforeTheCheck() {
        revealCylon();
        assertEquals(
                all(
                        single(new SimultaneousDecisionsEvent(List.of(
                                new PlayerDecisionEvent<>(2, PlayCardsBeforeSkillCheckEvent.class),
                                new PlayerDecisionEvent<>(3, PlayCardsBeforeSkillCheckEvent.class)))),
                        single(new RevealCardsBeforeSkillCheckEvent())),
                FollowupUtils.playCardsBeforeSkillCheck(game));
    }

    // One player answers his decisions in their order, so asking only him at once changes nothing.
    @Test
    void decisionsOfOnePlayerAreAskedInTheirOrderAndOfSeveralAtOnce() {
        val card = new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class);
        val ability = new PlayerDecisionEvent<>(2, UseRollAbilityEvent.class);
        val other = new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class);

        assertEquals(Followup.NONE, FollowupUtils.simultaneous(List.of()));
        assertEquals(all(card, ability), FollowupUtils.simultaneous(List.of(card, ability)));
        assertEquals(single(new SimultaneousDecisionsEvent(List.of(card, ability, other))),
                FollowupUtils.simultaneous(List.of(card, ability, other)));
    }
}
