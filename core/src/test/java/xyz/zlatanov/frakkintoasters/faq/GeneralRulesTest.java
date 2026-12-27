package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipEvent;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.ResolveCapricaCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.InfluentialEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ReorderTopQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SelfishActEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ConsultTheOracleEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.FoodRationingEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.ally.ConsiderQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.ally.TakeQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.character.NecessaryStepsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaDrawAndResolveCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.ReorderTopCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.LeaveBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class GeneralRulesTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(3);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, TOM_ZAREK, ADMINISTRATION);
    }

    // "Players must be given a reasonable opportunity to use abilities before moving on to the next step."
    @Test
    void nobodyRushesPastTheMomentOfAnAbility() {
        hand(3, card(1, STRATEGIC_PLANNING));
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        rolls(1);

        run(AttackCylonShipEvent.byGalactica(1, basestar()));

        assertAsksFor(PlayInterruptCardEvent.class);
        assertEquals(3, asked());
        assertEquals(1, rollsLeft());
    }

    // "Can you look at which civilian ships have been destroyed?" "Yes."
    @Test
    void everyoneSeesTheDestroyedCivilianShips() {
        run(new DrawAndDestroyCivilianShipsEvent(2));

        for (int viewer = 1; viewer <= 3; viewer++) {
            assertEquals(2, GameProjection.of(game(), engine.pendingInput(), Viewer.player(viewer)).destroyedShips().size());
        }
    }

    // "After all modifications to a die roll have been calculated, any number greater than an "8" is treated as an "8""
    @Test
    void aRollIsAtMost8() {
        setUp(ops -> {
            for (int i = 0; i < 10; i++) {
                ops.galactica().placeRaider(GALACTICA_SPACE_1);
            }
        });
        val viper = pilot(1, GALACTICA_SPACE_1);
        hand(1, card(4, BEST_OF_THE_BEST), card(1, STRATEGIC_PLANNING));
        hand(2, card(1, CALCULATIONS));
        rolls(8);

        run(new AttackCylonShipEvent(viper, raiders().getFirst(), 1));
        submit(1, PlayInterruptCardEvent.play(1, card(4, BEST_OF_THE_BEST)));
        submit(1, PlayInterruptCardEvent.play(1, card(1, STRATEGIC_PLANNING)));
        passAll();

        assertEquals(2, raiders().size());
    }

    // "Remove the basestar without drawing any tokens."
    @Test
    void aTextThatDestroysABasestarDrawsNoToken() {
        setUp(ops -> {
            ops.gainNuke();
            ops.galactica().placeBasestar(GALACTICA_SPACE_1);
        });
        admiral(1);
        rolls(5);

        run(new LaunchNukeEvent(1, GALACTICA_SPACE_1));

        assertIdle();
        assertTrue(galactica().shipsInSpace(Basestar.class).isEmpty());
        assertEquals(List.of(), facts(ShipFact.BasestarDamageAttached.class));
    }

    // "Resolve each one separately in left-to-right order."
    @Test
    void theIconsOfACardActivateFromLeftToRight() {
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        // The pass: "Activate: basestars, launch raiders."
        destiny(card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING));
        hand(2, card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING));
        rolls(1);

        run(new ResolveSuperCrisisCardEvent(1, SuperCrisisCard.FLEET_MOBILIZATION));
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        submit(2, new PlayCardsIntoSkillCheckEvent(2, player(2).skillCards().cards()));
        passAll();

        val facts = engine.journal().facts();
        val roll = facts.indexOf(facts(GameFact.DieRolled.class).getFirst());
        val launch = facts.indexOf(facts(ShipFact.ShipMoved.class).getLast());
        assertEquals(3, raiders().size());
        assertTrue(roll < launch, "The basestar attacks before the raiders launch");
    }

    // "You cannot, for instance, first activate raiders in Sector 1, moving them to Sector 2, then activate Sector 2 for
    // the same activation icon": but another activation of the same turn activates them again.
    @Test
    void aCylonShipActivatesOnceForEachActivation() {
        setUp(ops -> {
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        });

        run(new ActivateRaidersEvent());
        val first = galactica().shipsInSpace(Raider.class).stream().map(galactica()::locate).toList();
        assertNotEquals(List.of(GALACTICA_SPACE_1), first);
        assertEquals(1, facts(ShipFact.ShipMoved.class).size());

        run(new ActivateRaidersEvent());
        assertEquals(1, facts(ShipFact.ShipMoved.class).size());
    }

    // "Landing a viper is a movement. It can be done as a player's Movement Step or as a move granted by an "Executive
    // Order" ... or by a "State of Emergency" ... He cannot land a viper as an action."
    @Test
    void aViperLandsByAMovementOnly() {
        hand(2, card(1, SUPPORT_THE_PEOPLE), card(1, SUPPORT_THE_PEOPLE));
        pilot(2, GALACTICA_SPACE_1);
        setUp(ops -> ops.changeCurrentPlayer(2));

        run(new MovementStepEvent());
        assertAsksFor(MoveEvent.class);
        submit(2, new MoveEvent(2, COMMAND, card(1, SUPPORT_THE_PEOPLE)));
        assertAt(COMMAND, LOUANNE_KAT_KATRAINE);

        pilot(2, GALACTICA_SPACE_1);
        run(new ActionStepEvent());
        assertFalse(asksFor(MoveEvent.class));
        pass();

        run(new GrantEvent(2, GrantEvent.Grant.MOVE, GrantEvent.GrantedBy.EXECUTIVE_ORDER));
        assertAsksFor(MoveEvent.class);
        pass();
        run(new GrantEvent(2, GrantEvent.Grant.MOVE_OR_ACTION, GrantEvent.GrantedBy.STATE_OF_EMERGENCY));
        assertAsksFor(MoveEvent.class);
    }

    // "The current player may move his character to any space on Galactica."
    @Test
    void theBrigLetsOutToGalacticaOnly() {
        seat(1, SAUL_TIGH, BRIG);
        hand(1, card(1, SUPPORT_THE_PEOPLE));
        destiny(card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING));

        run(new BrigEvent(1));
        passUntil(LeaveBrigEvent.class);

        assertRefused(1, new LeaveBrigEvent(1, ADMINISTRATION, null));
        assertRefused(1, new LeaveBrigEvent(1, PEGASUS_CIC, null));
        submit(1, new LeaveBrigEvent(1, ARMORY, null));
        assertAt(ARMORY, SAUL_TIGH);
    }

    // "The roll for population loss happens first. The admiral only needs to make a destination choice after he knows the
    // result of that roll."
    @Test
    void ftlControlRollsBeforeTheDestinationIsChosen() {
        seat(1, SAUL_TIGH, FTL_CONTROL);
        admiral(1);
        setUp(ops -> {
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
        });
        rolls(1);
        val population = galactica().population();

        run(new FTLControlEvent(1));

        assertAsksFor(ChooseDestinationEvent.class);
        assertEquals(population - 3, galactica().population());
    }

    // "The effects of a Destination Card are "immediately" followed ... So the admiral has to make his choice before
    // receiving a new loyalty card."
    @Test
    void theDestinationResolvesBeforeTheSleeperAgentCards() {
        admiral(1);
        setUp(ops -> {
            ops.galactica().reachDestination(ASTEROID_FIELD);
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
        });
        stack(LOYALTY, NOT_CYLON, NOT_CYLON, NOT_CYLON);
        stack(DESTINATION, TYLIUM_PLANET, ICY_MOON);
        rolls(8);

        run(new JumpingTheFleetEvent(false));
        choose(1, new ChooseDestinationEvent(1, TYLIUM_PLANET, List.of(ICY_MOON)));

        assertAsksFor(RiskShipsEvent.class);
        assertTrue(player(1).loyaltyCards().isEmpty());
        choose(1, new RiskShipsEvent(1, RiskShipsEvent.Risk.TYLIUM_PLANET));
        assertEquals(1, player(1).loyaltyCards().size());
    }

    // "Is it possible to choose the replacement version of a character (from Daybreak) after the execution of the
    // original?" "No. They cannot be chosen."
    @Test
    void theOtherVersionOfAnExecutedCharacterIsGone() {
        run(new ExecuteEvent(3));

        passUntil(SelectCharacterEvent.class);
        assertRefused(3, new SelectCharacterEvent(3, TOM_ZAREK_ALT));
        submit(3, new SelectCharacterEvent(3, LAURA_ROSLIN));
        assertEquals(LAURA_ROSLIN, player(3).character());
    }

    // "Decks are empty and reshuffled even if the card(s) are only being "looked at.""
    @Test
    void necessaryStepsReshufflesTheDeckItEmpties() {
        seat(3, TOM_ZAREK_ALT, ADMINISTRATION);
        piles(MUTINY, List.of(PANIC), List.of(BLACKMAIL));

        run(new DrawMutinyCardEvent(1));

        choose(3, new NecessaryStepsEvent(3, 1, PANIC, BLACKMAIL, false));
        assertEquals(List.of(PANIC), player(1).mutinyCards().cards());
    }

    @Test
    void influentialReshufflesTheDeckItEmpties() {
        seat(3, TORY_FOSTER, ADMINISTRATION);
        piles(QUORUM, List.of(EULOGY, PROBATION), List.of(RESIGNATION, ACCEPT_PROPHECY));

        run(new InfluentialEvent(3));

        assertEquals(4, facts(PlayerFact.CardsSeen.class).getLast().cards().size());
        assertRefused(3, new ReorderTopQuorumCardsEvent(3, List.of(PROBATION, EULOGY)));
        submit(3, new ReorderTopQuorumCardsEvent(3, List.of(RESIGNATION, PROBATION, ACCEPT_PROPHECY, EULOGY)));
        assertEquals(List.of(RESIGNATION, PROBATION, ACCEPT_PROPHECY, EULOGY), game().decks().deck(QUORUM).cards());
        assertEquals(0, game().decks().deck(QUORUM).discardSize());
    }

    @Test
    void hybridTankReshufflesTheDeckItEmpties() {
        newGame(3, EARTH);
        seat(1, SAUL_TIGH, HYBRID_TANK);
        setUp(ops -> {
            ops.placeRebelBasestar(Allegiance.HUMAN);
            ops.player(1).gainMiracleToken();
        });
        piles(CRISIS, List.of(RESISTANCE), List.of(WITCH_HUNT));

        run(new HybridTankEvent(1, null));

        submit(1, new ReorderTopCrisisCardsEvent(1, List.of(WITCH_HUNT, RESISTANCE)));
        assertEquals(List.of(WITCH_HUNT, RESISTANCE), game().decks().deck(CRISIS).cards());
    }

    // Aaron Doral's Ally Card looks at the top 3 cards.
    @Test
    void aLookAtTheQuorumDeckReshufflesTheDeckItEmpties() {
        president(3);
        piles(QUORUM, List.of(EULOGY), List.of(FOOD_RATIONING));

        run(new ConsiderQuorumCardsEvent(1));
        choose(1, new TakeQuorumCardEvent(1, FOOD_RATIONING, List.of(EULOGY)));

        assertAsksFor(FoodRationingEvent.class);
        assertEquals(List.of(EULOGY), game().decks().deck(QUORUM).cards());
    }

    // "This doesn't apply when looking at "the entire deck" (such as with "Consult the Oracle".)"
    @Test
    void aLookAtTheEntireDeckReshufflesNothing() {
        president(3);
        quorum(CONSULT_THE_ORACLE);
        piles(MUTINY, List.of(PANIC), List.of(BLACKMAIL));

        run(new ConsultTheOracleEvent(3, MUTINY));

        assertEquals(List.of(PANIC), game().decks().deck(MUTINY).cards());
        assertEquals(1, game().decks().deck(MUTINY).discardSize());
    }

    // "Cylon ship icons in the lower left corner of crisis cards never activate when the crisis is played from Caprica."
    @Test
    void theShipIconsOfCapricaNeverActivate() {
        reveal(1, CYLON_REDUCE_MORALE);
        setUp(ops -> {
            ops.player(1).moveTo(CAPRICA);
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        });
        president(2);
        stack(CRISIS, AMBUSHED_BY_THE_PRESS, AMBUSHED_BY_THE_PRESS);

        run(new CapricaDrawAndResolveCrisisCardsEvent(1), new ActivateCylonShipsStepEvent(), new PrepareForJumpStepEvent());
        choose(1, new ResolveCapricaCrisisCardEvent(1, AMBUSHED_BY_THE_PRESS, AMBUSHED_BY_THE_PRESS));
        choose(2, new ChooseCrisisSectionEvent(2, AMBUSHED_BY_THE_PRESS, TOP));
        passAll();

        assertEquals(List.of(), facts(ShipFact.ShipMoved.class));
    }

    // The "very rare situation": the current player is in the "Brig" and draws no Crisis Card of his own, but his Activate
    // Cylon Ships step still comes, after a Cylon took "Caprica"'s action in his "State of Emergency".
    @Test
    void theShipIconOfCapricaDoesNotActivateInTheTurnOfAPrisoner() {
        reveal(2, CYLON_REDUCE_MORALE);
        president(3);
        setUp(ops -> {
            ops.player(1).sendTo(BRIG);
            ops.player(2).moveTo(CAPRICA);
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        });
        stack(CRISIS, AMBUSHED_BY_THE_PRESS, AMBUSHED_BY_THE_PRESS);

        run(new CapricaDrawAndResolveCrisisCardsEvent(2), new CrisisStepEvent(), new ActivateCylonShipsStepEvent());
        choose(2, new ResolveCapricaCrisisCardEvent(2, AMBUSHED_BY_THE_PRESS, AMBUSHED_BY_THE_PRESS));
        choose(3, new ChooseCrisisSectionEvent(3, AMBUSHED_BY_THE_PRESS, TOP));
        passAll();

        assertEquals(List.of(), facts(ShipFact.ShipMoved.class));
        assertEquals(List.of(), game().turn().crisisCards());
    }

    // "If in the process of (a non-mutineer) playing a Mutiny card, you draw another, you are not sent to the Brig for
    // having two Mutiny cards."
    @Test
    void aPlayedMutinyCardIsNoLongerInTheHand() {
        mutiny(1, SELFISH_ACT);
        piles(MUTINY, List.of(PANIC, BLACKMAIL), List.of());

        run(new SelfishActEvent(1));
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.TACTICS, 2)));

        assertAt(COMMAND, SAUL_TIGH);
        assertEquals(List.of(PANIC), player(1).mutinyCards().cards());
    }

    // "If you have 5 cards in hand, and play "Support the People", you may draw the 2 cards."
    @Test
    void aPlayedSkillCardIsNoLongerInTheHand() {
        hand(1, card(1, SUPPORT_THE_PEOPLE), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR));

        destiny(card(1, REPAIR), card(1, REPAIR));
        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsBeforeSkillCheckEvent.class);
        submit(1, new PlayCardsBeforeSkillCheckEvent(1, List.of(card(1, SUPPORT_THE_PEOPLE))));
        passUntil(PickDrawEvent.class);

        submit(1, new PickDrawEvent(1, Map.of(SkillCardColor.TACTICS, 2), null));
        while (asksFor(PickDrawEvent.class)) {
            pass();
        }
        assertEquals(6, player(1).skillCards().size());
    }

    // "Technically, it should go into the discard pile as soon as it is played and begins to resolve ... if the discard
    // pile for that deck needs to be reshuffled before the effect is fully resolved, the played card should be included."
    @Test
    void aCardWithALastingEffectIsDiscardedAtOnce() {
        hand(1, card(1, EXECUTIVE_ORDER));
        piles(LEADERSHIP, List.of(card(3, MAJOR_VICTORY)), List.of());

        run(new ExecutiveOrderEvent(1, card(1, EXECUTIVE_ORDER), 2));

        assertEquals(2, asked());
        assertEquals(List.of(card(1, EXECUTIVE_ORDER)), game().decks().deck(LEADERSHIP).discardedCards());
    }
}
