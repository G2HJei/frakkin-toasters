package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.AssumeCommandEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.MakeADealEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EnactProductionQuotasEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PresidentialPardonEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.MotiveCards;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerReduceMoraleEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.FinishCylonRevealEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEventProcessor;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonRevealPowers;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEventProcessor;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

/**
 * "Detention" in the place of the "Brig" (rules 9.8.2 to 9.8.2.2): who goes there, what it shares with the "Brig" and
 * what it doesn't.
 * <p>
 * Galactica is away. Kara "Starbuck" Thrace is player 1, the current player and the CAG, William Adama player 2 and the
 * Admiral, Laura Roslin player 3 and the President, Galen Tyrol player 4, all at "Resistance HQ".
 */
class DetentionTest extends NewCapricaHarness {

    private static final List<SkillCard> FIVE_CARDS = List.of(new SkillCard(1, REPAIR), new SkillCard(1, REPAIR),
            new SkillCard(1, REPAIR), new SkillCard(2, REPAIR), new SkillCard(2, REPAIR));

    @BeforeEach
    void setUp() {
        newGame(4);
        seat(1, KARA_STARBUCK_THRACE, RESISTANCE_HQ);
        seat(2, WILLIAM_ADAMA, RESISTANCE_HQ);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        seat(4, CHIEF_GALEN_TYROL, RESISTANCE_HQ);
        cag(KARA_STARBUCK_THRACE);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        occupy();
    }

    // The effects that choose a character, and the card that names him.
    static Stream<Event> sends() {
        return Stream.of(
                new SendToBrigEvent(2),
                new ChooseCharacterForBrigEvent(1, 2));
    }

    // "Any effect that would send a character on a New Caprica location to the "Brig" sends them to "Detention" instead."
    // (rule 9.8.2)
    @ParameterizedTest
    @MethodSource("sends")
    void theBrigIsDetention(Event send) {
        play(send);

        assertAt(DETENTION, WILLIAM_ADAMA);
        assertRefused(new ChooseCharacterForBrigEvent(1, 2)); // he is there already
    }

    // The "You Are a Cylon" powers choose "a character on Galactica".
    @Test
    void theRevealPowersDontReachNewCaprica() {
        assertRefused(new CylonPowerSendToBrigEvent(1, 2));
        assertRefused(new CylonPowerSendToSickbayEvent(1, 2));
        assertEquals(NONE, CylonRevealPowers.power(game, 1, CYLON_SEND_TO_BRIG));
        assertEquals(NONE, CylonRevealPowers.power(game, 1, CYLON_SEND_TO_SICKBAY));
    }

    // "If the Admiral or CAG is sent to "Detention," they retain their Title Cards." (rule 9.8.2)
    @Test
    void theTitlesStay() {
        play(new SendToBrigEvent(1));
        play(new SendToBrigEvent(2));
        play(new SendToBrigEvent(3));

        assertEquals(KARA_STARBUCK_THRACE, cag());
        assertEquals(WILLIAM_ADAMA, admiral());
        assertEquals(LAURA_ROSLIN, president());
        assertTrue(MakeAdmiralEventProcessor.canBecomeAdmiral(game, KARA_STARBUCK_THRACE));
    }

    @Test
    void theTitlesLeaveThemInTheBrig() {
        assertEquals(single(new DetermineNextAdmiralEvent()), run(new SendToBrigEvent(2, BRIG)));
        assertFalse(MakeAdmiralEventProcessor.canBecomeAdmiral(game, WILLIAM_ADAMA));
    }

    // "Cylon players cannot be sent to "Detention"" (rule 9.8.2).
    @Test
    void aRevealedCylonIsNotSentThere() {
        reveal(4, CYLON_REDUCE_MORALE);

        assertRefused(new ChooseCharacterForBrigEvent(1, 4));
        play(new SendToBrigEvent(4));

        assertAt(RESISTANCE_HQ, CHIEF_GALEN_TYROL);
    }

    // He doesn't move, and no effect takes him elsewhere (FAQ).
    @Test
    void aPrisonerStays() {
        assertTrue(Actions.canMove(game, player(1)));
        play(new SendToBrigEvent(1));

        assertFalse(Actions.canMove(game, player(1)));
        assertRefused(new MoveEvent(1, SHIPYARD, null));
        play(new SendToSickbayEvent(1));
        assertAt(DETENTION, KARA_STARBUCK_THRACE);
    }

    // "A character in "Detention" may play a maximum of two Skill Cards" (rule 10.3.1), one in the "Brig" only one.
    @Test
    void atMostTwoCardsIntoACheck() {
        ops.skillCheck().start(SkillCheckType.WATER_SABOTAGED);
        assertTrue(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 5));

        play(new SendToBrigEvent(1));

