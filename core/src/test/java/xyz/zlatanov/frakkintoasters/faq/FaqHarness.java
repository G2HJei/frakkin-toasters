package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.FillTraumaPoolEvent;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.OpsEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.RunEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.MakeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.operation.TestOps;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.Player;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShip;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * The answers of the BoardGameGeek FAQ (assets/Rules/Battlestar Galactica - BoardGameGeek FAQ.pdf), each played
 * through the engine. A game idles between what a test runs, so the test sets it up and looks at it in between, and the
 * die shows what the test stacked. Player 1 is the current player until a test says otherwise.
 */
abstract class FaqHarness {

    protected GameEngine engine;

    private StackedDice dice;
    private boolean     diceLost;
    private int         factsBefore;

    protected void newGame(int players) {
        newGame(players, KOBOL);
    }

    protected void newGame(int players, ObjectiveCard objective) {
        // as printed: every player may answer in an interrupt window
        newGame(players, objective, GameOptions.builder().waitForInterrupts(true).build());
    }

    protected void newGame(int players, ObjectiveCard objective, GameOptions options) {
        dice = new StackedDice();
        diceLost = false;
        engine = TestEngines.start(players, dice, objective, options,
                new ScriptEvent(single(new PlayerDecisionEvent<>(1, RunEvent.class))));
        setUp(ops -> {
            switch (objective) {
                case EARTH -> ops.setUpEarth();
                case IONIAN_NEBULA -> ops.setUpIonianNebula();
                case NEW_CAPRICA -> ops.setUpNewCaprica();
                default -> {
                }
            }
            ops.galactica().setUp();
            clearSpace(ops);
            ops.startTurn(); // under way, so a new character replaces an executed one
            ops.changeStep(GameStep.ACTION);
        });
    }

