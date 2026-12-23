package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.RunEvent;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AttorneyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedLocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedNextEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ResoluteEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.VisionsEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.CriticalSituationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PreventivePolicyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.DutifulEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEvent;
import xyz.zlatanov.frakkintoasters.event.character.MementoEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.character.NoOneGetsLeftBehindEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReluctantDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PresidentsOfficeEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ResearchLabEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.DetentionEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.OccupationAuthorityCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.LeaveBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.PersonalVicesEvent;
import xyz.zlatanov.frakkintoasters.event.turn.DiscardStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class DaybreakCharactersTest extends FaqHarness {

    private static final SkillCard CARD = card(1, REPAIR);

    // "Any limitation or requirement involved in the use of actions of a particular type also apply to the use of Movement
    // abilities of that same type."
    @Test
    void hoshiPaysForAMovementCardToo() {
        hoshi();
        val critical = card(1, SkillCardType.CRITICAL_SITUATION);
        hand(1, critical);
        assertInvalid(new CriticalSituationEvent(1, critical));

        hand(1, CARD);
        run(new CriticalSituationEvent(1, critical));
        assertEquals(List.of(), player(1).skillCards().cards());
    }

    // "The three locations ... must all be different from each other, but each time he activates "Command,"
    // "Communications," or "Weapons Control," he can use "Dutiful" ... only once per turn."
    @Test
    void dutifulWorksOnceWithinOrganized() {
        hoshi();
        hand(1, CARD, CARD);

        run(new OrganizedEvent(1));
        organized(COMMAND);
        submit(1, new CommandEvent(1, false));
        passUntil(DutifulEvent.class);
        choose(1, new DutifulEvent(1, COMMAND, CARD));
        submit(1, new CommandEvent(1, false));
        passUntil(OrganizedLocationEvent.class);
        assertFalse(options().contains(single(new OrganizedLocationEvent(1, COMMAND, List.of(COMMAND)))));

        organized(PRESIDENTS_OFFICE, COMMAND);
        submit(1, new PresidentsOfficeEvent(1));
        assertAsksFor(OrganizedLocationEvent.class); // chosen after each activation
        organized(RESEARCH_LAB, COMMAND, PRESIDENTS_OFFICE);
        submit(1, new ResearchLabEvent(1, SkillCardColor.ENGINEERING));
        assertIdle();
    }

    // "Hoshi must always choose exactly 3 locations, he cannot choose less."
    @Test
    void organizedTakesExactlyThreeLocations() {
        hoshi();

        run(new OrganizedEvent(1));
        assertFalse(options().contains(single(new NoOpEvent(1))));
        organized(PRESIDENTS_OFFICE);
        submit(1, new PresidentsOfficeEvent(1));
        assertFalse(options().contains(single(new NoOpEvent(1))));
        organized(RESEARCH_LAB, PRESIDENTS_OFFICE);
        submit(1, new ResearchLabEvent(1, SkillCardColor.TACTICS));
        assertFalse(options().contains(single(new NoOpEvent(1))));
    }

    // "He can choose Brig/Detention if not there; if he does, run the check as normal. If the check is passed, Hoshi moves to
    // any location on Galactica (NC for Detention)"
    @Test
    void hoshiPassesTheCheckOfTheBrigFromOutside() {
        hoshi();
        destiny(card(5, SkillCardType.INVESTIGATIVE_COMMITTEE), card(5, SkillCardType.INVESTIGATIVE_COMMITTEE));

        run(new OrganizedEvent(1));
        organized(BRIG);
        submit(1, new BrigEvent(1));
        passUntil(LeaveBrigEvent.class);
        submit(1, new LeaveBrigEvent(1, ARMORY));

        assertAt(ARMORY, LOUIS_HOSHI);
        assertAsksFor(OrganizedLocationEvent.class);
        assertFalse(options().contains(single(new OrganizedLocationEvent(1, BRIG, List.of(BRIG)))));
    }

    // "if the check is failed nothing happens."
    @Test
    void hoshiFailsTheCheckOfTheBrigFromOutside() {
        hoshi();
        destiny(card(1, REPAIR), card(1, REPAIR));

        run(new OrganizedEvent(1));
        organized(BRIG);
        submit(1, new BrigEvent(1));
        passUntil(OrganizedLocationEvent.class);

        assertAt(COMMUNICATIONS, LOUIS_HOSHI);
    }

    @Test
    void hoshiPassesTheCheckOfDetentionFromOutside() {
        newCaprica(LOUIS_HOSHI);
        setUp(ops -> ops.player(1).gainMiracleToken());
        destiny(card(5, SkillCardType.INVESTIGATIVE_COMMITTEE), card(5, SkillCardType.INVESTIGATIVE_COMMITTEE));

        run(new OrganizedEvent(1));
        organized(DETENTION);
        submit(1, new DetentionEvent(1));
        passUntil(MoveFromDetentionEvent.class);
        submit(1, new MoveFromDetentionEvent(1, SHIPYARD));

        assertAt(SHIPYARD, LOUIS_HOSHI);
    }

    // "if he lands in the Brig during the process he can continue using it (and perhaps activate the Brig itself as one of his
    // activations)."
    @Test
    void organizedGoesOnInTheBrig() {
        hoshi();
        destiny(card(5, SkillCardType.INVESTIGATIVE_COMMITTEE), card(5, SkillCardType.INVESTIGATIVE_COMMITTEE));

        run(oneAfterTheOther(new SendToBrigEvent(1), new OrganizedNextEvent(1, List.of(COMMAND))));
        organized(BRIG, COMMAND);
        submit(1, new BrigEvent(1));
        passUntil(LeaveBrigEvent.class);
        submit(1, new LeaveBrigEvent(1, ARMORY));

        assertAt(ARMORY, LOUIS_HOSHI);
        assertAsksFor(OrganizedLocationEvent.class);
    }

    // "When he draws the Mutiny Card required by his "Disreputable" ability, he draws two Mutiny Cards, keeps one, and places
    // the other on the bottom of the deck."
    @Test
    void necessaryStepsAppliesToZareksStartingMutinyCard() {
        newGame(3);
        stack(MUTINY, MutinyCard.ASSUME_COMMAND, MutinyCard.PANIC);

        run(new SelectCharacterEvent(1, TOM_ZAREK_ALT));

        assertEquals(2, options().size());
    }

    @Test
    void theBaseGamesApolloMayStartInAnAssaultRaptor() {
        newGame(3);

        run(new SelectCharacterEvent(1, LEE_APOLLO_ADAMA));
        passUntil(LaunchViperEvent.class);
        submit(1, new LaunchViperEvent(1, ShipType.ASSAULT_RAPTOR, GALACTICA_SPACE_2, LEE_APOLLO_ADAMA, null));

        assertInstanceOf(AssaultRaptor.class, galactica().pilotedFighter(LEE_APOLLO_ADAMA).orElseThrow());
    }

    // "Hot Dog's ability is triggered by population being reduced. A loss of zero does not reduce population."
    @Test
    void mementoFollowsNoLossAPreventativePolicyPrevented() {
        newGame(3);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, BRENDAN_HOTDOG_COSTANZA, ARMORY);
        val policy = card(1, SkillCardType.PREVENTIVE_POLICY);
        hand(1, policy);

        run(new PreventivePolicyEvent(1, policy, Resource.POPULATION));
        run(new LoseResourceEvent(Resource.POPULATION, 1));
        assertIdle();

        run(new LoseResourceEvent(Resource.POPULATION, 1));
        assertAsksFor(MementoEvent.class);
    }

    // "... the restrictions being limited to 'positive abilities', i.e., For Love can be used to counter Tigh's Alcoholic,
    // Roslin's Terminal Illness, and Hoshi's Reluctant."
    @Test
    void forLoveCountersAlcoholic() {
        athenaWith(SAUL_TIGH, COMMAND);
        hand(1, CARD);

        run(new StartTurnEvent());
        passUntil(ForLoveEvent.class);
        assertEquals(2, asked());
        choose(2, option(ForLoveEvent.class));

        assertEquals(List.of(CARD), player(1).skillCards().cards());
    }

    @Test
    void forLoveCountersTerminalIllness() {
        athenaWith(LAURA_ROSLIN, PRESIDENTS_OFFICE);
        hand(1, CARD, CARD);

        run(new PresidentsOfficeEvent(1));
        choose(2, option(ForLoveEvent.class));
        submit(1, new DiscardSkillCardsEvent(1, List.of(CARD)));

        assertEquals(3, player(1).skillCards().size()); // the other card and the 2 drawn
    }

    // A cost he can't pay in full is none "For Love" makes payable: "You can't try to move without a card and hope that Athena
    // will love you."
    @Test
    void terminalIllnessNeedsBothCards() {
        athenaWith(LAURA_ROSLIN, PRESIDENTS_OFFICE);
        hand(1, CARD);

        assertInvalid(new PresidentsOfficeEvent(1));
    }

    @Test
    void forLoveCountersReluctant() {
        athenaWith(LOUIS_HOSHI, COMMUNICATIONS);
        val repair = card(2, REPAIR);
        hand(1, repair, CARD);
        setUp(ops -> {
            ops.player(1).moveTo(ARMORY);
            ops.sandbox().damage(ARMORY);
        });

        run(new RepairEvent(1, repair, List.of()));
        choose(2, option(ForLoveEvent.class));

        assertEquals(List.of(CARD), player(1).skillCards().cards());
        assertFalse(galactica().isDamaged(ARMORY));
    }

    // "Let Louis Hoshi discard": he pays as without her.
    @Test
    void reluctantIsPaidWhenAthenaPasses() {
        athenaWith(LOUIS_HOSHI, ARMORY);
        val repair = card(2, REPAIR);
        hand(1, repair, CARD);
        setUp(ops -> ops.sandbox().damage(ARMORY));

        run(new RepairEvent(1, repair, List.of()));
        choose(2, new ReluctantDiscardEvent(1, repair, true));

        assertEquals(List.of(), player(1).skillCards().cards());
        assertFalse(galactica().isDamaged(ARMORY));
    }

    // "Exceptions: ... This includes discards caused by Kat's "Hot shot" ability, Hoshi's "Dutiful" ability, and Anders's
    // "Star Player" ability."
    @Test
    void forLoveDoesNotReduceDutiful() {
        athenaWith(LOUIS_HOSHI, COMMAND);
        hand(1, CARD);

        run(new CommandEvent(1, false));
        passUntil(DutifulEvent.class);
        choose(1, new DutifulEvent(1, COMMAND, CARD));

        assertAsksFor(CommandEvent.class);
        assertEquals(List.of(), player(1).skillCards().cards());
    }

    @Test
    void forLoveDoesNotReduceHotshot() {
        athenaWith(LOUANNE_KAT_KATRAINE, COMMAND);
        hand(1, CARD);

        run(rollDie(1, RollFor.OTHER, new NoOpEvent(1)));
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.HOTSHOT, CARD, null));

        assertIdle();
        assertEquals(List.of(), player(1).skillCards().cards());
    }

    // "When a player discards down to his/her hand limit."
    @Test
    void forLoveDoesNotReduceTheDiscardToTheHandLimit() {
        athenaWith(SAUL_TIGH, COMMAND);
        hand(1, Collections.nCopies(11, CARD).toArray(SkillCard[]::new));

        run(new DiscardStepEvent());
        submit(1, new DiscardSkillCardsEvent(1, List.of(CARD)));

        assertIdle();
        assertEquals(10, player(1).skillCards().size());
    }

    // "You can't try to move without a card and hope that Athena will love you."
    @Test
    void nobodyMovesToAnotherShipWithoutACard() {
        athenaWith(SAUL_TIGH, COMMAND);

        assertInvalid(new MoveEvent(1, PRESS_ROOM, null));
    }

    // "There is no effect if a Cylon leader would be moved from a Cylon location to a human location by any means other than
    // the Human Fleet action." (Athena using "Resolute" on the "Hangar Deck" while on "Caprica")
    @Test
    void resoluteTakesNoHangarDeckFromCaprica() {
        newGame(4);
        seat(1, SHARON_ATHENA_AGATHON, CAPRICA);
        setUp(ops -> ops.player(1).gainMiracleToken());

        assertInvalid(new ResoluteEvent(1, HANGAR_DECK));
        assertInvalid(new ResoluteEvent(1, BRIG));
    }

    // "The alternate version of Apollo cannot use "Choose a Different Path" after Helo has used "Moral Compass.""
    @Test
    void noDifferentPathAfterMoralCompass() {
        newGame(4);
        seat(1, LEE_ADAMA, ARMORY);
        seat(2, SAUL_TIGH, COMMAND);
        seat(3, KARL_HELO_AGATHON, ARMORY);
        seat(4, LAURA_ROSLIN, PRESS_ROOM);
        president(4);
        setUp(ops -> {
            ops.player(1).gainMiracleToken();
            ops.player(3).gainMiracleToken();
            ops.playCrisisCard(CrisisCard.WATER_SABOTAGED);
        });

        run(new ResolveCrisisCardEvent(CrisisCard.WATER_SABOTAGED));
        assertAsksFor(ChooseADifferentPathEvent.class);
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.WATER_SABOTAGED, TOP));
        choose(3, option(MoralCompassEvent.class));

        while (!idle()) {
            assertFalse(asksFor(ChooseADifferentPathEvent.class));
            pass();
        }
        assertEquals(1, player(1).miracleTokens());
    }

    // "Does D'Anna have to discard down to 3 cards if she uses Visions while in the Brig?" "No."
    @Test
    void visionsInTheBrigDiscardsNothing() {
        newGame(4);
        seat(1, DANNA_BIERS, BRIG);
        seat(2, SAUL_TIGH, COMMAND);
        setUp(ops -> ops.player(1).infiltrateGalactica(BRIG));
        deal(2, LoyaltyCard.NOT_CYLON);
        hand(1, CARD, CARD, CARD, CARD, CARD);

        run(new VisionsEvent(1, 2));
        passAll();

        assertEquals(5, player(1).skillCards().size());
    }

    // "Can Doral use his miracle ability to move to the Resurrection Ship to immediately draw a super crisis?" "No."
    @Test
    void meticulousMovesNotToTheResurrectionShip() {
        newGame(4);
        seat(1, AARON_DORAL, COMMAND);
        setUp(ops -> {
            ops.player(1).infiltrateGalactica(COMMAND);
            ops.player(1).gainMiracleToken();
        });

        run(new MeticulousEvent(1, RESURRECTION_SHIP));

        assertIdle(); // the usual return, without another action
        assertAt(RESURRECTION_SHIP, AARON_DORAL);
        assertEquals(1, player(1).miracleTokens());
    }

    // "Can alternate Baltar reveal outside the Brig?" "No, except ... he is executed." "Any ability or effect listed after the
    // text "If you are not in the brig," is not resolved."
    @Test
    void theAlternateBaltarRevealsOnlyInTheBrig() {
        newGame(4);
        seat(1, GAIUS_BALTAR_ALT, COMMAND);
        deal(1, LoyaltyCard.CYLON_REDUCE_MORALE);
        assertInvalid(new RevealCylonEvent(1, LoyaltyCard.CYLON_REDUCE_MORALE));

        setUp(ops -> ops.player(1).sendTo(BRIG));
        val morale = galactica().morale();
        run(new RevealCylonEvent(1, LoyaltyCard.CYLON_REDUCE_MORALE));
        passAll();

        assertAt(RESURRECTION_SHIP, GAIUS_BALTAR_ALT);
        assertEquals(morale, galactica().morale());
    }

    // "The treachery card is drawn first, so Nupollo can discard it for his Moral Dilemma."
    @Test
    void theTreacheryCardOfPersonalVicesPaysForMoralDilemma() {
        newGame(3);
        seat(1, LEE_ADAMA, COMMAND);
        hand(1, CARD);
        val treachery = card(3, SkillCardType.PERSONAL_VICES);
        stack(TREACHERY, treachery, treachery, treachery);
        stack(MUTINY, MutinyCard.PANIC);

        run(new PersonalVicesEvent());
        submit(1, new DiscardSkillCardsEvent(1, List.of(CARD, treachery)));

        assertEquals(List.of(), player(1).skillCards().cards());
    }

    // "Daybreak Helo can't use his ability because there's no Remove Ships step during the final jump."
    @Test
    void noOneGetsLeftBehindNotOnTheFinalJump() {
        newGame(3);
        seat(1, KARL_HELO_AGATHON_ALT, COMMAND);
        admiral(1);
        setUp(ops -> ops.player(1).gainMiracleToken());
        stack(DESTINATION, DestinationCard.TYLIUM_PLANET, DestinationCard.TYLIUM_PLANET);
        run(new JumpingTheFleetEvent());
        assertAsksFor(NoOneGetsLeftBehindEvent.class);
        passUntil(ChooseDestinationEvent.class);
        choose(1, options().iterator().next());
        passAll();

        setUp(ops -> {
            ops.sandbox().reachDestination(DestinationCard.CYLON_AMBUSH);
            ops.sandbox().reachDestination(DestinationCard.CYLON_RAIDERS);
            ops.sandbox().reachDestination(DestinationCard.LIONS_HEAD_NEBULA);
        });
        engine.submit(1, new RunEvent(1, single(new JumpingTheFleetEvent())));
        assertEquals(Optional.empty(), engine.pendingInput());
    }

    // New Caprica

    // "She can choose either version of board spaces."
    @Test
    void resoluteTakesEitherSideOfALocationOfNewCaprica() {
        newCaprica(SHARON_ATHENA_AGATHON);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new ResoluteEvent(1, OCCUPATION_AUTHORITY));

        val answers = LegalAnswers.of(engine.view(), ((AwaitingDecision) pending()).decision()).events();
        assertTrue(answers.stream().anyMatch(OccupationAuthorityCylonEvent.class::isInstance), answers::toString);
    }

    // "He ends his Infiltration, moves to any New Caprica Location, and then takes another action."
    @Test
    void meticulousOnNewCaprica() {
        newCaprica(AARON_DORAL);
        setUp(ops -> {
            ops.player(1).infiltrateGalactica(MEDICAL_CENTER);
            ops.player(1).gainMiracleToken();
        });

        run(new MeticulousEvent(1, SHIPYARD));

        assertFalse(player(1).isInfiltrating());
        assertAt(SHIPYARD, AARON_DORAL);
        assertEquals(0, player(1).miracleTokens());
        assertFalse(idle());
    }

    // "When he is on New Caprica, he instead moves a character in "Detention" to any New Caprica location and takes all of
    // that player's Skill Cards."
    @Test
    void attorneyOnNewCapricaBeforeGalacticaReturns() {
        newCaprica(ROMO_LAMPKIN);
        setUp(ops -> {
            ops.player(1).gainMiracleToken();
            ops.player(2).moveTo(DETENTION);
        });
        hand(2, CARD, CARD);

        run(new AttorneyEvent(1, 2, SHIPYARD));

        assertAt(SHIPYARD, player(2).character());
        assertEquals(List.of(CARD, CARD), player(1).skillCards().cards());
    }

    // "If Romo is on Galatica, it works as described on the character sheet. If Romo is on New Caprica, the previous answer
    // applies."
    @Test
    void attorneyAfterGalacticaReturned() {
        newCaprica(ROMO_LAMPKIN);
        setUp(ops -> ops.player(1).gainMiracleToken());
        run(new GalacticaReturnsEvent());
        passAll();
        setUp(ops -> {
            ops.player(2).moveTo(DETENTION);
            ops.player(3).moveTo(BRIG);
            ops.player(1).moveTo(COMMAND);
        });
        assertInvalid(new AttorneyEvent(1, 2, SHIPYARD));
        assertInvalid(new AttorneyEvent(1, 3, SHIPYARD));

        setUp(ops -> ops.player(1).moveTo(RESISTANCE_HQ));
        assertInvalid(new AttorneyEvent(1, 3, COMMAND));
        run(new AttorneyEvent(1, 2, SHIPYARD));
        assertAt(SHIPYARD, player(2).character());

        setUp(ops -> {
            ops.player(1).gainMiracleToken();
            ops.player(1).moveTo(COMMAND);
        });
        run(new AttorneyEvent(1, 3, ARMORY));
        assertAt(ARMORY, player(3).character());
    }

    // "Until Galatica is back, you only activate NC locations"
    @Test
    void onlyNewCapricasLocationsAreActivatedWhileGalacticaIsAway() {
        newCaprica(LOUIS_HOSHI);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new OrganizedEvent(1));

        assertFalse(options().isEmpty());
        options().forEach(option -> {
            val location = ((OrganizedLocationEvent) ((Followup.Single) option).event()).location();
            assertEquals(LocationsArea.NEW_CAPRICA, location.area());
        });
    }

    private void hoshi() {
        newGame(4);
        seat(1, LOUIS_HOSHI, COMMUNICATIONS);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, SAUL_TIGH, COMMAND);
        seat(4, CHIEF_GALEN_TYROL, HANGAR_DECK);
        setUp(ops -> ops.player(1).gainMiracleToken());
    }

    private void organized(Location location, Location... used) {
        choose(1, new OrganizedLocationEvent(1, location, List.of(used)));
    }

    // Player 1's character with player 2's Infiltrating Sharon "Athena" Agathon.
    private void athenaWith(Character character, Location location) {
        newGame(4);
        seat(1, character, location);
        seat(2, SHARON_ATHENA_AGATHON, WEAPONS_CONTROL);
        setUp(ops -> ops.player(2).infiltrateGalactica(WEAPONS_CONTROL));
        stack(TREACHERY, card(3, SkillCardType.PERSONAL_VICES), card(3, SkillCardType.PERSONAL_VICES));
    }
}
