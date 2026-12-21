package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEventProcessor;
import xyz.zlatanov.frakkintoasters.event.sandbox.BringGalacticaBackEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.GameStep.PREPARE_FOR_JUMP;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.A_CYLON_ALLY;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.PREPARED_CIVILIAN_SHIPS;

/**
 * Galactica's return to New Caprica at "Auto Jump" (rule 14.5), and what changes with it: the jump track stops (rule
 * 8.7.2), the evacuation icons count (rule 14.5.2), and the Pursuit track places no civilian ship (rule 14.5.4).
 * <p>
 * Galactica is away. Kara "Starbuck" Thrace is player 1 and the current player, at "Resistance HQ"; William Adama is
 * player 2, at the "Shipyard".
 */
class GalacticaReturnTest extends NewCapricaHarness {

    private static final CivilianShip PREPARED = new CivilianShip(2001, 0, 0, 1);

    @BeforeEach
    void setUp() {
        newGame(3);
        occupy();
        seats();
    }

    private void seats() {
        seat(1, KARA_STARBUCK_THRACE, RESISTANCE_HQ);
        seat(2, WILLIAM_ADAMA, SHIPYARD);
        board().lock(List.of());
    }

    private void inOrbit() {
        newGame(3);
        orbit();
        seats();
    }

    // The step past -1 is "Auto Jump": away from New Caprica, Galactica jumps back into its orbit instead of the fleet
    // jumping (rule 14.5).
    @Test
    void autoJumpBringsGalacticaBack() {
        toMinusOne();

        assertEquals(single(new GalacticaReturnsEvent()), run(new IncreaseJumpPreparationEvent()));
        assertEquals(JumpPreparation.START, galacticaBoard.jumpPreparation());
    }

    // A basestar and 4 raiders in each area above Galactica, and 2 vipers into each viper launch area (rule 14.5), as
    // the Ionian Nebula's battle places them.
    @Test
    void theReturnBringsABattle() {
        play(new GalacticaReturnsEvent());

        assertEquals(NewCapricaStep.GALACTICA_IN_ORBIT, board().step());
        assertTrue(game.galacticaInOrbit());
        assertFalse(game.galacticaAway());
        for (var area : List.of(GALACTICA_SPACE_5_6, GALACTICA_SPACE_3)) {
            assertEquals(1, galacticaBoard.shipsIn(area, Basestar.class).size(), area.name());
            assertEquals(4, galacticaBoard.shipsIn(area, Raider.class).size(), area.name());
        }
        for (var area : List.of(GALACTICA_SPACE_2, GALACTICA_SPACE_4)) {
            assertEquals(2, galacticaBoard.shipsIn(area, Viper.class).size(), area.name());
        }
        val facts = journal.facts();
        val firstShip = facts.stream().filter(ShipFact.class::isInstance).findFirst().orElseThrow();
        assertTrue(facts.indexOf(new NewCapricaFact.GalacticaReturned()) < facts.indexOf(firstShip));
        assertTrue(journal.facts().stream().noneMatch(BoardFact.JumpPreparationReset.class::isInstance));
    }

    // Once Galactica is in orbit the jump track isn't used (rule 8.7.2): nothing moves it, and "FTL Control" has no
    // action, so no jump comes from it.
    @Test
    void theJumpTrackStopsInOrbit() {
        inOrbit();
        toMinusOne();

        assertEquals(NONE, run(new IncreaseJumpPreparationEvent()));
        assertEquals(NONE, run(new DecreaseJumpPreparationEvent()));
        assertEquals(JumpPreparation.MINUS_1, galacticaBoard.jumpPreparation());
        assertFalse(FTLControlEventProcessor.canAct(game));
    }

    // In orbit an evacuation icon has the current player evacuate the top Prepared ship to a viper launch area he picks
    // (rule 14.5.2), and the jump icon does nothing, so the Mutineer draws no Mutiny Card for it (rule 8.7.1).
    @Test
    void anEvacuationIconInOrbit() {
        inOrbit();
        board().addOnTop(PREPARED_CIVILIAN_SHIPS, PREPARED);
        player(1).loyaltyCards().addOnTop(MUTINEER);
        ops.playCrisisCard(A_CYLON_ALLY);

        assertEquals(all(new OfferEvacuationEvent(1)), run(new PrepareForJumpStepEvent()));
        assertEquals(PREPARE_FOR_JUMP, game.turn().step());
        assertEquals(one(new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_2), new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_4)),
                run(new OfferEvacuationEvent(1)));

        play(new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_4));
        assertEquals(List.of(PREPARED), galacticaBoard.shipsIn(GALACTICA_SPACE_4, CivilianShip.class));
        assertEquals(NONE, run(new OfferEvacuationEvent(1))); // none is left to evacuate
    }

    // While Galactica is away the evacuation icon is ignored, and the jump icon moves the track as usual (rule 8.7.2).
    @Test
    void whileAwayTheJumpIconCounts() {
        board().addOnTop(PREPARED_CIVILIAN_SHIPS, PREPARED);
        ops.playCrisisCard(A_CYLON_ALLY);

        assertEquals(all(new IncreaseJumpPreparationEvent()), run(new PrepareForJumpStepEvent()));
    }

    // In orbit the CAG places no civilian ship when the Pursuit marker reaches a civilian ship space (rule 14.5.4).
    @Test
    void thePursuitTrackPlacesNoCivilianShip() {
        inOrbit();
        assertEquals(Pursuit.START, cylonFleetBoard.pursuitTrack());
        assertTrue(game.decks().civilianShipsLeft() > 0); // the CAG would have one to place

        assertEquals(NONE, run(new AdvancePursuitTrackEvent()));
        assertEquals(Pursuit.ONE_CIVILIAN_SHIP, cylonFleetBoard.pursuitTrack());
    }

    // The sandbox brings Galactica back at once, only while it is away.
    @Test
    void theSandboxBringsGalacticaBack() {
        assertEquals(single(new GalacticaReturnsEvent()), run(new BringGalacticaBackEvent()));

        inOrbit();
        assertRefused(new BringGalacticaBackEvent());
        assertRefused(new GalacticaReturnsEvent());
    }

    private void toMinusOne() {
        while (galacticaBoard.jumpPreparation() != JumpPreparation.MINUS_1) {
            galacticaBoard.advanceJumpPreparation();
        }
    }
}
