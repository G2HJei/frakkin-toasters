package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue.Kind;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * When the bots of a game may speak, from each seat's own look.
 */
class CueTest {

    private static final int PLAYERS = 5;

    // That the bots speak must not tell whom the game asks for an interrupt card, or that it asks for one.
    @Test
    void everySeatSeesTheSameCuesAndNoneInAnInterruptWindow() {
        val play = new BotPlay(PLAYERS, 3, Bot.standard());
        val cues = new LinkedHashSet<Cue>();
        var windows = 0;
        while (play.engine.pendingInput().isPresent()) {
            val seen = new HashSet<List<Cue>>();
            for (int seat = 1; seat <= PLAYERS; seat++) {
                seen.add(Cue.of(play.projection(seat), play.follow(seat)));
            }
            assertEquals(1, seen.size(), () -> play.engine.pendingInput() + ": " + seen);
            val now = seen.iterator().next();
            if (play.engine.view().turn().interruptWindow().isPresent()) {
                windows++;
                assertEquals(List.of(), now);
            }
            cues.addAll(now);
            play.apply(play.asked(), play.answer(play.asked()));
        }
        assertTrue(windows > 0);
        val checks = play.engine.journal().facts().stream().filter(SkillCheckFact.SkillCheckStarted.class::isInstance).count();
        for (val kind : List.of(Kind.CHECK, Kind.CARDS)) {
            assertTrue(keys(cues, kind).size() <= checks, () -> kind + " " + keys(cues, kind) + " of " + checks);
        }
        for (val kind : List.of(Kind.CHECK, Kind.CARDS, Kind.ORDER, Kind.ACTION)) {
            val keys = keys(cues, kind);
            assertFalse(keys.isEmpty(), kind.name());
            assertEquals(keys.stream().sorted().toList(), keys, kind.name());
        }
    }

    private static List<Integer> keys(Set<Cue> cues, Kind kind) {
        return cues.stream().filter(cue -> cue.kind() == kind).map(Cue::key).toList();
    }

    // The choices inside an action are no new one, and each action of an "Executive Order" is.
    @Test
    void whoIsAskedForAnActionMayOpenTheTalkOnce() {
        val play = new BotPlay(PLAYERS, 3, Bot.standard());
        val cues = new LinkedHashSet<Cue>();
        assertTrue(play.playUntil(game -> {
            IntStream.rangeClosed(1, PLAYERS).forEach(game::follow);
            Cue.of(game.projection(1), game.memories[1]).stream().filter(cue -> cue.kind() == Kind.ACTION).forEach(cues::add);
            return game.memories[1].orders().stream().anyMatch(BotMemory.OrderMemory::over);
        }, 50_000));
        val order = play.memories[1].orders().getLast();
        val asked = cues.stream().filter(cue -> cue.opener() == order.target()).toList();
        assertEquals(asked.stream().distinct().count(), asked.stream().map(Cue::key).distinct().count());
        assertTrue(cues.stream().anyMatch(cue -> cue.opener() == order.giver()));
        assertFalse(asked.isEmpty());
    }

    @Test
    void aCheckIsTalkedAboutBeforeItsCards() {
        val play = new BotPlay(PLAYERS, 3, Bot.standard());
        assertTrue(play.playUntil(game -> game.projection(game.asked()).input() instanceof Decide decide
                && decide.action() == PlayCardsIntoSkillCheckEvent.class, 50_000));
        val seat = play.asked();
        val memory = play.follow(seat);
        assertEquals(List.of(new Cue(Kind.CHECK, 1), new Cue(Kind.CARDS, 1)), Cue.of(play.projection(seat), memory));
        val solo = LineText.write(new Line.Solo(null));
        memory.hear(seat % PLAYERS + 1, false, solo);
        assertEquals(2, Cue.of(play.projection(seat), memory).size(), "a bot's line is no cue");
        memory.hear(seat % PLAYERS + 1, true, solo);
        assertEquals(new Cue(Kind.CHAT, 1), Cue.of(play.projection(seat), memory).getFirst());
    }
}