    // Player 1's character where the phase starts it, every other one in the "Medical Center"
    protected void newCaprica(Character character) {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        seat(1, character, ARMORY);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, SAUL_TIGH, COMMAND);
        seat(4, CHIEF_GALEN_TYROL, HANGAR_DECK);
        run(new NewCapricaPhaseEvent());
        assertAt(player(1).isHuman() ? RESISTANCE_HQ : OCCUPATION_AUTHORITY, character);
        setUp(ops -> {
            for (int other = 2; other <= 4; other++) {
                ops.player(other).moveTo(MEDICAL_CENTER);
            }
        });
    }

    private void clearSpace(GameOps ops) {
        ids(CylonShip.class).forEach(id -> ops.ship(id).destroy());
        ids(HumanFighter.class).forEach(id -> ops.ship(id).returnToReserves());
        ids(CivilianShip.class).forEach(id ->
                ops.sandbox().relocateCivilianShip(id, ShipZone.GALACTICA_SPACE, ShipZone.CIVILIAN_DECK, null));
    }

    protected void setUp(Consumer<GameOps> change) {
        run(new OpsEvent(change));
    }

    protected void seat(int playerNumber, Character character, Location location) {
        setUp(ops -> {
            val player = ops.player(playerNumber);
            if (player(playerNumber).character() != character) {
                if (player(playerNumber).character() != null) {
                    player.removeCharacter();
                }
                player.selectCharacter(character);
            }
            player.moveTo(location);
        });
    }

    protected void reveal(int playerNumber, LoyaltyCard card) {
        deal(playerNumber, card);
        setUp(ops -> ops.player(playerNumber).revealLoyaltyCard(card));
    }

    protected void deal(int playerNumber, LoyaltyCard... cards) {
        setUp(ops -> {
            TestOps.stackDeck(ops, DeckId.LOYALTY, List.of(cards));
            ops.player(playerNumber).drawLoyaltyCards(cards.length);
        });
    }

    protected void hand(int playerNumber, SkillCard... cards) {
        setUp(ops -> Arrays.stream(cards).forEach(card -> ops.player(playerNumber).receiveSkillCard(card)));
    }

    protected void stack(DeckId deck, Object... topFirst) {
        setUp(ops -> TestOps.stackDeck(ops, deck, List.of(topFirst)));
    }

    // The deck holds exactly these cards, in its two piles.
    protected void piles(DeckId deck, List<?> drawPile, List<?> discardPile) {
        setUp(ops -> TestOps.setPiles(ops, deck, drawPile, discardPile));
    }

    protected void destiny(SkillCard... topFirst) {
        setUp(ops -> TestOps.stackDestinyDeck(ops, List.of(topFirst)));
    }

    protected void mutiny(int playerNumber, MutinyCard... cards) {
        setUp(ops -> Arrays.stream(cards).forEach(card -> ops.player(playerNumber).holdMutinyCard(card)));
    }

    protected void quorum(QuorumCard... cards) {
        setUp(ops -> Arrays.stream(cards).forEach(card -> ops.titles().giveQuorumCardToPresident(card)));
    }

    // The trauma pool holds exactly these tokens.
    protected void pool(int benevolent, int antagonistic, int disaster) {
        val pool = game().trauma().pool();
        run(new FillTraumaPoolEvent(benevolent - pool.get(TraumaToken.BENEVOLENT),
                antagonistic - pool.get(TraumaToken.ANTAGONISTIC), disaster - pool.get(TraumaToken.DISASTER)));
    }

    protected void president(int playerNumber) {
        setUp(ops -> ops.titles().assignPresident(player(playerNumber).character()));
    }

    protected void admiral(int playerNumber) {
        setUp(ops -> ops.titles().assignAdmiral(player(playerNumber).character()));
    }

    protected void cag(int playerNumber) {
        setUp(ops -> ops.titles().assignCag(player(playerNumber).character()));
    }

    // Starts the check at the cards played before it.
    protected void check(SkillCheckType type) {
        run(new OpsEvent(ops -> ops.skillCheck().start(type)), new MakeSkillCheckEvent());
    }

    protected void check(SkillCheckType type, int targetPlayerNumber) {
        run(new OpsEvent(ops -> ops.skillCheck().start(type, targetPlayerNumber)), new MakeSkillCheckEvent());
    }

    protected int viperIn(Location area) {
        val before = fighters();
        setUp(ops -> ops.galactica().launchHumanFighter(ShipType.VIPER, area, null));
        return fighters().stream().filter(id -> !before.contains(id)).findFirst().orElseThrow();
    }

    protected int pilot(int playerNumber, Location area) {
        val viper = viperIn(area);
        setUp(ops -> ops.player(playerNumber).pilot(viper));
        return viper;
    }

    private List<Integer> fighters() {
        return ids(HumanFighter.class);
    }

    protected List<Integer> raiders() {
        return ids(Raider.class);
    }

    protected int basestar() {
        return ids(Basestar.class).getFirst();
    }

    protected <S extends Ship> List<Integer> ids(Class<S> type) {
        return galactica().shipsInSpace(type).stream().map(Ship::id).sorted().toList();
    }

    protected void rolls(Integer... faces) {
        assertFalse(diceLost, "The die is random after a refused event");
        dice.stack(List.of(faces));
    }

    protected int rollsLeft() {
        return dice.left();
    }

    protected static SkillCard card(int value, SkillCardType type) {
        return new SkillCard(value, type);
    }

    protected void run(Event... events) {
        run(events.length == 1 ? single(events[0]) : all(events));
    }

    protected void run(Followup followup) {
        assertTrue(idle(), () -> "It waits for " + pending());
        factsBefore = engine.journal().facts().size();
        submit(1, new RunEvent(1, followup));
    }

    protected boolean idle() {
        return pending() instanceof AwaitingDecision(var decision) && decision.action() == RunEvent.class;
    }

    protected PendingInput pending() {
        return engine.pendingInput().orElseThrow(() -> new AssertionError("The game is over"));
    }

    // An event a choice offers a decision for answers both.
    protected void submit(int playerNumber, Event event) {
        chooseDecision(playerNumber, event);
        engine.submit(playerNumber, event);
        assertRestoresTheSameGame();
    }

    private void chooseDecision(int playerNumber, Event event) {
        if (pending() instanceof AwaitingChoice(var ignored, var options)) {
            options.stream()
                    .filter(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> decision)
                            && decision.action().isInstance(event))
                    .findFirst()
                    .ifPresent(option -> engine.choose(playerNumber, option));
        }
    }

    protected void choose(int playerNumber, Event event) {
        choose(playerNumber, single(event));
    }

    protected void choose(int playerNumber, Followup option) {
        assertTrue(options().contains(option), () -> option + " isn't among " + options());
        engine.choose(playerNumber, option);
        assertRestoresTheSameGame();
    }

    protected void assertRefused(int playerNumber, Event event) {
        chooseDecision(playerNumber, event);
        assertThrows(InvalidActionException.class, () -> engine.submit(playerNumber, event), event::toString);
    }

    // The only option of the event's type.
    protected Followup option(Class<? extends Event> type) {
        val found = options().stream().filter(option -> asksFor(option, type)).toList();
        assertEquals(1, found.size(), () -> type.getSimpleName() + " among " + options());
        return found.getFirst();
    }

    // A rule forbids the event: the engine reports a queued one like this.
    // The rollback rebuilds the game with its own randomness, so a test stacks the die before what it refuses.
    protected void assertInvalid(Event event) {
        assertThrows(FrakCallTheAdmiralException.class, () -> run(event), event::toString);
        diceLost = true;
    }

    protected Set<Followup> options() {
        return assertInstanceOf(AwaitingChoice.class, pending()).options();
    }

    protected int asked() {
        return pending().players().getFirst();
    }

    // Whether the pause asks for an answer of the type, as a decision or as an option of a choice.
    protected boolean asksFor(Class<? extends Event> type) {
        return switch (pending()) {
            case AwaitingDecision(var decision) -> decision.action() == type;
            case AwaitingDecisions(var decisions) -> decisions.stream().anyMatch(decision -> decision.action() == type);
            case AwaitingChoice(var ignored, var options) -> options.stream().anyMatch(option -> asksFor(option, type));
        };
    }

    private static boolean asksFor(Followup option, Class<? extends Event> type) {
        return switch (option) {
            case Followup.Single(PlayerDecisionEvent<?> decision) -> decision.action() == type;
            case Followup.Single(var event) -> type.isInstance(event);
            case Followup.AllOf(var followups) -> followups.stream().anyMatch(followup -> asksFor(followup, type));
            case Followup.OneOf(var followups) -> followups.stream().anyMatch(followup -> asksFor(followup, type));
            case Followup.None ignored -> false;
        };
    }

    protected void assertAsksFor(Class<? extends Event> type) {
        assertTrue(asksFor(type), () -> "It waits for " + pending());
    }

    protected void assertIdle() {
        assertTrue(idle(), () -> "It waits for " + pending());
    }

    // Passes what is optional until the game asks for the type.
    protected void passUntil(Class<? extends Event> type) {
        while (!asksFor(type)) {
            assertFalse(idle(), () -> "It never asked for " + type.getSimpleName());
            pass();
        }
    }

    protected void passAll() {
        while (!idle()) {
            pass();
        }
    }

    protected void pass() {
        switch (pending()) {
            case AwaitingDecision(var decision) -> pass(decision);
            case AwaitingDecisions decisions -> pass(decisions.first().decision());
            case AwaitingChoice(var player, var options) -> choose(player, options.stream()
                    .filter(option -> option.equals(single(new NoOpEvent(player))))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Nothing to pass with among " + options)));
        }
    }

    private void pass(PlayerDecisionEvent<?> decision) {
        val player = decision.playerNumber();
        val action = decision.action();
        final Event pass;
        if (action == PlayInterruptCardEvent.class) {
            pass = PlayInterruptCardEvent.pass(player);
        } else if (action == UseRollAbilityEvent.class) {
            pass = UseRollAbilityEvent.pass(player);
        } else if (action == PlayCardsBeforeSkillCheckEvent.class) {
            pass = new PlayCardsBeforeSkillCheckEvent(player);
        } else if (action == PlayCardsIntoSkillCheckEvent.class) {
            pass = new PlayCardsIntoSkillCheckEvent(player, List.of());
        } else if (action == PickDrawEvent.class && decision.eventConstraints().contains(EventConstraint.MAY_DRAW_2)) {
            pass = new PickDrawEvent(player, Map.of(), null);
        } else {
            throw new AssertionError("Nothing to pass with for " + decision);
        }
        submit(player, pass);
    }

    protected Game game() {
        return (Game) engine.view();
    }

    protected Player player(int playerNumber) {
        return game().player(playerNumber);
    }

    protected GalacticaBoardView galactica() {
        return engine.view().boards().galactica();
    }

    protected void assertAt(Location location, Character character) {
        assertEquals(location, game().locate(character).orElse(null));
    }

    // What the last run recorded.
    protected <F extends Fact> List<F> facts(Class<F> type) {
        return engine.journal().facts().stream().skip(factsBefore).filter(type::isInstance).map(type::cast).toList();
    }

    protected static Followup oneAfterTheOther(Event... events) {
        return all(Stream.of(events).map(Followup::single).toArray(Followup[]::new));
    }

    private void assertRestoresTheSameGame() {
        assertEquals(GameSnapshot.of(game()), GameSnapshot.of((Game) GameEngine.restore(engine.journal()).view()));
    }
}
