package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlResultEventProcessor;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.FTL_CONTROL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class InterruptPolicyTest extends PolicyHarness {

    private static final SkillCard DECLARE  = new SkillCard(1, DECLARE_EMERGENCY);
    private static final SkillCard PLANNING = new SkillCard(1, STRATEGIC_PLANNING);
    private static final SkillCard CALCULATE = new SkillCard(1, CALCULATIONS);

    private final InterruptPolicy policy = new InterruptPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // "Water Sabotaged" (13) totaled at 12: "Declare Emergency" makes it pass, which saves the last 2 food.
    private void oneShortOfAPass(int food) {
        food(food);
        game.startSkillCheck(SkillCheckType.WATER_SABOTAGED).totalStrength(12);
        ops.interrupts().openWindow(new AfterStrengthTotaled());
    }

    private void beforeRoll(RollKind kind, Integer... steps) {
        val rollFor = new RollFor(kind, List.of(steps));
        ops.startDieRoll(rollFor);
        ops.interrupts().openWindow(new BeforeDieRoll(rollFor));
    }

    // Gaeta jumps from the first space out of the red zone: below a 7 the fleet loses 3 population.
    private void ftlControl() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        galacticaBoard.advanceJumpPreparation().advanceJumpPreparation().advanceJumpPreparation();
        ops.startDieRoll(FTLControlResultEventProcessor.ROLL_FOR);
    }

    @Test
    void aHumanDeclaresAnEmergencyThatSavesTheFleet() {
        oneShortOfAPass(2);
        hand(1, DECLARE);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, DECLARE)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    @Test
    void aHiddenCylonLeavesTheEmergencyToOthers() {
        hiddenCylon(1);
        oneShortOfAPass(2);
        hand(1, DECLARE);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(1)), move(decide(1, PlayInterruptCardEvent.class)));
    }

    // A nuke's roll: 3 or more destroys the basestar, 7 three raiders too, 8 everything.
    @Test
    void strategicPlanningGoesOnARollWithLargeStakes() {
        beforeRoll(RollKind.OTHER, 3, 7, 8);
        hand(1, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PLANNING)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    // A raider's attack on a viper hits more on a high roll.
    @Test
    void strategicPlanningNeverHelpsACylonShipsAttack() {
        beforeRoll(RollKind.RAIDER_ATTACK, 5, 8);
        hand(1, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(1)), move(decide(1, PlayInterruptCardEvent.class)));
    }

    @Test
    void strategicPlanningGoesOnTheJumpsRoll() {
        ftlControl();
        ops.interrupts().openWindow(new BeforeDieRoll(FTLControlResultEventProcessor.ROLL_FOR));
        hand(1, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PLANNING)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    @Test
    void calculationsLiftsASixOnTheJumpsRoll() {
        ftlControl();
        ops.replaceDieRoll(6, false);
        ops.interrupts().openWindow(new AfterFtlControlRoll());
        hand(2, CALCULATE);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(2, 1, CALCULATE)),
                move(decide(2, PlayInterruptCardEvent.class)));
    }
}
