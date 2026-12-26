package xyz.zlatanov.frakkintoasters.event.interrupt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.*;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class ReopenInterruptWindowEventProcessorTest extends EventTestHarness<ReopenInterruptWindowEvent> {

    @BeforeEach
    void setUpCharacters() {
        player(1).character(KARL_HELO_AGATHON);
        player(2).character(FELIX_GAETA);
        player(3).character(KARA_STARBUCK_THRACE);
    }

    // "Only 1 "Calculations" card may be used per die roll", so the abilities are left.
    @Test
    void shouldAskForTheAbilitiesLeftAfterACalculations() {
        rolled(5);
        ops.playOnDieRoll(CALCULATIONS, 1);
        player(3).skillCards().addOnTop(new SkillCard(2, CALCULATIONS));

        execute(new ReopenInterruptWindowEvent(new AfterFtlControlRoll()));

        assertFollowup(all(
                single(new SimultaneousDecisionsEvent(List.of(
                        new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class),
                        new PlayerDecisionEvent<>(2, UseRollAbilityEvent.class)))),
                single(new CloseInterruptWindowEvent())));
        assertEquals(Optional.of(new AfterFtlControlRoll()), game.turn().interruptWindow());
    }

    @Test
    void shouldAskForTheCardsLeftOnTheRollUnderWay() {
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.playOnDieRoll(STRATEGIC_PLANNING, 2);
        player(2).skillCards().addOnTop(new SkillCard(3, STRATEGIC_PLANNING));
        player(3).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST));

        execute(new ReopenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 1)));

        assertFollowup(all(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
        assertEquals(2, game.turn().dieRoll().modifier());
    }

    @Test
    void shouldAskForOneBestOfTheBestAnAttack() {
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.playOnDieRoll(BEST_OF_THE_BEST, 0);
        player(3).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST));

        execute(new ReopenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 1)));

        assertFollowup(NONE);
    }

    // The attacker's reroll of an attack on the occupation forces stays his after another player's "Calculations".
    @Test
    void shouldAskTheAttackerForMaximumFirepowerAfterACalculations() {
        rolled(5);
        ops.playOnDieRoll(CALCULATIONS, -1);
        ops.actingPlayer(3);
        player(3).skillCards().addOnTop(new SkillCard(3, MAXIMUM_FIREPOWER));
        game.turn().currentPlayerNumber(3);

        execute(new ReopenInterruptWindowEvent(new AfterOccupationForcesAttacked()));

        assertFollowup(all(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
    }

    // The first 4 raiders of the area miss already, those of another one don't.
    @Test
    void shouldAskForRunInterferenceInTheOtherSpaceAreas() {
        for (int player = 1; player <= 3; player++) {
            player(player).skillCards().addOnTop(new SkillCard(3, RUN_INTERFERENCE));
        }
        ops.player(1).pilot(viperAt(GALACTICA_SPACE_2).id());
        ops.player(3).pilot(viperAt(GALACTICA_SPACE_4).id());
        raiderAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_4);
        ops.interrupts().raidersWillMiss(GALACTICA_SPACE_2, 1);

        execute(new ReopenInterruptWindowEvent(new BeforeRaidersActivate()));

        assertFollowup(all(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
    }

    // "Longshot", "Hotshot": nothing modifies the face, and no die is left to roll for "Best of the Best".
    @Test
    void shouldAskForNothingOnAFixedFace() {
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.replaceDieRoll(5, true);
        player(2).skillCards().addOnTop(new SkillCard(3, STRATEGIC_PLANNING));
        player(3).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST));

        execute(new ReopenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 1)));

        assertFollowup(NONE);
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotOpenWhileAWindowIsOpen() {
        ops.interrupts().openWindow(new AfterDieRoll());

        assertInvalid(new ReopenInterruptWindowEvent(new AfterDieRoll()));
    }
}
