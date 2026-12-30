package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotInput;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.OrderMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound.Spoke;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.OpsEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.RunEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.MakeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.operation.TestOps;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

/**
 * A table of bots at a skill check or an Action step the test deals the hands for, played through the engine: at each pause
 * they talk, then whoever is asked says what he has to of his answer and gives it, each from its projection, its log and
 * the chat.
 */
final class TalkTable {

    private static final long SEED = 1;

    /**
     * What was said, "character: line".
     */
    final List<String> chat = new ArrayList<>();
    final GameEngine   engine;

    private final Bot             bot      = Bot.standard();
    private final List<Character> seats;
    private final BotMemory[]     memories;
    private final TalkRound       round    = new TalkRound();
    // the answers a test gives for a seat instead of its bot
    private final Map<Integer, List<Event>> plays = new HashMap<>();
    // what a test has a person say as the check begins, and as he puts his cards in
    private final Map<Integer, Line>        words = new HashMap<>();
    private final Map<Integer, Pledge>      names = new HashMap<>();
    // whose turn to put cards in a check stops at, null for none
    private       Integer         stop;
    private       BotTuning       tuning   = PolicyHarness.CALM;

    /**
     * @param inOrder the players from the current player's left on, as they put their cards into a check: he is the last.
     *                He is Admiral, and the first President
     */
    TalkTable(Character... inOrder) {
        this(ObjectiveCard.KOBOL, inOrder);
    }

    TalkTable(ObjectiveCard objective, Character... inOrder) {
        val count = inOrder.length;
        // the first seat is the current player's
        seats = new ArrayList<>(List.of(inOrder[count - 1]));
        seats.addAll(Arrays.asList(inOrder).subList(0, count - 1));
        memories = new BotMemory[count + 1];
        for (int seat = 1; seat <= count; seat++) {
            memories[seat] = new BotMemory(seat);
        }
        engine = TestEngines.start(count, SEED, objective, new ScriptEvent(single(new PlayerDecisionEvent<>(1, RunEvent.class))));
        setUp(ops -> {
            ops.galactica().setUp();
            for (int seat = 1; seat <= count; seat++) {
                ops.player(seat).selectCharacter(seats.get(seat - 1));
                ops.player(seat).moveTo(Location.COMMAND);
            }
            ops.titles().assignAdmiral(seats.get(0));
            ops.titles().assignPresident(seats.get(1));
            ops.startTurn();
            ops.changeStep(GameStep.CRISIS);
        });
    }

    TalkTable tuned(BotTuning tuning) {
        this.tuning = tuning;
        return this;
    }

    void setUp(Consumer<GameOps> change) {
        engine.submit(1, new RunEvent(1, single(new OpsEvent(change))));
    }

    TalkTable human(Character... characters) {
        Arrays.stream(characters).forEach(character -> deal(character, LoyaltyCard.NOT_CYLON));
        return this;
    }

    TalkTable cylon(Character character) {
        return deal(character, LoyaltyCard.CYLON_REDUCE_MORALE);
    }

    TalkTable deal(Character character, boolean cylon) {
        return cylon ? cylon(character) : human(character);
    }

    private TalkTable deal(Character character, LoyaltyCard card) {
        setUp(ops -> {
            TestOps.stackDeck(ops, DeckId.LOYALTY, List.of(card));
            ops.player(seat(character)).drawLoyaltyCards(1);
        });
        return this;
    }

    TalkTable hand(Character character, SkillCard... cards) {
        setUp(ops -> Arrays.stream(cards).forEach(card -> ops.player(seat(character)).receiveSkillCard(card)));
        return this;
    }

    /**
     * Has the character draw the cards from their decks, where the others see the colors.
     */
    TalkTable draws(Character character, SkillCard... cards) {
        setUp(ops -> Arrays.stream(cards).forEach(card -> {
            TestOps.stackDeck(ops, DeckId.of(card.type().color()), List.of(card));
            ops.player(seat(character)).drawSkillCards(card.type().color());
        }));
        return this;
    }

    TalkTable at(Character character, Location location) {
        setUp(ops -> ops.player(seat(character)).moveTo(location));
        return this;
    }

    /**
     * The character flies an assault raptor in the area.
     */
    TalkTable flies(Character character, Location area) {
        setUp(ops -> {
            ops.galactica().buildAssaultRaptor();
            ops.player(seat(character)).pilot(ops.galactica().launchHumanFighter(ShipType.ASSAULT_RAPTOR, area, null));
        });
        return this;
    }

