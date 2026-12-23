package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.CrossroadsFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.ally.PlaceTraumaOnAllyEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaiderAreaEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseCrossroadsResultEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.DamageChosenBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.ChangeResourceEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.event.crossroads.PlayCrossroadsTokenEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveTraumaTokenEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceAllyEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceShipEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.CrossroadsSeat;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.FINAL_FIVE_YOU_ARE_EXECUTED;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CROSSROADS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY_NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

/**
 * The Crossroads phase (rule 15): its two triggers, the battle in place of the jump's Reset step, the deal and the
 * secret picks, the reveals and their results. Kara "Starbuck" Thrace is player 1 and the current player, William Adama
 * player 2 and the Admiral, Laura Roslin player 3 and the President. The fleet has gone 6 distance, and the jump offers
 * the card the test names and "Icy Moon". A test fills the pool, gives the tokens and stacks the Crossroads deck itself.
 */
class CrossroadsPhaseTest {

    private static final int ADMIRAL = 2;

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // The jump to 8 distance sets up the battle, whose reset of the jump track is the jump's Reset step (rule 15.2).
    @Test
    void theJumpToEightBeginsThePhaseWithTheBattle() {
        start(Followup.NONE, DEEP_SPACE);

        play(engine -> engine.choose(ADMIRAL, destination(DEEP_SPACE)));

        val galactica = game().boards().galactica();
        for (val area : List.of(GALACTICA_SPACE_5_6, GALACTICA_SPACE_3)) {
            assertEquals(1, galactica.shipsIn(area, Basestar.class).size(), area.name());
            assertEquals(4, galactica.shipsIn(area, Raider.class).size(), area.name());
        }
        for (val area : List.of(GALACTICA_SPACE_2, GALACTICA_SPACE_4)) {
            assertEquals(2, galactica.shipsIn(area, Viper.class).size(), area.name());
        }
        assertEquals(8, game().distanceTraveled());
        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
        val facts = facts();
        assertEquals(1, facts.stream().filter(BoardFact.JumpPreparationReset.class::isInstance).count());
        assertTrue(facts.indexOf(new CrossroadsFact.PhaseStarted(List.of(), List.of()))
                < facts.indexOf(new BoardFact.JumpPreparationReset()));
    }

    // Each player with trauma plays a token at once and in secret. Laura Roslin holds none and picks her result at the
    // reveal. Kara's "Disturbing Vision" executes the Admiral before his reveal: his new character resolves his card.
    // "Scanned"'s move on the jump track stays, as the battle reset the track before the reveals.
    @Test
    void theRevealsGoClockwiseAfterTheSecretPicks() {
        start(all(single(new FillTraumaPoolEvent(13, 1, 0)), give(1, ANTAGONISTIC), give(2, BENEVOLENT),
                stack(DISTURBING_VISION, THE_OPERA_HOUSE, SCANNED)), DEEP_SPACE);
        play(engine -> engine.choose(ADMIRAL, destination(DEEP_SPACE)));

        val asked = ((AwaitingDecisions) engine.pendingInput().orElseThrow()).decisions().stream()
                .map(PlayerDecisionEvent::playerNumber)
                .toList();
        assertEquals(List.of(1, 2), asked);
        assertEquals(DISTURBING_VISION, seat(1, 1).card());
        assertNull(seat(2, 1).card());
        assertTrue(seat(2, 1).hasCard());
        assertEquals(SCANNED, seat(3, 3).card());

        play(engine -> engine.submit(2, new PlayCrossroadsTokenEvent(2, BENEVOLENT)));

        assertTrue(seat(1, 2).playedToken());
        assertNull(seat(1, 2).token());
        assertEquals(BENEVOLENT, seat(2, 2).token());

        play(engine -> engine.submit(1, new PlayCrossroadsTokenEvent(1, ANTAGONISTIC)));

        // the Admiral is executed, picks a new character and draws his 3 starting tokens (rule 7.6)
        assertTrue(facts().contains(new CrossroadsFact.CardRevealed(1, DISTURBING_VISION, ANTAGONISTIC)));
        play(engine -> engine.submit(2, new SelectCharacterEvent(2, CHIEF_GALEN_TYROL)));
        // Galen Tyrol resolves the card: he draws 3 tokens, then another player of his choice does
        assertTrue(facts().contains(new CrossroadsFact.CardRevealed(2, THE_OPERA_HOUSE, BENEVOLENT)));
        play(engine -> engine.choose(2, single(new CrossroadsTargetEvent(2, THE_OPERA_HOUSE, BENEVOLENT, 3))));
        assertTrue(facts().contains(new CrossroadsFact.CardRevealed(3, SCANNED, null)));
        // the raider at 7-8 may destroy its civilian ship, and those at 5-6 then move to 3, toward the ones at 1, instead
        // of to 7-8: the order of the areas matters
        play(engine -> engine.inject(new PlaceShipEvent(ShipType.RAIDER, GALACTICA_SPACE_7_8)));
        play(engine -> engine.inject(new PlaceShipEvent(ShipType.CIVILIAN, GALACTICA_SPACE_7_8)));
        play(engine -> engine.choose(3, single(new ChooseCrossroadsResultEvent(3, ANTAGONISTIC))));
        activateRaiders(3);

        val reveals = facts(CrossroadsFact.CardRevealed.class).stream().map(CrossroadsFact.CardRevealed::playerNumber).toList();
        assertEquals(List.of(1, 2, 3), reveals);
        assertEquals(JumpPreparation.POSITION_1, game().boards().galactica().jumpPreparation());
        // the Trial: the humans' benevolent tokens go, and nobody is left with any
        assertEquals(Collections.nCopies(6, BENEVOLENT), game().crossroads().shown().get(2));
        assertEquals(List.of(BENEVOLENT, BENEVOLENT, BENEVOLENT), game().crossroads().shown().get(3));
        assertTrue(facts(PlayerFact.Eliminated.class).isEmpty());
        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
        assertTrue(Arrays.stream(new CrossroadsCard[]{DISTURBING_VISION, THE_OPERA_HOUSE, SCANNED})
                .allMatch(game().removedComponents()::contains));
        assertEquals(0, game().trauma().poolSize());
        assertTrue(game().players().stream().allMatch(player -> player.trauma().isEmpty()));
    }

