package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.AttackViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.FoodRationingEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ResignationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.UnorthodoxPlanEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.DetentionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardKind;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.DiscardStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfMovementStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_DOWN_TO_HAND_LIMIT;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_1;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * The answers the BoardGameGeek FAQ gives without a designer behind them, by extension of an official one or by consensus,
 * which the others of this package don't play already.
 */
class UnofficialAnswersTest extends FaqHarness {

    private static final Followup ACT_TWICE_2 = all(executiveOrderAction(2), executiveOrderAction(2));

    private static Event executiveOrderAction(int playerNumber) {
        return new GrantEvent(playerNumber, GrantEvent.Grant.ACTION, GrantEvent.GrantedBy.EXECUTIVE_ORDER);
    }

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, LAURA_ROSLIN, ADMIRALS_QUARTERS);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    // "In general, when multiple players have to discard skill cards, in what order do they do that?" "If there is no draw
    // component, all discards are simultaneous. If there is a draw component, start with current player and go
    // clockwise." (InfoCynic, after answers from Zach) CrisisCardsTest plays the second one.
    @Test
    void discardsWithoutADrawAreSimultaneous() {
        hand(1, card(1, REPAIR), card(2, REPAIR), card(3, REPAIR));
        hand(2, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, BAIT));
        hand(3, card(1, EXECUTIVE_ORDER));

        // Laura Roslin has no card
        run(new ResolveCrisisSectionEvent(CrisisCard.CYLON_SCREENINGS, BOTTOM));

        assertEquals(List.of(1, 2, 3), pending().players());
        submit(2, pick(2, card(1, LAUNCH_SCOUT), card(3, BAIT)));
        submit(3, pick(3, card(1, EXECUTIVE_ORDER)));
        assertEquals(List.of(1), pending().players());
        assertEquals(List.of(), facts(PlayerFact.CardsLost.class));

        submit(1, pick(1, card(1, REPAIR), card(2, REPAIR)));
        passAll();
        assertEquals(List.of(1, 2, 3), facts(PlayerFact.CardsLost.class).stream()
                .filter(lost -> lost.pile() == PlayerPile.SKILL)
                .map(PlayerFact.CardsLost::playerNumber)
                .toList());
        assertEquals(List.of(card(3, REPAIR)), player(1).skillCards().cards());
        assertEquals(List.of(card(2, LAUNCH_SCOUT)), player(2).skillCards().cards());
        // "otherwise it counts": he picked "Bait"
        assertEquals(1, player(2).mutinyCards().size());
    }

    // The same at the end of a turn, whoever holds more cards than his hand limit.
    @Test
    void theHandLimitIsSimultaneous() {
        hand(2, Collections.nCopies(11, card(1, REPAIR)).toArray(SkillCard[]::new));
        hand(3, Collections.nCopies(10, card(1, REPAIR)).toArray(SkillCard[]::new));
        hand(3, card(5, REPAIR), card(4, REPAIR));
        hand(2, card(5, REPAIR));

        run(new DiscardStepEvent());

        assertEquals(List.of(2, 3), pending().players());
        submit(3, new PickDiscardEvent(3, List.of(card(1, REPAIR), card(4, REPAIR)), DISCARD_DOWN_TO_HAND_LIMIT));
        assertEquals(12, player(3).skillCards().size());
        submit(2, new PickDiscardEvent(2, List.of(card(1, REPAIR), card(1, REPAIR)), DISCARD_DOWN_TO_HAND_LIMIT));
        assertIdle();
        assertEquals(10, player(2).skillCards().size());
        assertEquals(10, player(3).skillCards().size());
    }

    // "For Love" makes a discard smaller, so Sharon "Athena" Agathon decides before anyone picks, a discard at a time.
    @Test
    void forLoveComesBeforeTheSimultaneousDiscards() {
        seat(3, SHARON_ATHENA_AGATHON, HANGAR_DECK);
        setUp(ops -> ops.player(3).infiltrateGalactica(HANGAR_DECK)); // as a human, so she can't ignore her own discard
        hand(1, card(1, REPAIR), card(2, REPAIR), card(3, REPAIR));
        hand(2, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, LAUNCH_SCOUT));
        stack(TREACHERY, card(3, A_BETTER_MACHINE));

        run(new ResolveCrisisSectionEvent(CrisisCard.CYLON_SCREENINGS, BOTTOM));

        choose(3, new ForcedDiscardEvent(1, DiscardKind.AT_ONCE, 2, true));
        choose(3, new ForLoveEvent(3, 2, DiscardKind.AT_ONCE, 2));
        // she holds the card she drew, which she has to discard
        assertEquals(List.of(1, 2, 3), pending().players());
        assertRefused(2, pick(2, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT)));
        submit(2, new PickDiscardEvent(2, List.of(card(1, LAUNCH_SCOUT)), DISCARD_EXACTLY_1));
        submit(3, pick(3, card(3, A_BETTER_MACHINE)));
        submit(1, pick(1, card(1, REPAIR), card(2, REPAIR)));
        assertIdle();
        assertEquals(1, player(1).skillCards().size());
        assertEquals(2, player(2).skillCards().size());
        assertEquals(0, player(3).skillCards().size());
    }

    private static PickDiscardEvent pick(int playerNumber, SkillCard... cards) {
        return new PickDiscardEvent(playerNumber, List.of(cards), DISCARD_EXACTLY_2);
    }

    // "When playing with the Ionian Nebula option in the Exodus expansion, even if drawing a basestar damage token will destroy
    // that basestar for sure (it already has 2 hits), you should still go through the motions to ensure the drawn damage token
    // is not Collateral Damage nor Damage To Personnel, 2 damage tokens that have effects that extend beyond the destruction
    // of the basestar."
    @Test
    void theTokenThatDestroysABasestarIsStillDrawn() {
        newGame(3, ObjectiveCard.IONIAN_NEBULA);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESURRECTION_SHIP);
        reveal(2, LoyaltyCard.CYLON_SEND_TO_BRIG);
        pool(4, 0, 0);
        val trauma = player(2).trauma().size();
        stack(BASESTAR_DAMAGE, BasestarDamage.STRUCTURAL_DAMAGE, BasestarDamage.DISABLED_WEAPONS, BasestarDamage.DAMAGE_TO_PERSONNEL);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));

        for (int hit = 1; hit <= 3; hit++) {
            assertEquals(1, ids(Basestar.class).size());
            run(new DamageBasestarEvent(basestar()));
        }

        assertIdle();
        assertEquals(List.of(), ids(Basestar.class));
        assertEquals(trauma + 2, player(2).trauma().size());
    }

    // "If Helo is using his reroll ability and no Strategic Planning was played for the first roll, any human may play one
    // before the second roll. By extension, we can assume that the same thing holds for rerolls caused by playing Evasive
    // Maneuvers."
    @Test
    void aStrategicPlanningMayBePlayedOnTheRerollOfEvasiveManeuvers() {
        val viper = viperIn(GALACTICA_SPACE_2);
        setUp(ops -> ops.galactica().placeRaider(GALACTICA_SPACE_2));
        hand(2, card(1, EVASIVE_MANOEUVRES));
        hand(3, card(1, STRATEGIC_PLANNING));
        rolls(8, 3);

        run(new AttackViperEvent(raiders().getFirst(), viper));
        submit(3, PlayInterruptCardEvent.pass(3));
        submit(2, PlayInterruptCardEvent.play(2, card(1, EVASIVE_MANOEUVRES)));

        assertEquals(1, rollsLeft());
        submit(3, PlayInterruptCardEvent.play(3, card(1, STRATEGIC_PLANNING)));
        assertIdle();
        assertEquals(5, game().turn().dieRoll().result());
    }

    // "Suppose Ellen encounters an ally in her location, and meeting that ally moves her to another location ... Can she then
    // use Adroit on a player in her new location?" "Common sense says "yes"." "Of course, she can only use Adroit once, and
    // only meet one ally on her turn."
    @Test
    void ellenIsPoliticallyAdroitWhereTheAllyMovedHer() {
        newGame(3, ObjectiveCard.IONIAN_NEBULA);
        seat(1, ELLEN_TIGH, COMMAND);
        seat(2, KARL_HELO_AGATHON, SICKBAY);
        seat(3, SAUL_TIGH, SICKBAY);
        hand(1, card(1, EXECUTIVE_ORDER), card(2, EXECUTIVE_ORDER));
        pool(0, 3, 0);
        setUp(ops -> {
            ops.allies().place(AllyCard.CHIEF_GALEN_TYROL, null);
            ops.trauma().placeOnAlly(AllyCard.CHIEF_GALEN_TYROL);
            ops.player(1).moveTo(AllyCard.CHIEF_GALEN_TYROL.location());
        });
        stack(ALLY, AllyCard.BILLY_KEIKEYA); // his replacement

        run(new EndOfMovementStepEvent());
        passUntil(PoliticallyAdroitEvent.class);

        assertAt(SICKBAY, ELLEN_TIGH);
        submit(1, new PoliticallyAdroitEvent(1, 2, card(1, EXECUTIVE_ORDER)));
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.LEADERSHIP, 2)));
        assertIdle();
        assertEquals(1, facts(AllyFact.AllyEncountered.class).size());
    }

    // "Note that in principle there is nothing against someone using Administration to elect the current President, but it is a
    // useless action, even in the case of Ellen being temporary President."
    @Test
    void administrationMayKeepThePresident() {
        seat(1, ELLEN_TIGH, ADMINISTRATION);
        seat(3, TOM_ZAREK, PRESS_ROOM);
        president(3);
        setUp(ops -> ops.player(1).gainMiracleToken());
        stack(MUTINY, MutinyCard.values()[0]);
        run(new ManipulativeEvent(1, Title.PRESIDENT));

        run(new AdministrationEvent(1));
        assertAsksFor(MakePresidentEvent.class);
        pass();

        assertIdle();
        assertEquals(ELLEN_TIGH, game().president());
        run(new EndTurnEvent());
        assertEquals(TOM_ZAREK, game().president());
    }

    // "By extension, we may assume that if a player plays "Executive Order" and is executed (e.g., because he is in the Brig
    // and gave an XO to the President who as his first action plays "Execute Prisoner"), the targeted player also gets to take
    // his second action. However, in an Exodus game the turn would end before the Crisis step happens."
    @Test
    void anExecutiveOrderGoesOnAfterItsPlayerWasExecuted() {
        president(2);
        quorum(QuorumCard.EXECUTE_PRISONER);
        setUp(ops -> ops.player(1).moveTo(BRIG));
        hand(1, card(1, EXECUTIVE_ORDER));

        run(new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 2));
        choose(2, ACT_TWICE_2);
        submit(2, new ExecutePrisonerEvent(2, 1));
        submit(1, new SelectCharacterEvent(1, SHARON_BOOMER_VALERII));

        assertEquals(2, asked(), () -> "It waits for " + pending());
        assertAsksFor(ActionEvent.class);
        pass();
        run(new CrisisStepEvent());
        assertEquals(List.of(), facts(GameFact.CrisisCardPlayed.class));
    }

    // "The same would hold, by the way, ... if player A manages to reveal as a Cylon on player B's first action (e.g., player A
    // is Apollo and player B uses Command to launch a viper, which Apollo then boards with his AVP ability, after which he uses
    // his bonus action to reveal)."
    @Test
    void anExecutiveOrderGoesOnAfterItsPlayerRevealed() {
        seat(1, LEE_APOLLO_ADAMA, ARMORY);
        seat(2, LOUANNE_KAT_KATRAINE, COMMAND);
        deal(1, LoyaltyCard.CYLON_REDUCE_MORALE);
        hand(1, card(1, EXECUTIVE_ORDER));

        run(new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 2));
        choose(2, ACT_TWICE_2);
        submit(2, new CommandEvent(2));
        submit(2, new ActivateViperEvent(2, ViperActivation.launch(VIPER, GALACTICA_SPACE_2)));
        choose(1, new AlertViperPilotEvent(1, ids(HumanFighter.class).getFirst()));
        submit(1, new RevealCylonEvent(1, LoyaltyCard.CYLON_REDUCE_MORALE));
        while (asked() == 1) {
            choose(1, options().iterator().next());
        }

        assertFalse(player(1).isHuman());
        assertEquals(2, asked(), () -> "It waits for " + pending());
        pass(); // the second viper of "Command"
        assertEquals(2, asked(), () -> "It waits for " + pending());
        assertAsksFor(ActionEvent.class);
        pass();
        assertIdle();
    }

    // "What happens if Zarek (Political Leader) plays "Unorthodox Plan" to activate one of those locations with a character
    // occupying it?" "Consensus is Zarek cannot activate those such locations."
    @Test
    void convictedCriminalForbidsAnUnorthodoxPlanToAnOccupiedLocation() {
        seat(2, TOM_ZAREK, PRESS_ROOM);
        hand(2, card(3, UNORTHODOX_PLAN));
        setUp(ops -> {
            ops.galactica().placeCenturion();
            ops.player(1).moveTo(ARMORY);
        });

        assertInvalid(new UnorthodoxPlanEvent(2, card(3, UNORTHODOX_PLAN), ARMORY));
        run(new UnorthodoxPlanEvent(2, card(3, UNORTHODOX_PLAN), COMMAND));
    }

    // "If someone other than the President (or Ellen using her OPG) is playing Resignation, the person they give the
    // Presidency to will stay the President."
    @Test
    void someoneElsesResignationGivesThePresidencyAway() {
        president(2);
        setUp(ops -> ops.player(4).gainMiracleToken());
        quorum(FOOD_RATIONING);
        stack(QUORUM, RESIGNATION, EULOGY, EULOGY, EULOGY);

        run(new SkilledPoliticianEvent(4));
        choose(4, new SkilledPoliticianChoiceEvent(4, RESIGNATION, List.of(EULOGY, EULOGY, EULOGY)));
        assertRefused(4, new ResignationEvent(4, List.of(FOOD_RATIONING))); // the hand is the President's, not hers
        submit(4, new ResignationEvent(4, List.of()));

        assertFalse(options().contains(single(new MakePresidentEvent(LAURA_ROSLIN)))); // "another character"
        choose(4, new MakePresidentEvent(SAUL_TIGH));
        assertIdle();
        assertEquals(SAUL_TIGH, game().president());
        assertEquals(List.of(RESIGNATION), game().decks().<QuorumCard>deck(QUORUM).discardedCards());
        run(new EndTurnEvent());
        assertEquals(SAUL_TIGH, game().president());
    }

    @Test
    void thePresidentOfEllensResignationStays() {
        seat(1, ELLEN_TIGH, PRESS_ROOM);
        president(2);
        quorum(RESIGNATION);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new ManipulativeEvent(1, Title.PRESIDENT), new ResignationEvent(1, List.of()));
        submit(1, new MakePresidentEvent(KARL_HELO_AGATHON));
        run(new EndTurnEvent());

        assertEquals(KARL_HELO_AGATHON, game().president());
    }

    // What a player in "Detention" can do: "(must) draw a crisis and activate ships and prepare for jump".
    @Test
    void aPrisonerInDetentionDrawsHisCrisis() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> ops.player(1).moveTo(DETENTION));
        admiral(1);
        stack(CRISIS, CrisisCard.NCP_GRADUATION);
        val before = galactica().jumpPreparation();

        run(new CrisisStepEvent(), new PrepareForJumpStepEvent());
        passUntil(ChooseCrisisSectionEvent.class);
        choose(1, options().iterator().next());
        passAll();

        assertEquals(List.of(new GameFact.CrisisCardPlayed(CrisisCard.NCP_GRADUATION)), facts(GameFact.CrisisCardPlayed.class));
        assertEquals(JumpPreparation.values()[before.ordinal() + 1], galactica().jumpPreparation());
    }

    // "play Quorum cards (remember to roll the die)", "attempt to escape". The President's die only sends him to "Detention",
    // where he is, so it isn't rolled (choices.md): the card's own is.
    @Test
    void aPrisonerInDetentionPlaysQuorumCardsAndTriesToEscape() {
        newCaprica(GAIUS_BALTAR);
        setUp(ops -> ops.player(1).moveTo(DETENTION));
        president(1);
        quorum(FOOD_RATIONING);

        rolls(1);

        run(new FoodRationingEvent(1));
        passAll();
        assertEquals(1, facts(GameFact.DieRolled.class).size());
        assertAt(DETENTION, GAIUS_BALTAR);

        run(new DetentionEvent(1));
        assertEquals(1, game().activeSkillCheck().targetPlayerNumber());
    }

    // "stop infiltrating", "play movement abilities"
    @Test
    void aLeaderInDetentionStopsInfiltrating() {
        newCaprica(SAUL_TIGH);
        seat(2, CAVIL, CAPRICA);
        setUp(ops -> {
            ops.player(2).infiltrateGalactica(ARMORY);
            ops.player(2).moveTo(DETENTION);
        });

        run(new ReturnToResurrectionShipEvent(2));

        assertIdle();
        assertAt(MEDICAL_CENTER, CAVIL);
        assertFalse(player(2).isHuman());
    }

    // "be Admiral (or CAG in Exodus)", "order the final jump (but you will be executed)"
    @Test
    void theAdmiralInDetentionOrdersTheFinalJumpAndIsExecuted() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> {
            ops.newCaprica().returnGalactica();
            ops.player(1).moveTo(DETENTION);
        });
        admiral(1);
        cag(1);
        assertEquals(List.of(SAUL_TIGH, SAUL_TIGH), List.of(game().admiral(), game().cag()));

        val facts = engine.journal().facts().size();
        run(new OrderGalacticaToLeaveEvent(1));

        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        assertTrue(engine.journal().facts().stream().skip(facts)
                .anyMatch(new PlayerFact.CharacterRemoved(1, SAUL_TIGH)::equals));
    }
}