    TalkTable civilianShips(Location area, int count) {
        setUp(ops -> IntStream.range(0, count).forEach(ship -> ops.galactica().placeCivilianShip(area)));
        return this;
    }

    TalkTable raiders(Location area, int count) {
        setUp(ops -> IntStream.range(0, count).forEach(ship -> ops.galactica().placeRaider(area)));
        return this;
    }

    TalkTable population(int population) {
        setUp(ops -> ops.galactica().decreasePopulation(engine.view().boards().galactica().population() - population));
        return this;
    }

    TalkTable fuel(int fuel) {
        setUp(ops -> ops.galactica().decreaseResource(Resource.FUEL, engine.view().boards().galactica().fuel() - fuel));
        return this;
    }

    TalkTable morale(int morale) {
        setUp(ops -> ops.galactica().decreaseMorale(engine.view().boards().galactica().morale() - morale));
        return this;
    }

    TalkTable destiny(SkillCard... topFirst) {
        setUp(ops -> TestOps.stackDestinyDeck(ops, List.of(topFirst)));
        return this;
    }

    /**
     * What a person in the character's seat says as the check or the step begins, before any bot.
     */
    TalkTable says(Character character, Line line) {
        words.put(seat(character), line);
        return this;
    }

    /**
     * Answers the seat gives instead of its bot, each to the first decision it fits.
     */
    TalkTable plays(Character character, Event... answers) {
        plays.put(seat(character), new ArrayList<>(List.of(answers)));
        return this;
    }

    /**
     * What a person in the character's seat calls the cards he puts into the check, right before he does.
     */
    TalkTable names(Character character, Pledge cards) {
        names.put(seat(character), cards);
        return this;
    }

    int seat(Character character) {
        return seats.indexOf(character) + 1;
    }

    /**
     * Plays the check to its end.
     */
    TalkTable check(SkillCheckType type) {
        return play(all(new OpsEvent(ops -> ops.skillCheck().start(type)), new MakeSkillCheckEvent()));
    }

    /**
     * Plays the check that frees the current player from the "Brig" to its end.
     *
     * @param decided whether "Political Prowess" has passed it before any cards
     */
    TalkTable brig(boolean decided) {
        return play(all(new OpsEvent(ops -> {
            ops.skillCheck().start(SkillCheckType.BRIG, 1);
            if (decided) {
                ops.skillCheck().determineResult(SkillCheckResult.PASS);
            }
        }), new MakeSkillCheckEvent()));
    }

    /**
     * Plays the check until the character has to put his cards in.
     */
    TalkTable checkUpTo(Character character, SkillCheckType type) {
        stop = seat(character);
        return check(type);
    }

    /**
     * What the character's bot answers to a person's line now, nothing where it says nothing.
     */
    Optional<Line> answersAPerson(Character character) {
        return bot.say(input(seat(character), true), new Cue(Cue.Kind.CHAT, 1));
    }

    /**
     * What the character's bot says of putting these cards in, nothing where it says nothing.
     */
    Optional<Line> saysOf(Character character, SkillCard... cards) {
        val seat = seat(character);
        return bot.say(input(seat, true), new BotMove.Submit(new PlayCardsIntoSkillCheckEvent(seat, List.of(cards))));
    }

    /**
     * Plays the current player's Action step.
     */
    TalkTable action() {
        return play(single(new ActionStepEvent()));
    }

    /**
     * The looker sees a Loyalty Card of the other, and the table talks about it.
     */
    TalkTable looks(Character looker, Character other) {
        setUp(ops -> ops.player(seat(looker)).lookAtLoyaltyCard(seat(other)));
        return chats();
    }

    /**
     * The people say what they have to, and the bots what they make of it.
     */
    TalkTable chats() {
        hear();
        talk();
        return this;
    }

    private TalkTable play(Followup followup) {
        engine.submit(1, new RunEvent(1, followup));
        while (!idle()) {
            talk();
            val seat = engine.pendingInput().orElseThrow().players().getFirst();
            if (Objects.equals(stop, seat) && asks(seat, PlayCardsIntoSkillCheckEvent.class)) {
                return this;
            }
            answer(seat);
        }
        return this;
    }