    // "Legendary Discovery" brings the fleet from 7 to 8 distance outside a jump: the phase begins there (rule 15).
    @Test
    void legendaryDiscoveryBeginsThePhase() {
        engine = new GameEngine(3, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(all(setUp(),
                single(new ReachDestinationEvent(ICY_MOON)),
                all(new KeepCrisisCardInPlayEvent(SkillCheckType.LEGENDARY_DISCOVERY), new ObjectiveInstructionsEvent(7)),
                CYLONS_WIN)));
        BattlePlacement.placeTheLastBasestar(engine);
        assertRestoresTheSameGame();

        assertEquals(8, game().distanceTraveled());
        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
        // the setup's basestar is still in front of Galactica, so the supply has one for the battle (rule 11.4.2)
        assertEquals(4, game().boards().galactica().shipsIn(GALACTICA_SPACE_3, Raider.class).size());
    }

    // "Lion's Head Nebula" adds its 2 where the Reset step would have come: after the phase (rule A2.3.14.2).
    @Test
    void lionsHeadNebulaMovesTheJumpTrackAfterThePhase() {
        start(Followup.NONE, LIONS_HEAD_NEBULA);

        play(engine -> engine.choose(ADMIRAL, destination(LIONS_HEAD_NEBULA)));

        assertEquals(9, game().distanceTraveled());
        assertEquals(JumpPreparation.POSITION_2, game().boards().galactica().jumpPreparation());
        val facts = facts();
        assertTrue(facts.indexOf(new CrossroadsFact.PhaseEnded()) < facts.indexOf(new BoardFact.JumpPreparationIncreased()));
    }

    // Anastasia "Dee" Dualla, the current player, brings morale to 2 with her own "Miraculous Return" ("Deep Space" took
    // it to 3): "Emotionally Fragile" executes her at once, her new character resolves the rest of her card, and her turn
    // ends once the phase is over (ruling 9, rule 15.4.1's step 6).
    @Test
    void deeIsExecutedAtOnceAndHerTurnEndsAfterThePhase() {
        start(ANASTASIA_DEE_DUALLA, all(single(new ChangeResourceEvent(MORALE, -6)), single(new FillTraumaPoolEvent(13, 2, 0)),
                give(1, ANTAGONISTIC), give(2, ANTAGONISTIC), stack(MIRACULOUS_RETURN, THE_OPERA_HOUSE, DISTURBING_VISION)), DEEP_SPACE);
        play(engine -> engine.choose(ADMIRAL, destination(DEEP_SPACE)));
        play(engine -> engine.submit(1, new PlayCrossroadsTokenEvent(1, ANTAGONISTIC)));
        play(engine -> engine.submit(2, new PlayCrossroadsTokenEvent(2, ANTAGONISTIC)));

        // "-1 morale" leaves 2, and she is executed before the civilian ship and the basestar of her card
        assertEquals(2, game().boards().galactica().morale());
        assertTrue(facts().contains(new PlayerFact.CharacterRemoved(1, ANASTASIA_DEE_DUALLA)));
        assertTrue(game().turn().endedEarly());
        assertFalse(facts().stream().anyMatch(fact -> fact instanceof CrossroadsFact.CardRevealed revealed && revealed.playerNumber() == 2));
        play(engine -> engine.submit(1, new SelectCharacterEvent(1, CHIEF_GALEN_TYROL)));

        // Galen Tyrol picks the basestar her card damages, and the player whose card resolves decides on the way
        var basestarPicked = false;
        while (engine.pendingInput().orElse(null) instanceof PendingInput.AwaitingChoice(var player, var options) && player == 1) {
            basestarPicked |= options.stream().anyMatch(option -> option instanceof Followup.Single(var event) && event instanceof DamageChosenBasestarEvent);
            play(engine -> engine.choose(player, options.iterator().next()));
        }
        assertTrue(basestarPicked);
        play(engine -> engine.choose(3, single(new ChooseCrossroadsResultEvent(3, BENEVOLENT))));

        assertEquals(List.of(1, 2, 3), facts(CrossroadsFact.CardRevealed.class).stream().map(CrossroadsFact.CardRevealed::playerNumber).toList());
        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
        assertEquals(CHIEF_GALEN_TYROL, game().player(1).character());
        assertTrue(game().turn().endedEarly());
    }