        assertTrue(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 2));
        assertFalse(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 3));
        moveTo(BRIG, KARA_STARBUCK_THRACE);
        assertFalse(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 2));
    }

    // A turn takes one "Executive Order" (A2.3.8.4), so the one the target holds is no action to him. Laura Roslin can't pay
    // for "Detention"'s action with it alone ("Terminal Illness"), and has no other.
    @Test
    void aPrisonerWithoutAnActionTakesNoExecutiveOrder() {
        newGame(3);
        seat(1, KARA_STARBUCK_THRACE, DETENTION);
        seat(2, LAURA_ROSLIN, DETENTION);
        occupy();
        ops.player(2).loseMiracleTokens();
        for (int player = 1; player <= 2; player++) {
            moveTo(DETENTION, player(player).character());
            player(player).gainSkillCards(new SkillCard(1, EXECUTIVE_ORDER));
        }
        assertFalse(SkillCardPlays.canPlay(game, player(1), EXECUTIVE_ORDER));

        moveTo(RESISTANCE_HQ, LAURA_ROSLIN);

        assertTrue(SkillCardPlays.canPlay(game, player(1), EXECUTIVE_ORDER));
    }

    // Only the "Brig" keeps its prisoner from drawing a Crisis Card (choices.md).
    @Test
    void aPrisonerDrawsACrisisCard() {
        play(new SendToBrigEvent(1));
        assertNotEquals(NONE, run(new CrisisStepEvent()));

        moveTo(BRIG, KARA_STARBUCK_THRACE);
        assertEquals(NONE, run(new CrisisStepEvent()));
    }

    // "players may not use the reveal actions on Loyalty Cards while in "Detention."" (rule 9.8.2.2): he reveals without it.
    @Test
    void aPrisonerRevealsWithoutThePower() {
        player(1).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        player(4).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        moveTo(DETENTION, KARA_STARBUCK_THRACE);

        assertEquals(single(new FinishCylonRevealEvent(1, true)), run(new RevealCylonEvent(1, CYLON_REDUCE_MORALE)));
        assertEquals(all(one(new CylonPowerReduceMoraleEvent(4), new NoOpEvent(4)), single(new FinishCylonRevealEvent(4, true))),
                run(new RevealCylonEvent(4, CYLON_REDUCE_MORALE)));
    }

    // The second Mutiny Card sends him there, and whoever is there already discards and stays.
    @Test
    void theSecondMutinyCard() {
        val discard = single(new PlayerDecisionEvent<>(1, Discard1MutinyCardEvent.class));
        mutinyDeck.addOnTop(PANIC);
        mutinyDeck.addOnTop(CLIPPED_WINGS);
        player(1).mutinyCards().addOnTop(MAKE_A_DEAL);

        assertEquals(all(single(new SendToBrigEvent(1)), discard), run(new DrawMutinyCardEvent(1)));
        play(new SendToBrigEvent(1));
        ops.player(1).discard(MAKE_A_DEAL);
        assertEquals(discard, run(new DrawMutinyCardEvent(1)));
    }

    // Personal Goals and Motive Cards that name the "Brig" take "Detention" too (choices.md).
    @Test
    void goalsThatNameTheBrig() {
        player(4).mutinyCards().addOnTop(PANIC);
        assertFalse(RevealPersonalGoalEventProcessor.canReveal(game, player(4), NOT_CYLON_POLITICAL_INTRIGUE));
        assertFalse(MotiveCards.canReveal(game, player(4), MotiveCard.MAKE_AN_ALLY));
        assertFalse(RevealPersonalGoalEventProcessor.canReveal(game, player(3), NOT_CYLON_SELF_DESTRUCTION));

        play(new SendToBrigEvent(3));

        assertTrue(RevealPersonalGoalEventProcessor.canReveal(game, player(4), NOT_CYLON_POLITICAL_INTRIGUE));
        assertTrue(MotiveCards.canReveal(game, player(4), MotiveCard.MAKE_AN_ALLY));
        assertTrue(RevealPersonalGoalEventProcessor.canReveal(game, player(3), NOT_CYLON_SELF_DESTRUCTION));
    }

    @Test
    void assumeCommandIsNotPlayedFromThere() {
        player(1).mutinyCards().addOnTop(ASSUME_COMMAND);
        player(1).gainSkillCards(FIVE_CARDS.toArray(SkillCard[]::new));
        assertDoesNotThrow(() -> prepare(new AssumeCommandEvent(1, FIVE_CARDS)));

        play(new SendToBrigEvent(1));

        assertRefused(new AssumeCommandEvent(1, FIVE_CARDS));
    }

    // "Make a Deal" names any location on Galactica: for a prisoner of "Detention" any on New Caprica, the hazardous one
    // too (choices.md).
    @Test
    void aDealFreesAPrisoner() {
        player(1).mutinyCards().addOnTop(MAKE_A_DEAL);
        assertRefused(new MakeADealEvent(1, 2, SHIPYARD, 4));

        play(new SendToBrigEvent(2));

        assertRefused(new MakeADealEvent(1, 2, COMMAND, 4));
        assertRefused(new MakeADealEvent(1, 2, DETENTION, 4));
        assertDoesNotThrow(() -> prepare(new MakeADealEvent(1, 2, MEDICAL_CENTER, 4)));
        assertDoesNotThrow(() -> prepare(new MakeADealEvent(1, 2, SHIPYARD, 4)));
    }

    // "While the President is on a New Caprica location, any Quorum Card effects that apply to the "Brig" apply to
    // "Detention" instead." (rule 9.8.2.1)
    @Test
    void theQuorumCardsOfAPresidentOnNewCaprica() {
        presidentHand.addOnTop(ARREST_ORDER, EXECUTE_PRISONER, PRESIDENTIAL_PARDON);
        assertFalse(QuorumCardPlays.hasEffect(game, player(3), EXECUTE_PRISONER));
        assertFalse(QuorumCardPlays.hasEffect(game, player(3), PRESIDENTIAL_PARDON));

        play(new SendToBrigEvent(4));

        assertRefused(new ArrestOrderEvent(3, 4));
        assertRefused(new PresidentialPardonEvent(3, 4, COMMAND));
        assertRefused(new PresidentialPardonEvent(3, 4, MEDICAL_CENTER));
        assertDoesNotThrow(() -> prepare(new PresidentialPardonEvent(3, 4, SHIPYARD)));
        assertEquals(all(new ExecuteEvent(4), new PresidentDetentionRollEvent(3, LAURA_ROSLIN)), run(new ExecutePrisonerEvent(3, 4)));
    }

    // Once the President and the target may be on different boards, "Arrest Order" follows the target, and the prisoners a
    // card names are those of the President's board (rule 9.8.2.1).
    @Test
    void thePresidentsPlaceDecidesWhosePrisonersTheCardNames() {
        newGame(4);
        seat(2, WILLIAM_ADAMA, COMMAND);
        seat(3, LAURA_ROSLIN, SHIPYARD);
        seat(4, CHIEF_GALEN_TYROL, SHIPYARD);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        presidentHand.addOnTop(ARREST_ORDER, ARREST_ORDER, PRESIDENTIAL_PARDON);

        play(new ArrestOrderEvent(3, 2));
        assertAt(BRIG, WILLIAM_ADAMA);
        assertRefused(new PresidentialPardonEvent(3, 2, COMMAND));

        moveTo(COMMAND, LAURA_ROSLIN);
        play(new ArrestOrderEvent(3, 4));
        assertAt(DETENTION, CHIEF_GALEN_TYROL);
        assertRefused(new PresidentialPardonEvent(3, 4, SHIPYARD));
        assertDoesNotThrow(() -> prepare(new PresidentialPardonEvent(3, 2, COMMAND)));
    }

    // While Galactica is away nobody goes to its "Brig", also not with a President off the board.
    @Test
    void aStrandedPresidentAndAnotherPlayersCard() {
        ops.player(3).removeCharacter();
        player(3).character(KARL_HELO_AGATHON);
        president(KARL_HELO_AGATHON);
        ops.player(1).holdQuorumCard(ARREST_ORDER);

        play(new ArrestOrderEvent(1, 2));

        assertAt(DETENTION, WILLIAM_ADAMA);
    }

    // The President's Title Card: "When you play a Quorum Card while on a New Caprica location, roll a die." Nobody else
    // rolls (FAQ), e.g. the player of a card that "Popular Influence" drew.
    @Test
    void onlyThePresidentRolls() {
        presidentHand.addOnTop(ENACT_PRODUCTION_QUOTAS);
        ops.player(2).holdQuorumCard(ENACT_PRODUCTION_QUOTAS);

        assertTrue(run(new EnactProductionQuotasEvent(3)).toString().contains("PresidentDetentionRollEvent"));
        assertFalse(run(new EnactProductionQuotasEvent(2)).toString().contains("PresidentDetentionRollEvent"));
    }

    @Test
    void onThreeOrLessThePresidentGoesToDetention() {
        rolled(4);
        play(new PresidentDetentionResultEvent(3));
        assertAt(RESISTANCE_HQ, LAURA_ROSLIN);

        rolled(3);
        play(new PresidentDetentionResultEvent(3));
        assertAt(DETENTION, LAURA_ROSLIN);
        assertEquals(LAURA_ROSLIN, president());
    }

    // No roll for a President it can't send: one in "Detention" already, or one his own card executed.
    @Test
    void noRollThatDecidesNothing() {
        assertNotEquals(NONE, run(new PresidentDetentionRollEvent(3, LAURA_ROSLIN)));
        assertEquals(NONE, run(new PresidentDetentionRollEvent(3, TORY_FOSTER)));

        play(new SendToBrigEvent(3));

        assertEquals(NONE, run(new PresidentDetentionRollEvent(3, LAURA_ROSLIN)));
    }
}
