package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Hidden;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.LogEntry;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;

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
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, FELIX_GAETA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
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

    // Players 2 and 3 put cards into a check that failed with far more against it than the Destiny cards explain:
    // player 2 two cards, player 3 one, player 4 none.
    @Test
    void strengthAgainstACheckThatNothingExplainsFallsOnThoseWhoPutCardsIn() {
        sabotagedCheck();

        val suspicion = suspicion();

        assertTrue(suspicion.of(2) > suspicion.of(3), suspicion.all().toString());
        assertTrue(suspicion.of(3) > PRIOR, suspicion.all().toString());
        assertEquals(PRIOR, suspicion.of(4), 1e-9);
    }

    // Player 2 put the most into the sabotaged check, player 4 nothing; the seat saw player 3's Cylon card.
    @Test
    void theSeatSuspectsThoseTheEvidenceIsAgainst() {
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

        assertTrue(suspicion.of(2) < PRIOR, suspicion.all().toString());
        assertEquals(PRIOR, suspicion.of(3), 1e-9);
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
        assertTrue(suspicion.of(2) < PRIOR, suspicion.all().toString());
    }

    // The seat's own Engineering card helped the check under "Scientific Research", so it explains none of what went
    // against it.
    @Test
    void theSeatsEngineeringCardUnderScientificResearchExplainsNothingAgainstTheCheck() {
        sabotagedCheckUnderScientificResearch(false);
        val without = suspicion().of(2);
        log.subList(1, log.size()).clear();

        sabotagedCheckUnderScientificResearch(true);

        assertEquals(without, suspicion().of(2), 1e-12);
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
        scope(new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(new SkillCard(1, REPAIR)), false)),
                new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING,
                        List.of(new SkillCard(5, EXPLOIT_A_WEAKNESS), new SkillCard(5, EXPLOIT_A_WEAKNESS),
                                new SkillCard(4, VIOLENT_OUTBURSTS), new SkillCard(1, CONSOLIDATE_POWER)), false)),
                new Shown(new SkillCheckFact.TotalStrengthDetermined(-14)),
                new Shown(new SkillCheckFact.ResultDetermined(FAIL)),
                new Shown(new SkillCheckFact.SkillCheckEnded()));
    }

    // Water Sabotaged under player 4's "Scientific Research", failed with Treachery against it: player 2 put two cards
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
                        List.of(new SkillCard(5, EXPLOIT_A_WEAKNESS), new SkillCard(5, EXPLOIT_A_WEAKNESS),
                                new SkillCard(4, VIOLENT_OUTBURSTS)), false)),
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
        scopes++;
        log.add(new ScopeLog(scopes, 0, SEAT, NoOpEvent.class, null, List.of(facts), false, Instant.EPOCH));
    }

    private Suspicion suspicion() {
        val memory = new BotMemory(SEAT);
        memory.fold(new LiveUpdateProjection(List.copyOf(log)), log.size());
        return Suspicion.of(GameProjection.of(game, Optional.empty(), Viewer.player(SEAT)), memory, SEAT,
                BotPreset.STEADY.tuning());
    }
}
