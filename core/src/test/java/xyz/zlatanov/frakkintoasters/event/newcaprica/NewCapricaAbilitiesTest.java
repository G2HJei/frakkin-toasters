package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AttorneyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CoupEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.character.RemoteActions;
import xyz.zlatanov.frakkintoasters.event.character.CharacterBans;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.SkillCheckResultFollowups;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfActionStepEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.action.GrantEvent.Grant.ACTION;
import static xyz.zlatanov.frakkintoasters.event.action.GrantEvent.GrantedBy.METICULOUS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

/**
 * The abilities that name the "Brig", "Sickbay", Galactica's or the Cylon locations, on New Caprica (rule 9.8.2, the FAQ
 * and A2.1.1). Player 1 is the character a test names and the current player, at "Resistance HQ"; William Adama, player
 * 2, is the Admiral, in "Detention"; Laura Roslin, player 3, at "Resistance HQ" too. Galactica is away, unless a test
 * plays after its return.
 */
class NewCapricaAbilitiesTest extends NewCapricaHarness {

    @BeforeEach
    void setUp() {
        afterTheReturn();
        occupy();
    }

    // The same seats with Galactica in orbit.
    private void afterTheReturn() {
        newGame(4);
        seat(2, WILLIAM_ADAMA, DETENTION);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
    }

    // "he gains the Admiral title and, if Galactica has not yet returned to orbit he moves to "Resistance HQ."" (rule
    // A2.1.1.5)
    @Test
    void coupFromDetention() {
        seat(1, FELIX_GAETA, DETENTION);

        play(new CoupEvent(1));

        assertEquals(FELIX_GAETA, admiral());
        assertAt(RESISTANCE_HQ, FELIX_GAETA);
    }

    // "If Galactica has returned to orbit, he moves to "Command" (and does not need to discard any Skill Cards to do so)."
    // (rule A2.1.1.5)
    @Test
    void coupFromDetentionAfterTheReturn() {
        afterTheReturn();
        seat(1, FELIX_GAETA, DETENTION);
        player(1).gainSkillCards(new SkillCard(1, REPAIR));

        play(new CoupEvent(1));

        assertEquals(FELIX_GAETA, admiral());
        assertAt(COMMAND, FELIX_GAETA);
        assertEquals(1, player(1).skillCards().size());
    }

    // "When he is on New Caprica, he instead moves a character in "Detention" to any New Caprica location and takes all of
    // that player's Skill Cards" (FAQ), one that isn't hazardous, as his sheet says.
    @Test
    void attorneyOnNewCaprica() {
        seat(1, ROMO_LAMPKIN, RESISTANCE_HQ);
        player(2).gainSkillCards(new SkillCard(1, REPAIR), new SkillCard(2, REPAIR));
        assertRefused(new AttorneyEvent(1, 3, SHIPYARD));
        assertRefused(new AttorneyEvent(1, 2, COMMAND));
        assertRefused(new AttorneyEvent(1, 2, MEDICAL_CENTER));

        play(new AttorneyEvent(1, 2, SHIPYARD));

        assertAt(SHIPYARD, WILLIAM_ADAMA);
        assertEquals(WILLIAM_ADAMA, admiral());
        assertSkillCards(1, new SkillCard(1, REPAIR), new SkillCard(2, REPAIR));
    }

    // "It works as described on his character sheet when he is not on New Caprica."
    @Test
    void attorneyOffNewCaprica() {
        afterTheReturn();
        seat(1, ROMO_LAMPKIN, COMMAND);
        moveTo(BRIG, LAURA_ROSLIN);

        assertRefused(new AttorneyEvent(1, 2, SHIPYARD));
        play(new AttorneyEvent(1, 3, ARMORY));

        assertAt(ARMORY, LAURA_ROSLIN);
    }

