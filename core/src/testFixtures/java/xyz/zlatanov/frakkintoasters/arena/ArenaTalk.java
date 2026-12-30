package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound.Spoke;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The talk at an arena table, held as the backend holds it: before each answer and right before the move itself, through
 * the text of the chat and its reader.
 */
final class ArenaTalk {

    // --talk: every line, or none
    static final String ON  = "on";
    static final String OFF = "off";

    private static final Set<String> KINDS = Arrays.stream(Line.class.getPermittedSubclasses())
            .map(Class::getSimpleName).collect(Collectors.toCollection(TreeSet::new));

    private final ArenaSeat[] seats;
    private final ArenaGame   game;
    private final Set<String> kinds;
    private final TalkRound   round = new TalkRound();

    /**
     * @param seats by number, none at 0
     * @param kinds the lines that are said ({@link #kinds}), any other a bot has is left out
     */
    ArenaTalk(ArenaSeat[] seats, ArenaGame game, Set<String> kinds) {
        this.seats = seats;
        this.game = game;
        this.kinds = kinds;
        Arrays.stream(seats).filter(Objects::nonNull).forEach(seat -> seat.joins(this));
    }

    /**
     * The kinds of lines the argument names: {@code on} for all, {@code off} for none, or some of them for measuring
     * them apart ({@code Solo,Offer}).
     */
    static Set<String> kinds(String talk) {
        if (talk.equals(ON)) {
            return KINDS;
        }
        if (talk.equals(OFF)) {
            return Set.of();
        }
        val named = Arrays.stream(talk.split(",")).map(String::strip).collect(Collectors.toCollection(TreeSet::new));
        if (!KINDS.containsAll(named)) {
            throw new IllegalArgumentException("--talk takes on, off or some of " + KINDS + ": " + talk);
        }
        return named;
    }

    void before(GameEngine engine) {
        for (int seat = 1; seat < seats.length; seat++) {
            seats[seat].nextPause();
        }
        val asked = seats[engine.pendingInput().map(PendingInput::players).orElseThrow().getFirst()];
        val projection = asked.look(engine);
        val cues = Cue.of(projection, asked.memory(engine));
        if (round.due(cues)) {
            val speakers = TalkRound.speakers(projection, IntStream.range(1, seats.length).boxed().toList());
            round.hold(cues, speakers, new Table(engine, projection));
        }
    }

    /**
     * What the seat's bot says of the move it is about to make.
     */
    void moving(GameEngine engine, int seat, BotMove move) {
        new Table(engine, seats[seat].look(engine)).speak(seat, "move", () -> seats[seat].say(engine, move));
    }

    private final class Table implements TalkRound.Table {

        private final GameEngine     engine;
        private final GameProjection projection;

        private Table(GameEngine engine, GameProjection projection) {
            this.engine = engine;
            this.projection = projection;
        }

        @Override
        public Spoke speak(int seat, Cue cue) {
            return speak(seat, cue.kind(), () -> seats[seat].say(engine, cue));
        }

        private Spoke speak(int seat, Object on, Supplier<Optional<Line>> saying) {
            try {
                val line = saying.get().filter(said -> kinds.contains(said.getClass().getSimpleName()));
                line.ifPresent(said -> say(seat, said));
                return line.isPresent() ? Spoke.A_LINE : Spoke.NOTHING;
            } catch (RuntimeException | StackOverflowError thrown) {
                game.fallback(seat, "talk " + on, "THREW", String.valueOf(thrown));
                return Spoke.NOTHING;
            }
        }

        private void say(int seat, Line line) {
            val text = LineText.write(line);
            val inGame = projection.players().stream().map(PlayerProjection::character).filter(Objects::nonNull).toList();
            val heard = LineText.read(text, inGame);
            if (heard.size() != 1 || !heard.getFirst().equals(line)) {
                game.fallback(seat, "talk", "MISREAD", text + " -> " + heard);
            }
            for (int listener = 1; listener < seats.length; listener++) {
                seats[listener].memory(engine).hear(seat, false, text);
            }
            val side = Side.of(seats[seat].look(engine), seat);
            game.said(seat, side, projection.turn().number(), line, text);
            if (line instanceof Line.Claim(var character, var cylon)) {
                projection.players().stream().filter(player -> player.character() == character).map(PlayerProjection::number)
                        .findFirst().ifPresent(named -> game.claimed(side, cylon, Side.of(seats[named].look(engine), named)));
            }
        }
    }
}