    private boolean asks(int seat, Class<? extends Event> action) {
        return engine.pendingInput().flatMap(pending -> pending.asks(seat)).orElseThrow()
                instanceof AwaitingDecision(var decision) && decision.action() == action;
    }

    private boolean idle() {
        return engine.pendingInput().orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == RunEvent.class;
    }

    private void talk() {
        val first = projection(1);
        if (first.skillCheck() != null || first.turn().step() == GameStep.ACTION) {
            hear();
        }
        val people = plays.keySet();
        val bots = IntStream.rangeClosed(1, seats.size()).boxed().filter(seat -> !people.contains(seat)).toList();
        round.hold(Cue.of(first, follow(1)), TalkRound.speakers(first, bots), (seat, cue) -> {
            val line = bot.say(input(seat, true), cue);
            line.ifPresent(said -> say(seat, false, said));
            return line.isPresent() ? Spoke.A_LINE : Spoke.NOTHING;
        });
    }

    /**
     * Has the people say what they have to now.
     */
    void hear() {
        words.forEach((seat, line) -> say(seat, true, line));
        words.clear();
    }

    private void say(int seat, boolean person, Line line) {
        val text = LineText.write(line);
        chat.add(LineText.name(seats.get(seat - 1)) + ": " + text);
        for (int listener = 1; listener <= seats.size(); listener++) {
            follow(listener).hear(seat, person, text);
        }
    }

    private void answer(int seat) {
        val asked = engine.pendingInput().flatMap(pending -> pending.asks(seat)).orElseThrow();
        if (asked instanceof AwaitingDecision(var decision)) {
            val planned = plays.getOrDefault(seat, List.of()).stream().filter(decision.action()::isInstance).findFirst();
            if (planned.isPresent()) {
                plays.get(seat).remove(planned.get());
                if (planned.get() instanceof PlayCardsIntoSkillCheckEvent && names.containsKey(seat)) {
                    say(seat, true, new Line.Playing(names.get(seat)));
                }
                engine.submit(seat, planned.get());
                return;
            }
        }
        val move = bot.answer(input(seat, false)).move();
        bot.say(input(seat, true), move).ifPresent(line -> say(seat, false, line));
        switch (move) {
            case BotMove.Submit(var event) -> engine.submit(seat, event);
            case BotMove.Choose(int option, var ignored) ->
                    engine.choose(seat, ((GameProjection.Choose) projection(seat).input()).options().get(option));
            case BotMove.Anytime(var event) -> engine.submit(seat, event);
            case BotMove.Wait() -> throw new AssertionError(seats.get(seat - 1) + " waits at " + engine.pendingInput());
        }
    }

    private BotInput input(int seat, boolean talk) {
        val size = engine.journal().playedSize();
        return new BotInput(projection(seat), follow(seat), tuning,
                talk ? Bot.talkRandom(SEED, seat, size) : Bot.random(SEED, seat, size));
    }

    private GameProjection projection(int seat) {
        return GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), Viewer.player(seat),
                engine::cardsAhead);
    }

    private BotMemory follow(int seat) {
        val entries = engine.journal().entries();
        memories[seat].fold(LiveUpdateProjection.of(entries, memories[seat].sequence(), Viewer.player(seat)), entries.size());
        return memories[seat];
    }

    /**
     * The last "Executive Order" as everyone saw it.
     */
    OrderMemory order() {
        return follow(1).orders().getLast();
    }

    /**
     * The actions the character took, in order.
     */
    List<Class<?>> actions(Character character) {
        val actions = new ArrayList<Class<?>>();
        for (val entry : engine.journal().entries()) {
            if (entry instanceof JournalEntry.ScopeOpened scope && scope.event() instanceof ActionEvent
                    && Objects.equals(scope.actor(), seat(character))) {
                actions.add(scope.event().getClass());
            }
        }
        return actions;
    }

    /**
     * What the table looks like to the character's bot now.
     */
    Situation situation(Character character) {
        return Situation.of(input(seat(character), false));
    }

    /**
     * The last check as everyone saw it.
     */
    CheckMemory seen() {
        return follow(1).checks().getLast();
    }

    int cardsIn(Character character) {
        return seen().cardsIn(seat(character));
    }

    SkillCheckResult result() {
        return seen().result();
    }

    /**
     * How suspect the seat finds the other player.
     */
    double suspicion(Character seat, Character player) {
        val number = seat(seat);
        return Suspicion.of(projection(number), follow(number), number, tuning).of(seat(player));
    }
}
