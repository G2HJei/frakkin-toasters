package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.event.interrupt.CloseInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterOccupationForcesAttacked;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeReroll;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * The occupation forces (rule 8.6.1.2) and the two actions the New Caprica board prints for everyone on it (rule 8.4.2).
 * <p>
 * Galactica is away. Kara "Starbuck" Thrace is player 1 and the current player, at the "Shipyard" with William Adama,
 * player 2. Laura Roslin, player 3, is at "Resistance HQ", and Galen Tyrol, player 4, is a revealed Cylon at the
 * "Shipyard".
 */
class OccupationForcesTest extends NewCapricaHarness {

    private static final CivilianShip TWO_PEOPLE = new CivilianShip(2001, 0, 0, 2);
    private static final CivilianShip FUEL       = new CivilianShip(2002, 1, 0, 1);
    private static final CivilianShip NOTHING    = new CivilianShip(2003, 0, 0, 0);

    private static final RollFor ROLL = AttackOccupationForcesResultEventProcessor.ROLL_FOR;

    @BeforeEach
    void setUp() {
        newGame(4);
        seat(1, KARA_STARBUCK_THRACE, SHIPYARD);
        seat(2, WILLIAM_ADAMA, SHIPYARD);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        seat(4, CHIEF_GALEN_TYROL, SHIPYARD);
        reveal(4, CYLON_REDUCE_MORALE);
        occupy();
        board().lock(List.of(TWO_PEOPLE, FUEL, NOTHING));
    }

    // "If there are no occupation forces on the board, place one on "Occupation Authority" instead."
    @Test
    void anActivationWithoutTokensPlacesOne() {
        play(new ActivateOccupationForcesEvent());

        assertForces(1, 0, 0);
    }

    @Test
    void anActivationMovesEveryTokenOneSpace() {
        occupationForces(OCCUPATION_AUTHORITY, 2);
        occupationForces(BREEDERS_CANYON, 1);

        play(new ActivateOccupationForcesEvent());

        assertForces(0, 2, 1);
        assertEquals(3, board().lockedShips().size());
    }

    // Each token activated on the "Shipyard" leaves the board and destroys a ship, whose cargo is lost. The board the
    // moves emptied gets no new token.
    @Test
    void theTokensOnTheShipyardEachDestroyAShip() {
        occupationForces(SHIPYARD, 2);
        val fuel = galacticaBoard.fuel();
        val population = galacticaBoard.population();

        play(new ActivateOccupationForcesEvent());

        assertForces(0, 0, 0);
        assertEquals(4, board().occupationForcesInSupply());
        assertEquals(List.of(NOTHING), board().lockedShips());
        assertTrue(game.removedComponents().items().containsAll(List.of(TWO_PEOPLE, FUEL)));
        assertEquals(fuel - 1, galacticaBoard.fuel());
        assertEquals(population - 3, galacticaBoard.population());
    }

    // "the 4 occupation force tokens ... are the limit"
    @Test
    void theFifthTokenIsNotPlaced() {
        occupationForces(OCCUPATION_AUTHORITY, 4);

        play(new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY));

