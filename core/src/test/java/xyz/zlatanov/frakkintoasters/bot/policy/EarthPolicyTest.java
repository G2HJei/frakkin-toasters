package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceMissionCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.TacticalPlotEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.MissionCard.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;

/**
 * What the bots do aboard Demetrius: the missions, of which "The Search for Home" brings 2 distance, and the "Captain's
 * Cabin".
 */
class EarthPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;

    @Override
    ObjectiveCard objective() {
        return ObjectiveCard.EARTH;
    }

    @BeforeEach
    void shuffleTheMissions() {
        journal.openScope(new NoOpEvent(GAETA), GAETA, Journal.ROOT_SCOPE);
        ops.setUpEarth();
        journal.closeScope(Followup.NONE);
    }

    private void fillTheHands() {
        for (int player = 1; player <= 4; player++) {
            for (int card = 0; card < 5; card++) {
                hand(player, new SkillCard(3, CONSOLIDATE_POWER));
            }
        }
    }

    // Its 2 distance would bring the phase on sooner.
    @Test
    void noMissionIsAttemptedBeforeTheSleeperAgentPhaseWhileTheSearchIsToBeFound() {
        assertTrue(Double.isNaN(value(GAETA, new BridgeEvent(GAETA))));

        sleeperAgentPhase();
        assertTrue(value(GAETA, new BridgeEvent(GAETA)) > 0);
    }

    @Test
    void theOtherMissionsDontWaitOnceTheSearchIsDone() {
        game.missions().activate(THE_SEARCH_FOR_HOME);
        game.missions().reach(THE_SEARCH_FOR_HOME);

        assertTrue(value(GAETA, new BridgeEvent(GAETA)) > 0);
    }

    @Test
    void theSearchKnownOnTopIsAttemptedBeforeAnUnknownMission() {
        fillTheHands();
        sleeperAgentPhase();
        val unknown = value(GAETA, new BridgeEvent(GAETA));

        looked(GAETA, THE_SEARCH_FOR_HOME, true);
        assertTrue(value(GAETA, new BridgeEvent(GAETA)) > unknown);
        // Roslin saw only that Gaeta left it there
        assertTrue(value(ROSLIN, new BridgeEvent(ROSLIN)) > unknown);
    }

    @Test
    void theSearchWaitsForTheCardsToPassIt() {
        sleeperAgentPhase();
        looked(GAETA, THE_SEARCH_FOR_HOME, true);
        assertEquals(0, value(GAETA, new BridgeEvent(GAETA)));

        fillTheHands();
        assertTrue(value(GAETA, new BridgeEvent(GAETA)) > 1);
    }

    @Test
    void aHumanLooksForTheSearchUntilHeKnowsItIsOnTop() {
        val first = value(GAETA, new TacticalPlotEvent(GAETA));
        looked(ROSLIN, RESCUE_HERA, false);
        assertTrue(value(GAETA, new TacticalPlotEvent(GAETA)) > first, "one card less to look through");

        looked(GAETA, THE_SEARCH_FOR_HOME, true);
        assertEquals(0, value(GAETA, new TacticalPlotEvent(GAETA)));
        assertTrue(value(ROSLIN, new TacticalPlotEvent(ROSLIN)) < first, "Gaeta left it there");
    }

    @Test
    void aHumanLeavesOnlyTheSearchOnTopUntilTheFleetHasIt() {
        assertEquals(0, placed(GAETA, THE_SEARCH_FOR_HOME));
        assertEquals(1, placed(GAETA, RESCUE_HERA));

        hiddenCylon(GAETA);
        assertEquals(1, placed(GAETA, THE_SEARCH_FOR_HOME));
    }

    @Test
    void theCaptainsCabinIsWorthMoreTheFewerCardsThePlayersHold() {
        val empty = value(GAETA, new CaptainsCabinEvent(GAETA, SkillCardColor.POLITICS));
        fillTheHands();

        assertTrue(value(GAETA, new CaptainsCabinEvent(GAETA, SkillCardColor.POLITICS)) < empty);
    }

    private void sleeperAgentPhase() {
        journal.openScope(new SleeperAgentPhaseEvent(), GAETA, Journal.ROOT_SCOPE);
        journal.closeScope(Followup.NONE);
    }

    // A "Tactical Plot": he looks at the card and leaves it on top or puts it under.
    private void looked(int seat, MissionCard card, boolean top) {
        journal.openScope(new LookAtTopCardEvent(seat, DeckId.MISSION), seat, Journal.ROOT_SCOPE);
        ops.player(seat).drawMissionCard();
        ops.player(seat).see(DeckId.MISSION, List.of(card));
        journal.closeScope(Followup.NONE);
        val place = place(seat, card, top);
        journal.openScope(place, seat, Journal.ROOT_SCOPE);
        ops.player(seat).putBack(DeckId.MISSION, place.top(), place.bottom());
        journal.closeScope(Followup.NONE);
    }

    private static PlaceMissionCardsEvent place(int seat, MissionCard card, boolean top) {
        return new PlaceMissionCardsEvent(seat, top ? List.of(card) : List.of(), top ? List.of() : List.of(card));
    }

    // 0 where he leaves it on top, 1 under the deck
    private int placed(int seat, MissionCard card) {
        val situation = choose(seat, place(seat, card, true), place(seat, card, false));
        return ((BotMove.Choose) new JumpPolicy().propose(situation).getFirst().move()).option();
    }

    private double value(int seat, Event event) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).of(event);
    }
}
