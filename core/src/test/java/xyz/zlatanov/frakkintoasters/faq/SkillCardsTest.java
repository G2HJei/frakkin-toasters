package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.CardRemoved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.CardsPlaced;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.TotalStrengthDetermined;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.CriticalSituationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.NegotiationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PreventivePolicyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.StateOfEmergencyEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.KeepChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OrderChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TakeBackChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ArmoryEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.LeaveNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCylonShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.DogfightEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ForceTheirHandEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.CylonGenocidePassEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class SkillCardsTest extends FaqHarness {

    private static final Followup ACT_TWICE_2 = actTwice(2);
    private static final Followup ACT_TWICE_3 = actTwice(3);

    private static Followup actTwice(int playerNumber) {
        val action = new GrantEvent(playerNumber, GrantEvent.Grant.ACTION, GrantEvent.GrantedBy.EXECUTIVE_ORDER);
        return all(action, action);
    }

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seatPlayers();
    }

    private void seatPlayers() {
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, LAURA_ROSLIN, ADMIRALS_QUARTERS);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    // "If an XO'd player activates a board location requiring a skill check, who decides the target": "The player who was
    // given the XO." "who plays first into the Check": "Left of the Current Player."
    @Test
    void theTargetOfAnExecutiveOrderPicksTheTargetOfHisCheck() {
        seat(3, KARL_HELO_AGATHON, ADMIRALS_QUARTERS);
        for (int player = 1; player <= 4; player++) {
            hand(player, card(1, REPAIR));
        }
        hand(1, card(1, EXECUTIVE_ORDER));

        run(new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 3));
        choose(3, ACT_TWICE_3);
        submit(3, new AdmiralsQuartersEvent(3, 4));

        assertEquals(4, game().activeSkillCheck().targetPlayerNumber());
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        assertEquals(2, asked());
    }

    // "If a Cylon Leader is infiltrating and receives an Executive Order or uses a Critical Situation card, can he stop
    // infiltrating for his first action and still receive a second action": "No, they don't get a second action."
    @Test
    void aLeaderWhoStopsInfiltratingLosesTheSecondActionOfAnExecutiveOrder() {
        infiltrate(3);
        hand(1, card(1, EXECUTIVE_ORDER));

        run(new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 3));
        choose(3, ACT_TWICE_3);
        submit(3, new ReturnToResurrectionShipEvent(3));

        assertIdle();
        assertAt(RESURRECTION_SHIP, CAVIL);
    }

    @Test
    void aLeaderWhoStopsInfiltratingLosesTheActionAfterACriticalSituation() {
        infiltrate(1);
        hand(1, card(3, CRITICAL_SITUATION));

        run(new MovementStepEvent(), new ActionStepEvent());
        submit(1, new CriticalSituationEvent(1, card(3, CRITICAL_SITUATION)));
        submit(1, new ReturnToResurrectionShipEvent(1));

        assertIdle();
        assertAt(RESURRECTION_SHIP, CAVIL);
    }

    // "The player playing the card must be the one who killed the appropriate target."
    @Test
    void onlyThePlayerWhoDestroyedTheCenturionPlaysMajorVictory() {
        seat(1, SAUL_TIGH, ARMORY);
        setUp(ops -> ops.galactica().placeCenturion());
        hand(1, card(5, MAJOR_VICTORY));
        hand(2, card(5, MAJOR_VICTORY));
        rolls(8);

        run(new ArmoryEvent(1, galactica().boardingPartyTrack().keySet().iterator().next().id()));

        assertEquals(1, asked());
        assertAsksFor(PlayInterruptCardEvent.class);
        pass();
        assertIdle();
    }

    // "In both of those cases, the current player would not be able to play a Major Victory card."
    @Test
    void cylonGenocideAndBenevolentAreNoMajorVictory() {
        hand(1, card(5, MAJOR_VICTORY));
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        run(new CylonGenocidePassEvent());
        assertIdle();
        assertTrue(ids(Basestar.class).isEmpty());

        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        run(new DestroyCylonShipsEvent(GALACTICA_SPACE_1));
        assertIdle();
        assertTrue(ids(Basestar.class).isEmpty());
    }

    // "Can you discard multiple "Max Firepower" cards to continue rerolling against an occupation force?" "Yes."
    @Test
    void severalMaximumFirepowersRerollTheAttackOnAnOccupationForce() {
        newCaprica(SAUL_TIGH);
        seat(1, LEE_APOLLO_ADAMA, SHIPYARD);
        setUp(ops -> ops.newCaprica().placeOccupationForce(SHIPYARD));
        hand(1, card(3, MAXIMUM_FIREPOWER), card(4, MAXIMUM_FIREPOWER));
        rolls(1, 2, 8);

        run(new AttackOccupationForcesEvent(1));
        passUntil(PlayInterruptCardEvent.class);
        submit(1, PlayInterruptCardEvent.play(1, card(3, MAXIMUM_FIREPOWER)));
        passUntil(PlayInterruptCardEvent.class);
        submit(1, PlayInterruptCardEvent.play(1, card(4, MAXIMUM_FIREPOWER)));
        passAll();

        assertEquals(0, rollsLeft());
        assertEquals(0, game().boards().newCaprica().occupationForces(SHIPYARD));
    }

    // "Can Preventative Policy be used to prevent the loss of resources during the final jump away from New Caprica?" "Yes."
    @Test
    void preventivePolicyReducesALossOfTheOrderToLeave() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> ops.newCaprica().returnGalactica());
        hand(1, card(3, PREVENTIVE_POLICY));
        val population = game().boards().galactica().population();
        val lost = Stream.concat(game().boards().newCaprica().lockedShips().stream(), game().boards().newCaprica().preparedShips().stream())
                .mapToInt(ship -> ship.populationCost()).sum();

        run(new PreventivePolicyEvent(1, card(3, PREVENTIVE_POLICY), Resource.POPULATION), new LeaveNewCapricaEvent());

        assertTrue(lost > 0);
        assertEquals(population - lost + 1, engine.view().boards().galactica().population());
    }

    // "If a player plays "State of Emergency" and executes another player, does the executed player still get the move or
    // action (possibly as a newly-revealed Cylon or as a new character)?" "Yes."
    @Test
    void aPlayerExecutedDuringAStateOfEmergencyStillGetsHisTurnOfIt() {
        president(1);
        quorum(QuorumCard.EXECUTE_PRISONER);
        setUp(ops -> ops.player(2).moveTo(BRIG));
        hand(1, card(6, STATE_OF_EMERGENCY));

        run(new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));
        submit(1, new ExecutePrisonerEvent(1, 2));
        submit(2, new SelectCharacterEvent(2, SHARON_BOOMER_VALERII));

        assertEquals(2, asked());
        submit(2, new MoveEvent(2, COMMAND, null));
        assertAt(COMMAND, SHARON_BOOMER_VALERII);
        assertEquals(3, asked());
    }

    @Test
    void aPlayerExecutedAsACylonDuringAStateOfEmergencyStillGetsHisTurnOfIt() {
        president(1);
        quorum(QuorumCard.EXECUTE_PRISONER);
        setUp(ops -> ops.player(2).moveTo(BRIG));
        deal(2, LoyaltyCard.CYLON_REDUCE_MORALE);
        hand(1, card(6, STATE_OF_EMERGENCY));

        run(new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));
        submit(1, new ExecutePrisonerEvent(1, 2));
        passUntil(MoveEvent.class);

        assertEquals(2, asked());
        assertFalse(player(2).isHuman());
        submit(2, new MoveEvent(2, CAPRICA, null));
        assertEquals(3, asked());
    }

    // "Can XO or Critical Situation (Pegasus) be played in the same turn as "State of Emergency"?" "Yes."
    @Test
    void anExecutiveOrderMayBePlayedDuringAStateOfEmergency() {
        hand(1, card(6, STATE_OF_EMERGENCY), card(1, EXECUTIVE_ORDER));

        run(new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));
        submit(1, new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 2));
        choose(2, ACT_TWICE_2);
        pass();
        pass();

        assertEquals(2, asked()); // his turn of the "State of Emergency"
        pass();
        assertEquals(3, asked());
    }

    @Test
    void aStateOfEmergencyMayBePlayedAfterACriticalSituation() {
        hand(1, card(3, CRITICAL_SITUATION), card(6, STATE_OF_EMERGENCY));

        run(new MovementStepEvent(), new ActionStepEvent());
        submit(1, new CriticalSituationEvent(1, card(3, CRITICAL_SITUATION)));
        submit(1, new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));

        for (int player = 1; player <= 4; player++) {
            assertEquals(player, asked());
            pass();
        }
    }

    // "Once the card has been played, its action will be resolved completely, even if the current player is executed or
    // revealed as a Cylon."
    @Test
    void aStateOfEmergencyGoesOnAfterItsPlayerRevealed() {
        deal(1, LoyaltyCard.CYLON_REDUCE_MORALE);
        hand(1, card(6, STATE_OF_EMERGENCY));

        run(new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));
        submit(1, new RevealCylonEvent(1, LoyaltyCard.CYLON_REDUCE_MORALE));

        while (asked() == 1) {
            choose(1, options().iterator().next());
        }
        for (int player = 2; player <= 4; player++) {
            assertEquals(player, asked());
            pass();
        }
    }

    // "Red Tape only checks the printed values of the cards."
    @Test
    void redTapeLeavesTheCardsEstablishNetworkDoubled() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, RED_TAPE), card(0, ESTABLISH_NETWORK));
        hand(3, card(3, REPAIR), card(5, EXPLOIT_A_WEAKNESS));

        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, RED_TAPE), card(0, ESTABLISH_NETWORK)),
                List.of(card(3, REPAIR), card(5, EXPLOIT_A_WEAKNESS)));
        choose(1, new ResolveSkillCheckAbilityEvent(ESTABLISH_NETWORK));
        choose(1, new ResolveSkillCheckAbilityEvent(RED_TAPE));

        assertEquals(List.of(card(5, EXPLOIT_A_WEAKNESS)), removed());
    }

    // "Quick thinking looks at the printed value of the card."
    @Test
    void quickThinkingTakesACardEstablishNetworkDoubled() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, QUICK_THINKING), card(0, ESTABLISH_NETWORK));
        hand(3, card(3, REPAIR), card(4, MAXIMUM_FIREPOWER));

        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, QUICK_THINKING), card(0, ESTABLISH_NETWORK)),
                List.of(card(3, REPAIR), card(4, MAXIMUM_FIREPOWER)));
        choose(1, new ResolveSkillCheckAbilityEvent(ESTABLISH_NETWORK));

        assertRefused(1, new QuickThinkingEvent(card(4, MAXIMUM_FIREPOWER)));
        submit(1, new QuickThinkingEvent(card(3, REPAIR)));
        assertEquals(List.of(card(3, REPAIR)), player(1).skillCards().cards());
    }

    // "The current player chooses one to resolve first. If you resolve Trust Instincts first, the 5s and 6s revealed by that
    // will be discarded by Red Tape. If you resolve Red Tape first, any 5/6 drawn by Trust Instincts will NOT be discarded."
    @Test
    void redTapeDiscardsWhatTrustInstinctsDrewBefore() {
        redTapeAndTrustInstincts();
        choose(1, new ResolveSkillCheckAbilityEvent(TRUST_INSTINCTS));

        assertEquals(Set.of(card(5, MAXIMUM_FIREPOWER), card(6, BUILD_NUKE)), Set.copyOf(removed()));
    }

    @Test
    void redTapeLeavesWhatTrustInstinctsDrawsAfter() {
        redTapeAndTrustInstincts();
        choose(1, new ResolveSkillCheckAbilityEvent(RED_TAPE));

        assertEquals(List.of(), removed());
        assertTrue(facts(CardsPlaced.class).stream().anyMatch(placed -> placed.cards().contains(card(5, MAXIMUM_FIREPOWER))));
    }

    // The same choice when "Force Their Hand" brings "Trust Instincts" in: its ability is ordered with the ones left.
    @Test
    void redTapeDiscardsWhatATrustInstinctsPlayedByForceTheirHandDrew() {
        forceTrustInstinctsIn();
        choose(1, new ResolveSkillCheckAbilityEvent(TRUST_INSTINCTS));

        assertEquals(Set.of(card(5, MAXIMUM_FIREPOWER), card(6, BUILD_NUKE)), Set.copyOf(removed()));
    }

    @Test
    void redTapeLeavesWhatATrustInstinctsPlayedByForceTheirHandDrawsAfter() {
        forceTrustInstinctsIn();
        choose(1, new ResolveSkillCheckAbilityEvent(RED_TAPE));

        assertEquals(List.of(), removed());
        assertTrue(facts(CardsPlaced.class).stream().anyMatch(placed -> placed.cards().contains(card(5, MAXIMUM_FIREPOWER))));
    }

    private void forceTrustInstinctsIn() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER), card(5, MAXIMUM_FIREPOWER), card(6, BUILD_NUKE));
        hand(1, card(0, TRUST_INSTINCTS));
        hand(2, card(0, FORCE_THEIR_HAND), card(0, RED_TAPE));
        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, FORCE_THEIR_HAND), card(0, RED_TAPE)), List.of());
        choose(1, new ResolveSkillCheckAbilityEvent(FORCE_THEIR_HAND));
        submit(1, new ForceTheirHandEvent(1, card(0, TRUST_INSTINCTS)));
    }

    private List<SkillCard> removed() {
        return facts(CardRemoved.class).stream().map(CardRemoved::card).toList();
    }

    private void redTapeAndTrustInstincts() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER), card(5, MAXIMUM_FIREPOWER), card(6, BUILD_NUKE));
        hand(2, card(0, RED_TAPE), card(0, TRUST_INSTINCTS));
        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, RED_TAPE), card(0, TRUST_INSTINCTS)), List.of());
        assertEquals(1, asked());
    }

    // "It adds one to the total strength for each zero-strength card in the check during the "Total Strength" step, even if
    // more cards were added since the effect was resolved."
    @Test
    void allHandsOnDeckCountsTheZerosAddedLater() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER), card(0, IRON_WILL), card(0, INSTALL_UPGRADES));
        hand(2, card(0, ALL_HANDS_ON_DECK), card(0, TRUST_INSTINCTS));
        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, ALL_HANDS_ON_DECK), card(0, TRUST_INSTINCTS)), List.of());

        choose(1, new ResolveSkillCheckAbilityEvent(ALL_HANDS_ON_DECK));
        passAll();

        assertEquals(List.of(4 - 2), facts(TotalStrengthDetermined.class).stream().map(TotalStrengthDetermined::totalStrength).toList());
    }

    // "Current player chooses to resolve AHOD, then QT, picking up AHOD. Remaining 0's DO still have +1"
    @Test
    void allHandsOnDeckCountsAfterQuickThinkingTookIt() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, ALL_HANDS_ON_DECK), card(0, QUICK_THINKING));
        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, ALL_HANDS_ON_DECK), card(0, QUICK_THINKING)), List.of());

        choose(1, new ResolveSkillCheckAbilityEvent(ALL_HANDS_ON_DECK));
        submit(1, new QuickThinkingEvent(card(0, ALL_HANDS_ON_DECK)));
        passAll();

        assertEquals(List.of(-1), facts(TotalStrengthDetermined.class).stream().map(TotalStrengthDetermined::totalStrength).toList());
    }

    // "How many skill cards does a player draw for 'Install Upgrades' if the check results in a partial pass?" "Zero."
    @Test
    void installUpgradesDrawsNothingOnAPartialPass() {
        assertEquals(1, upgradesAt(card(2, EXECUTIVE_ORDER)));
        assertEquals(0, upgradesAt(card(3, EXECUTIVE_ORDER)));
        assertEquals(2, upgradesAt(card(3, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER)));
    }

    // "Elections Loom": 8, a partial pass from 5. The Destiny deck adds 2.
    private int upgradesAt(SkillCard... cards) {
        setUpGame();
        president(4);
        hand(2, card(0, INSTALL_UPGRADES));
        hand(3, cards);
        val before = player(1).skillCards().size();
        checkWith(SkillCheckType.ELECTIONS_LOOM, List.of(card(0, INSTALL_UPGRADES)), List.of(cards));
        while (asksFor(DiscardSkillCardsEvent.class)) { // the President's, before the draw
            submit(4, new DiscardSkillCardsEvent(4, player(4).skillCards().cards()));
        }
        return player(1).skillCards().size() - before;
    }

    // "If Political Prowess or Boomer's "Mysterious Intuition" Ability is used to make a check pass, "Change of Plans" may be
    // played to change the pass result."
    @Test
    void changeOfPlansFollowsPoliticalProwess() {
        seat(1, SAUL_TIGH, ADMIRALS_QUARTERS);
        hand(2, card(4, POLITICAL_PROWESS));
        hand(3, card(3, CHANGE_OF_PLANS));

        run(new AdmiralsQuartersEvent(1, 4));
        passUntil(PlayInterruptCardEvent.class);
        submit(2, PlayInterruptCardEvent.play(2, card(4, POLITICAL_PROWESS)));
        choose(2, new PoliticalProwessEvent(2, true));

        assertEquals(3, asked());
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        assertAsksFor(PickDrawEvent.class);
        assertAt(ADMIRALS_QUARTERS, LAURA_ROSLIN);
    }

    @Test
    void changeOfPlansFollowsMysteriousIntuition() {
        seat(2, SHARON_BOOMER_VALERII, RESEARCH_LAB);
        hand(3, card(3, CHANGE_OF_PLANS));
        setUp(ops -> ops.player(2).gainMiracleToken());
        val morale = galactica().morale();

        setUp(ops -> ops.skillCheck().start(SkillCheckType.INFORMING_THE_PUBLIC));
        run(FollowupUtils.beforeSkillCheckFollowups(engine.view()));
        passUntil(MysteriousIntuitionEvent.class);
        choose(2, new MysteriousIntuitionEvent(2, true));

        assertEquals(3, asked());
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        assertAsksFor(PickDrawEvent.class);
        assertEquals(SkillCheckResult.PASS, game().activeSkillCheck().result());
        assertEquals(morale, galactica().morale());
    }

    // "These occur at the same time (they are both changing the pass result). Current player determines the order. If CoP goes
    // second, no execution and humans draw 2."
    @Test
    void changeOfPlansAfterIntolerantDrawsAndExecutesNobody() {
        changeOfPlansBesideIntolerant();
        choose(3, new KeepChangeOfPlansEvent(3));

        choose(1, new OrderChangeOfPlansEvent(false));

        assertFalse(asksFor(IntolerantEvent.class));
        assertAsksFor(PickDrawEvent.class);
        assertAt(ADMIRALS_QUARTERS, LAURA_ROSLIN);
    }

    // "If CoP goes first, execution and no human draw."
    @Test
    void changeOfPlansBeforeIntolerantExecutesAndDrawsNothing() {
        changeOfPlansBesideIntolerant();
        choose(3, new KeepChangeOfPlansEvent(3));

        choose(1, new OrderChangeOfPlansEvent(true));
        assertEquals(2, asked());
        choose(2, new IntolerantEvent(2, 4));
        submit(4, new SelectCharacterEvent(4, GAIUS_BALTAR));

        assertIdle();
        assertEquals(List.of(card(3, CHANGE_OF_PLANS)), game().decks().deck(LEADERSHIP).discardedCards().stream()
                .filter(card(3, CHANGE_OF_PLANS)::equals).toList());
        assertEquals(0, player(1).skillCards().size());
    }

    // "Before the current player chooses the order, the player who wishes to play "Change of Plans" has the opportunity to
    // return the card to his hand instead."
    @Test
    void changeOfPlansGoesBackToTheHandBesideIntolerant() {
        changeOfPlansBesideIntolerant();

        choose(3, new TakeBackChangeOfPlansEvent(3));

        assertTrue(player(3).skillCards().cards().contains(card(3, CHANGE_OF_PLANS)));
        assertEquals(2, asked());
        assertEquals(2, options().size());
        choose(2, new SendToBrigEvent(4));
        assertIdle();
        assertAt(BRIG, LAURA_ROSLIN);
    }

    // In a game that doesn't wait, the first card played closes the window to the other holders before they answer.
    @Test
    void aChangeOfPlansTakenBackLeavesTheOtherHoldersTheirs() {
        newGame(4, ObjectiveCard.KOBOL, GameOptions.DEFAULT);
        seatPlayers();
        hand(1, card(4, CHANGE_OF_PLANS));
        checkPassedBesideIntolerant();
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        assertRefused(1, PlayInterruptCardEvent.play(1, card(4, CHANGE_OF_PLANS)));
        submit(1, PlayInterruptCardEvent.pass(1));

        choose(3, new TakeBackChangeOfPlansEvent(3));

        // not player 3, who could take his back forever
        assertEquals(List.of(1), pending().players());
        submit(1, PlayInterruptCardEvent.play(1, card(4, CHANGE_OF_PLANS)));
        choose(1, new TakeBackChangeOfPlansEvent(1));
        assertEquals(List.of(2), pending().players());
        assertAsksFor(IntolerantEvent.class);
    }

    @Test
    void aChangeOfPlansTakenBackLeavesTheLoserOfTheTieHis() {
        hand(1, card(4, CHANGE_OF_PLANS));
        checkPassedBesideIntolerant();
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        submit(1, PlayInterruptCardEvent.play(1, card(4, CHANGE_OF_PLANS)));
        choose(1, new TiebreakInterruptCardsEvent(new PlayedInterruptCard(3, card(3, CHANGE_OF_PLANS), null)));

        choose(3, new TakeBackChangeOfPlansEvent(3));

        assertEquals(List.of(1), pending().players());
        submit(1, PlayInterruptCardEvent.play(1, card(4, CHANGE_OF_PLANS)));
        choose(1, new KeepChangeOfPlansEvent(1));
        choose(1, new OrderChangeOfPlansEvent(false));
        assertAsksFor(PickDrawEvent.class);
        assertAt(ADMIRALS_QUARTERS, LAURA_ROSLIN);
    }

    private void changeOfPlansBesideIntolerant() {
        checkPassedBesideIntolerant();
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        assertEquals(3, asked());
    }

    private void checkPassedBesideIntolerant() {
        seat(2, HELENA_CAIN, ARMORY);
        setUp(ops -> ops.player(2).gainMiracleToken());
        hand(3, card(5, EXECUTIVE_ORDER), card(5, DECLARE_EMERGENCY), card(3, CHANGE_OF_PLANS));
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));

        check(SkillCheckType.ADMIRALS_QUARTERS, 4);
        playIn(3, List.of(card(5, EXECUTIVE_ORDER), card(5, DECLARE_EMERGENCY)));
        passUntil(PlayInterruptCardEvent.class);
    }

    // "It does not prevent the placement of Cylon ships during the turn it was played, but it does prevent the activation of
    // centurions."
    @Test
    void negotiationHoldsTheCenturionsButPlacesShips() {
        hand(1, card(5, NEGOTIATION));
        setUp(ops -> ops.galactica().placeCenturion());
        val boardingParty = galactica().boardingPartyTrack();

        run(new NegotiationEvent(1, card(5, NEGOTIATION)));
        assertEquals(1, ids(Basestar.class).size());
        run(new PlaceShipsEvent(0, 3, 0), new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(3, raiders().size());
        assertEquals(boardingParty, galactica().boardingPartyTrack());
    }

    // "Any time a player discards one or more Skill Cards, he is considered to have chosen the cards unless he was either
    // instructed to discard them randomly ... or instructed to discard all of his Skill Cards"
    @Test
    void aDiscardOfAGivenNumberIsAlwaysChosen() {
        hand(1, card(1, BAIT));
        hand(2, card(2, DRADIS_CONTACT));
        hand(3, card(1, BAIT));
        hand(4, card(1, BAIT), card(2, DRADIS_CONTACT));

        run(single(new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_2)));
        submit(1, new DiscardSkillCardsEvent(1, List.of(card(1, BAIT))));
        run(new DiscardRandomSkillCardsEvent(2, 1), new DiscardAllSkillCardsEvent(3));
        run(single(new PlayerDecisionEvent<>(4, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_2)));
        submit(4, new DiscardSkillCardsEvent(4, List.of(card(1, BAIT), card(2, DRADIS_CONTACT))));

        assertEquals(List.of(1, 0, 0, 1), List.of(mutinyCards(1), mutinyCards(2), mutinyCards(3), mutinyCards(4)));
        hand(4, card(1, BAIT));
        run(single(new PlayerDecisionEvent<>(4, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
        submit(4, new DiscardSkillCardsEvent(4, List.of(card(1, BAIT))));
        assertEquals(1, mutinyCards(4));
    }

    private int mutinyCards(int playerNumber) {
        return player(playerNumber).mutinyCards().size();
    }

    // "Can Dog Fight be used to remove a card on New Caprica before Galactica returns": "No, since you cannot choose to damage
    // a viper."
    @Test
    void dogfightRemovesNoCardWhileGalacticaIsAway() {
        newCaprica(SAUL_TIGH);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, DOGFIGHT));
        assertTrue(galactica().reserves().stream().anyMatch(Viper.class::isInstance));

        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, DOGFIGHT)), List.of());

        val viper = galactica().reserves().stream().filter(Viper.class::isInstance).findFirst().orElseThrow().id();
        if (asksFor(DogfightEvent.class)) {
            assertRefused(1, new DogfightEvent(1, viper, card(1, EXECUTIVE_ORDER)));
        }
        assertEquals(List.of(), removed());
    }

    private void infiltrate(int playerNumber) {
        seat(playerNumber, CAVIL, RESURRECTION_SHIP);
        setUp(ops -> ops.player(playerNumber).infiltrateGalactica(WEAPONS_CONTROL));
    }

    private void checkWith(SkillCheckType type, List<SkillCard> of2, List<SkillCard> of3) {
        check(type);
        playIn(2, of2);
        playIn(3, of3);
        while (asksFor(PlayCardsIntoSkillCheckEvent.class)) {
            pass();
        }
    }

    private void playIn(int playerNumber, List<SkillCard> cards) {
        while (!asksFor(PlayCardsIntoSkillCheckEvent.class) || asked() != playerNumber) {
            pass();
        }
        submit(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, cards));
    }
}
