package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisRollEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.SkillCheckResultFollowups;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.ResistanceBombingsPassEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.treachery;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PARTIAL_PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;

/**
 * The 30 New Caprica Crisis Cards (rule A2.3.11), in the phase with Galactica away: their sections, the results of their
 * checks and the occupation forces icon (choices.md, "New Caprica").
 * <p>
 * Kara "Starbuck" Thrace is player 1 and the current player, at the "Shipyard". William Adama, player 2 and the Admiral,
 * and Laura Roslin, player 3 and the President, are at "Resistance HQ"; Galen Tyrol, player 4, at "Breeder's Canyon".
 * Each holds 3 Skill Cards, and two civilian ships are Locked.
 */
class NewCapricaCrisisCardsTest extends NewCapricaHarness {

    private static final CivilianShip FIRST  = new CivilianShip(2001, 0, 0, 2);
    private static final CivilianShip SECOND = new CivilianShip(2002, 0, 1, 1);

    @BeforeEach
    void setUp() {
        newGame(4);
        occupy();
        seats();
    }

    private void seats() {
        seat(1, KARA_STARBUCK_THRACE, SHIPYARD);
        seat(2, WILLIAM_ADAMA, RESISTANCE_HQ);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        seat(4, CHIEF_GALEN_TYROL, BREEDERS_CANYON);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        board().lock(List.of(FIRST, SECOND));
        loyaltyNotCylonDeck.nextCard(NOT_CYLON); // for an execution
        for (int player = 1; player <= 4; player++) {
            ops.player(player).drawSkillCards(Collections.nCopies(3, POLITICS));
        }
    }

    private void inOrbit() {
        newGame(4);
        orbit();
        seats();
    }

    // The scans: the jump icon comes with the evacuation icon on 23 cards and 7 print neither, 14 print the occupation
    // forces icon, and 22 a check. "Contact Raptor"'s is 7 Politics and Engineering, "Intra-Atmos Entry"'s has Engineering
    // beside Leadership, Tactics and Piloting.
    @Test
    void theCardsPrintWhatTheScansShow() {
        val cards = CrisisCard.NEW_CAPRICA;

        assertEquals(30, cards.size());
        assertTrue(cards.stream().allMatch(card -> card.evacuation() == card.prepareForJump()));
        assertEquals(23, cards.stream().filter(CrisisCard::evacuation).count());
        assertEquals(14, cards.stream().filter(CrisisCard::occupationForces).count());
        assertEquals(22, cards.stream().filter(card -> card.skillCheck() != null).count());
        assertEquals(7, SkillCheckType.CONTACT_RAPTOR.difficulty());
        assertEquals(List.of(POLITICS, ENGINEERING), SkillCheckType.CONTACT_RAPTOR.skillCheckColors());
        assertEquals(List.of(LEADERSHIP, TACTICS, PILOTING, ENGINEERING), SkillCheckType.INTRA_ATMOS_ENTRY.skillCheckColors());
        assertEquals(9, SkillCheckType.INTRA_ATMOS_ENTRY.partialPass());
        assertTrue(cards.stream().noneMatch(card -> card.chooser() == null && card.skillCheck() == null));
    }

    // "A Cylon Ally"'s first section can't be chosen while the current player isn't on New Caprica (choices.md).
    @Test
    void aCylonAllyNeedsTheCurrentPlayerOnNewCaprica() {
        assertEquals(one(new ChooseCrisisSectionEvent(2, A_CYLON_ALLY, TOP), new ChooseCrisisSectionEvent(2, A_CYLON_ALLY, BOTTOM)),
                resolve(A_CYLON_ALLY));

        inOrbit();
        moveTo(COMMAND, KARA_STARBUCK_THRACE);

        assertEquals(single(new ChooseCrisisSectionEvent(2, A_CYLON_ALLY, BOTTOM)), resolve(A_CYLON_ALLY));
    }

