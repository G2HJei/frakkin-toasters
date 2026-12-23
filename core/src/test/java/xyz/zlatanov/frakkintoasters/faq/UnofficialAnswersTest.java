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
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.DetentionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfMovementStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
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
