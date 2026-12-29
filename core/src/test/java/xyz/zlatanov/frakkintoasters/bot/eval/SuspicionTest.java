package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ScoutForFuelEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResolveDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckResultEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ChoiceLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Hidden;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.LogEntry;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;

class SuspicionTest extends TestHarness {

    private static final int SEAT = 1;
    // 4 players: 8 "You Are Not a Cylon" cards, one Cylon card and the Mutineer, the seat's own a human card
    private static final double PRIOR = 1.0 / 9;

    private final List<LogEntry> log = new ArrayList<>();
    private int scopes;

    @BeforeEach
    void setUp() {
        setUpGame(4);
        player(1).character(FELIX_GAETA);
        player(2).character(CHIEF_GALEN_TYROL);
        player(3).character(KARA_STARBUCK_THRACE);
        player(4).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, FELIX_GAETA);
        moveTo(PRESIDENTS_OFFICE, CHIEF_GALEN_TYROL);
        moveTo(ADMIRALS_QUARTERS, KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, LEE_APOLLO_ADAMA);
        for (int player = 1; player <= 4; player++) {
            player(player).loyaltyCards().addOnTop(NOT_CYLON);
        }
        scope(new Shown(new GameFact.TurnStarted(1)));
    }

    @Test
    void theLoyaltyDeckSetsTheOddsBeforeAnything() {
        val suspicion = suspicion();

        for (int player = 2; player <= 4; player++) {
            assertEquals(PRIOR, suspicion.of(player), 1e-9);
        }
    }

    // Three cards against a check of three colors, one of which the Destiny cards explain: player 2 put in two cards,
    // player 3 one, player 4 none.
    @Test
    void cardsAgainstACheckThatNothingExplainsFallOnThoseWhoPutCardsIn() {
        sabotagedCheck();

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(2) > suspicion.evidence(3), suspicion.all().toString());
        assertTrue(suspicion.evidence(3) > 0, suspicion.all().toString());
        assertEquals(0, suspicion.evidence(4), 1e-9);
    }

    // The same check before and after it, and a deed for the fleet, which says no more than before.
    @Test
    void sinceTheSleeperAgentPhaseWhatSpeaksAgainstAPlayerCountsMore() {
        sabotagedCheck();
        val against = suspicion().evidence(2);
        log.clear();
        played(PREVENTIVE_POLICY);
        val deed = suspicion().evidence(2);
        assertTrue(against > 0 && deed < 0, against + " and " + deed);

        log.clear();
        scope(SEAT, 0, SleeperAgentPhaseEvent.class);
        played(PREVENTIVE_POLICY);
        assertEquals(deed, suspicion().evidence(2), 1e-9);
        sabotagedCheck();
        assertEquals(deed + against * Suspicion.Weights.DEFAULT.sleeperPress(), suspicion().evidence(2), 1e-9);
    }

    // Player 2 has everyone draw at the "Captain's Cabin".
    @Test
    void drawingForEveryoneSpeaksForAPlayerAndTreacheryDoesnt() {
        cabin(DeckId.POLITICS);
        assertEquals(-Suspicion.Deeds.DEFAULT.cabin(), suspicion().evidence(2), 1e-9);

        log.clear();
        cabin(DeckId.TREACHERY);
        assertEquals(0, suspicion().evidence(2), 1e-9);
    }

    private void cabin(DeckId deck) {
        scope(2, 0, CaptainsCabinEvent.class, new Hidden(DeckFact.CardsDrawn.class, null, null, deck, null, null, 1),
                new Hidden(PlayerFact.CardsGained.class, 2, null, null, PlayerPile.SKILL, null, 1));
    }

    // Player 2 draws Engineering and player 4 doesn't: the Engineering Cards against the check are player 2's, unless
    // player 4 drew one from outside his skill set.
    @Test
    void onlyWhoCanDrawTheColorIsBlamedForIt() {
        val against = List.of(new SkillCard(1, REPAIR), new SkillCard(2, REPAIR), new SkillCard(1, REPAIR));
        check(2, List.of(new SkillCard(1, CONSOLIDATE_POWER)), against, 1, 0, 1);

        assertTrue(suspicion().evidence(2) > 0, suspicion().all().toString());
        assertEquals(0, suspicion().evidence(4), 1e-9);

        log.subList(1, log.size()).clear();
        scope(new Shown(new DeckFact.CardsDrawn(DeckId.ENGINEERING, List.of(against.getFirst()))),
                new Hidden(PlayerFact.CardsGained.class, 4, null, null, PlayerPile.SKILL, null, 1));
        check(2, List.of(new SkillCard(1, CONSOLIDATE_POWER)), against, 1, 0, 1);

        assertTrue(suspicion().evidence(4) > 0, suspicion().all().toString());
    }

    // Two cards against a check of three colors: one of the two Destiny cards is expected to be against it, and none
    // under "Guts and Initiative".
    @Test
    void theDestinyCardsExplainAsManyCardsAsColorsDontCount() {
        val against = List.of(new SkillCard(1, EVASIVE_MANOEUVRES));
        val matching = List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, EXECUTIVE_ORDER));
        check(2, matching, against, 0, 0, 2);
        assertTrue(suspicion().evidence(4) < 0, suspicion().all().toString());

        log.subList(1, log.size()).clear();
        check(0, matching, against, 0, 0, 2);
        assertTrue(suspicion().evidence(4) > 0, suspicion().all().toString());
    }

    // Everyone saw which two cards "Trust Instincts" added.
    @Test
    void theCardsOfTrustInstinctsBlameNobody() {
        val card = new SkillCard(4, MAXIMUM_FIREPOWER);
        start(2);
        cardsIn(4, 2);
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(new SkillCard(1, EXECUTIVE_ORDER)), false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, List.of(new SkillCard(1, EVASIVE_MANOEUVRES)), false)));
        scope(new Shown(new DeckFact.CardsDrawn(DeckId.DESTINY, List.of(card, card))),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, List.of(card, card), true)));
        end(FAIL);

        assertTrue(suspicion().evidence(4) < 0, suspicion().all().toString());
    }

    // A check with no more against it than its Destiny cards explain speaks for each by his cards, though it failed.
    @Test
    void aCleanCheckClearsByTheCards() {
        check(2, List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, EXECUTIVE_ORDER)),
                List.of(new SkillCard(1, REPAIR)), 2, 1, 0);

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(2) < suspicion.evidence(3), suspicion.all().toString());
        assertTrue(suspicion.evidence(3) < 0, suspicion.all().toString());
        assertEquals(0, suspicion.evidence(4), 1e-9);
    }

    // Under "Investigative Committee" a card counts by its strength: player 2's one strong card for him more than
    // player 3's two weak ones, an Engineering Card twice under "Establish Network", a 0 as 1 under "All Hands on
    // Deck".
    @Test
    void cardsShownClearByTheirStrength() {
        val strong = new SkillCard(5, DECLARE_EMERGENCY);
        val weak = List.of(new SkillCard(1, EXECUTIVE_ORDER), new SkillCard(1, EXECUTIVE_ORDER));
        start(0);
        shown(2, List.of(strong));
        shown(3, weak);
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING,
                List.of(strong, weak.getFirst(), weak.getFirst()), false)));
        end(PASS);

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(2) < suspicion.evidence(3), suspicion.all().toString());
        assertTrue(suspicion.evidence(3) < 0, suspicion.all().toString());
    }

    @Test
    void aZeroUnderAllHandsOnDeckClears() {
        val zero = new SkillCard(0, ALL_HANDS_ON_DECK);
        start(0);
        shown(2, List.of(zero));
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(zero), false)));
        end(PASS);
        assertEquals(0, suspicion().evidence(2), 1e-9);

        log.subList(1, log.size()).clear();
        start(0);
        shown(2, List.of(zero));
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(zero), false)),
                new Shown(new SkillCheckFact.AbilityResolved(ALL_HANDS_ON_DECK)));
        end(PASS);
        assertTrue(suspicion().evidence(2) < 0, suspicion().all().toString());
    }

    // Player 3 sent the seat, a human, to the "Brig" by the "Admiral's Quarters", player 2 by a Quorum Card; a Crisis
    // Card that nobody picked him for says nothing of whose turn it was.
    @Test
    void whoSendsAHumanToTheBrigIsSuspectUnlessACrisisDidIt() {
        scope(new Shown(new PlayerFact.CharacterSelected(SEAT, FELIX_GAETA)));
        scope(3, 0, ResolveCrisisCardEvent.class);
        scope(3, scopes, SendToBrigEvent.class, new Shown(new PlayerFact.CharacterMoved(FELIX_GAETA, BRIG)));
        assertEquals(0, suspicion().evidence(3), 1e-9);

        scope(3, 0, new AdmiralsQuartersEvent(3, SEAT));
        scope(4, scopes, ResolveSkillCheckResultEvent.class);
        scope(4, scopes, SendToBrigEvent.class, new Shown(new PlayerFact.CharacterMoved(FELIX_GAETA, BRIG)));
        scope(2, 0, ArrestOrderEvent.class);
        scope(2, scopes, SendToBrigEvent.class, new Shown(new PlayerFact.CharacterMoved(FELIX_GAETA, BRIG)));

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(3) > 0, suspicion.all().toString());
        assertTrue(suspicion.evidence(2) > 0, suspicion.all().toString());
        assertEquals(0, suspicion.evidence(4), 1e-9);
    }

    // The vote alone counts, whatever its result: against the accuser of a player the seat knows to be human, less
    // against that of one it knows little of, and for that of a Cylon.
    @Test
    void whoAccusesATrustedPlayerIsSuspectEvenWhenTheVoteFails() {
        looked(4, NOT_CYLON);
        scope(3, 0, new AdmiralsQuartersEvent(3, 4));
        val ofAHuman = suspicion().evidence(3);
        assertEquals(1.2, ofAHuman, 0.01);
        assertEquals(0, suspicion().evidence(4), 1e-9);

        log.subList(1, log.size()).clear();
        scope(3, 0, new AdmiralsQuartersEvent(3, 4));
        val ofAnyone = suspicion().evidence(3);
        assertTrue(ofAnyone > 0 && ofAnyone < ofAHuman, "" + ofAnyone);

        log.subList(1, log.size()).clear();
        looked(4, CYLON_REDUCE_MORALE);
        scope(3, 0, new AdmiralsQuartersEvent(3, 4));
        assertEquals(-1.2, suspicion().evidence(3), 0.01);
    }

    // Player 3 had to send somebody: sparing the Cylon the seat saw speaks against him, sending him doesn't, nor does
    // picking one of two the seat knows as little of.
    @Test
    void whoHasToPickSomebodyIsJudgedByWhomHeSpares() {
        for (int player = 1; player <= 4; player++) {
            scope(new Shown(new PlayerFact.CharacterSelected(player, player(player).character())));
        }
        val selected = log.size();
        log.add(new ChoiceLog(0, 3, new Followup.Single(new SendToSickbayEvent(4)), Instant.EPOCH));
        assertEquals(0, suspicion().evidence(3), 1e-9);

        looked(2, CYLON_REDUCE_MORALE);
        assertEquals(1.2, suspicion().evidence(3), 0.01);

        log.subList(selected, log.size()).clear();
        looked(2, CYLON_REDUCE_MORALE);
        scope(3, 0, new ChooseCharacterForBrigEvent(3, 2));
        assertEquals(0, suspicion().evidence(3), 1e-9);
    }

    // The table reads the seat's own accusations too.
    @Test
    void accusingATrustedPlayerExposesTheSeat() {
        val before = suspicion().exposure();

        scope(SEAT, 0, new AdmiralsQuartersEvent(SEAT, 4));

        assertTrue(suspicion().exposure() > before, suspicion().exposure() + " from " + before);
    }

    // What a player does for the fleet speaks for him.
    @Test
    void deedsForTheFleetClear() {
        val deeds = new LinkedHashMap<String, Runnable>();
        deeds.put("Executive Order", () -> played(EXECUTIVE_ORDER));
        deeds.put("Preventive Policy", () -> played(PREVENTIVE_POLICY));
        deeds.put("Major Victory", () -> interrupted(MAJOR_VICTORY, null));
        deeds.put("Change of Plans", () -> interrupted(CHANGE_OF_PLANS, null));
        deeds.put("a raider destroyed", () -> {
            scope(2, 0, AttackCylonShipEvent.class);
            scope(2, scopes, NoOpEvent.class, new Shown(new ShipFact.ShipMoved(1, ShipZone.GALACTICA_SPACE, ShipZone.CYLON_SUPPLY, null)));
        });
        deeds.put("a resource gained", () -> {
            scope(2, 0, ScoutForFuelEvent.class);
            scope(2, scopes, GainResourceEvent.class, new Shown(new BoardFact.ResourceIncreased(Resource.FUEL, 1)));
        });
        deeds.put("a repair", () -> scope(2, 0, RepairEvent.class, new Shown(new BoardFact.LocationRepaired(COMMAND))));
        deeds.put("Strategic Planning on an attack", () -> {
            roll(RollKind.ATTACK_ON_RAIDER);
            interrupted(STRATEGIC_PLANNING, null);
        });
        deeds.put("Calculations against a raider's attack", () -> {
            roll(RollKind.RAIDER_ATTACK);
            interrupted(CALCULATIONS, -1);
        });
        for (val deed : deeds.entrySet()) {
            log.subList(1, log.size()).clear();
            deed.getValue().run();

            assertTrue(suspicion().evidence(2) < 0, deed.getKey());
            assertEquals(0, suspicion().evidence(3), 1e-9, deed.getKey());
            assertEquals(0, suspicion().evidence(4), 1e-9, deed.getKey());
        }
    }

    // The Admiral's destination says nothing of him, however far it is.
    @Test
    void aFarDestinationClearsNobody() {
        scope(2, 0, ChooseDestinationEvent.class);
        scope(4, scopes, ResolveDestinationCardEvent.class,
                new Shown(new GameFact.DestinationReached(DestinationCard.DESOLATE_MOON)));

        assertEquals(3, DestinationCard.DESOLATE_MOON.distance());
        assertEquals(0, suspicion().evidence(2), 1e-9);
    }

    // A raider that leaves in a crisis, a resource a skill check brings: nobody's deed.
    @Test
    void whatNobodyChoseToDoClearsNobody() {
        scope(2, 0, AdmiralsQuartersEvent.class);
        scope(2, scopes, ResolveSkillCheckResultEvent.class);
        scope(2, scopes, GainResourceEvent.class, new Shown(new BoardFact.ResourceIncreased(Resource.FOOD, 1)));
        scope(2, 0, NoOpEvent.class, new Shown(new ShipFact.ShipMoved(1, ShipZone.GALACTICA_SPACE, ShipZone.CYLON_SUPPLY, null)));

        assertEquals(0, suspicion().evidence(2), 1e-9);
    }

    @Test
    void calculationsAgainstTheHumansIsSuspect() {
        roll(RollKind.ATTACK_ON_RAIDER);
        interrupted(CALCULATIONS, -1);

        assertTrue(suspicion().evidence(2) > 0, suspicion().all().toString());
    }

    // However much speaks against a player, only a card seen or a reveal makes the seat certain.
    @Test
    void evidenceAloneIsNeverCertain() {
        for (int check = 0; check < 40; check++) {
            check(0, List.of(), List.of(new SkillCard(5, REPAIR), new SkillCard(5, REPAIR)), 2, 0, 0);
        }

        assertTrue(suspicion().of(2) > 0.9, suspicion().all().toString());
        assertTrue(suspicion().of(2) < Suspicion.CERTAIN, suspicion().all().toString());
    }

    @Test
    void investigativeCommitteeSpeaksForItsPlayerMost() {
        start(2, new GameProjection.ShownCards(2, List.of(new SkillCard(3, INVESTIGATIVE_COMMITTEE))),
                new GameProjection.ShownCards(3, List.of(new SkillCard(1, SUPPORT_THE_PEOPLE))));
        end(FAIL);

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(2) < suspicion.evidence(3), suspicion.all().toString());
        assertTrue(suspicion.evidence(3) < 0, suspicion.all().toString());
    }

    // One Cylon card among 9 cards nobody showed the seat, 3 of them the other players': what speaks for player 2 leaves
    // it to the others, and what speaks against him clears them.
    @Test
    void theCylonCardsAreOnlySoMany() {
        check(0, List.of(), List.of(new SkillCard(5, REPAIR), new SkillCard(5, REPAIR)), 2, 0, 0);
        val blamed = suspicion();
        val odds = Math.exp(blamed.evidence(2));
        assertEquals(0, blamed.evidence(3), 1e-9);
        assertEquals(odds / (odds + 8), blamed.of(2), 1e-9);
        assertEquals(1 / (odds + 8), blamed.of(3), 1e-9);

        log.subList(1, log.size()).clear();
        played(EXECUTIVE_ORDER);
        assertTrue(suspicion().of(3) > PRIOR, suspicion().all().toString());
    }

    // Two Cylon cards among 5: one of players 2 and 3 holds two cards, the other one, and two are left in the deck.
    @Test
    void thePosteriorCountsTheDeals() {
        val even = Suspicion.posterior(new int[]{2, 1}, 2, 2, new double[]{0, 0});
        assertEquals(0.7, even[0], 1e-9);
        assertEquals(0.4, even[1], 1e-9);

        // the deals by who holds a Cylon card: 1 nobody, 5 player 2 alone, 2 player 3 alone, 2 both
        val twice = Suspicion.posterior(new int[]{2, 1}, 2, 2, new double[]{0, Math.log(2)});
        assertEquals(9.0 / 14, twice[0], 1e-9);
        assertEquals(8.0 / 14, twice[1], 1e-9);
    }

    // Player 2 put the most into two sabotaged checks, player 4 nothing; the seat saw player 3's Cylon card.
    @Test
    void theSeatSuspectsThoseTheEvidenceIsAgainst() {
        sabotagedCheck();
        sabotagedCheck();
        scope(new Shown(new PlayerFact.LoyaltyCardSeen(SEAT, 3, CYLON_REDUCE_MORALE)));

        val suspicion = suspicion();

        assertTrue(suspicion.suspects(2), suspicion.all().toString());
        assertTrue(suspicion.suspects(3), suspicion.all().toString());
        assertFalse(suspicion.suspects(4), suspicion.all().toString());
    }

    @Test
    void aCylonCardSeenOrRevealedIsCertain() {
        scope(new Shown(new PlayerFact.LoyaltyCardSeen(SEAT, 2, CYLON_REDUCE_MORALE)));
        player(3).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE).reveal(CYLON_REDUCE_MORALE);

        val suspicion = suspicion();

        assertTrue(suspicion.of(2) > 0.99);
        assertTrue(suspicion.of(3) > 0.99);
    }

    @Test
    void aHumanCardSeenClearsItsHolderUntilHeGetsAnother() {
        scope(new Shown(new PlayerFact.LoyaltyCardSeen(SEAT, 2, NOT_CYLON)));

        assertTrue(suspicion().of(2) < 0.01);
    }

    // As the others read it, the seat that put strength against the check is suspect too; and a look at its Cylon card
    // gives it away.
    @Test
    void theSeatsExposureIsTheSameModelFromWhatEveryoneSees() {
        player(SEAT).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        val before = suspicion().exposure();
        sabotagedCheck(2);

        assertTrue(suspicion().exposure() > before);

        scope(new Shown(new PlayerFact.LoyaltyCardSeen(3, SEAT, CYLON_REDUCE_MORALE)));
        assertTrue(suspicion().exposure() > 0.99);
    }

    // A card played before a check helps the humans, but "Jury Rigged" into the "Admiral's Quarters" may send a human
    // to the "Brig".
    @Test
    void aCardPlayedBeforeACheckSpeaksForItsPlayer() {
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(),
                List.of(new GameProjection.ShownCards(2, List.of(new SkillCard(1, SUPPORT_THE_PEOPLE))))));
        scope(new Shown(new SkillCheckFact.SkillCheckEnded()));
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.ADMIRALS_QUARTERS)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(),
                List.of(new GameProjection.ShownCards(3, List.of(new SkillCard(1, JURY_RIGGED))))));
        scope(new Shown(new SkillCheckFact.SkillCheckEnded()));

        val suspicion = suspicion();

        assertTrue(suspicion.evidence(2) < 0, suspicion.all().toString());
        assertEquals(0, suspicion.evidence(3), 1e-9);
    }

    // Under player 3's "Scientific Research" player 2 put an Engineering card in face up ("Investigative Committee"):
    // it helped the check, which failed all the same.
    @Test
    void anEngineeringCardShownUnderScientificResearchHelpsTheCheck() {
        val repair = new SkillCard(5, REPAIR);
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(
                new GameProjection.ShownCards(3, List.of(new SkillCard(3, SCIENTIFIC_RESEARCH))),
                new GameProjection.ShownCards(4, List.of(new SkillCard(3, INVESTIGATIVE_COMMITTEE))))));
        destinyCards();
        cardsIn(2, 1);
        scope(new Shown(new SkillCheckFact.CardsShown(2, List.of(repair))));
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING,
                        List.of(repair, new SkillCard(2, CONSOLIDATE_POWER)), false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING,
                        List.of(new SkillCard(1, EVASIVE_MANOEUVRES)), false)),
                new Shown(new SkillCheckFact.TotalStrengthDetermined(6)),
                new Shown(new SkillCheckFact.ResultDetermined(FAIL)),
                new Shown(new SkillCheckFact.SkillCheckEnded()));

        val suspicion = suspicion();

        assertFalse(suspicion.suspects(2), suspicion.all().toString());
        assertTrue(suspicion.evidence(2) < 0, suspicion.all().toString());
    }

    // The seat's own Engineering card helped the check under "Scientific Research", so it explains none of what went
    // against it.
    @Test
    void theSeatsEngineeringCardUnderScientificResearchExplainsNothingAgainstTheCheck() {
        sabotagedCheckUnderScientificResearch(false);
        val without = suspicion().evidence(3);
        assertTrue(without > 0);
        log.subList(1, log.size()).clear();

        sabotagedCheckUnderScientificResearch(true);

        assertEquals(without, suspicion().evidence(3), 1e-12);
    }

    private void sabotagedCheck() {
        sabotagedCheck(0);
    }

    private void sabotagedCheck(int seatCards) {
        val type = SkillCheckType.WATER_SABOTAGED;
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(type)));
        scope(new Hidden(DeckFact.CardsDrawn.class, null, null, DeckId.DESTINY, null, null, 2),
                new Hidden(SkillCheckFact.CardsPlaced.class, null, null, null, null, SkillCheckPile.CARDS, 2));
        cardsIn(2, 2);
        cardsIn(3, 1);
        if (seatCards > 0) {
            cardsIn(SEAT, seatCards);
        }
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(new SkillCard(1, CONSOLIDATE_POWER)), false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING,
                        List.of(new SkillCard(5, REPAIR), new SkillCard(5, REPAIR), new SkillCard(4, REPAIR)), false)),
                new Shown(new SkillCheckFact.TotalStrengthDetermined(-13)),
                new Shown(new SkillCheckFact.ResultDetermined(FAIL)),
                new Shown(new SkillCheckFact.SkillCheckEnded()));
    }

    // Water Sabotaged (Politics, Leadership, Tactics) with that many Destiny cards and cards of players 2, 3 and 4.
    private void check(int destiny, List<SkillCard> matching, List<SkillCard> against, int... cards) {
        start(destiny);
        for (int player = 2; player <= 4; player++) {
            if (cards[player - 2] > 0) {
                cardsIn(player, cards[player - 2]);
            }
        }
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, matching, false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, against, false)));
        end(FAIL);
    }

    private void start(int destiny, GameProjection.ShownCards... before) {
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(before)));
        if (destiny > 0) {
            destinyCards();
        }
    }

    private void end(SkillCheckResult result) {
        scope(new Shown(new SkillCheckFact.TotalStrengthDetermined(0)),
                new Shown(new SkillCheckFact.ResultDetermined(result)),
                new Shown(new SkillCheckFact.SkillCheckEnded()));
    }

    private void shown(int player, List<SkillCard> cards) {
        cardsIn(player, cards.size());
        scope(new Shown(new SkillCheckFact.CardsShown(player, cards)));
    }

    private void played(SkillCardType type) {
        scope(new Shown(new GameFact.SkillCardPlayed(2, new SkillCard(1, type))));
    }

    private void interrupted(SkillCardType type, Integer modifier) {
        scope(new Shown(new InterruptFact.InterruptCardResolved(new PlayedInterruptCard(2, new SkillCard(1, type), modifier))));
    }

    private void roll(RollKind kind) {
        scope(new Shown(new GameFact.DieRollStarted(new RollFor(kind, List.of(3), null), 2)));
    }

    // Water Sabotaged under player 4's "Scientific Research", failed with Piloting against it: player 2 put two cards
    // in, player 3 one and, when it does, the seat an Engineering 5.
    private void sabotagedCheckUnderScientificResearch(boolean seatRepair) {
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(),
                List.of(new GameProjection.ShownCards(4, List.of(new SkillCard(3, SCIENTIFIC_RESEARCH))))));
        destinyCards();
        cardsIn(2, 2);
        cardsIn(3, 1);
        val matching = new ArrayList<>(List.of(new SkillCard(1, REPAIR)));
        if (seatRepair) {
            val repair = new SkillCard(5, REPAIR);
            scope(new Shown(new PlayerFact.CardsLost(SEAT, PlayerPile.SKILL, List.of(repair))),
                    new Hidden(SkillCheckFact.CardsPlaced.class, null, null, null, null, SkillCheckPile.CARDS, 1));
            matching.add(repair);
        }
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, matching, false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING,
                        List.of(new SkillCard(5, MAXIMUM_FIREPOWER), new SkillCard(5, MAXIMUM_FIREPOWER),
                                new SkillCard(4, MAXIMUM_FIREPOWER)), false)),
                new Shown(new SkillCheckFact.TotalStrengthDetermined(-13)),
                new Shown(new SkillCheckFact.ResultDetermined(FAIL)),
                new Shown(new SkillCheckFact.SkillCheckEnded()));
    }

    private void destinyCards() {
        scope(new Hidden(DeckFact.CardsDrawn.class, null, null, DeckId.DESTINY, null, null, 2),
                new Hidden(SkillCheckFact.CardsPlaced.class, null, null, null, null, SkillCheckPile.CARDS, 2));
    }

    private void cardsIn(int player, int count) {
        scope(new Hidden(PlayerFact.CardsLost.class, player, null, null, PlayerPile.SKILL, null, count),
                new Hidden(SkillCheckFact.CardsPlaced.class, null, null, null, null, SkillCheckPile.CARDS, count));
    }

    private void scope(FactProjection... facts) {
        scope(SEAT, 0, NoOpEvent.class, facts);
    }

    private void scope(int actor, int parent, Class<? extends Event> event, FactProjection... facts) {
        scopes++;
        log.add(new ScopeLog(scopes, parent, actor, event, null, List.of(facts), false, Instant.EPOCH));
    }

    private void scope(int actor, int parent, Event event, FactProjection... facts) {
        scopes++;
        log.add(new ScopeLog(scopes, parent, actor, event.getClass(), event, List.of(facts), false, Instant.EPOCH));
    }

    private void looked(int player, LoyaltyCard card) {
        scope(new Shown(new PlayerFact.LoyaltyCardSeen(SEAT, player, card)));
    }

    private Suspicion suspicion() {
        val memory = new BotMemory(SEAT);
        memory.fold(new LiveUpdateProjection(List.copyOf(log)), log.size());
        return Suspicion.of(GameProjection.of(game, Optional.empty(), Viewer.player(SEAT)), memory, SEAT,
                BotPreset.STEADY.tuning());
    }
}