    // A ship is prepared, then a roll of 5 or less sends the current player to "Detention".
    @ParameterizedTest
    @CsvSource({"5, DETENTION", "6, SHIPYARD"})
    void aCylonAllyPreparesAShipThenRolls(int roll, Location place) {
        nextRoll(roll);
        play(section(A_CYLON_ALLY, TOP));

        assertEquals(List.of(FIRST), board().preparedShips());
        assertAt(place, KARA_STARBUCK_THRACE);
    }

    // With nothing to prepare or evacuate nobody is asked; with one way it happens; in orbit with both he picks (choices.md).
    @Test
    void prepareOrEvacuateOffersWhatCanHappen() {
        board().lock(List.of());
        assertEquals(NONE, run(new OfferPrepareOrEvacuateEvent(1)));

        board().lock(List.of(FIRST));
        assertEquals(single(new PrepareCivilianShipEvent(1)), run(new OfferPrepareOrEvacuateEvent(1)));

        inOrbit();
        play(new PrepareCivilianShipEvent(1));
        assertEquals(one(new PrepareCivilianShipEvent(1), new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_2),
                new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_4)), run(new OfferPrepareOrEvacuateEvent(1)));
    }

    // "The President chooses a human player on New Caprica": not one in "Detention" already, nor a revealed Cylon, and
    // nobody is asked when there is none (choices.md).
    @Test
    void thePresidentSendsAHumanOnNewCapricaToDetention() {
        moveTo(DETENTION, CHIEF_GALEN_TYROL);
        reveal(2, CYLON_REDUCE_MORALE);

        val choice = section(DEMANDED_SURRENDER, TOP);

        assertEquals(one(new SendHumanOnNewCapricaEvent(3, 3, DETENTION), new SendHumanOnNewCapricaEvent(3, 1, DETENTION)),
                choice);
        play(new SendHumanOnNewCapricaEvent(3, 1, DETENTION));
        assertAt(DETENTION, KARA_STARBUCK_THRACE);
        assertRefused(new SendHumanOnNewCapricaEvent(3, 4, DETENTION));
        assertRefused(new SendHumanOnNewCapricaEvent(3, 2, DETENTION));
    }

    @Test
    void nobodyOnNewCapricaToSend() {
        inOrbit();
        moveTo(COMMAND, KARA_STARBUCK_THRACE);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(HANGAR_DECK, CHIEF_GALEN_TYROL);

        assertEquals(NONE, section(KEEPING_HERA_HIDDEN, BOTTOM));
        assertEquals(NONE, section(BRUTAL_TREATMENT, BOTTOM));
    }

    // "Prepare for a Fight": nobody already in the "Medical Center", and nobody leaves "Detention" for it.
    @Test
    void theCurrentPlayerSendsAHumanToTheMedicalCenter() {
        moveTo(MEDICAL_CENTER, WILLIAM_ADAMA);
        moveTo(DETENTION, LAURA_ROSLIN);

        assertEquals(one(new SendHumanOnNewCapricaEvent(1, 1, MEDICAL_CENTER), new SendHumanOnNewCapricaEvent(1, 4, MEDICAL_CENTER)),
                section(PREPARE_FOR_A_FIGHT, BOTTOM));
        play(new SendHumanOnNewCapricaEvent(1, 4, MEDICAL_CENTER));
        assertAt(MEDICAL_CENTER, CHIEF_GALEN_TYROL);
    }

    @Test
    void establishSanitationSkipsThePrepareForJumpStep() {
        play(section(ESTABLISH_SANITATION, TOP));

        assertTrue(game.turn().prepareForJumpSkipped());
    }

    @ParameterizedTest
    @CsvSource({"5, true", "6, false"})
    void theExecutionListRollsForThePresident(int roll, boolean executed) {
        ops.playCrisisCard(EXECUTION_LIST);
        rolled(roll);

        assertEquals(executed ? single(new ExecuteEvent(3)) : NONE, run(new ResolveCrisisRollEvent(EXECUTION_LIST, TOP)));
    }

    @ParameterizedTest
    @CsvSource({"4, true", "5, false"})
    void rescueDetaineesRollsForASend(int roll, boolean sends) {
        ops.playCrisisCard(RESCUE_DETAINEES);
        rolled(roll);

        val followup = run(new ResolveCrisisRollEvent(RESCUE_DETAINEES, BOTTOM));

        assertEquals(sends, followup instanceof Followup.OneOf, followup.toString());
    }

    @Test
    void keepingHeraHiddenShufflesTreacheryIntoTheDestinyDeck() {
        val treachery = destinyDeck.cards().stream().filter(card -> card.type().color() == TREACHERY).count();

        play(section(KEEPING_HERA_HIDDEN, TOP));

        assertEquals(treachery + 2, destinyDeck.cards().stream().filter(card -> card.type().color() == TREACHERY).count());
    }

    // The Admiral picks the token where they stand in several, before the discards: his 2, the current player's 3.
    @Test
    void marineReinforcementsDestroyAnOccupationForce() {
        occupationForces(OCCUPATION_AUTHORITY, 1);
        occupationForces(BREEDERS_CANYON, 1);

        val followup = section(MARINE_REINFORCEMENTS, TOP);

        val first = ((Followup.AllOf) followup).followups().getFirst();
        assertEquals(single(new OfferOccupationForceDestructionEvent(2)), first);
        assertEquals(one(new DestroyOccupationForceEvent(2, OCCUPATION_AUTHORITY), new DestroyOccupationForceEvent(2, BREEDERS_CANYON)),
                run(new OfferOccupationForceDestructionEvent(2)));
        play(new DestroyOccupationForceEvent(2, BREEDERS_CANYON));
        assertEquals(single(new DestroyOccupationForceEvent(2, OCCUPATION_AUTHORITY)), run(new OfferOccupationForceDestructionEvent(2)));
        play(new DestroyOccupationForceEvent(2, OCCUPATION_AUTHORITY));
        assertEquals(NONE, run(new OfferOccupationForceDestructionEvent(2)));
    }

    // -1 morale, and each human draws 2 Skill Cards: a revealed Cylon doesn't.
    @Test
    void attackOnThePowerPlant() {
        reveal(4, CYLON_REDUCE_MORALE);

        assertEquals(all(single(lose(MORALE, 1)), all(drawTwo(1), drawTwo(2), drawTwo(3))), section(ATTACK_ON_THE_POWER_PLANT, TOP));
    }

    // "Each player discards 2 Skill Cards and draws 2 Treachery Cards": a revealed Cylon may ignore the discard.
    @Test
    void arrestsAtNightReachEachPlayer() {
        reveal(4, CYLON_REDUCE_MORALE);

        val followup = (Followup.AllOf) section(ARRESTS_AT_NIGHT, BOTTOM);

        assertEquals(4, followup.followups().size());
        assertEquals(allOf(player(4).skillCards().isEmpty() ? NONE : optional(4, discard(4, 2)), single(treachery(4, 2))),
                followup.followups().getLast());
    }

    @Test
    void heldForQuestioningDiscardsAtRandom() {
        play(section(HELD_FOR_QUESTIONING, BOTTOM));

        assertEquals(0, player(1).skillCards().size());
    }

    // "the current player is sent to "Detention" if he is on New Caprica", read as the fail resolves (decision 30)
    @ParameterizedTest
    @CsvSource({"ARRESTS_AT_NIGHT, DETENTION", "HELD_FOR_QUESTIONING, DETENTION", "PREPARE_FOR_A_FIGHT, DETENTION",
            "LABOR_UNION_STRIKE, DETENTION", "RECOVER_LAUNCH_KEYS, DETENTION", "BRUTAL_TREATMENT, MEDICAL_CENTER",
            "CENTURION_AMBUSH, MEDICAL_CENTER"})
    void aFailSendsTheCurrentPlayerOnNewCaprica(SkillCheckType type, Location place) {
        play(result(type, FAIL));

        assertAt(place, KARA_STARBUCK_THRACE);
    }

    @Test
    void aFailLeavesTheCurrentPlayerOffNewCaprica() {
        inOrbit();
        moveTo(COMMAND, KARA_STARBUCK_THRACE);

        play(result(SkillCheckType.ARRESTS_AT_NIGHT, FAIL));
        play(result(SkillCheckType.BRUTAL_TREATMENT, FAIL));

        assertAt(COMMAND, KARA_STARBUCK_THRACE);
    }

    // A revealed Cylon ignores the penalties of a check (rule 6.1.2.1), e.g. one who drew the card at "Breeder's Canyon".
    @Test
    void aFailLeavesARevealedCylonWhereHeIs() {
        reveal(1, CYLON_REDUCE_MORALE);

        play(result(SkillCheckType.HELD_FOR_QUESTIONING, FAIL));
        assertEquals(NONE, result(SkillCheckType.BETRAYED_FROM_WITHIN, FAIL));

        assertAt(SHIPYARD, KARA_STARBUCK_THRACE);
    }

    @Test
    void betrayedFromWithin() {
        assertEquals(single(new ExecuteEvent(1)), result(SkillCheckType.BETRAYED_FROM_WITHIN, FAIL));
        assertEquals(NONE, result(SkillCheckType.BETRAYED_FROM_WITHIN, PASS));
        assertEquals(2, ((Followup.AllOf) result(SkillCheckType.BETRAYED_FROM_WITHIN, PARTIAL_PASS)).followups().size());
    }

    @Test
    void aFailPlacesAnOccupationForce() {
        play(result(SkillCheckType.DECODE_CYLON_MAPS, FAIL));
        play(result(SkillCheckType.PREPARE_THE_CIVILIANS, FAIL));

        assertEquals(2, board().occupationForces(OCCUPATION_AUTHORITY));
    }

    // "Galactica is damaged if it is in orbit": no damage while it is away.
    @Test
    void intraAtmosEntry() {
        assertEquals(single(lose(FUEL, 1)), result(SkillCheckType.INTRA_ATMOS_ENTRY, FAIL));

        play(result(SkillCheckType.INTRA_ATMOS_ENTRY, PASS));
        assertEquals(List.of(FIRST), board().preparedShips());

        inOrbit();
        assertEquals(all(lose(FUEL, 1), new DamageBattlestarEvent()), result(SkillCheckType.INTRA_ATMOS_ENTRY, FAIL));
        assertEquals(all(single(new OfferPrepareOrEvacuateEvent(1)), single(new IncreaseJumpPreparationEvent())),
                result(SkillCheckType.INTRA_ATMOS_ENTRY, PASS));
    }

    // The top Locked ship, its costs lost (8.6.1.2).
    @Test
    void organizeThePilotsLosesAStackedShip() {
        val population = galacticaBoard.population();

        play(result(SkillCheckType.ORGANIZE_THE_PILOTS, FAIL));

        assertEquals(List.of(SECOND), board().lockedShips());
        assertEquals(population - 2, galacticaBoard.population());
    }

    @Test
    void dissentAmongCylonsLetsEachHumanDraw() {
        reveal(4, CYLON_REDUCE_MORALE);

        assertEquals(all(optional(1, drawTwoDecision(1)), optional(2, drawTwoDecision(2)), optional(3, drawTwoDecision(3))),
                result(SkillCheckType.DISSENT_AMONG_CYLONS, PASS));
        assertEquals(NONE, result(SkillCheckType.DISSENT_AMONG_CYLONS, PARTIAL_PASS));
    }

    // "may move 1 character from "Detention" to any other New Caprica location"
    @Test
    void secondThoughtsFreeSomeoneFromDetention() {
        assertEquals(NONE, result(SkillCheckType.SECOND_THOUGHTS, PASS));
        moveTo(DETENTION, CHIEF_GALEN_TYROL);

        val choice = (Followup.OneOf) result(SkillCheckType.RESCUE_DETAINEES, PASS);

        assertEquals(5, choice.options().size()); // the 4 that aren't hazardous, or nobody
        assertTrue(choice.options().contains(single(new NoOpEvent(1))));
        play(new MoveFromBrigEvent(4, SHIPYARD));
        assertAt(SHIPYARD, CHIEF_GALEN_TYROL);
    }

    // The Admiral pays 1 morale to execute a revealed Cylon, or to destroy 2 occupation forces, or doesn't (decision 32).
    @Test
    void resistanceBombingsOffersTheAdmiralItsTargets() {
        assertEquals(NONE, result(SkillCheckType.RESISTANCE_BOMBINGS, PASS));
        reveal(4, CYLON_REDUCE_MORALE);
        occupationForces(SHIPYARD, 2);

        assertEquals(one(new ResistanceBombingsPassEvent(2, 4), new ResistanceBombingsPassEvent(2, null), new NoOpEvent(2)),
                result(SkillCheckType.RESISTANCE_BOMBINGS, PASS));
        assertRefused(new ResistanceBombingsPassEvent(2, 1));
        assertRefused(new ResistanceBombingsPassEvent(1, 4));
    }

    @Test
    void resistanceBombingsExecutesACylon() {
        reveal(4, CYLON_REDUCE_MORALE);
        val morale = galacticaBoard.morale();

        play(new ResistanceBombingsPassEvent(2, 4));

        assertEquals(morale - 1, galacticaBoard.morale());
        assertAt(MEDICAL_CENTER, CHIEF_GALEN_TYROL); // his resurrection while Galactica is away (rule 9.8.3)
    }

    @Test
    void resistanceBombingsDestroysTwoOccupationForces() {
        occupationForces(SHIPYARD, 2);

        play(new ResistanceBombingsPassEvent(2, null));

        assertEquals(0, board().occupationForcesInPlay());
    }

    @Test
    void prepareForAFightDestroysAnOccupationForce() {
        occupationForces(BREEDERS_CANYON, 1);

        play(result(SkillCheckType.PREPARE_FOR_A_FIGHT, PASS));

        assertEquals(0, board().occupationForcesInPlay());
    }

    // The occupation forces icon activates the tokens after the card's ships (decision 14): with none on the board, one
    // goes on "Occupation Authority".
    @Test
    void theOccupationForcesIconActivatesTheTokens() {
        ops.playCrisisCard(DEMANDED_SURRENDER);

        play(run(new ActivateCylonShipsStepEvent()));

        assertEquals(1, board().occupationForces(OCCUPATION_AUTHORITY));
    }

    @Test
    void noIconNoActivation() {
        ops.playCrisisCard(ATTACK_ON_THE_POWER_PLANT);

        play(run(new ActivateCylonShipsStepEvent()));

        assertEquals(0, board().occupationForcesInPlay());
    }

    private Followup resolve(CrisisCard card) {
        ops.playCrisisCard(card);
        return run(new ResolveCrisisCardEvent(card));
    }

    private Followup section(CrisisCard card, Section section) {
        ops.playCrisisCard(card);
        return new CrisisCardFollowups(game).followup(card, section);
    }

    private Followup result(SkillCheckType type, SkillCheckResult result) {
        ops.playCrisisCard(CrisisCard.NEW_CAPRICA.stream().filter(card -> card.skillCheck() == type).findFirst().orElseThrow());
        game.startSkillCheck(type).result(result);
        return new SkillCheckResultFollowups(game).followup();
    }

    private static Followup drawTwo(int player) {
        return single(drawTwoDecision(player));
    }

    private static Event drawTwoDecision(int player) {
        return new PlayerDecisionEvent<>(player, DrawSkillCardsEvent.class, DRAW_EXACTLY_2);
    }
}
