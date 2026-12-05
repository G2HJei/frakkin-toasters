package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ResoluteEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.FlipCylonOverlayEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HubDestroyedEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.ResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveSuperCrisisCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_3;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard.FIGHTING_BLIND;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.SUPER_CRISIS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * The Cylon Locations overlay on its "Hub Destroyed" side (rule 9.5.1), in an Earth game. Player 1 is the current
 * player and plays the Cylon Leader each test names, Kara "Starbuck" Thrace is player 2, William Adama (Admiral) player
 * 3 and Laura Roslin (President) player 4.
 */
class HubDestroyedTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final List<SkillCard> HAND = List.of(new SkillCard(1, EVASIVE_MANOEUVRES),
            new SkillCard(2, LAUNCH_SCOUT), new SkillCard(3, REPAIR), new SkillCard(4, MAXIMUM_FIREPOWER));

    private GameEngine engine;

    // The tokens keep their places, and whoever stood on the "Resurrection Ship" stands on "Hub Destroyed".
    @Test
    void theFlipMovesWhoeverIsOnTheResurrectionShip() {
        start(4, all(setUp(CAPRICA_SIX), single(new MoveCharacterEvent(CAPRICA_SIX, RESURRECTION_SHIP)),
                single(new MoveCharacterEvent(KARA_STARBUCK_THRACE, HANGAR_DECK)), flip(), CYLONS_WIN));

        assertTrue(game().boards().galactica().hubDestroyed());
        assertEquals(HUB_DESTROYED, game().locate(CAPRICA_SIX).orElseThrow());
        assertEquals(HANGAR_DECK, game().locate(KARA_STARBUCK_THRACE).orElseThrow());
        assertFalse(game().inPlay(RESURRECTION_SHIP));
        assertTrue(game().inPlay(HUB_DESTROYED));
        assertEquals(HUB_DESTROYED, game().resurrectionLocation());
    }

    // "Return to the Resurrection Ship" ends an Infiltration at "Hub Destroyed" once the hub is destroyed.
    @Test
    void anInfiltratingCylonLeaderReturnsToHubDestroyed() {
        start(4, all(setUp(CAPRICA_SIX), infiltrate(CAPRICA_SIX, COMMAND), flip(), single(new ActionStepEvent()),
                CYLONS_WIN));

        act(1);
        play(engine -> engine.submit(1, new ReturnToResurrectionShipEvent(1)));

        assertFalse(game().player(1).isInfiltrating());
        assertEquals(HUB_DESTROYED, game().locate(CAPRICA_SIX).orElseThrow());
    }

    // The reveal's "Resurrect" goes to "Hub Destroyed".
    @Test
    void aRevealedCylonGoesToHubDestroyed() {
        start(3, all(
                new SelectCharacterEvent(1, KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(2, WILLIAM_ADAMA),
                new SelectCharacterEvent(3, LAURA_ROSLIN),
                new MakePresidentEvent(LAURA_ROSLIN),
                new MakeAdmiralEvent(WILLIAM_ADAMA),
                new MoveCharacterEvent(KARA_STARBUCK_THRACE, HANGAR_DECK),
                new MoveCharacterEvent(WILLIAM_ADAMA, COMMAND),
                new MoveCharacterEvent(LAURA_ROSLIN, PRESIDENTS_OFFICE),
                new StackDeckEvent(LOYALTY, List.of(CYLON_SEND_TO_BRIG)),
                new DealLoyaltyCardsEvent(1, 1, false),
                new FlipCylonOverlayEvent(),
                new ActionStepEvent(),
                new CylonsWinEvent()));

        act(1);
        play(engine -> engine.submit(1, new RevealCylonEvent(1, CYLON_SEND_TO_BRIG)));
        play(engine -> engine.choose(1, single(new CylonPowerSendToBrigEvent(1, 2))));

        assertTrue(game().player(1).isRevealedCylon());
        assertEquals(HUB_DESTROYED, game().locate(KARA_STARBUCK_THRACE).orElseThrow());
    }

    // At "Hub Destroyed" the Receive Skills step discards the Super Crisis Cards and draws no Skill Cards.
    @Test
    void theReceiveSkillsStepAtHubDestroyedDiscardsTheSuperCrisisCardsAndDrawsNothing() {
        start(4, all(setUp(CAPRICA_SIX), flip(), single(new MoveCharacterEvent(CAPRICA_SIX, HUB_DESTROYED)),
                single(new GiveSuperCrisisCardToPlayerEvent(1, FIGHTING_BLIND)), single(new ReceiveSkillsStepEvent()),
                CYLONS_WIN));

        val caprica = game().player(1);
        assertTrue(caprica.superCrisisCards().isEmpty());
        assertTrue(caprica.skillCards().isEmpty());
        assertTrue(game().decks().deck(SUPER_CRISIS).discardedCards().contains(FIGHTING_BLIND));
        assertEquals(EngineStatus.finished(CYLONS), engine.status(1));
    }

    // The action: 3 Skill Cards discarded, a Super Crisis Card drawn, then the "Cylon Fleet".
    @Test
    void theActionDiscards3DrawsASuperCrisisCardAndMovesToTheCylonFleet() {
        start(4, all(setUp(CAPRICA_SIX), flip(), single(new MoveCharacterEvent(CAPRICA_SIX, HUB_DESTROYED)),
                give(HAND), single(new ActionStepEvent()), CYLONS_WIN));

        act(1);
        play(engine -> engine.submit(1, new HubDestroyedEvent(1)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_3)));
        play(engine -> engine.submit(1, new DiscardSkillCardsEvent(1, HAND.subList(0, 3), DISCARD_EXACTLY_3)));

        val caprica = game().player(1);
        assertEquals(CYLON_FLEET, game().locate(CAPRICA_SIX).orElseThrow());
        assertEquals(List.of(HAND.get(3)), caprica.skillCards().cards());
        assertEquals(1, caprica.superCrisisCards().size());
    }

    // The "Resurrection Ship"'s action isn't there any more, and "Hub Destroyed"'s is.
    @Test
    void onlyTheSideOnTopHasAnAction() {
        start(4, all(setUp(CAPRICA_SIX), single(new MoveCharacterEvent(CAPRICA_SIX, RESURRECTION_SHIP)), give(HAND),
                flip(), CYLONS_WIN));

        val caprica = game().player(1);
        assertFalse(LocationEvent.canAct(game(), caprica, RESURRECTION_SHIP));
        assertTrue(LocationEvent.canAct(game(), caprica, HUB_DESTROYED));
        assertThrows(Exception.class, () -> engine.submit(1, new ResurrectionShipEvent(1)));
    }

    // "Heretic" names the "Resurrection Ship": leaving "Hub Destroyed" costs D'Anna Biers nothing. She picks one of her
    // two start locations first.
    @Test
    void hereticCostsNothingAtHubDestroyed() {
        start(4, all(setUp(DANNA_BIERS), single(new MoveCharacterEvent(DANNA_BIERS, RESURRECTION_SHIP)),
                single(new GiveSuperCrisisCardToPlayerEvent(1, FIGHTING_BLIND)), CYLONS_WIN));
        play(engine -> engine.choose(1, single(new PlaceInSetupLocationEvent(1, HUMAN_FLEET))));
        assertTrue(CharacterMoves.hereticCost(game(), game().player(1)));

        start(4, all(setUp(DANNA_BIERS), single(new MoveCharacterEvent(DANNA_BIERS, RESURRECTION_SHIP)),
                single(new GiveSuperCrisisCardToPlayerEvent(1, FIGHTING_BLIND)), flip(), CYLONS_WIN));
        play(engine -> engine.choose(1, single(new PlaceInSetupLocationEvent(1, HUMAN_FLEET))));
        assertEquals(HUB_DESTROYED, game().locate(DANNA_BIERS).orElseThrow());
        assertFalse(CharacterMoves.hereticCost(game(), game().player(1)));
    }

    // Athena starts Infiltrating. Activating "Hub Destroyed" with "Resolute" takes her to the "Cylon Fleet" and ends her
    // Infiltration (A2.1.1.1).
    @Test
    void athenaInfiltratingStopsInfiltratingAtTheCylonFleet() {
        start(4, all(setUp(SHARON_ATHENA_AGATHON), single(new MoveCharacterEvent(SHARON_ATHENA_AGATHON, COMMAND)),
                flip(), give(HAND), single(new ActionStepEvent()), CYLONS_WIN));
        assertTrue(game().player(1).isInfiltrating());

        act(1);
        play(engine -> engine.submit(1, new ResoluteEvent(1, HUB_DESTROYED)));
        play(engine -> engine.submit(1, new HubDestroyedEvent(1)));
        play(engine -> engine.submit(1, new DiscardSkillCardsEvent(1, HAND.subList(0, 3), DISCARD_EXACTLY_3)));

        val athena = game().player(1);
        assertFalse(athena.isInfiltrating());
        assertEquals(CYLON_FLEET, game().locate(SHARON_ATHENA_AGATHON).orElseThrow());
        assertEquals(1, athena.superCrisisCards().size());
    }

    private static Followup setUp(Character leader) {
        return all(
                new SelectCharacterEvent(1, leader),
                new SelectCharacterEvent(2, KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(3, WILLIAM_ADAMA),
                new SelectCharacterEvent(4, LAURA_ROSLIN),
                new MakePresidentEvent(LAURA_ROSLIN),
                new MakeAdmiralEvent(WILLIAM_ADAMA));
    }

    private static Followup flip() {
        return single(new FlipCylonOverlayEvent());
    }

    // The leader infiltrates at the "Human Fleet", then goes where the test wants it.
    private static Followup infiltrate(Character leader, Location location) {
        return all(
                new MoveCharacterEvent(leader, HUMAN_FLEET),
                new HumanFleetInfiltrateEvent(1, COMMAND),
                new MoveCharacterEvent(leader, location));
    }

    private static Followup give(List<SkillCard> cards) {
        return all(cards.stream().map(card -> single(new GiveSkillCardEvent(1, card))).toArray(Followup[]::new));
    }

    private void start(int players, Followup script) {
        engine = new GameEngine(players, Randomness.seeded(42), EARTH, new ScriptEvent(script));
        assertRestoresTheSameGame(players);
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame(engine.view().players().size());
    }

    private void act(int player) {
        val option = single(new PlayerDecisionEvent<>(player, ActionEvent.class));
        val choice = (PendingInput.AwaitingChoice) engine.pendingInput().orElseThrow();
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame(int players) {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, players).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, players).mapToObj(restored::status).toList());
    }
}
