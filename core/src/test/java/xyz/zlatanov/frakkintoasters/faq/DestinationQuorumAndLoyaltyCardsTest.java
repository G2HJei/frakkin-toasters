package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.EndInfiltrationEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignArbitratorEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignMissionSpecialistEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignVicePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ConsultTheOracleEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PlayQuorumCardWithoutTargetEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PresidentialPardonEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.GasCloudEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamagePilesEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.ResolveFinalFiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtAllLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseBattlestarDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class DestinationQuorumAndLoyaltyCardsTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR));
    }

    // "Can a Cylon with the "send someone on Galactica to the Brig" reveal power use this on a player on New Caprica or
    // Pegasus?" "No, the card says someone on Galactica, and those locations are not on Galactica." (Corey)
    @Test
    void theBrigPowerReachesOnlyGalactica() {
        afterGalacticasReturn(LoyaltyCard.CYLON_SEND_TO_BRIG);

        assertEquals(Set.of(single(new CylonPowerSendToBrigEvent(1, 4)), single(new NoOpEvent(1))), options());
        choose(1, new CylonPowerSendToBrigEvent(1, 4));
        assertAt(BRIG, CHIEF_GALEN_TYROL);
    }

    @Test
    void theSickbayPowerReachesOnlyGalactica() {
        afterGalacticasReturn(LoyaltyCard.CYLON_SEND_TO_SICKBAY);

        assertEquals(Set.of(single(new CylonPowerSendToSickbayEvent(1, 4)), single(new NoOpEvent(1))), options());
    }

    // "Can one play a Quorum card with no legal target?" "Yes. However, when you play a Quorum card, you must choose a legal
    // target if able." (Corey)
    @Test
    void aQuorumCardWithoutALegalTargetMayBePlayed() {
        quorum(EXECUTE_PRISONER, ARREST_ORDER);

        assertRefused(4, new PlayQuorumCardWithoutTargetEvent(4, ARREST_ORDER));
        run(new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));

        assertEquals(List.of(ARREST_ORDER), game().presidentHand().cards());
        assertEquals(EXECUTE_PRISONER, game().decks().deck(QUORUM).lastDiscarded());

        setUp(ops -> ops.player(1).sendTo(BRIG));
        quorum(EXECUTE_PRISONER);
        assertInvalid(new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));
    }

    // It is an action like any other of the hand.
    @Test
    void theActionStepOffersACardWithoutALegalTarget() {
        quorum(EXECUTE_PRISONER);

        run(new PlayerDecisionEvent<>(4, ActionEvent.class));
        submit(4, new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));

        assertTrue(game().presidentHand().isEmpty());
    }

    // "Presidential Pardon should be discarded after use." (Tim)
    @Test
    void presidentialPardonIsDiscarded() {
        setUp(ops -> ops.player(1).sendTo(BRIG));
        quorum(PRESIDENTIAL_PARDON);

        run(new PresidentialPardonEvent(4, 1, COMMAND));

        assertAt(COMMAND, SAUL_TIGH);
        assertTrue(game().presidentHand().isEmpty());
        assertEquals(PRESIDENTIAL_PARDON, game().decks().deck(QUORUM).lastDiscarded());
    }

    // "Players cannot choose the Loyalty deck or the Agenda deck. If using the Daybreak expansion, players cannot choose the
    // Motive deck." (FAQ)
    @Test
    void consultTheOracleLooksAtNoLoyaltyOrMotiveDeck() {
        quorum(CONSULT_THE_ORACLE);
        stack(LOYALTY, NOT_CYLON);
        stack(MOTIVE, MotiveCard.SAVOR_THEIR_DEMISE);

        assertInvalid(new ConsultTheOracleEvent(4, LOYALTY));
        assertInvalid(new ConsultTheOracleEvent(4, MOTIVE));
        run(new ConsultTheOracleEvent(4, SUPER_CRISIS));
        assertEquals(CONSULT_THE_ORACLE, game().decks().deck(QUORUM).lastDiscarded());
    }

    // "The player may split them and put them in any order in any combination." (Corey, on "Gas Cloud")
    @Test
    void gasCloudSplitsTheThreeCrisisCardsInAnyOrder() {
        stack(CRISIS, WITCH_HUNT, RESISTANCE, BOMB_THREAT, WATER_SABOTAGED);

        run(new GasCloudEvent(1));

        // 3! orders, each cut in 4 places between the top and the bottom
        assertEquals(24, options().size());
        choose(1, new PlaceCrisisCardsEvent(1, List.of(RESISTANCE), List.of(BOMB_THREAT, WITCH_HUNT)));
        val deck = game().decks().<CrisisCard>deck(CRISIS).cards();
        assertEquals(List.of(RESISTANCE, WATER_SABOTAGED), deck.subList(0, 2));
        assertEquals(List.of(BOMB_THREAT, WITCH_HUNT), deck.subList(deck.size() - 2, deck.size()));
    }

    // "Players set up the New Caprica Phase during the "Kobol Instructions" step of Jumping the Fleet, and then advance the
    // Jump Preparation track by 2 after the "Reset Jump Preparation Track" step." (FAQ)
    @Test
    void lionsHeadNebulaIntoNewCapricaKeepsItsTwoSteps() {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        jumpToLionsHeadNebula();

        assertTrue(game().galacticaAway());
        assertEquals(JumpPreparation.POSITION_2, galactica().jumpPreparation());
    }

    // "The rules for the Crossroads Phase tells players to skip the "Reset Jump Preparation Track" step, but players should
    // still advance the track by 2 after that step would be resolved, even when it is skipped." (FAQ)
    @Test
    void lionsHeadNebulaIntoTheIonianNebulaKeepsItsTwoSteps() {
        newGame(4, ObjectiveCard.IONIAN_NEBULA);
        piles(CROSSROADS, List.of(), List.of()); // only the battle is left of the phase
        jumpToLionsHeadNebula();

        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
        assertEquals(JumpPreparation.POSITION_2, galactica().jumpPreparation());
    }

    private void jumpToLionsHeadNebula() {
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        admiral(1);
        president(4);
        setUp(ops -> {
            game().players().forEach(player -> ops.trauma().discard(player.number(), List.copyOf(player.trauma()))); // nor the Trial
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
        });
        stack(DESTINATION, DestinationCard.LIONS_HEAD_NEBULA, DestinationCard.ICY_MOON);

        run(new JumpingTheFleetEvent(false));
        choose(1, new ChooseDestinationEvent(1, DestinationCard.LIONS_HEAD_NEBULA, List.of(DestinationCard.ICY_MOON)));
        takeFirstOptions();
    }

    private void takeFirstOptions() {
        while (!idle()) {
            if (pending() instanceof PendingInput.AwaitingChoice(var player, var options)) {
                choose(player, options.stream().min((a, b) -> a.toString().compareTo(b.toString())).orElseThrow());
            } else {
                pass();
            }
        }
    }

    // "Can an infiltrating Cylon be the target of the Assign Vice President card?" "No. But an Infiltrating Cylon Leader may
    // be given other Quorum Cards such as "Assign Mission Specialist" or "Assign Arbitrator" when they are played. When a
    // Cylon Leader ends his Infiltration, he discards any Quorum Cards he was given without effect." (FAQ)
    @Test
    void anInfiltratingLeaderHoldsTheAssignCardsButTheVicePresidents() {
        seat(3, CAPRICA_SIX, HUMAN_FLEET);
        setUp(ops -> ops.player(3).infiltrateGalactica(RESEARCH_LAB));
        quorum(ASSIGN_VICE_PRESIDENT, ASSIGN_MISSION_SPECIALIST, ASSIGN_ARBITRATOR);

        assertInvalid(new AssignVicePresidentEvent(4, 3));
        run(new AssignMissionSpecialistEvent(4, 3));
        run(new AssignArbitratorEvent(4, 3));
        assertEquals(List.of(new QuorumCardInPlay(ASSIGN_MISSION_SPECIALIST, 3), new QuorumCardInPlay(ASSIGN_ARBITRATOR, 3)),
                game().quorumCardsInPlay());

        run(new EndInfiltrationEvent(3));

        assertTrue(game().quorumCardsInPlay().isEmpty());
        assertEquals(Set.of(ASSIGN_MISSION_SPECIALIST, ASSIGN_ARBITRATOR),
                Set.copyOf(game().decks().<QuorumCard>deck(QUORUM).discardedCards()));
    }

    // "For each of the five damage tokens drawn, the current player chooses whether to draw a Galactica or Pegasus damage
    // token. The player that revealed the Loyalty Card then chooses which two of those five tokens to resolve." (FAQ)
    @Test
    void theCurrentPlayerPicksThePilesOfAnotherPlayersDamage() {
        deal(3, LoyaltyCard.CYLON_DAMAGE_GALACTICA);

        run(new RevealCylonEvent(3, LoyaltyCard.CYLON_DAMAGE_GALACTICA));
        choose(3, new CylonPowerDamageGalacticaEvent(3));

        // 0 to 4 of the five from Pegasus' four tokens
        assertEquals(Set.copyOf(IntStream.rangeClosed(0, 4)
                .mapToObj(pegasus -> single(new CylonPowerDamagePilesEvent(1, 3, pegasus)))
                .toList()), options());
        choose(1, new CylonPowerDamagePilesEvent(1, 3, 3));

        assertEquals(3, asked());
        assertEquals(10, options().size()); // every pair of the five
        options().forEach(option -> {
            val tokens = (ChooseBattlestarDamageTokensEvent) ((Followup.Single) option).event();
            assertEquals(2, tokens.galacticaResolved().size() + tokens.pegasusResolved().size());
            assertEquals(2, tokens.galacticaResolved().size() + tokens.galacticaReturned().size());
            assertEquals(3, tokens.pegasusResolved().size() + tokens.pegasusReturned().size());
        });
    }

    // "All effects of the Final Five Loyalty Cards must be applied, even if the player examining the cards or the character
    // whose cards are being examined is executed. The current player chooses the order in which the cards are resolved."
    @Test
    void everyFinalFiveCardIsResolvedInTheCurrentPlayersOrder() {
        deal(3, LoyaltyCard.FINAL_FIVE_YOU_ARE_EXECUTED, LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED,
                LoyaltyCard.FINAL_FIVE_DAMAGE_GALACTICA_TWICE);
        val tokens = game().decks().deck(DeckId.GALACTICA_DAMAGE).size() + game().decks().deck(DeckId.PEGASUS_DAMAGE).size();

        run(new LookAtAllLoyaltyCardsEvent(2, 3));

        assertEquals(1, asked());
        assertEquals(3, options().size());
        chooseFirst(LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED);
        submit(2, new SelectCharacterEvent(2, KARL_HELO_AGATHON));
        assertEquals(1, asked());
        assertEquals(2, options().size());
        chooseFirst(LoyaltyCard.FINAL_FIVE_YOU_ARE_EXECUTED);
        submit(3, new SelectCharacterEvent(3, SHARON_BOOMER_VALERII));
        takeFirstOptions();

        assertTrue(facts(PlayerFact.CharacterRemoved.class).contains(new PlayerFact.CharacterRemoved(2, LOUANNE_KAT_KATRAINE)));
        assertTrue(facts(PlayerFact.CharacterRemoved.class).contains(new PlayerFact.CharacterRemoved(3, CHIEF_GALEN_TYROL)));
        assertEquals(tokens - 2,
                game().decks().deck(DeckId.GALACTICA_DAMAGE).size() + game().decks().deck(DeckId.PEGASUS_DAMAGE).size());
    }

    // "If an unrevealed Cylon has a Personal Goal loyalty card at the end of the game, do you lose the resources on it?"
    // "Yes. He is still a human player by the game terms" (Tim)
    @Test
    void thePersonalGoalOfAnUnrevealedCylonCostsItsResource() {
        deal(3, LoyaltyCard.CYLON_REDUCE_MORALE, LoyaltyCard.NOT_CYLON_SACRIFICE);
        val before = resources();

        run(new EndGameEvent());

        assertEquals(before - 1, resources());
    }

    // "Can you choose yourself if you are otherwise a legal target?" "Not unless no other legal choice exists. If you are
    // President and Admiral and must look at the President or Admiral's loyalty card, nothing happens, but if you are not
    // Admiral and the same choice happens, you must look at the President's loyalty card(s)." (Tim)
    @Test
    void theAdmiralLooksAtThePresidentsLoyaltyCard() {
        deal(1, NOT_CYLON);
        deal(4, NOT_CYLON);

        failCylonScreenings();

        assertEquals(List.of(4), facts(PlayerFact.LoyaltyCardSeen.class).stream().map(PlayerFact.LoyaltyCardSeen::targetPlayerNumber).toList());
    }

    @Test
    void thePresidentAndAdmiralLooksAtNothing() {
        president(1);
        deal(1, NOT_CYLON);

        failCylonScreenings();

        assertTrue(facts(PlayerFact.LoyaltyCardSeen.class).isEmpty());
    }

    private void failCylonScreenings() {
        check(SkillCheckType.CYLON_SCREENINGS);
        passAll();
    }

    private int resources() {
        return galactica().fuel() + galactica().food() + galactica().morale() + galactica().population();
    }

    private void chooseFirst(LoyaltyCard card) {
        choose(asked(), options().stream()
                .filter(option -> option instanceof Followup.AllOf(var followups)
                        && followups.getFirst().equals(single(new ResolveFinalFiveCardEvent(3, card, 2))))
                .findFirst().orElseThrow());
    }

    // The revealer is on Galactica, as player 4; player 2 is on New Caprica and player 3 on Pegasus.
    private void afterGalacticasReturn(LoyaltyCard power) {
        newCaprica(WILLIAM_ADAMA);
        setUp(ops -> {
            ops.newCaprica().returnGalactica();
            ops.player(1).moveTo(COMMAND);
            ops.player(2).moveTo(SHIPYARD);
            ops.player(3).moveTo(PEGASUS_CIC);
            ops.player(4).moveTo(HANGAR_DECK);
        });
        deal(1, power);

        run(new RevealCylonEvent(1, power));
    }

    // "Can the "Send a Character to Sickbay" reveal power be used on someone already in Sickbay?" "Yes." (Corey)
    @Test
    void theSickbayPowerMakesAPatientDiscard() {
        setUp(ops -> ops.player(4).sendTo(SICKBAY));
        hand(4, card(1, REPAIR), card(2, REPAIR));
        deal(1, LoyaltyCard.CYLON_SEND_TO_SICKBAY);

        run(new RevealCylonEvent(1, LoyaltyCard.CYLON_SEND_TO_SICKBAY));
        choose(1, new CylonPowerSendToSickbayEvent(1, 4));
        submit(4, new DiscardSkillCardsEvent(4, List.of(card(1, REPAIR), card(2, REPAIR))));

        assertAt(SICKBAY, TOM_ZAREK);
        assertTrue(player(4).skillCards().isEmpty());
    }

    // "Players on New Caprica go to detention, otherwise to the Brig." (Corey)
    @Test
    void arrestOrderFollowsTheTargetAfterGalacticasReturn() {
        newCaprica(WILLIAM_ADAMA);
        setUp(ops -> {
            ops.newCaprica().returnGalactica();
            ops.player(1).moveTo(COMMAND);
            ops.player(2).moveTo(SHIPYARD);
            ops.player(3).moveTo(HANGAR_DECK);
        });
        president(1);
        quorum(ARREST_ORDER, ARREST_ORDER);

        run(new ArrestOrderEvent(1, 2));
        assertAt(DETENTION, LOUANNE_KAT_KATRAINE);

        setUp(ops -> ops.player(1).moveTo(SHIPYARD));
        rolls(8); // the President's, for a card played on New Caprica
        run(new ArrestOrderEvent(1, 3));
        assertAt(BRIG, SAUL_TIGH);
    }
}
