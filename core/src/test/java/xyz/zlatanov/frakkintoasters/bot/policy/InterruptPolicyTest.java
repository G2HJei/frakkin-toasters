package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlResultEventProcessor;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeSkillCheckMade;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.FTL_CONTROL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CHANGE_OF_PLANS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.POLITICAL_PROWESS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class InterruptPolicyTest extends PolicyHarness {

    private static final SkillCard DECLARE  = new SkillCard(1, DECLARE_EMERGENCY);
    private static final SkillCard PLANNING = new SkillCard(1, STRATEGIC_PLANNING);
    private static final SkillCard CALCULATE = new SkillCard(1, CALCULATIONS);
    private static final SkillCard PLANS    = new SkillCard(5, CHANGE_OF_PLANS);
    private static final SkillCard PROWESS  = new SkillCard(1, POLITICAL_PROWESS);

    private final InterruptPolicy policy = new InterruptPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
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
        val rollFor = new RollFor(kind, List.of(steps), null);
        ops.startDieRoll(rollFor, 1);
        ops.interrupts().openWindow(new BeforeDieRoll(rollFor, 1));
    }

    // The player in the "Brig" makes its check (7, Politics and Tactics), before anyone plays a card in.
    private void brigCheck(int prisoner) {
        game.turn().currentPlayerNumber(prisoner);
        game.startSkillCheck(SkillCheckType.BRIG);
        ops.interrupts().openWindow(new BeforeSkillCheckMade());
    }

    // "Political Prowess" passes Gaeta's own check out of the "Brig".
    @Test
    void aHumanPlaysPoliticalProwessToLeaveTheBrig() {
        moveTo(BRIG, FELIX_GAETA);
        hand(1, PROWESS);
        brigCheck(1);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PROWESS)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    // Roslin, whom Gaeta saw to be a Cylon, makes it: he keeps his card.
    @Test
    void aCylonIsLeftInTheBrig() {
        moveTo(BRIG, LAURA_ROSLIN);
        hiddenCylon(2);
        looksAt(1, 2);
        hand(1, PROWESS);
        brigCheck(2);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(1)), move(decide(1, PlayInterruptCardEvent.class)));
    }

    // Gaeta jumps from the first space out of the red zone: below a 7 the fleet loses 3 population.
    private void ftlControl() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        galacticaBoard.advanceJumpPreparation().advanceJumpPreparation().advanceJumpPreparation();
        ops.startDieRoll(FTLControlResultEventProcessor.ROLL_FOR, 1);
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
        ops.interrupts().openWindow(new BeforeDieRoll(FTLControlResultEventProcessor.ROLL_FOR, 1));
        hand(1, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PLANNING)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    // Gaeta passed the "Brig"'s check: he keeps his release rather than draw 2 Skill Cards for everyone.
    @Test
    void aHumanKeepsHisReleaseFromTheBrig() {
        moveTo(BRIG, FELIX_GAETA);
        passed(SkillCheckType.BRIG);
        hand(1, PLANS);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(1)), move(decide(1, PlayInterruptCardEvent.class)));
    }

    // Roslin has seen nothing against Gaeta: his release is a pass she keeps.
    @Test
    void aHumanKeepsTheReleaseOfAPrisonerHeDoesNotSuspect() {
        moveTo(BRIG, FELIX_GAETA);
        passed(SkillCheckType.BRIG);
        hand(2, PLANS);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(2)), move(decide(2, PlayInterruptCardEvent.class)));
    }

    // Roslin saw Gaeta's Cylon card: his release is a pass she replaces.
    @Test
    void aHumanKeepsAKnownCylonInTheBrig() {
        hiddenCylon(1);
        looksAt(2, 1);
        moveTo(BRIG, FELIX_GAETA);
        passed(SkillCheckType.BRIG);
        hand(2, PLANS);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(2, PLANS)),
                move(decide(2, PlayInterruptCardEvent.class)));
    }

    // "Analyze Enemy Fighter"'s pass does nothing.
    @Test
    void aHumanChangesPlansWhereThePassDoesNothing() {
        passed(SkillCheckType.ANALYZE_ENEMY_FIGHTER);
        hand(1, PLANS);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PLANS)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }

    // "Cylon Genocide": on 4 or less Gaeta, the current player, goes to the "Brig".
    private void beforeCylonGenocide() {
        val rollFor = new CrisisCardFollowups(game).rollFor(CrisisCard.CYLON_GENOCIDE, Section.TOP);
        ops.startDieRoll(rollFor, 1);
        ops.interrupts().openWindow(new BeforeDieRoll(rollFor, 1));
    }

    @Test
    void strategicPlanningKeepsAHumanOutOfTheBrig() {
        beforeCylonGenocide();
        hand(2, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(2, PLANNING)),
                move(decide(2, PlayInterruptCardEvent.class)));
    }

    // Roslin saw Gaeta's Cylon card: what the roll does is where she wants him.
    @Test
    void strategicPlanningLeavesAKnownCylonToTheBrig() {
        hiddenCylon(1);
        looksAt(2, 1);
        beforeCylonGenocide();
        hand(2, PLANNING);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.pass(2)), move(decide(2, PlayInterruptCardEvent.class)));
    }

    private void passed(SkillCheckType type) {
        game.startSkillCheck(type).result(SkillCheckResult.PASS);
        ops.interrupts().openWindow(new AfterSkillCheckPassed());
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

    // The others hold the cards to let Roslin out: a Cylon keeps her in the "Brig".
    @Test
    void aHiddenCylonPlaysPoliticalProwessOverTheBrig() {
        moveTo(BRIG, LAURA_ROSLIN);
        hiddenCylon(1);
        for (int player = 2; player <= 4; player++) {
            hand(player, new SkillCard(5, STRATEGIC_PLANNING), new SkillCard(5, STRATEGIC_PLANNING),
                    new SkillCard(5, STRATEGIC_PLANNING), new SkillCard(5, STRATEGIC_PLANNING));
        }
        hand(1, PROWESS);
        brigCheck(2);

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, PROWESS)),
                move(decide(1, PlayInterruptCardEvent.class)));
    }
}
