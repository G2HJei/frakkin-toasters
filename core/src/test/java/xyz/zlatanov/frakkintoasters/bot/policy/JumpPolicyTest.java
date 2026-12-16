package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceDestinationCardsEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.GasGiantEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ReturnAssaultRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;

class JumpPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ADAMA  = 3;
    private static final int APOLLO = 4;
    private static final BotMove ON_TOP = new BotMove.Choose(0, null);
    private static final BotMove UNDER  = new BotMove.Choose(1, null);

    private final JumpPolicy policy = new JumpPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // Both go 2 distance: "Barren Planet" for 2 fuel, "Binary Star" for 1.
    @Test
    void theAdmiralJumpsAsFarForLessFuel() {
        assertEquals(new BotMove.Choose(1, null), move(choose(ADAMA,
                new ChooseDestinationEvent(ADAMA, BARREN_PLANET, List.of(BINARY_STAR)),
                new ChooseDestinationEvent(ADAMA, BINARY_STAR, List.of(BARREN_PLANET)))));
    }

    // At the jump Apollo stays in his assault raptor rather than land on the "Hangar Deck".
    @Test
    void aPilotStaysInHisAssaultRaptor() {
        val raptor = assaultRaptorAt(GALACTICA_SPACE_2);
        ops.player(APOLLO).pilot(raptor.id());

        assertEquals(new BotMove.Choose(1, null), move(choose(APOLLO, new ReturnAssaultRaptorEvent(APOLLO, raptor.id()),
                new NoOpEvent(APOLLO))));
    }

    @Test
    void anUnmannedAssaultRaptorGoesToTheReserves() {
        val raptor = assaultRaptorAt(GALACTICA_SPACE_2);

        assertEquals(new BotMove.Choose(0, null), move(choose(GAETA, new ReturnAssaultRaptorEvent(GAETA, raptor.id()),
                new NoOpEvent(GAETA))));
    }

    // "Tylium Planet": 2 fuel on 3 or more, a raptor lost otherwise.
    @Test
    void theAdmiralRisksARaptorForTwoFuel() {
        assertEquals(new BotMove.Choose(0, null), move(choose(ADAMA,
                new RiskShipsEvent(ADAMA, RiskShipsEvent.Risk.TYLIUM_PLANET), new NoOpEvent(ADAMA))));
    }

    // "Gas Giant": a fuel is worth a plain viper, not a better fighter.
    @Test
    void theAdmiralGivesUpAPlainViperBeforeAnAssaultRaptor() {
        val assaultRaptor = new GasGiantEvent(ADAMA, reserve(AssaultRaptor.class));
        val viper = new GasGiantEvent(ADAMA, reserve(Viper.class));

        assertEquals(new BotMove.Choose(1, null), move(choose(ADAMA, assaultRaptor, viper)));
    }

    private int reserve(Class<? extends Ship> type) {
        return galacticaBoard.reserves().stream().filter(ship -> ship.getClass() == type).findFirst().orElseThrow().id();
    }

    @Test
    void aHumanScoutsTheDestinationDeck() {
        assertEquals(new BotMove.Choose(1, null), move(choose(GAETA, new LookAtTopCardEvent(GAETA, CRISIS),
                new LookAtTopCardEvent(GAETA, DESTINATION))));
    }

    // Once the fleet has the final jump's distance, the next jump draws no Destination Card.
    @Test
    void afterTheFinalJumpsDistanceAHumanScoutsTheCrisisDeck() {
        Stream.of(ASTEROID_FIELD, CYLON_AMBUSH, BARREN_PLANET).forEach(game::reachDestination);

        assertEquals(new BotMove.Choose(0, null), move(choose(GAETA, new LookAtTopCardEvent(GAETA, CRISIS),
                new LookAtTopCardEvent(GAETA, DESTINATION))));
    }

    @Test
    void aHumanPutsADestinationOfOneDistanceUnder() {
        assertEquals(UNDER, move(place(GAETA, ICY_MOON)));
        assertEquals(UNDER, move(place(GAETA, RAGNAR_ANCHORAGE)));
        assertEquals(ON_TOP, move(place(GAETA, BINARY_STAR)));
        assertEquals(ON_TOP, move(place(GAETA, DESOLATE_MOON)));
    }

    // With 3 left to the final jump only a destination of 3 reaches it.
    @Test
    void withThreeLeftAHumanPutsADestinationOfTwoUnder() {
        Stream.of(ASTEROID_FIELD, BARREN_PLANET).forEach(game::reachDestination);

        assertEquals(UNDER, move(place(GAETA, BINARY_STAR)));
        assertEquals(ON_TOP, move(place(GAETA, DESOLATE_MOON)));
    }

    // Nobody sees the card, so a hidden Cylon puts it back as a revealed one does.
    @Test
    void aCylonKeepsTheShortJumpsAndPutsTheLongOnesUnder() {
        hiddenCylon(GAETA);

        assertEquals(ON_TOP, move(place(GAETA, ICY_MOON)));
        assertEquals(UNDER, move(place(GAETA, DESOLATE_MOON)));
    }

    // Each Crisis Card against the average one: the milder ones stay, the harsher go under.
    @Test
    void aHumanPutsTheHarsherCrisesUnder() {
        val moves = Stream.of(CrisisCard.values()).limit(30)
                .map(card -> move(choose(GAETA, new PlaceCrisisCardsEvent(GAETA, List.of(card), List.of()),
                        new PlaceCrisisCardsEvent(GAETA, List.of(), List.of(card)))))
                .toList();

        assertTrue(moves.contains(ON_TOP) && moves.contains(UNDER), moves.toString());
    }

    // A human keeps on top the distance first ("Legendary Discovery"), then a card with the jump icon ("Water
    // Sabotaged"), and puts a card without either that does the humans no good under ("Cylon Virus").
    @Test
    void aHumanKeepsTheDistanceThenTheJumpIconOnTop() {
        val legendary = CrisisCard.LEGENDARY_DISCOVERY;
        val jump = CrisisCard.WATER_SABOTAGED;
        assertTrue(jump.prepareForJump());
        assertEquals(new BotMove.Choose(1, null), move(choose(GAETA,
                new PlaceCrisisCardsEvent(GAETA, List.of(jump, legendary), List.of()),
                new PlaceCrisisCardsEvent(GAETA, List.of(legendary, jump), List.of()),
                new PlaceCrisisCardsEvent(GAETA, List.of(legendary), List.of(jump)))));

        val virus = CrisisCard.CYLON_VIRUS;
        assertFalse(virus.prepareForJump());
        assertEquals(new BotMove.Choose(0, null), move(choose(GAETA,
                new PlaceCrisisCardsEvent(GAETA, List.of(jump), List.of(virus)),
                new PlaceCrisisCardsEvent(GAETA, List.of(jump, virus), List.of()),
                new PlaceCrisisCardsEvent(GAETA, List.of(virus, jump), List.of()))));
    }

    @Test
    void aHumanPlaysLaunchScoutForTheDistance() {
        val situation = choose(GAETA, new NoOpEvent(GAETA));
        assertTrue(JumpPolicy.scouting(situation, new Outcomes(situation)) > 0.3);
    }

    private Situation place(int seat, DestinationCard card) {
        return choose(seat, new PlaceDestinationCardsEvent(seat, List.of(card), List.of()),
                new PlaceDestinationCardsEvent(seat, List.of(), List.of(card)));
    }
}
