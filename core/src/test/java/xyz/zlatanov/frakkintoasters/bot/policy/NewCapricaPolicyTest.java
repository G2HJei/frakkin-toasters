package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveToGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceLockedShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaBoard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BREEDERS_CANYON;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SHIPYARD;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

/**
 * New Caprica's decisions: the Admiral's order to leave, by what stays behind; the ships' way off the planet; the moves
 * aboard Galactica; the occupation force destroyed; and a Cylon's look at a Locked ship.
 * <p>
 * Galactica is in orbit with both stacks empty and nobody on the planet, unless a test says otherwise; Adama, player 3,
 * is the Admiral.
 */
class NewCapricaPolicyTest extends PolicyHarness {

    private static final int GAETA = 1;
    private static final int ADAMA = 3;

    private static final CivilianShip EMPTY   = new CivilianShip(2001, 0, 0, 0);
    private static final CivilianShip CROWDED = new CivilianShip(2003, 0, 0, 2);

    private final NewCapricaPolicy policy = new NewCapricaPolicy();

    @Override
    ObjectiveCard objective() {
        return ObjectiveCard.NEW_CAPRICA;
    }

    @BeforeEach
    void inOrbit() {
        game.turn().currentPlayerNumber(ADAMA);
        ops.newCaprica().start();
        ops.newCaprica().returnGalactica();
        board().lock(List.of());
    }

    private NewCapricaBoard board() {
        return game.boards().newCaprica();
    }

    // ships 2004 to 2012 of the deck, unseen
    private void locked(int count) {
        val ships = new ArrayList<CivilianShip>();
        for (int i = 0; i < count; i++) {
            ships.add(new CivilianShip(2004 + i, 0, 0, 1));
        }
        board().lock(ships);
    }

    private static final BotMove ORDER = new BotMove.Submit(new OrderGalacticaToLeaveEvent(ADAMA));

    private Optional<BotMove> ordered() {
        val situation = decide(ADAMA, ActionEvent.class);
        assertTrue(situation.decide().answers().events().contains(new OrderGalacticaToLeaveEvent(ADAMA)));
        return policy.propose(situation).stream().findFirst().map(Policy.Proposal::move);
    }

    // What stays behind can't cost the game, and waiting only risks it.
    @Test
    void aHumanAdmiralLeavesWhenNothingCanCostTheGame() {
        assertEquals(Optional.of(ORDER), ordered());
    }

