package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.RemoteActions;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.*;
import xyz.zlatanov.frakkintoasters.event.newcaprica.ActivateOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.SkillCheckResultFollowups;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.beforeSkillCheckFollowups;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.POPULATION;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ENACT_PRODUCTION_QUOTAS;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.EULOGY;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.WATER_SHORTAGE_RAIDERS;

/**
 * The actions of the New Caprica locations (rule 9.8): the "Human Action" for human players, the "Cylon Action" for Cylon
 * players.
 * <p>
 * Galactica is away. Galen Tyrol is player 1 and the current player, William Adama, player 2, a revealed Cylon, Gaius
 * Baltar player 3 and the President, Tom Zarek player 4, all at "Resistance HQ".
 */
class NewCapricaLocationsTest extends NewCapricaHarness {

    private static final int HUMAN = 1;
    private static final int CYLON = 2;

    @BeforeEach
    void setUp() {
        newGame(4);
        seats();
        occupy();
        ops.newCaprica().lockCivilianShips();
    }

    private void seats() {
        seat(HUMAN, CHIEF_GALEN_TYROL, RESISTANCE_HQ);
        seat(CYLON, WILLIAM_ADAMA, RESISTANCE_HQ);
        reveal(CYLON, CYLON_REDUCE_MORALE);
        seat(3, GAIUS_BALTAR, RESISTANCE_HQ);
        seat(4, TOM_ZAREK, RESISTANCE_HQ);
        president(GAIUS_BALTAR);
    }

    private record Printed(Location location, IntFunction<LocationEvent> action, boolean human) {

        @Override
        public String toString() {
            return action.apply(0).getClass().getSimpleName();
        }
    }

    static Stream<Printed> sides() {
        return Stream.of(
                new Printed(RESISTANCE_HQ, player -> new ResistanceHqEvent(player, 4), true),
                new Printed(BREEDERS_CANYON, BreedersCanyonEvent::new, true),
                new Printed(SHIPYARD, player -> new ShipyardEvent(player, null), true),
                new Printed(OCCUPATION_AUTHORITY, OccupationAuthorityCylonEvent::new, false),
                new Printed(BREEDERS_CANYON, BreedersCanyonCylonEvent::new, false),
                new Printed(SHIPYARD, ShipyardCylonEvent::new, false));
    }

    // "Human Actions can only be performed by human players, and Cylon Actions by Cylon players." (rule 9.8.1)
    @ParameterizedTest
    @MethodSource("sides")
    void eachActionIsOneSides(Printed printed) {
        val ours = printed.action().apply(printed.human() ? HUMAN : CYLON);
        val theirs = printed.action().apply(printed.human() ? CYLON : HUMAN);
        stand(MEDICAL_CENTER);
        assertRefused(ours);

        stand(printed.location());
        prepare(ours);
        assertRefused(theirs);
    }

    // An Infiltrating Cylon Leader counts as a human (rule 6.2.3.4).
    @Test
    void anInfiltratingLeaderTakesTheHumanActions() {
        ops.player(4).removeCharacter();
        seat(4, CAVIL, BREEDERS_CANYON);
        prepare(new BreedersCanyonCylonEvent(4));
        assertRefused(new BreedersCanyonEvent(4));

        ops.player(4).infiltrateGalactica(BREEDERS_CANYON);

        prepare(new BreedersCanyonEvent(4));
        assertRefused(new BreedersCanyonCylonEvent(4));
    }

    @Test
    void theMedicalCenterHasNoAction() {
        stand(MEDICAL_CENTER);

        assertFalse(LocationEvent.canAct(game, player(HUMAN)));
        assertFalse(LocationEvent.canAct(game, player(CYLON)));
    }

    /* "Resistance HQ" */

    // "Choose a character on New Caprica, human or Cylon": any other one, "Detention" included.
    @Test
    void resistanceHqStartsItsCheckOnACharacterOnNewCaprica() {
        moveTo(DETENTION, TOM_ZAREK);

        val followup = run(new ResistanceHqEvent(HUMAN, 4));

        assertEquals(SkillCheckType.RESISTANCE_HQ, game.activeSkillCheck().type());
        assertEquals(4, game.activeSkillCheck().targetPlayerNumber());
        assertEquals(beforeSkillCheckFollowups(game), followup);
        assertEquals(single(new ExecuteEvent(4, false, false, true)), result(SkillCheckResult.PASS));
    }

    @Test
    void resistanceHqNamesACylonPlayerToo() {
        run(new ResistanceHqEvent(HUMAN, CYLON));

        play(result(SkillCheckResult.PASS));

        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
    }

