package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Claim;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.Said;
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
import xyz.zlatanov.frakkintoasters.event.action.ResetActingPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ScoutForFuelEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResolveDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ResearchLabEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckResultEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ForceTheirHandEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.RedTapeEvent;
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
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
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
import java.util.stream.Stream;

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
    private final List<Said>     said = new ArrayList<>();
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
            dealt(player);
            scope(new Shown(new PlayerFact.CharacterSelected(player, player(player).character())));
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
        val even = Suspicion.posterior(new int[]{2, 1}, 2, 2, new double[]{0, 0}, set -> 1);
        assertEquals(0.7, even[0], 1e-9);
        assertEquals(0.4, even[1], 1e-9);

        // the deals by who holds a Cylon card: 1 nobody, 5 player 2 alone, 2 player 3 alone, 2 both
        val twice = Suspicion.posterior(new int[]{2, 1}, 2, 2, new double[]{0, Math.log(2)}, set -> 1);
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

    // Player 2 put a card against the check instead of the strong one he promised, player 3 kept his word.
    @Test
    void whoseWordIsBrokenIsSuspectedAndWhoseIsKeptIsNot() {
        val mid = List.of(new SkillCard(4, INVESTIGATIVE_COMMITTEE));
        val against = List.of(new SkillCard(5, REPAIR));
        check(0, mid, against, 1, 1, 0);
        val silent = suspicion();
        assertEquals(silent.evidence(2), silent.evidence(3), 1e-9);

        log.clear();
        setUp();
        start(0);
        says(2, new Pledge(1, 0, 0));
        says(3, new Pledge(0, 1, 0));
        ends(FAIL, mid, against, 1, 1, 0);

        val suspicion = suspicion();
        assertTrue(suspicion.evidence(2) > silent.evidence(2) + 0.5, suspicion.all().toString());
        assertTrue(suspicion.evidence(3) < silent.evidence(3), suspicion.all().toString());
        assertEquals(0, suspicion.evidence(4), 1e-9);
    }

    // The cards lie shuffled: which of the two didn't come nobody can tell.
    @Test
    void aMissingCardIsSharedByWhoPromisedOne() {
        start(0);
        says(2, new Pledge(0, 1, 0));
        says(3, new Pledge(0, 1, 0));
        ends(FAIL, List.of(new SkillCard(4, INVESTIGATIVE_COMMITTEE)), List.of(new SkillCard(5, REPAIR)), 1, 1, 0);

        val suspicion = suspicion();
        assertEquals(suspicion.evidence(2), suspicion.evidence(3), 1e-9);
        assertTrue(suspicion.evidence(2) > 0, suspicion.all().toString());
    }

    // Enough was in: he kept a card the check didn't need.
    @Test
    void aCardKeptBackFromACheckThatPassedIsNotMissing() {
        val matching = List.of(new SkillCard(5, INVESTIGATIVE_COMMITTEE), new SkillCard(5, INVESTIGATIVE_COMMITTEE),
                new SkillCard(5, INVESTIGATIVE_COMMITTEE));
        start(0);
        says(2, new Pledge(2, 0, 1));
        says(3, new Pledge(1, 0, 0));
        ends(PASS, matching, List.of(), 2, 1, 0);
        val passed = suspicion().evidence(2);

        log.clear();
        said.clear();
        setUp();
        start(0);
        says(2, new Pledge(2, 0, 1));
        says(3, new Pledge(1, 0, 0));
        ends(FAIL, matching, List.of(), 2, 1, 0);

        assertTrue(passed < 0, "" + passed);
        assertTrue(suspicion().evidence(2) > passed + 0.5, suspicion().all().toString());
    }

    @Test
    void aSoloWithoutItsCardsSpeaksAgainstWhoSaidItAndNobodyElse() {
        start(0);
        says(2, new Solo(null));
        ends(FAIL, List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, CONSOLIDATE_POWER)), List.of(), 2, 0, 0);

        val suspicion = suspicion();
        assertTrue(suspicion.evidence(2) > 1.5, suspicion.all().toString());
        assertEquals(0, suspicion.evidence(3), 1e-9);
        assertEquals(0, suspicion.evidence(4), 1e-9);
    }

    // Player 3 was the first to play into what player 2 was to pass alone, player 4 then stepped in. Both can hold
    // Piloting cards.
    @Test
    void cardsNobodyAskedForSpeakAgainstTheFirstWhoPutSomeIn() {
        val matching = List.of(new SkillCard(5, INVESTIGATIVE_COMMITTEE), new SkillCard(5, INVESTIGATIVE_COMMITTEE),
                new SkillCard(5, INVESTIGATIVE_COMMITTEE), new SkillCard(4, INVESTIGATIVE_COMMITTEE));
        val against = List.of(new SkillCard(5, MAXIMUM_FIREPOWER), new SkillCard(5, MAXIMUM_FIREPOWER));
        check(0, matching, against, 4, 1, 1);
        val silent = suspicion();
        assertEquals(silent.evidence(3), silent.evidence(4), 1e-9);

        log.clear();
        setUp();
        start(0);
        says(2, new Solo(null));
        ends(FAIL, matching, against, 4, 1, 1);

        val suspicion = suspicion();
        assertTrue(suspicion.evidence(3) > suspicion.evidence(4) + 0.5, suspicion.all().toString());
        assertTrue(suspicion.evidence(2) <= silent.evidence(2), suspicion.all().toString());
    }

    // The same cards as where they were promised: a promise may be broken for a reason, but nothing comes between naming
    // the cards and putting them in.
    @Test
    void whoNamesOtherCardsThanHePutsInIsSuspectedMoreThanWhoBreaksAPromise() {
        val mid = List.of(new SkillCard(4, INVESTIGATIVE_COMMITTEE));
        val against = List.of(new SkillCard(5, REPAIR));
        start(0);
        says(2, new Pledge(1, 0, 0));
        says(3, new Pledge(0, 1, 0));
        ends(FAIL, mid, against, 1, 1, 0);
        val promised = suspicion();

        log.clear();
        said.clear();
        setUp();
        start(0);
        names(2, new Pledge(1, 0, 0));
        names(3, new Pledge(0, 1, 0));
        placed(FAIL, mid, against);

        val named = suspicion();
        assertTrue(named.evidence(2) > promised.evidence(2) + 0.5, named.all().toString());
        assertEquals(promised.evidence(3), named.evidence(3), 1e-9);
    }

    // "Red Tape" throws the strong ones out once they lie open: who named his is no liar for it, and one against the
    // check still speaks against whoever may have put it in.
    @Test
    void whatIsTakenOutOfACheckThatLiesOpenWasInItAllTheSame() {
        val strong = new SkillCard(5, INVESTIGATIVE_COMMITTEE);
        val against = new SkillCard(5, MAXIMUM_FIREPOWER);
        val there = thrownOut(strong, against);
        val gone = thrownOut(strong, against, strong, against);

        assertTrue(there.evidence(4) > there.evidence(2) + 0.5, there.all().toString());
        for (int player = 2; player <= 4; player++) {
            assertEquals(there.evidence(player), gone.evidence(player), 1e-9);
        }
    }

    // players 2 and 3 name their cards, player 4 says nothing of his
    private Suspicion thrownOut(SkillCard strong, SkillCard against, SkillCard... cards) {
        log.clear();
        said.clear();
        setUp();
        start(0);
        names(2, new Pledge(1, 0, 0));
        names(3, new Pledge(0, 1, 0));
        cardsIn(4, 1);
        opened(List.of(strong, new SkillCard(4, INVESTIGATIVE_COMMITTEE)), List.of(against));
        scope(SEAT, 0, RedTapeEvent.class, Stream.of(cards)
                .map(card -> new Shown(new SkillCheckFact.CardRemoved(card, null))).toArray(FactProjection[]::new));
        end(FAIL);
        return suspicion();
    }

    // "Force Their Hand" has the current player add a card to a check that lies open: everyone sees that it is his, and
    // it says nothing of those he had named, face down or shown.
    @Test
    void aCardAddedToAnOpenCheckIsHisAloneAndLeavesHisWordAlone() {
        for (val face : List.of(true, false)) {
            val before = added(face, null);
            val after = added(face, new SkillCard(3, MAXIMUM_FIREPOWER));

            assertEquals(before.evidence(3), after.evidence(3), 1e-9);
            assertEquals(before.evidence(4), after.evidence(4), 1e-9);
            assertEquals(before.evidence(2) + 3 * Suspicion.Weights.DEFAULT.shownAgainst(), after.evidence(2), 1e-9);
        }
    }

    // players 2 and 3 name what they put in, player 4 says nothing of his
    private Suspicion added(boolean shown, SkillCard card) {
        val his = List.of(new SkillCard(4, INVESTIGATIVE_COMMITTEE), new SkillCard(2, CONSOLIDATE_POWER));
        val anothers = List.of(new SkillCard(5, INVESTIGATIVE_COMMITTEE));
        val open = Stream.of(his, anothers).flatMap(List::stream).toList();
        log.clear();
        said.clear();
        setUp();
        start(0);
        if (shown) {
            says(2, Pledge.of(his));
            shown(2, his);
        } else {
            names(2, Pledge.of(his));
        }
        names(3, Pledge.of(anothers));
        cardsIn(4, 1);
        opened(open, List.of(new SkillCard(5, MAXIMUM_FIREPOWER)));
        if (card != null) {
            scope(2, 0, ForceTheirHandEvent.class, new Shown(new PlayerFact.CardsLost(2, PlayerPile.SKILL, List.of(card))),
                    new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, List.of(card), true)));
        }
        end(FAIL);
        return suspicion();
    }

    // "Trust Instincts" adds two cards from the Destiny deck before everyone's eyes.
    @Test
    void aCardOfTheDestinyDeckEveryoneSawStandsForNobodysCard() {
        val mid = new SkillCard(4, INVESTIGATIVE_COMMITTEE);
        start(0);
        names(2, new Pledge(0, 1, 0));
        opened(List.of(), List.of(new SkillCard(5, MAXIMUM_FIREPOWER)));
        scope(SEAT, 0, NoOpEvent.class, new Shown(new DeckFact.CardsDrawn(DeckId.DESTINY, List.of(mid))),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(mid), true)));
        end(FAIL);

        assertEquals(Suspicion.Words.DEFAULT.misnamed(), suspicion().evidence(2), 0.1);
    }

    // It goes in for its ability, whatever its color.
    @Test
    void aCardOfStrengthZeroIsALowOne() {
        val low = suspectedOfAZero(new Pledge(0, 0, 1));
        val mid = suspectedOfAZero(new Pledge(0, 1, 0));

        assertTrue(low < mid - 1, low + " and " + mid);
    }

    private double suspectedOfAZero(Pledge named) {
        log.clear();
        said.clear();
        setUp();
        start(0);
        names(2, named);
        names(3, new Pledge(1, 0, 0));
        placed(PASS, List.of(new SkillCard(5, INVESTIGATIVE_COMMITTEE)), List.of(new SkillCard(0, INSTALL_UPGRADES)));
        return suspicion().evidence(2);
    }

    @Test
    void whoNamesFewerCardsThanHePromisedStillBreaksHisPromise() {
        val low = List.of(new SkillCard(1, CONSOLIDATE_POWER));
        start(0);
        names(2, new Pledge(0, 0, 1));
        placed(FAIL, low, List.of());
        val nothingPromised = suspicion().evidence(2);

        log.clear();
        said.clear();
        setUp();
        start(0);
        says(2, new Pledge(2, 0, 0));
        names(2, new Pledge(0, 0, 1));
        placed(FAIL, low, List.of());

        assertTrue(suspicion().evidence(2) > nothingPromised + 0.5, suspicion().all().toString());
    }

    // The check came to 11 of 13, and failing it cost 2 food.
    @Test
    void sayingThatACheckCannotPassSpeaksAgainstHimWhereItNearlyDid() {
        start(0);
        says(4, new Save(Save.Reason.CANT_PASS));
        cardsIn(2, 3);
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(new SkillCard(5, INVESTIGATIVE_COMMITTEE),
                new SkillCard(3, INVESTIGATIVE_COMMITTEE), new SkillCard(3, INVESTIGATIVE_COMMITTEE)), false)));
        end(FAIL, 11);
        assertTrue(suspicion().evidence(4) > 0.3, suspicion().all().toString());

        log.clear();
        said.clear();
        setUp();
        start(0);
        says(4, new Save(Save.Reason.CANT_PASS));
        end(FAIL, 0);
        assertEquals(0, suspicion().evidence(4), 1e-9);
    }

    // Player 2 asked for an "Executive Order" to use the "Research Lab".
    @Test
    void whoDoesNotDoWhatHeAskedAnOrderForIsSuspected() {
        val promise = new Promise(Promise.Kind.USE_LOCATION, RESEARCH_LAB);
        ordered(promise, new ResearchLabEvent(2, SkillCardColor.ENGINEERING));
        val kept = suspicion().evidence(2);
        ordered(promise, new CommandEvent(2, false));
        val broken = suspicion().evidence(2);

        assertTrue(kept < 0, "" + kept);
        assertTrue(broken > 0.5, "" + broken);
    }

    // There the civilian ships come into space from the Prepared stack.
    @Test
    void whoEscortsACivilianShipAwayFromNewCapricaKeepsHisWord() {
        scope(new Shown(new ShipFact.ShipMoved(1, ShipZone.PREPARED_CIVILIAN_SHIPS, ShipZone.GALACTICA_SPACE, GALACTICA_SPACE_1)));
        says(2, new OrderRequest(new Promise(Promise.Kind.ESCORT)));
        scope(1, 0, new ExecutiveOrderEvent(1, new SkillCard(1, EXECUTIVE_ORDER), 2));
        scope(new Shown(new ShipFact.ShipMoved(1, ShipZone.GALACTICA_SPACE, ShipZone.CIVILIAN_DECK, null)));
        scope(2, 0, new ResetActingPlayerEvent());

        assertTrue(suspicion().evidence(2) < 0, suspicion().all().toString());
    }

    // No Cylon ship was on the board, and who said nothing of what he would do promised nothing.
    @Test
    void anOrderThatCouldNotBeUsedAsAskedSpeaksAgainstNobody() {
        ordered(new Promise(Promise.Kind.ATTACK), new CommandEvent(2, false));
        assertEquals(0, suspicion().evidence(2), 1e-9);

        ordered(null, new CommandEvent(2, false));
        assertEquals(0, suspicion().evidence(2), 1e-9);
    }

    // Player 1 orders player 2, who asked for it. The card's scope opens again once its cost is paid ("Reluctant").
    private void ordered(Promise promise, Event action) {
        log.clear();
        said.clear();
        setUp();
        says(2, new OrderRequest(promise));
        val order = new ExecutiveOrderEvent(1, new SkillCard(1, EXECUTIVE_ORDER), 2);
        scope(1, 0, order);
        scope(1, 0, order);
        scope(2, 0, action);
        scope(2, 0, new ResetActingPlayerEvent());
    }

    // Player 2 looked at a card of player 3's and calls him a Cylon. Before that he had put the most into two sabotaged
    // checks, or nothing was known of him.
    @Test
    void anAccuserDistrustedBeforeIsSuspectedMoreThanTheOneHeAccuses() {
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, true));
        val fresh = suspicion();
        assertTrue(fresh.of(3) > fresh.of(2), fresh.all().toString());
        assertTrue(fresh.suspects(3), fresh.all().toString());

        anew();
        sabotagedCheck();
        sabotagedCheck();
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, true));
        val distrusted = suspicion();
        assertTrue(distrusted.of(2) > distrusted.of(3) + 0.1, distrusted.all().toString());
    }

    // The card he saw is one of two: the other may be the Cylon card.
    @Test
    void whoSawOneOfTwoHumanCardsClearsHimInPart() {
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, false));
        val one = suspicion().of(3);

        anew();
        player(3).loyaltyCards().addOnTop(NOT_CYLON);
        dealt(3);
        val silent = suspicion().of(3);
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, false));
        val ofTwo = suspicion().of(3);

        assertTrue(one < 0.02, "" + one);
        assertTrue(ofTwo < silent - 0.05 && ofTwo > one + 0.05, silent + " " + ofTwo);
    }

    // The phase deals everyone a second card: a human may have become a Cylon since, and a Cylon stays one.
    @Test
    void whatWasSaidBeforeTheSleeperAgentPhaseCountsForTheCardSeen() {
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, false));
        sleeperAgents();
        val cleared = suspicion().of(3);

        anew();
        sleeperAgents();
        val silent = suspicion().of(3);

        anew();
        looks(2, 3);
        says(2, new Claim(KARA_STARBUCK_THRACE, true));
        sleeperAgents();
        val accused = suspicion().of(3);

        assertTrue(cleared < silent - 0.05 && cleared > 0.05, silent + " " + cleared);
        assertTrue(accused > silent + 0.2, silent + " " + accused);
    }

    // A person who saw nothing takes a guess. Said again it is the same guess.
    @Test
    void aClaimWithoutALookSaysLittleAndSaidTwiceNoMore() {
        says(2, new Claim(KARA_STARBUCK_THRACE, true));
        val guess = suspicion().of(3);
        assertTrue(guess > PRIOR + 0.01 && guess < 0.25, "" + guess);

        says(2, new Claim(KARA_STARBUCK_THRACE, true));
        assertEquals(guess, suspicion().of(3), 1e-9);
    }

    private void anew() {
        log.clear();
        said.clear();
        setUp();
    }

    private void looks(int looker, int player) {
        scope(new Hidden(PlayerFact.LoyaltyCardSeen.class, looker, player, null, PlayerPile.LOYALTY, null, 1));
    }

    private void dealt(int player) {
        scope(new Hidden(PlayerFact.CardsGained.class, player, null, null, PlayerPile.LOYALTY, null, 1));
    }

    private void sleeperAgents() {
        scope(SEAT, 0, SleeperAgentPhaseEvent.class);
        for (int player = 1; player <= 4; player++) {
            player(player).loyaltyCards().addOnTop(NOT_CYLON);
            dealt(player);
        }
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
        ends(FAIL, matching, against, cards);
    }

    private void ends(SkillCheckResult result, List<SkillCard> matching, List<SkillCard> against, int... cards) {
        for (int player = 2; player <= 4; player++) {
            if (cards[player - 2] > 0) {
                cardsIn(player, cards[player - 2]);
            }
        }
        placed(result, matching, against);
    }

    private void placed(SkillCheckResult result, List<SkillCard> matching, List<SkillCard> against) {
        opened(matching, against);
        end(result);
    }

    private void opened(List<SkillCard> matching, List<SkillCard> against) {
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, matching, false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, against, false)));
    }

    private void says(int player, Line line) {
        said.add(new Said(log.size(), player, false, LineText.write(line)));
    }

    // the player puts as many cards in as he names
    private void names(int player, Pledge cards) {
        says(player, new Playing(cards));
        cardsIn(player, cards.cards());
    }

    private void start(int destiny, GameProjection.ShownCards... before) {
        scope(new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED)));
        scope(new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(before)));
        if (destiny > 0) {
            destinyCards();
        }
    }

    private void end(SkillCheckResult result) {
        end(result, 0);
    }

    private void end(SkillCheckResult result, int strength) {
        scope(new Shown(new SkillCheckFact.TotalStrengthDetermined(strength)),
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
        scope(player, 0, PlayCardsIntoSkillCheckEvent.class,
                new Hidden(PlayerFact.CardsLost.class, player, null, null, PlayerPile.SKILL, null, count),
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
        memory.fold(new LiveUpdateProjection(List.copyOf(log)), log.size(), said);
        return Suspicion.of(GameProjection.of(game, Optional.empty(), Viewer.player(SEAT)), memory, SEAT,
                BotPreset.STEADY.tuning());
    }
}
