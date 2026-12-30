package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer;
import xyz.zlatanov.frakkintoasters.bot.BotInput;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns.Input;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.fuzz.Answerer;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.Optional;
import java.util.Random;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * A seat of an arena game, played as the backend plays a bot's seat: from its projection and its log, built at each
 * pause it is asked at. Its side's player answers: the humans' while the seat is human, the Cylons' once it is one.
 */
public final class ArenaSeat implements Answerer {

    // 1 in how many pauses a random Cylon Leader reveals a Motive Card he can
    private static final int RANDOM_ANYTIME_CHANCE = 20;

    private final int         seat;
    private final long        seed;
    private final ArenaGame   game;
    private final ArenaPlayer humans;
    private final ArenaPlayer cylons;
    private final BotTuning   humanTuning;
    private final BotTuning   cylonTuning;
    private final Viewer      viewer;
    private final Random      random;
    private       BotMemory   memory;
    // the look the talk took at this pause, for the answer that follows it
    private       GameProjection looked;
    // null at a silent table
    private       ArenaTalk   talk;

    ArenaSeat(int seat, long seed, ArenaGame game, ArenaPlayer humans, ArenaPlayer cylons) {
        this.seat = seat;
        this.seed = seed;
        this.game = game;
        this.humans = humans;
        this.cylons = cylons;
        this.viewer = Viewer.player(seat);
        val jitter = new Random(seed * 31 + seat);
        this.humanTuning = humans.tuning().jittered(jitter);
        this.cylonTuning = cylons.tuning().jittered(jitter);
        this.random = new Random(seed * 0x2545F4914F6CDD1DL + seat);
        this.memory = new BotMemory(seat);
    }

    /**
     * A bot of the default preset for every seat, in a game nobody reads the arena's statistics of: the fuzzer's.
     */
    public static IntFunction<Answerer> bots(int players, long seed) {
        val game = new ArenaGame(players, seed);
        val player = ArenaPlayer.parse(BotPreset.DEFAULT.name(), null);
        val seats = IntStream.rangeClosed(1, players)
                .mapToObj(seat -> new ArenaSeat(seat, seed, game, player, player))
                .toList();
        return seat -> seats.get(seat - 1);
    }

    @Override
    public Optional<Input> answer(GameEngine engine, int asked) {
        val projection = look(engine);
        val side = Side.of(projection, seat);
        val player = side.cylon() ? cylons : humans;
        if (player.bot() == null) {
            looked = null;
            return Optional.empty();
        }
        val answer = ask(engine, projection, side, player.bot());
        game.revealing(seat, projection, answer);
        if (talk != null) {
            talk.moving(engine, seat, answer.move());
        }
        looked = null;
        return Optional.of(input(engine, projection, answer));
    }

    @Override
    public Optional<Input> anytime(GameEngine engine, int asked) {
        val view = engine.view();
        // a test's own anytime event isn't on the table: only a Motive Card asks a seat between its decisions
        val motiveCards = LegalAnswers.anytime(view, seat).events().stream()
                .filter(RevealMotiveCardEvent.class::isInstance)
                .toList();
        if (view.player(seat).motiveCards().cards().isEmpty() || motiveCards.isEmpty()) {
            return Optional.empty();
        }
        val projection = project(engine);
        val side = Side.of(projection, seat);
        val player = side.cylon() ? cylons : humans;
        if (player.bot() == null) {
            if (random.nextInt(RANDOM_ANYTIME_CHANCE) != 0) {
                return Optional.empty();
            }
            return Optional.of(new Input(seat, motiveCards.getFirst(), null));
        }
        val answer = ask(engine, projection, side, player.bot());
        return answer.move() instanceof BotMove.Anytime(var event)
                ? Optional.of(new Input(seat, event, null))
                : Optional.empty();
    }

    void joins(ArenaTalk talk) {
        this.talk = talk;
    }

    // The talk's look at a new pause: what the seat knew of the last one is old.
    void nextPause() {
        looked = null;
    }

    GameProjection look(GameEngine engine) {
        if (looked == null) {
            looked = project(engine);
        }
        return looked;
    }

    /**
     * The seat's memory up to now: its log and what it heard.
     */
    BotMemory memory(GameEngine engine) {
        follow(engine);
        return memory;
    }

    /**
     * What the seat's bot says on the cue; nothing where the fuzzer plays it.
     */
    Optional<Line> say(GameEngine engine, Cue cue) {
        return says(engine, (bot, input) -> bot.say(input, cue));
    }