    // 3 ships he hasn't seen likely hold the last 3 population.
    @Test
    void aHumanAdmiralWaitsWhileTheShipsLeftBehindCouldCostTheGame() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 3);
        locked(3);

        assertNotEquals(Optional.of(ORDER), ordered());
    }

    // Morale at 1: one ship in twelve carries morale, and a crisis may empty it any turn.
    @Test
    void aHumanAdmiralGamblesOnAShipWhenAResourceIsLow() {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 1);
        locked(1);

        assertEquals(Optional.of(ORDER), ordered());
    }

    // Gaeta left on the planet would be executed, the last morale with him.
    @Test
    void aHumanAdmiralDoesntLeaveAHumanBehindForTheLastMorale() {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 1);
        moveTo(SHIPYARD, FELIX_GAETA);

        assertNotEquals(Optional.of(ORDER), ordered());
    }

    @Test
    void aCylonAdmiralLeavesWhenItCostsTheHumansTheGame() {
        player(ADAMA).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 1);
        moveTo(SHIPYARD, FELIX_GAETA);

        assertEquals(Optional.of(ORDER), ordered());
    }

    @Test
    void aCylonAdmiralWaitsWhileTheHumansWouldWin() {
        player(ADAMA).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);

        assertNotEquals(Optional.of(ORDER), ordered());
    }

    // An evacuated ship is off the planet for good; a prepared one may still stay behind.
    @Test
    void aShipIsEvacuatedRatherThanPrepared() {
        board().lock(List.of(EMPTY, CROWDED));
        board().prepare(CROWDED.id());

        val situation = choose(GAETA, new PrepareCivilianShipEvent(GAETA),
                new EvacuateCivilianShipEvent(GAETA, GALACTICA_SPACE_2),
                new EvacuateCivilianShipEvent(GAETA, GALACTICA_SPACE_4));
        assertInstanceOf(EvacuateCivilianShipEvent.class, chosen(situation));
    }

    @Test
    void anEvacuatedShipGoesWhereTheRaidersReachItLeast() {
        board().lock(List.of(CROWDED));
        board().prepare(CROWDED.id());
        raiderAt(Location.GALACTICA_SPACE_1);
        raiderAt(Location.GALACTICA_SPACE_1);
        raiderAt(Location.GALACTICA_SPACE_1);

        val situation = choose(GAETA, new EvacuateCivilianShipEvent(GAETA, GALACTICA_SPACE_2),
                new EvacuateCivilianShipEvent(GAETA, GALACTICA_SPACE_4));
        assertEquals(new EvacuateCivilianShipEvent(GAETA, GALACTICA_SPACE_4), chosen(situation));
    }

    // After his evacuation at the "Shipyard", Gaeta goes aboard rather than stay where the order would leave him.
    @Test
    void aHumanGoesAboardGalacticaAfterAnEvacuation() {
        moveTo(SHIPYARD, FELIX_GAETA);

        val situation = choose(GAETA, new PlayerDecisionEvent<>(GAETA, MoveToGalacticaEvent.class),
                new NoOpEvent(GAETA));
        val move = policy.propose(situation).getFirst().move();
        assertTrue(Bot.listed(situation, move), move.toString());
        assertInstanceOf(MoveToGalacticaEvent.class, ((BotMove.Choose) move).then());
    }

    // The token at the "Shipyard" destroys the top Locked ship when it leaves; the one at "Occupation Authority" is two
    // activations away.
    @Test
    void aHumanDestroysTheOccupationForceNearestTheShips() {
        locked(3);
        board().placeOccupationForce(OCCUPATION_AUTHORITY);
        board().placeOccupationForce(SHIPYARD);

        val situation = choose(GAETA, new DestroyOccupationForceEvent(GAETA, OCCUPATION_AUTHORITY),
                new DestroyOccupationForceEvent(GAETA, SHIPYARD));
        assertEquals(new DestroyOccupationForceEvent(GAETA, SHIPYARD), chosen(situation));
    }

    @Test
    void aRevealedCylonDestroysTheOccupationForceFurthestFromTheShips() {
        revealed(GAETA, CYLON_REDUCE_MORALE);
        locked(3);
        board().placeOccupationForce(BREEDERS_CANYON);
        board().placeOccupationForce(SHIPYARD);

        val situation = choose(GAETA, new DestroyOccupationForceEvent(GAETA, BREEDERS_CANYON),
                new DestroyOccupationForceEvent(GAETA, SHIPYARD));
        assertEquals(new DestroyOccupationForceEvent(GAETA, BREEDERS_CANYON), chosen(situation));
    }

    // The "Shipyard"'s Cylon Action: a costly ship on top, where the occupation forces take it first.
    @Test
    void aCylonPutsACostlyShipOnTopOfTheLockedStack() {
        revealed(GAETA, CYLON_REDUCE_MORALE);

        val situation = choose(GAETA, new PlaceLockedShipEvent(GAETA, CROWDED, null),
                new PlaceLockedShipEvent(GAETA, null, CROWDED));
        assertEquals(new PlaceLockedShipEvent(GAETA, CROWDED, null), chosen(situation));
    }

    @Test
    void aCylonPutsAnEmptyShipAtTheBottom() {
        revealed(GAETA, CYLON_REDUCE_MORALE);

        val situation = choose(GAETA, new PlaceLockedShipEvent(GAETA, EMPTY, null),
                new PlaceLockedShipEvent(GAETA, null, EMPTY));
        assertEquals(new PlaceLockedShipEvent(GAETA, null, EMPTY), chosen(situation));
    }

    // In orbit the "Shipyard" evacuates the Prepared ship for a human, and takes him aboard after.
    @Test
    void aHumanAtTheShipyardEvacuatesInOrbit() {
        game.turn().currentPlayerNumber(GAETA);
        moveTo(SHIPYARD, FELIX_GAETA);
        board().lock(List.of(EMPTY, CROWDED));
        board().prepare(CROWDED.id());

        val answer = Bot.standard().answer(decideInput(GAETA, ActionEvent.class));
        val action = assertInstanceOf(ShipyardEvent.class, ((BotMove.Submit) answer.move()).event(), answer.reason());
        assertNotNull(action.launchArea(), "an evacuation");
    }

    private Object chosen(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        val option = ((BotMove.Choose) proposal.move()).option();
        return ((Followup.Single) situation.choose().options().get(option)).event();
    }
}