    @Test
    void resistanceHqHasNoOtherTarget() {
        assertRefused(new ResistanceHqEvent(HUMAN, HUMAN));
        assertRefused(new ResistanceHqEvent(HUMAN, 5));

        newGame(4);
        orbit();
        seats();
        moveTo(COMMAND, TOM_ZAREK);
        assertRefused(new ResistanceHqEvent(HUMAN, 4));
        moveTo(COMMAND, GAIUS_BALTAR);
        moveTo(RESURRECTION_SHIP, WILLIAM_ADAMA);
        assertFalse(LocationEvent.canAct(game, player(HUMAN)));
    }

    @Test
    void aFailedResistanceHqDoesNothing() {
        run(new ResistanceHqEvent(HUMAN, 4));

        assertEquals(NONE, result(SkillCheckResult.FAIL));
    }

    /* "Detention" */

    // "Pass this skill check to move to any New Caprica location" (rule A2.2.6.1), and Tom Zarek on New Caprica may change
    // the check (rule A2.1.1.17).
    @Test
    void detentionsCheckFreesHim() {
        moveTo(DETENTION, CHIEF_GALEN_TYROL);

        val followup = run(new DetentionEvent(HUMAN));

        assertEquals(SkillCheckType.DETENTION, game.activeSkillCheck().type());
        assertEquals(all(
                one(new FriendsInLowPlacesEvent(4, -2), new FriendsInLowPlacesEvent(4, 2), new NoOpEvent(4)),
                beforeSkillCheckFollowups(game)), followup);
        assertEquals(single(new PlayerDecisionEvent<>(HUMAN, MoveFromDetentionEvent.class)), result(SkillCheckResult.PASS));

        assertRefused(new MoveFromDetentionEvent(HUMAN, DETENTION));
        assertRefused(new MoveFromDetentionEvent(HUMAN, MEDICAL_CENTER));
        assertRefused(new MoveFromDetentionEvent(HUMAN, COMMAND));
        assertRefused(new MoveFromDetentionEvent(3, SHIPYARD)); // not in "Detention"
        play(new MoveFromDetentionEvent(HUMAN, SHIPYARD));
        assertAt(SHIPYARD, CHIEF_GALEN_TYROL);
    }

    @Test
    void aFailedDetentionCheckDoesNothing() {
        moveTo(DETENTION, CHIEF_GALEN_TYROL);
        run(new DetentionEvent(HUMAN));

        assertEquals(NONE, result(SkillCheckResult.FAIL));
    }

    @Test
    void someoneElseFreedHimDuringTheCheck() {
        moveTo(DETENTION, CHIEF_GALEN_TYROL);
        run(new DetentionEvent(HUMAN));
        moveTo(RESISTANCE_HQ, CHIEF_GALEN_TYROL);

        assertEquals(NONE, result(SkillCheckResult.PASS));
    }

    /* "Occupation Authority" */

    // "If you are the President, draw 1 Quorum Card. You may then play 1": no second draw, unlike the "Quorum Chamber".
    @Test
    void thePresidentDrawsAndMayPlay() {
        moveTo(OCCUPATION_AUTHORITY, GAIUS_BALTAR);
        quorumDeck.nextCard(ENACT_PRODUCTION_QUOTAS);

        assertEquals(one(new PlayerDecisionEvent<>(3, QuorumCardEvent.class), new NoOpEvent(3)),
                run(new OccupationAuthorityEvent(3)));
        assertEquals(List.of(ENACT_PRODUCTION_QUOTAS), presidentHand.cards());
    }

    @Test
    void thePresidentMayPlayACardWithoutALegalTarget() {
        moveTo(OCCUPATION_AUTHORITY, GAIUS_BALTAR);
        quorumDeck.nextCard(EULOGY); // nobody was executed

        assertEquals(one(new PlayerDecisionEvent<>(3, QuorumCardEvent.class), new NoOpEvent(3)),
                run(new OccupationAuthorityEvent(3)));
    }

    @Test
    void nobodyElseHasAHumanActionThere() {
        moveTo(OCCUPATION_AUTHORITY, CHIEF_GALEN_TYROL);

        assertRefused(new OccupationAuthorityEvent(HUMAN));
        assertRefused(new OccupationAuthorityCylonEvent(HUMAN));
        assertFalse(LocationEvent.canAct(game, player(HUMAN)));
    }