    // "He ends his Infiltration, moves to any New Caprica Location, and then takes another action." (FAQ), or returns to
    // the "Medical Center" without it.
    @Test
    void meticulousWhileGalacticaIsAway() {
        seat(1, AARON_DORAL, OCCUPATION_AUTHORITY);
        ops.player(1).infiltrateGalactica(RESISTANCE_HQ);

        assertEquals(one(new MeticulousEvent(1, MEDICAL_CENTER), new MeticulousEvent(1, OCCUPATION_AUTHORITY),
                new MeticulousEvent(1, BREEDERS_CANYON), new MeticulousEvent(1, SHIPYARD)), run(new ReturnToResurrectionShipEvent(1)));
        assertRefused(new MeticulousEvent(1, CAPRICA));
        assertRefused(new MeticulousEvent(1, DETENTION));
        assertEquals(single(new GrantEvent(1, ACTION, METICULOUS)), run(new MeticulousEvent(1, SHIPYARD)));

        assertAt(SHIPYARD, AARON_DORAL);
        assertFalse(player(1).isInfiltrating());
        assertEquals(0, player(1).miracleTokens());
    }

    // "When using this action in the "Brig" or in "Detention", he must discard all but three Skill Cards from his hand."
    // (rule 6.2.3.5)
    @Test
    void theReturnFromDetentionDiscardsDownToThree() {
        seat(1, CAVIL, OCCUPATION_AUTHORITY);
        ops.player(1).infiltrateGalactica(RESISTANCE_HQ);
        player(1).gainSkillCards(new SkillCard(1, REPAIR), new SkillCard(1, REPAIR), new SkillCard(1, REPAIR), new SkillCard(2, REPAIR));
        moveTo(DETENTION, CAVIL);

        assertTrue(run(new ReturnToResurrectionShipEvent(1)).toString().contains("DISCARD_DOWN_TO_3"));
        assertAt(MEDICAL_CENTER, CAVIL);
    }

    // "Stim Junkie" takes her to the "Medical Center", and not out of "Detention" (rule A2.1.1.13).
    @Test
    void stimJunkie() {
        seat(1, LOUANNE_KAT_KATRAINE, RESISTANCE_HQ);

        assertEquals(single(new SendToSickbayEvent(1)), endOfAnIdleTurnIn(RESISTANCE_HQ));
        play(new SendToSickbayEvent(1));
        assertAt(MEDICAL_CENTER, LOUANNE_KAT_KATRAINE);
        assertEquals(NONE, endOfAnIdleTurnIn(MEDICAL_CENTER));
        assertEquals(NONE, endOfAnIdleTurnIn(DETENTION));
    }

    // "All abilities that affect the "Brig" location affect "Detention" while that character is on New Caprica." (rule
    // A2.1.1.17)
    @Test
    void convictedCriminal() {
        seat(1, TOM_ZAREK, DETENTION);
        assertTrue(CharacterBans.canActivate(game, player(1), DETENTION));
        assertFalse(CharacterBans.canActivate(game, player(1), RESISTANCE_HQ));
    }

    @Test
    void friendsInLowPlacesIsForTheBrigOffNewCapricaAndForDetentionOnIt() {
        afterTheReturn();
        seat(1, TOM_ZAREK, COMMAND);
        ops.skillCheck().start(SkillCheckType.BRIG, 3);
        assertTrue(FriendsInLowPlacesEventProcessor.canUse(game, player(1)));

        moveTo(RESISTANCE_HQ, TOM_ZAREK);

        assertFalse(FriendsInLowPlacesEventProcessor.canUse(game, player(1)));

        ops.skillCheck().start(SkillCheckType.DETENTION, 2);
        assertTrue(FriendsInLowPlacesEventProcessor.canUse(game, player(1)));

        moveTo(COMMAND, TOM_ZAREK);
        assertFalse(FriendsInLowPlacesEventProcessor.canUse(game, player(1)));
    }

    // "Spiritual Crisis" forbids a "You Are a Cylon" card's action out of the "Brig".
    @Test
    void spiritualCrisis() {
        seat(1, GAIUS_BALTAR_ALT, RESISTANCE_HQ);
        assertFalse(CharacterBans.canUseCylonCardAction(game, player(1)));

        moveTo(DETENTION, GAIUS_BALTAR_ALT);

        assertTrue(CharacterBans.canUseCylonCardAction(game, player(1)));
    }

