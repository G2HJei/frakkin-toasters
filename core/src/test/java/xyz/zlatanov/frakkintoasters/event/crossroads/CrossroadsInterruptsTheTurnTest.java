package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.character.EscortEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.MementoEventProcessor;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.crossroads.Crossroads;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ECO_OFFICER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.MEMENTO;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DOGFIGHT;

/**
 * "As soon as the Crossroads phase begins, the current player's turn is interrupted" (rule 15.1): nobody's turn until it
 * ends, so what is limited to "your turn", "once per turn" or "this turn" doesn't apply in it, and waits for the turn to
 * resume. Karl "Helo" Agathon is player 1 and the current player, Brendan "Hot Dog" Costanza player 2, Sharon "Athena"
 * Agathon player 3, Laura Roslin player 4.
 */
class CrossroadsInterruptsTheTurnTest extends TestHarness {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(KARL_HELO_AGATHON);
        player(2).character(BRENDAN_HOTDOG_COSTANZA);
        player(3).character(SHARON_ATHENA_AGATHON);
        player(4).character(LAURA_ROSLIN);
    }

    @Test
    void itIsNobodysTurnFromTheStartOfThePhaseToItsEnd() {
        assertTrue(game.isTurnOf(1));

        startThePhase();
        assertTrue(game.turnInterrupted());
        assertFalse(game.isTurnOf(1));

        game.crossroads().end();
        assertFalse(game.turnInterrupted());
        assertTrue(game.isTurnOf(1));
    }

    // The player who reveals his card makes the current player's choices until the next one reveals (ruling 1).
    @Test
    void theRevealingPlayerDecidesAsTheCurrentPlayer() {
        startThePhase();
        assertEquals(1, game.decidingPlayerNumber());

        game.crossroads().reveal(2);
        assertEquals(2, game.decidingPlayerNumber());
        game.crossroads().reveal(3);
        assertEquals(3, game.decidingPlayerNumber());

        game.crossroads().startTrial();
        assertEquals(1, game.decidingPlayerNumber());
    }

    // "ECO Officer" is "during your turn": not while Helo resolves his own card, nor while another player does
    // (rulings 2a and 2b).
    @Test
    void heloRerollsNoDieInThePhase() {
        rolled(2);
        assertTrue(RollAbilities.canUse(game, player(1), ECO_OFFICER, new AfterDieRoll()));

        startThePhase();
        game.crossroads().reveal(1);
        assertFalse(RollAbilities.canUse(game, player(1), ECO_OFFICER, new AfterDieRoll()));
        game.crossroads().reveal(2);
        assertFalse(RollAbilities.canUse(game, player(1), ECO_OFFICER, new AfterDieRoll()));

        game.crossroads().end();
        assertTrue(RollAbilities.canUse(game, player(1), ECO_OFFICER, new AfterDieRoll()));
    }

    // "Memento" is once per turn, so a population loss in the phase triggers nothing (ruling 3).
    @Test
    void hotDogsMementoIsOffInThePhase() {
        startThePhase();

        ops.galactica().decreasePopulation(1);

        assertEquals(Set.of(), game.turn().triggeredAbilities().getOrDefault(2, Set.of()));
        assertFalse(MementoEventProcessor.canUse(game, player(2)));

        game.crossroads().end();
        ops.galactica().decreasePopulation(1);
        assertEquals(Set.of(MEMENTO), game.turn().triggeredAbilities().get(2));
    }

    // "Escort" is once per game, which the phase doesn't touch (ruling 4).
    @Test
    void hotDogsEscortWorksInThePhase() {
        val civilianShip = civilianShipAt(GALACTICA_SPACE_1);
        viperAt(GALACTICA_SPACE_4);
        startThePhase();

        assertNotEquals(NONE, EscortEventProcessor.offer(game, civilianShip.id()));
    }

    // "The next loss of the resource during this turn": not one in the phase, but the first after it (rulings 5a and
    // 5b, the morale of a civilian ship too, as every loss goes the same way).
    @Test
    void preventativePolicyWaitsForTheTurnToResume() {
        ops.reduceNextLoss(MORALE);
        val morale = galacticaBoard.morale();
        startThePhase();

        ops.galactica().decreaseResource(MORALE, 1);
        assertEquals(morale - 1, galacticaBoard.morale());
        assertEquals(Set.of(MORALE), game.turn().lossReductions());

        game.crossroads().end();
        ops.galactica().decreaseResource(MORALE, 1);
        assertEquals(morale - 1, galacticaBoard.morale());
        assertEquals(Set.of(), game.turn().lossReductions());
    }

    // "For the rest of this turn": the raiders and the Cylon ships activate in the phase, and are held again after it
    // (rulings 6a and 6b).
    @Test
    void negotiationHoldsNoShipInThePhase() {
        ops.holdCylonShips();
        assertTrue(game.cylonShipsHeld());

        startThePhase();
        assertFalse(game.cylonShipsHeld());

        game.crossroads().end();
        assertTrue(game.cylonShipsHeld());
    }

    // "For Love" is once per turn, so Athena prevents no discard in the phase, a Crossroads Card's or another (ruling 10).
    @Test
    void athenasForLoveIsOffInThePhase() {
        player(4).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(2, CONSOLIDATE_POWER));
        treacheryDeck.nextCard(new SkillCard(0, DOGFIGHT));
        assertEquals(3, ForLoveEventProcessor.athenaFor(game, 4, CHOSEN, 2).orElseThrow().number());

        startThePhase();

        assertTrue(ForLoveEventProcessor.athenaFor(game, 4, CHOSEN, 2).isEmpty());
    }

    private void startThePhase() {
        game.crossroads(new Crossroads(List.of(), List.of()));
    }
}
