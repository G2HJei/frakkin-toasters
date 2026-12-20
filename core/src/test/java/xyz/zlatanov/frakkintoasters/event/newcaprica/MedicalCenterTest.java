package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.FinishCylonRevealEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ViolentOutburstsEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;
import static xyz.zlatanov.frakkintoasters.state.GameStep.RECEIVE_SKILLS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * The "Medical Center" in the place of "Sickbay" (FAQ errata), and of the "Resurrection Ship" while Galactica is away
 * (rule 9.8.3). Galactica is away. Kara "Starbuck" Thrace is player 1 and the current player, William Adama player 2,
 * both at "Resistance HQ"; a test seats its own player 4.
 */
class MedicalCenterTest extends NewCapricaHarness {

    @BeforeEach
    void setUp() {
        newGame(4);
        seat(1, KARA_STARBUCK_THRACE, RESISTANCE_HQ);
        seat(2, WILLIAM_ADAMA, RESISTANCE_HQ);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        occupy();
    }

    @Test
    void sickbayIsTheMedicalCenter() {
        play(new SendToSickbayEvent(2));
        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertFalse(SendToSickbayEventProcessor.canBeChosenForSickbay(game, 2));
        assertTrue(SendToSickbayEventProcessor.canBeChosenForSickbay(game, 3));

        play(new ViolentOutburstsEvent());
        assertAt(MEDICAL_CENTER, KARA_STARBUCK_THRACE);

        play(new CylonPowerSendToSickbayEvent(1, 3));
        assertAt(MEDICAL_CENTER, LAURA_ROSLIN);
        assertTrue(RevealPersonalGoalEventProcessor.canReveal(game, player(3), NOT_CYLON_SELF_DESTRUCTION)); // choices.md
    }

    // After Galactica's return a character on Galactica still goes to "Sickbay".
    @Test
    void sickbayStaysSickbayOffNewCaprica() {
        newGame(3);
        seat(1, KARA_STARBUCK_THRACE, COMMAND);

        play(new SendToSickbayEvent(1));

        assertAt(SICKBAY, KARA_STARBUCK_THRACE);
    }

    // "Characters in the "Medical Center" may only draw one Skill Card during their Receive Skills Step" (rule 9.8.3),
    // whoever they are.
    @Test
    void aTurnStartedThereDrawsOneCard() {
        moveTo(MEDICAL_CENTER, KARA_STARBUCK_THRACE);
        assertEquals(draws(1), run(new ReceiveSkillsStepEvent()));

        game.turn().step(RECEIVE_SKILLS);
        assertDoesNotThrow(() -> prepare(new DrawSkillCardsEvent(1, Map.of(SkillCardColor.PILOTING, 1))));
        assertRefused(new DrawSkillCardsEvent(1, Map.of(SkillCardColor.PILOTING, 1, SkillCardColor.TACTICS, 1)));
        assertFalse(LocationEvent.canAct(game, player(1)));
    }

    @Test
    void anInfiltratingLeaderAndARevealedCylonDrawOneToo() {
        asPlayerOne(AARON_DORAL);
        ops.player(1).infiltrateGalactica(MEDICAL_CENTER);
        assertEquals(draws(1), run(new ReceiveSkillsStepEvent())); // "Industrious" is for elsewhere

        asPlayerOne(KARA_STARBUCK_THRACE);
        reveal(1, CYLON_REDUCE_MORALE);
        moveTo(MEDICAL_CENTER, KARA_STARBUCK_THRACE);
        assertEquals(draws(1), run(new ReceiveSkillsStepEvent()));
    }

    // "Grieving": no card in a hazardous location.
    @Test
    void athenaDrawsNothing() {
        asPlayerOne(SHARON_ATHENA_AGATHON);
        ops.player(1).infiltrateGalactica(MEDICAL_CENTER);

        assertEquals(NONE, run(new ReceiveSkillsStepEvent()));
    }

    // The "Resurrection Ship" of a Cylon who reveals (rule 6.1.1) is the "Medical Center" "until Galactica returns to
    // orbit" (rule 9.8.3).
    @Test
    void aRevealedCylonResurrectsThere() {
        reveal(2, CYLON_REDUCE_MORALE);

        run(new FinishCylonRevealEvent(2, true));

        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertEquals(1, player(2).superCrisisCards().size());
        assertFalse(SendToSickbayEventProcessor.canBeChosenForSickbay(game, 2));
    }

    @Test
    void aCylonWhoIsThereStays() {
        moveTo(MEDICAL_CENTER, WILLIAM_ADAMA);
        reveal(2, CYLON_REDUCE_MORALE);
        val moves = moves();

        run(new FinishCylonRevealEvent(2, true));

        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertEquals(moves, moves());
    }

    // Away from the phase the ship is where it was.
    @Test
    void theResurrectionShipStaysItselfWithGalacticaInPlace() {
        newGame(3);
        seat(2, WILLIAM_ADAMA, RESISTANCE_HQ);
        reveal(2, CYLON_REDUCE_MORALE);

        run(new FinishCylonRevealEvent(2, true));

        assertAt(RESURRECTION_SHIP, WILLIAM_ADAMA);
    }

    // The Infiltration Card's return goes there (choices.md), and "Clouded" doesn't hold Leoben where he is already.
    @Test
    void anInfiltratingLeaderReturnsThere() {
        seat(4, LEOBEN_CONOY, OCCUPATION_AUTHORITY);
        ops.player(4).infiltrateGalactica(RESISTANCE_HQ);
        assertTrue(ReturnToResurrectionShipEventProcessor.canReturn(game, player(4)));

        moveTo(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertTrue(CharacterMoves.cloudedBlocks(game, player(4), MEDICAL_CENTER));
        assertRefused(new ReturnToResurrectionShipEvent(4));

        moveTo(MEDICAL_CENTER, LEOBEN_CONOY);
        play(new ReturnToResurrectionShipEvent(4));
        assertFalse(player(4).isInfiltrating());
        assertAt(MEDICAL_CENTER, LEOBEN_CONOY);
    }

    private void asPlayerOne(Character character) {
        ops.player(1).removeCharacter();
        player(1).character(character);
    }

    private static Followup draws(int count) {
        return single(new PlayerDecisionEvent<>(1, DrawSkillCardsEvent.class, drawExactly(count)));
    }
}