    // Laura Roslin, a revealed Cylon, looks at the Admiral's cards with "Strange Music" and sees "You Are Executed". His new
    // character was an ally, whose replacement takes her last token: there is none left for the card's discard.
    @Test
    void strangeMusicDiscardsNothingOnceItsLookTookTheLastToken() {
        start(all(single(new StackDeckEvent(LOYALTY, List.of(CYLON_REDUCE_MORALE, FINAL_FIVE_YOU_ARE_EXECUTED))),
                all(new DealLoyaltyCardsEvent(3, 1, false), new DealLoyaltyCardsEvent(ADMIRAL, 1, false), new ExecuteEvent(3)),
                single(new StackDeckEvent(LOYALTY_NOT_CYLON, List.of(NOT_CYLON))),
                single(new StackDeckEvent(ALLY, List.of(AllyCard.LOUIS_HOSHI, AllyCard.BILLY_KEIKEYA))),
                single(new FillTraumaPoolEvent(13, 1, 0)), single(new PlaceAllyEvent(AllyCard.LOUIS_HOSHI)),
                give(3, BENEVOLENT), give(3, ANTAGONISTIC),
                stack(THE_OPERA_HOUSE, PERJURY, STRANGE_MUSIC)), DEEP_SPACE);
        play(engine -> engine.choose(ADMIRAL, destination(DEEP_SPACE)));
        play(engine -> engine.submit(3, new PlayCrossroadsTokenEvent(3, BENEVOLENT)));
        play(engine -> engine.choose(1, single(new ChooseCrossroadsResultEvent(1, ANTAGONISTIC))));
        play(engine -> engine.choose(ADMIRAL, single(new ChooseCrossroadsResultEvent(ADMIRAL, BENEVOLENT))));

        // the Admiral alone has Loyalty Cards, so the look at them is made for her
        play(engine -> engine.submit(ADMIRAL, new SelectCharacterEvent(ADMIRAL, LOUIS_HOSHI)));
        play(engine -> engine.submit(3, new PlaceTraumaOnAllyEvent(3, AllyCard.BILLY_KEIKEYA, ANTAGONISTIC)));

        assertTrue(game().player(3).trauma().isEmpty());
        assertEquals(CrossroadsStep.OVER, game().crossroads().step());
    }

    // The current player picks the order of the raiders' areas (rule 11.5): in the phase, which interrupts his turn, the
    // player whose card resolves (ruling 1, choices.md).
    private void activateRaiders(int decider) {
        var asked = false;
        while (engine.pendingInput().orElse(null) instanceof PendingInput.AwaitingChoice(var player, var options)
                && options.stream().allMatch(option -> option instanceof Followup.Single(var event) && event instanceof ActivateRaiderAreaEvent)) {
            assertEquals(decider, player);
            asked = true;
            play(engine -> engine.choose(player, options.iterator().next()));
        }
        assertTrue(asked);
    }

    private void start(Followup beforeTheJump, DestinationCard offered) {
        start(KARA_STARBUCK_THRACE, beforeTheJump, offered);
    }

    private void start(Character first, Followup beforeTheJump, DestinationCard offered) {
        val script = all(setUp(first),
                // each jump draws two cards and the one not chosen goes to the bottom
                single(new StackDeckEvent(DESTINATION, List.of(offered, ICY_MOON))),
                beforeTheJump,
                single(new JumpingTheFleetEvent()),
                CYLONS_WIN);
        engine = new GameEngine(3, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private static Followup setUp() {
        return setUp(KARA_STARBUCK_THRACE);
    }

    private static Followup setUp(Character first) {
        return all(
                all(new SelectCharacterEvent(1, first),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, LAURA_ROSLIN),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                all(new ReachDestinationEvent(ASTEROID_FIELD), new ReachDestinationEvent(DESOLATE_MOON)));
    }

    private static Followup give(int playerNumber, TraumaToken token) {
        return single(new GiveTraumaTokenEvent(playerNumber, token));
    }

    private static Followup stack(CrossroadsCard... topFirst) {
        return single(new StackDeckEvent(CROSSROADS, List.of(topFirst)));
    }

    private static Followup destination(DestinationCard chosen) {
        return single(new ChooseDestinationEvent(ADMIRAL, chosen, List.of(ICY_MOON)));
    }

    private CrossroadsSeat seat(int viewer, int playerNumber) {
        return GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(viewer)).ionianNebula().crossroads().seats().stream()
                .filter(seat -> seat.playerNumber() == playerNumber)
                .findFirst()
                .orElseThrow();
    }

    private List<Fact> facts() {
        return engine.journal().facts();
    }

    private <T extends Fact> List<T> facts(Class<T> type) {
        return facts().stream().filter(type::isInstance).map(type::cast).toList();
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 3).mapToObj(restored::status).toList());
    }
}