        assertForces(4, 0, 0);
        assertRefused(new PlaceOccupationForceEvent(RESISTANCE_HQ));
    }

    @Test
    void aCardDestroysOneWhereTheyStand() {
        occupationForces(BREEDERS_CANYON, 2);

        play(new DestroyOccupationForceEvent(2, BREEDERS_CANYON));

        assertForces(0, 1, 0);
        assertRefused(new DestroyOccupationForceEvent(2, SHIPYARD));
        assertRefused(new DestroyOccupationForceEvent(2, RESISTANCE_HQ));
    }

    // "A human player on New Caprica may always use an action to attack occupation forces in his location." (rule 8.4.2)
    @Test
    void aHumanAttacksTheForcesInHisLocation() {
        assertRefused(new AttackOccupationForcesEvent(1)); // none there
        occupationForces(SHIPYARD, 1);

        assertEquals(rollDie(new BeforeDieRoll(ROLL, 1), new AfterOccupationForcesAttacked(),
                new AttackOccupationForcesResultEvent(1, SHIPYARD)), run(new AttackOccupationForcesEvent(1)));
        assertTrue(Actions.canTakeOtherAction(game, player(1)));
        assertRefused(new AttackOccupationForcesEvent(3)); // elsewhere
        assertRefused(new AttackOccupationForcesEvent(4)); // a Cylon
    }

    @ParameterizedTest
    @CsvSource({"4, 2", "5, 1", "8, 1"})
    void fiveOrMoreDestroysOne(int roll, int left) {
        occupationForces(SHIPYARD, 2);
        rolled(roll);

        play(new AttackOccupationForcesResultEvent(1, SHIPYARD));

        assertForces(0, 0, left);
        assertEquals(List.of(5), ROLL.steps());
        assertEquals(RollSource.OCCUPATION_FORCES_ATTACK, ROLL.source());
    }

    // "The human player may also discard a "Maximum Firepower" Skill Card to reroll the die." His own attack, not another
    // player's, and no other roll.
    @Test
    void theAttackerMayRerollWithMaximumFirepower() {
        rolled(2);

        assertTrue(canPlay(1, MAXIMUM_FIREPOWER));
        assertFalse(canPlay(2, MAXIMUM_FIREPOWER));
        assertTrue(canPlay(2, CALCULATIONS));
        assertFalse(PlayInterruptCardEventProcessor.canPlay(game, player(1), MAXIMUM_FIREPOWER, new AfterDieRoll()));
    }

    // "if a "Strategic Planning" Tactics Card has been played on this roll, the reroll also receives +2 to its result"
    @Test
    void theRerollKeepsTheCardsPlayedOnTheRoll() {
        ops.startDieRoll(ROLL, 1);
        ops.playOnDieRoll(STRATEGIC_PLANNING, 2);
        nextRoll(1);
        ops.rollDie();
        val card = new SkillCard(3, MAXIMUM_FIREPOWER);
        player(1).skillCards().addOnTop(card);
        val window = new AfterOccupationForcesAttacked();
        ops.interrupts().openWindow(window);

        play(new PlayInterruptCardEvent(1, List.of(card), null));
        assertEquals(all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(),
                new OpenInterruptWindowEvent(window)), run(new CloseInterruptWindowEvent()));
        nextRoll(3);
        play(new RollDieEvent());

        assertEquals(5, game.turn().dieRoll().result());
        assertNoSkillCards(1);
        assertEquals(List.of(card), pilotingDeck.discardedCards());
    }

    // "If a Cylon player is in the same location as a human player and at least one occupation forces token, he may use an
    // action to detain the human" (rule 8.4.2).
    @Test
    void aCylonDetainsAHumanBesideAToken() {
        assertRefused(new DetainHumanEvent(4, 1)); // no token
        occupationForces(SHIPYARD, 1);

        assertEquals(rollDie(4, DetainHumanResultEventProcessor.ROLL_FOR, new DetainHumanResultEvent(4, 1)),
                run(new DetainHumanEvent(4, 1)));
        assertTrue(Actions.canTakeOtherAction(game, player(4)));
        assertRefused(new DetainHumanEvent(4, 3)); // elsewhere
        assertRefused(new DetainHumanEvent(4, 4));
        assertRefused(new DetainHumanEvent(1, 2)); // no Cylon
    }

    // "If the result is a 1-3, the human is moved to `Detention.' If the result is 4-7, human is moved to the `Medical
    // Center.' If the result is an 8 or higher, nothing happens." (FAQ errata)
    @ParameterizedTest
    @CsvSource({"1, DETENTION", "3, DETENTION", "4, MEDICAL_CENTER", "7, MEDICAL_CENTER", "8, SHIPYARD"})
    void theDetentionsRoll(int roll, Location place) {
        rolled(roll);

        play(new DetainHumanResultEvent(4, 2));

        assertAt(place, WILLIAM_ADAMA);
        assertEquals(List.of(4, 8), DetainHumanResultEventProcessor.ROLL_FOR.steps());
    }

    // The tokens stay with the board once Galactica is back in orbit, and so do the two actions (rule 14.5).
    @Test
    void bothActionsGoOnAfterTheReturn() {
        newGame(3);
        orbit();
        seat(1, KARA_STARBUCK_THRACE, BREEDERS_CANYON);
        seat(2, WILLIAM_ADAMA, BREEDERS_CANYON);
        reveal(2, CYLON_REDUCE_MORALE);
        occupationForces(BREEDERS_CANYON, 1);

        prepare(new AttackOccupationForcesEvent(1));
        prepare(new DetainHumanEvent(2, 1));
    }

    @Test
    void theSandboxSetsHowManyStandOnALocation() {
        play(new SetOccupationForcesEvent(BREEDERS_CANYON, 3));
        assertForces(0, 3, 0);
        play(new SetOccupationForcesEvent(BREEDERS_CANYON, 1));
        assertForces(0, 1, 0);

        assertRefused(new SetOccupationForcesEvent(BREEDERS_CANYON, 1));
        assertRefused(new SetOccupationForcesEvent(SHIPYARD, 4)); // one stands elsewhere
        assertRefused(new SetOccupationForcesEvent(SHIPYARD, -1));
        assertRefused(new SetOccupationForcesEvent(RESISTANCE_HQ, 1));
        newGame(3);
        assertRefused(new SetOccupationForcesEvent(SHIPYARD, 1)); // before the phase
    }

    private boolean canPlay(int playerNumber, SkillCardType type) {
        return PlayInterruptCardEventProcessor.canPlay(game, player(playerNumber), type, new AfterOccupationForcesAttacked());
    }

    private void assertForces(int occupationAuthority, int breedersCanyon, int shipyard) {
        assertEquals(List.of(occupationAuthority, breedersCanyon, shipyard),
                List.of(board().occupationForces(OCCUPATION_AUTHORITY), board().occupationForces(BREEDERS_CANYON),
                        board().occupationForces(SHIPYARD)));
    }
}