    /**
     * What it says of its move, before it makes it.
     */
    Optional<Line> say(GameEngine engine, BotMove move) {
        return says(engine, (bot, input) -> bot.say(input, move));
    }

    private Optional<Line> says(GameEngine engine, BiFunction<Bot, BotInput, Optional<Line>> saying) {
        val projection = look(engine);
        val side = Side.of(projection, seat);
        val player = side.cylon() ? cylons : humans;
        return player.bot() == null ? Optional.empty()
                : saying.apply(player.bot(), new BotInput(projection, memory(engine), side.cylon() ? cylonTuning : humanTuning,
                        Bot.talkRandom(seed, seat, engine.journal().playedSize())));
    }

    private GameProjection project(GameEngine engine) {
        return GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), viewer, engine::cardsAhead);
    }

    private BotAnswer ask(GameEngine engine, GameProjection projection, Side side, Bot bot) {
        val folding = System.nanoTime();
        follow(engine);
        game.foldTime.add(System.nanoTime() - folding);
        val input = new BotInput(projection, memory, side.cylon() ? cylonTuning : humanTuning,
                Bot.random(seed, seat, engine.journal().playedSize()));
        val start = System.nanoTime();
        val answer = bot.answer(input);
        game.answered(seat, kind(projection), side, answer, System.nanoTime() - start);
        game.acted(side, projection, answer);
        game.trace(seat, kind(projection), side, projection, answer);
        game.observe(seat, engine, projection, memory, side, input.tuning());
        return answer;
    }

    // The log since the last time, folded; from its start again after an undo.
    private void follow(GameEngine engine) {
        val entries = engine.journal().entries();
        if (memory.sequence() > entries.size()
                || !memory.fold(LiveUpdateProjection.of(entries, memory.sequence(), viewer), entries.size())) {
            val intent = memory.intent();
            memory = new BotMemory(seat);
            memory.intent(intent);
            memory.fold(LiveUpdateProjection.of(entries, 0, viewer), entries.size());
        }
    }

    // What the bot answered, judged by the processor as the engine will judge it: a bot whose answer is refused gets
    // its first listed answer, as the backend's driver does.
    private Input input(GameEngine engine, GameProjection projection, BotAnswer answer) {
        val kind = kind(projection);
        switch (answer.move()) {
            case BotMove.Submit(var event) -> {
                val decision = engine.pendingInput().flatMap(pending -> pending.asks(seat))
                        .filter(PendingInput.AwaitingDecision.class::isInstance)
                        .map(pending -> ((PendingInput.AwaitingDecision) pending).decision())
                        .orElse(null);
                if (decision != null && AnswerFinder.legal(engine.view(), decision, event, finding -> {
                }).isPresent()) {
                    return new Input(seat, event, null);
                }
                game.fallback(seat, kind, "REFUSED", String.valueOf(event));
            }
            case BotMove.Choose(int option, var ignored) when projection.input() instanceof Choose choose -> {
                return new Input(seat, null, choose.options().get(option));
            }
            case BotMove.Anytime(var event) -> {
                return new Input(seat, event, null);
            }
            default -> game.fallback(seat, kind, "WAITED", String.valueOf(answer.move()));
        }
        return first(projection);
    }

    private Input first(GameProjection projection) {
        return switch (projection.input()) {
            case Decide decide -> new Input(seat, Answers.first(decide.answers()), null);
            case Choose choose -> new Input(seat, null, choose.options().get(Answers.stableOrder(choose.options()).stream()
                    .filter(option -> choose.answers().stream()
                            .noneMatch(answers -> answers.option() == option && answers.answers().isEmpty()))
                    .findFirst()
                    .orElse(0)));
            default -> throw new IllegalStateException("Seat " + seat + " isn't asked: " + projection.input());
        };
    }

    static String kind(GameProjection projection) {
        return switch (projection.input()) {
            case Decide decide -> "D " + decide.action().getSimpleName();
            case Choose choose -> {
                val names = new TreeSet<String>();
                choose.options().forEach(option -> names.add(name(option)));
                yield "C " + String.join("/", names.stream().limit(4).toList()) + (names.size() > 4 ? "/..." : "");
            }
            case null, default -> "anytime";
        };
    }

    private static String name(Followup option) {
        val decision = LegalAnswers.decisionOf(option);
        if (decision != null) {
            return decision.action().getSimpleName();
        }
        return switch (option) {
            case Followup.Single single -> single.event().getClass().getSimpleName();
            case Followup.AllOf allOf when !allOf.followups().isEmpty() -> name(allOf.followups().getFirst());
            default -> option.getClass().getSimpleName();
        };
    }
}