    // "Activate 1 occupation force, then place 1 on this location": the activation of an empty board places one too.
    @Test
    void theCylonActivatesAForceAndPlacesOne() {
        moveTo(OCCUPATION_AUTHORITY, WILLIAM_ADAMA);

        play(new OccupationAuthorityCylonEvent(CYLON));
        assertEquals(2, board().occupationForces(OCCUPATION_AUTHORITY));

        play(new OccupationAuthorityCylonEvent(CYLON));
        assertEquals(2, board().occupationForces(OCCUPATION_AUTHORITY));
        assertEquals(1, board().occupationForces(BREEDERS_CANYON));

        assertEquals(all(one(new ActivateOccupationForceEvent(CYLON, OCCUPATION_AUTHORITY),
                                new ActivateOccupationForceEvent(CYLON, BREEDERS_CANYON)),
                        single(new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY))),
                run(new OccupationAuthorityCylonEvent(CYLON)));
    }

    /* "Breeder's Canyon" */

    // "Lose 1 of your highest resource to advance the fleet marker 1 space". The current player picks between tied ones
    // (rule 13.2).
    @Test
    void theHighestResourcePaysForTheJumpTrack() {
        stand(BREEDERS_CANYON);
        assertEquals(all(lose(POPULATION, 1), new IncreaseJumpPreparationEvent()), run(new BreedersCanyonEvent(HUMAN)));

        galacticaBoard.decreasePopulation(galacticaBoard.population() - galacticaBoard.morale());
        assertEquals(all(one(lose(MORALE, 1), lose(POPULATION, 1)), single(new IncreaseJumpPreparationEvent())),
                run(new BreedersCanyonEvent(HUMAN)));
    }

    // The jump track isn't used once Galactica is back (rule 8.7.2).
    @Test
    void theHumanActionIsOverWithTheReturn() {
        newGame(4);
        orbit();
        seats();
        stand(BREEDERS_CANYON);

        assertFalse(LocationEvent.canAct(game, player(HUMAN)));
        assertRefused(new BreedersCanyonEvent(HUMAN));
        prepare(new BreedersCanyonCylonEvent(CYLON));
    }

    // The card is the turn's Crisis Card. In a Cylon player's turn, which has no Activate Cylon Ships step, it activates
    // its icon all the same, and nobody's turn has a Prepare for Jump step after it (choices.md).
    @Test
    void theCylonDrawsACrisisCardInHisOwnTurn() {
        stand(BREEDERS_CANYON);
        game.turn().currentPlayerNumber(CYLON);
        assertEquals(NONE, run(new ActivateCylonShipsStepEvent()));
        crisisDeck.nextCard(WATER_SHORTAGE_RAIDERS);

        assertEquals(single(new ResolveCrisisCardEvent(WATER_SHORTAGE_RAIDERS)), run(new BreedersCanyonCylonEvent(CYLON)));

        assertEquals(List.of(WATER_SHORTAGE_RAIDERS), game.turn().crisisCards());
        assertEquals(single(CrisisCardFollowups.activation(WATER_SHORTAGE_RAIDERS.activation())),
                run(new ActivateCylonShipsStepEvent()));
        assertTrue(WATER_SHORTAGE_RAIDERS.prepareForJump());
        assertEquals(NONE, run(new PrepareForJumpStepEvent()));
        assertEquals(GameStep.ACTIVATE_CYLON_SHIPS, game.turn().step());

        ops.startTurn();
        assertFalse(game.turn().cardActivationAdded());
        assertFalse(game.turn().prepareForJumpSkipped());
    }

    // A human's turn has the step anyway, for the card drawn last (rule 8.6).
    @Test
    void theCylonDrawsACrisisCardInAHumansTurn() {
        stand(BREEDERS_CANYON);

        run(new BreedersCanyonCylonEvent(CYLON));

        assertFalse(game.turn().cardActivationAdded());
        assertTrue(game.turn().prepareForJumpSkipped());
    }

    // "can she use either the location's Human Action or the Cylon Action? A: Yes." (FAQ), Infiltrating or not, and by
    // "Resolute" alone: standing there she takes her side's.
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void resoluteTakesEitherAction(boolean infiltrating) {
        ops.player(4).removeCharacter();
        seat(4, SHARON_ATHENA_AGATHON, BREEDERS_CANYON);
        if (infiltrating) {
            ops.player(4).infiltrateGalactica(BREEDERS_CANYON);
        }
        assertRefused(infiltrating ? new BreedersCanyonCylonEvent(4) : new BreedersCanyonEvent(4));
        val locations = new ArrayList<>(RemoteActions.locations(game, player(4), true, 0));
        assertEquals(infiltrating, locations.remove(DETENTION)); // its pass would move a Cylon among the humans
        assertEquals(List.of(RESISTANCE_HQ, OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD), locations);

        ops.allowRemoteAction(4, BREEDERS_CANYON);

        prepare(new BreedersCanyonCylonEvent(4));
        prepare(new BreedersCanyonEvent(4));
        assertRefused(new ShipyardCylonEvent(4));
    }

    private void stand(Location location) {
        for (val character : List.<Character>of(CHIEF_GALEN_TYROL, WILLIAM_ADAMA)) {
            moveTo(location, character);
        }
    }

    private Followup result(SkillCheckResult result) {
        ops.skillCheck().determineResult(result);
        return new SkillCheckResultFollowups(game).followup();
    }
}