    // Two cards in "Detention" (rule 10.3.1) whatever the sheet: "Calculating" is disregarded there, and "Impulsive", so a
    // single card is allowed.
    @Test
    void theCardLimitInDetention() {
        ops.skillCheck().start(SkillCheckType.WATER_SABOTAGED);
        seat(1, SIMON_ONEIL, OCCUPATION_AUTHORITY);
        ops.player(1).infiltrateGalactica(RESISTANCE_HQ);
        assertEquals(3, PlayCardsIntoSkillCheckEventProcessor.maxCards(game, player(1)));
        moveTo(DETENTION, SIMON_ONEIL);
        assertEquals(2, PlayCardsIntoSkillCheckEventProcessor.maxCards(game, player(1)));

        replace(CALLANDRA_CALLY_TYROL, RESISTANCE_HQ);
        assertFalse(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 1));
        moveTo(DETENTION, CALLANDRA_CALLY_TYROL);
        assertTrue(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 1));
        assertFalse(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(1), 3));
    }

    // Before Galactica returns to orbit neither ability activates a location off the New Caprica board (FAQ). "Organized"
    // takes a human's actions, "Resolute" either side's.
    @Test
    void organizedAndResoluteReachNoOtherLocation() {
        afterTheReturn();
        seat(1, LOUIS_HOSHI, RESISTANCE_HQ);
        assertTrue(RemoteActions.locations(game, player(1), false, 0).contains(COMMAND));
        occupy();
        ops.newCaprica().lockCivilianShips();

        assertTrue(OrganizedEventProcessor.canUse(game, player(1)));
        assertEquals(List.of(RESISTANCE_HQ, DETENTION, BREEDERS_CANYON, SHIPYARD), RemoteActions.locations(game, player(1), false, 0));
        assertEquals(List.of(RESISTANCE_HQ, DETENTION, OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD),
                RemoteActions.locations(game, player(1), true, 0));

        moveTo(DETENTION, LOUIS_HOSHI);
        assertFalse(OrganizedEventProcessor.canUse(game, player(1)));
    }

    private Followup endOfAnIdleTurnIn(Location location) {
        moveTo(location, player(1).character());
        ops.noteStartLocation(location);
        return run(new EndOfActionStepEvent());
    }

    // "Clouded": with others at "Resistance HQ", "Breeder's Canyon" and the "Shipyard" while Galactica is away, Leoben
    // Conoy has nowhere to move, so his Movement step doesn't offer the move.
    @Test
    void cloudedLeobenWithNowhereToMove() {
        seat(1, LEOBEN_CONOY, OCCUPATION_AUTHORITY);
        seat(4, KARA_STARBUCK_THRACE, BREEDERS_CANYON);
        moveTo(SHIPYARD, WILLIAM_ADAMA);
        val move = new Followup.Single(new PlayerDecisionEvent<>(1, MoveEvent.class));

        assertFalse(MoveEventProcessor.hasDestination(game, player(1)));
        assertFalse(Actions.offerMovement(game, 1) instanceof Followup.OneOf offer && offer.options().contains(move));

        moveTo(DETENTION, WILLIAM_ADAMA);
        assertTrue(MoveEventProcessor.hasDestination(game, player(1)));
        assertInstanceOf(Followup.OneOf.class, Actions.offerMovement(game, 1));
        assertTrue(((Followup.OneOf) Actions.offerMovement(game, 1)).options().contains(move));
    }

    // With a fourth player at "Occupation Authority" too, "Detention"'s pass leaves him there: there is nowhere to go.
    @Test
    void cloudedLeobenStaysInDetention() {
        newGame(5);
        seat(1, LEOBEN_CONOY, DETENTION);
        seat(2, WILLIAM_ADAMA, SHIPYARD);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        seat(4, KARA_STARBUCK_THRACE, BREEDERS_CANYON);
        seat(5, CHIEF_GALEN_TYROL, DETENTION);
        occupy();
        assertTrue(MoveFromDetentionEventProcessor.hasDestination(game, player(1)));

        moveTo(OCCUPATION_AUTHORITY, CHIEF_GALEN_TYROL);
        assertFalse(MoveFromDetentionEventProcessor.hasDestination(game, player(1)));
        ops.skillCheck().start(SkillCheckType.DETENTION, 1);
        game.activeSkillCheck().result(SkillCheckResult.PASS);
        assertEquals(NONE, new SkillCheckResultFollowups(game).followup());
    }

    private void replace(Character character, Location location) {
        ops.player(1).removeCharacter();
        seat(1, character, location);
    }
}
