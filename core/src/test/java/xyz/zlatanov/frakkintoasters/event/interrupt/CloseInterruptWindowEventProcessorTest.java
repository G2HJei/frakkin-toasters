package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.*;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.player.DrawsAtOnce.drawAtOnce;
import static xyz.zlatanov.frakkintoasters.event.player.DrawsAtOnce.pick;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ECO_OFFICER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FTL_OPERATOR;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.LONGSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;

class CloseInterruptWindowEventProcessorTest extends EventTestHarness<CloseInterruptWindowEvent> {

    // Several plays in one window are of a game that waits for interrupt cards.
    @BeforeEach
    void setUpAGameThatWaits() {
        setUp(GameOptions.builder().waitForInterrupts(true).build());
    }

    private void setUp(GameOptions options) {
        setUpGame(Game.builder().options(options).build());
        player(1).character(WILLIAM_ADAMA);
        player(2).character(LOUANNE_KAT_KATRAINE);
        player(3).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void shouldCloseTheWindowWhenEveryonePassed() {
        ops.interrupts().openWindow(new BeforeRaidersActivate());

        execute(new CloseInterruptWindowEvent());

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldAdd2WithStrategicPlanningAndDiscardIt() {
        ops.startDieRoll(RollFor.OTHER, 1);
        val card = open(new BeforeDieRoll(), 2, STRATEGIC_PLANNING, null);

        execute(new CloseInterruptWindowEvent());

        assertEquals(List.of(STRATEGIC_PLANNING), game.turn().dieRoll().cards());
        assertEquals(2, game.turn().dieRoll().modifier());
        assertEquals(List.of(card.card()), tacticsDeck.discardedCards());
        assertEquals(List.of(STRATEGIC_PLANNING), game.turn().resolvedInterruptCardTypes());
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldAddOrSubtract1WithCalculations() {
        rolled(4);
        open(new AfterDieRoll(), 2, CALCULATIONS, -1);

        execute(new CloseInterruptWindowEvent());

        assertEquals(3, game.turn().dieRoll().result());
    }


    // "If both wish to, the current player ... decides who has the first opportunity to reroll the die" (FAQ).
    @Test
    void shouldLetTheCurrentPlayerPickWhoRerollsFirst() {
        rolled(3);
        ops.interrupts().openWindow(new AfterFtlControlRoll());
        ops.interrupts().useAbility(new UsedRollAbility(1, ECO_OFFICER, null, null));
        ops.interrupts().useAbility(new UsedRollAbility(2, FTL_OPERATOR, null, null));

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(
                one(new FirstRerollEvent(ECO_OFFICER), new FirstRerollEvent(FTL_OPERATOR)),
                single(new CloseInterruptWindowEvent())));
    }
    @Test
    void shouldLetTheCurrentPlayerSettleConflictingCards() {
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.interrupts().openWindow(new BeforeDieRoll());
        play(2, STRATEGIC_PLANNING, null);
        play(3, STRATEGIC_PLANNING, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(tiebreak());
        assertEquals(2, game.turn().windowCards().size());
    }

    @Test
    void shouldResolveRunInterferenceInEachPilotsSpaceArea() {
        pilotWithRaiders(2, GALACTICA_SPACE_2, 5);
        pilotWithRaiders(3, GALACTICA_SPACE_4, 2);
        ops.interrupts().openWindow(new BeforeRaidersActivate());
        play(2, RUN_INTERFERENCE, null);
        play(3, RUN_INTERFERENCE, null);

        execute(new CloseInterruptWindowEvent());

        // "The first 4 raiders", out of those that activate there
        assertEquals(Map.of(GALACTICA_SPACE_2, 4, GALACTICA_SPACE_4, 2), game.turn().raidersToMiss());
    }

    @Test
    void shouldConflictRunInterferenceInTheSameSpaceArea() {
        pilotWithRaiders(2, GALACTICA_SPACE_2, 1);
        pilotWithRaiders(3, GALACTICA_SPACE_2, 1);
        ops.interrupts().openWindow(new BeforeRaidersActivate());
        play(2, RUN_INTERFERENCE, null);
        play(3, RUN_INTERFERENCE, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(tiebreak());
    }

    // The current player keeps one of the two cards: an option each, which shows him the cards.
    private Followup tiebreak() {
        val cards = game.turn().windowCards();
        return all(
                one(new TiebreakInterruptCardsEvent(cards.get(0)), new TiebreakInterruptCardsEvent(cards.get(1))),
                single(new CloseInterruptWindowEvent()));
    }

    @Test
    void shouldRerollWithEvasiveManoeuvresAndSubtract2ForAPilotedViper() {
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.player(3).pilot(viper.id());
        rolled(7);
        val window = new AfterViperAttacked(viper.id());
        open(window, 2, EVASIVE_MANOEUVRES, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(window)));
        assertEquals(-2, game.turn().dieRoll().modifier());
    }

    @Test
    void shouldSubtract2OnceForTwoRerolls() {
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.player(3).pilot(viper.id());
        rolled(7);
        ops.playOnDieRoll(EVASIVE_MANOEUVRES, -2);
        open(new AfterViperAttacked(viper.id()), 2, EVASIVE_MANOEUVRES, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(new AfterViperAttacked(viper.id()))));
        assertEquals(-2, game.turn().dieRoll().modifier());
        assertEquals(List.of(EVASIVE_MANOEUVRES, EVASIVE_MANOEUVRES), game.turn().dieRoll().cards());
    }

    @Test
    void shouldRerollWithEvasiveManoeuvresWithoutSubtractingForAnUnmannedViper() {
        val viper = viperAt(GALACTICA_SPACE_2);
        rolled(7);
        open(new AfterViperAttacked(viper.id()), 2, EVASIVE_MANOEUVRES, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(new AfterViperAttacked(viper.id()))));
        assertEquals(0, game.turn().dieRoll().modifier());
    }

    @Test
    void shouldMarkTheAttackRollForBestOfTheBest() {
        ops.startDieRoll(RollFor.OTHER, 1);
        open(new BeforePilotedViperAttack(RollFor.OTHER, 1), 2, BEST_OF_THE_BEST, null);

        execute(new CloseInterruptWindowEvent());

        assertEquals(List.of(BEST_OF_THE_BEST), game.turn().dieRoll().cards());
        assertEquals(0, game.turn().dieRoll().modifier());
    }

    // Whoever plays "Best of the Best" rolls, not the player who attacks.
    @Test
    void shouldLetThePlayerOfBestOfTheBestRoll() {
        ops.startDieRoll(RollFor.OTHER, 1);
        open(new BeforePilotedViperAttack(RollFor.OTHER, 1), 3, BEST_OF_THE_BEST, null);

        execute(new CloseInterruptWindowEvent());

        assertEquals(3, game.turn().dieRoll().roller());
    }

    // The other player rolls now, so Kat keeps her card, and the "Strategic Planning" stays on the roll.
    @Test
    void shouldWithdrawHotshotWhenAnotherPlayersBestOfTheBestTakesTheRoll() {
        ops.startDieRoll(RollFor.OTHER, 2);
        val kept = new SkillCard(4, CONSOLIDATE_POWER);
        player(2).skillCards().addOnTop(kept);
        open(new BeforePilotedViperAttack(RollFor.OTHER, 2), 3, BEST_OF_THE_BEST, null);
        val strategicPlanning = new SkillCard(3, STRATEGIC_PLANNING);
        player(1).skillCards().addOnTop(strategicPlanning);
        ops.interrupts().play(new PlayedInterruptCard(1, strategicPlanning, null));
        ops.interrupts().useAbility(new UsedRollAbility(2, HOTSHOT, kept, null));

        execute(new CloseInterruptWindowEvent());

        assertFalse(game.turn().dieRoll().replaced());
        assertEquals(List.of(), game.turn().dieRoll().abilities());
        assertEquals(List.of(kept), player(2).skillCards().cards());
        assertEquals(2, game.turn().dieRoll().modifier());
        assertEquals(List.of(), game.turn().windowAbilities());
    }

    @Test
    void shouldUseHotshotForTheBestOfTheBestOfItsPlayer() {
        ops.startDieRoll(RollFor.OTHER, 3);
        val discarded = new SkillCard(4, CONSOLIDATE_POWER);
        player(2).skillCards().addOnTop(discarded);
        open(new BeforePilotedViperAttack(RollFor.OTHER, 3), 2, BEST_OF_THE_BEST, null);
        ops.interrupts().useAbility(new UsedRollAbility(2, HOTSHOT, discarded, null));

        execute(new CloseInterruptWindowEvent());

        assertEquals(2, game.turn().dieRoll().roller());
        assertEquals(6, game.turn().dieRoll().result());
        assertEquals(List.of(BEST_OF_THE_BEST), game.turn().dieRoll().cards());
        assertEquals(List.of(), player(2).skillCards().cards());
    }

    @Test
    void shouldRollForMajorVictory() {
        open(new AfterBasestarOrCenturionDestroyed(), 1, MAJOR_VICTORY, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(rollDie(1, MajorVictoryResultEventProcessor.ROLL_FOR, new MajorVictoryResultEvent()));
        assertEquals(List.of(MAJOR_VICTORY), game.turn().resolvedInterruptCardTypes());
    }

    @Test
    void shouldRerollWithAnAbilityAndOpenTheWindowAgain() {
        rolled(2);
        ops.interrupts().openWindow(new AfterDieRoll());
        ops.interrupts().useAbility(new UsedRollAbility(1, ECO_OFFICER, null, null));

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(new AfterDieRoll())));
        assertEquals(List.of(ECO_OFFICER), game.turn().dieRoll().abilities());
        assertTrue(game.turn().hasUsed(1, ECO_OFFICER));
        assertEquals(List.of(), game.turn().windowAbilities());
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    // A game that doesn't wait for interrupt cards: the first card closed the window to the rest, which it offers again.
    @Test
    void shouldOfferTheRestAgainAfterTheFirstPlay() {
        setUp(GameOptions.DEFAULT);
        ops.startDieRoll(RollFor.OTHER, 1);
        open(new BeforeDieRoll(), 1, STRATEGIC_PLANNING, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(new ReopenInterruptWindowEvent(new BeforeDieRoll()));
        assertEquals(2, game.turn().dieRoll().modifier());
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotOfferAgainWhatEveryonePassedOn() {
        setUp(GameOptions.DEFAULT);
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.interrupts().openWindow(new BeforeDieRoll());

        execute(new CloseInterruptWindowEvent());

        assertFollowup(NONE);
    }

    @Test
    void shouldOfferNothingAgainInAGameThatWaits() {
        ops.startDieRoll(RollFor.OTHER, 1);
        open(new BeforeDieRoll(), 1, STRATEGIC_PLANNING, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(NONE);
    }

    // The reroll opens the window again on the new roll, once.
    @Test
    void shouldNotOfferTheRestTwiceOnARollACardRerolls() {
        setUp(GameOptions.DEFAULT);
        val viper = viperAt(GALACTICA_SPACE_2);
        rolled(7);
        open(new AfterViperAttacked(viper.id()), 2, EVASIVE_MANOEUVRES, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(new AfterViperAttacked(viper.id()))));
    }

    // One reroll a window: the ability stays unused, for the window that opens again on the new roll.
    @Test
    void shouldRerollOnceAWindow() {
        val viper = viperAt(GALACTICA_SPACE_2);
        rolled(7);
        open(new AfterViperAttacked(viper.id()), 2, EVASIVE_MANOEUVRES, null);
        ops.interrupts().useAbility(new UsedRollAbility(1, ECO_OFFICER, null, null));

        execute(new CloseInterruptWindowEvent());

        assertFollowup(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(new AfterViperAttacked(viper.id()))));
        assertEquals(List.of(), game.turn().dieRoll().abilities());
        assertFalse(game.turn().hasUsed(1, ECO_OFFICER));
        assertEquals(List.of(), game.turn().windowAbilities());
    }

    // "Longshot": nothing modifies the result Anders chose, so a "Strategic Planning" played with it goes back unused.
    @Test
    void shouldFixTheResultWithLongshotAndGiveStrategicPlanningBack() {
        ops.startDieRoll(RollFor.OTHER, 1);
        val card = open(new BeforeDieRoll(), 2, STRATEGIC_PLANNING, null);
        ops.interrupts().useAbility(new UsedRollAbility(3, LONGSHOT, null, 7));

        execute(new CloseInterruptWindowEvent());

        assertEquals(7, game.turn().dieRoll().result());
        assertTrue(game.turn().dieRoll().fixed());
        assertEquals(List.of(), game.turn().dieRoll().cards());
        assertEquals(List.of(card.card()), player(2).skillCards().cards());
        assertEquals(0, player(3).miracleTokens()); // a miracle
        assertEquals(List.of(), game.turn().resolvedInterruptCards());
    }

    // "Hotshot": the discarded card's strength +2 instead of the roll, which nothing modifies (rule A2.1.1.13), so a
    // "Strategic Planning" played with it goes back unused.
    @Test
    void shouldUseTheStrengthOfTheCardDiscardedForHotshot() {
        ops.startDieRoll(RollFor.OTHER, 2);
        val discarded = new SkillCard(4, CONSOLIDATE_POWER);
        player(2).skillCards().addOnTop(discarded);
        val card = open(new BeforeDieRoll(), 3, STRATEGIC_PLANNING, null);
        ops.interrupts().useAbility(new UsedRollAbility(2, HOTSHOT, discarded, null));

        execute(new CloseInterruptWindowEvent());

        assertEquals(6, game.turn().dieRoll().result());
        assertTrue(game.turn().dieRoll().replaced());
        assertTrue(game.turn().dieRoll().fixed());
        assertEquals(List.of(), game.turn().dieRoll().cards());
        assertEquals(List.of(card.card()), player(3).skillCards().cards());
        assertEquals(List.of(), player(2).skillCards().cards());
        assertEquals(List.of(discarded), politicsDeck.discardedCards());
    }

    // "Political Prowess": "it automatically passes or fails (your choice)", once its card stands.
    @Test
    void shouldLetThePlayerOfPoliticalProwessChooseTheResult() {
        game.startSkillCheck(SkillCheckType.ADMIRALS_QUARTERS);
        open(new BeforeSkillCheckMade(), 2, POLITICAL_PROWESS, null);

        execute(new CloseInterruptWindowEvent());

        assertFollowup(one(new PoliticalProwessEvent(2, true), new PoliticalProwessEvent(2, false)));
        assertEquals(List.of(POLITICAL_PROWESS), game.turn().resolvedInterruptCardTypes());
    }

    // "Change of Plans": "Instead of resolving the "pass" result, each human player draws 2 Skill Cards."
    @Test
    void shouldReplaceThePassResultWithChangeOfPlans() {
        ops.changeCurrentPlayer(2);
        game.startSkillCheck(SkillCheckType.ADMIRALS_QUARTERS).result(PASS);
        open(new AfterSkillCheckPassed(), 3, CHANGE_OF_PLANS, null);

        execute(new CloseInterruptWindowEvent());

        assertTrue(game.activeSkillCheck().passResultReplaced());
        assertFollowup(drawAtOnce(pick(2, DRAW_EXACTLY_2), pick(3, DRAW_EXACTLY_2), pick(1, DRAW_EXACTLY_2)));
    }

    // "Declare Emergency": "reduce its difficulty by 2"
    @Test
    void shouldDeclareEmergency() {
        game.startSkillCheck(SkillCheckType.ADMIRALS_QUARTERS).totalStrength(5);
        open(new AfterStrengthTotaled(), 1, DECLARE_EMERGENCY, null);

        execute(new CloseInterruptWindowEvent());

        assertTrue(game.activeSkillCheck().emergencyDeclared());
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldCloseOnlyAnOpenWindow() {
        assertInvalid(new CloseInterruptWindowEvent());
    }

    private PlayedInterruptCard open(InterruptWindow window, int playerNumber, SkillCardType type, Integer modifier) {
        ops.interrupts().openWindow(window);
        return play(playerNumber, type, modifier);
    }

    private PlayedInterruptCard play(int playerNumber, SkillCardType type, Integer modifier) {
        val card = new SkillCard(3, type);
        player(playerNumber).skillCards().addOnTop(card);
        val played = new PlayedInterruptCard(playerNumber, card, modifier);
        ops.interrupts().play(played);
        return played;
    }

    private void pilotWithRaiders(int playerNumber, Location area, int raiders) {
        ops.player(playerNumber).pilot(viperAt(area).id());
        for (int i = 0; i < raiders; i++) {
            raiderAt(area);
        }
    }
}
