package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue.Kind;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.RollRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound.Spoke;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.GUTS_AND_INITIATIVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class TalkRoundTest {

    private static final Cue CHECK = new Cue(Kind.CHECK, 1);
    private static final Cue CARDS = new Cue(Kind.CARDS, 1);

    /**
     * Seats that say what the test gave them, one line each time they are asked.
     */
    private static final class Table implements TalkRound.Table {

        private final Map<Integer, List<Line>> toSay = new HashMap<>();
        private final List<String>             said  = new ArrayList<>();
        private final List<String>             asked = new ArrayList<>();
        // how many lines come before the game moves on
        private int                            until = Integer.MAX_VALUE;

        private Table seat(int seat, Line... lines) {
            toSay.put(seat, new ArrayList<>(List.of(lines)));
            return this;
        }

        @Override
        public Spoke speak(int seat, Cue cue) {
            if (said.size() == until) {
                return Spoke.TOO_LATE;
            }
            asked.add(cue.kind() + " " + seat);
            val lines = toSay.getOrDefault(seat, List.of());
            if (lines.isEmpty()) {
                return Spoke.NOTHING;
            }
            said.add(seat + ": " + LineText.write(lines.removeFirst()));
            return Spoke.A_LINE;
        }
    }

    @Test
    void eachSeatSpeaksInItsOrderThenOnceMoreToWhatItHeard() {
        val table = new Table()
                .seat(3, new Solo(GUTS_AND_INITIATIVE), new Solo(null), new Solo(null))
                .seat(1, new Offer(GUTS_AND_INITIATIVE));
        new TalkRound().hold(List.of(CHECK), List.of(3, 2, 1), table);
        assertEquals(List.of("3: I can solo pass this if somebody plays Guts and Initiative", "1: I'll play Guts and Initiative",
                "3: I can solo pass this"), table.said);
        assertEquals(List.of("CHECK 3", "CHECK 2", "CHECK 1", "CHECK 3", "CHECK 2", "CHECK 1"), table.asked);
    }

    @Test
    void nobodyIsAskedToReactToHisOwnLineNorToSilence() {
        val alone = new Table().seat(2, new Solo(null), new Solo(null));
        new TalkRound().hold(List.of(CHECK), List.of(3, 2, 1), alone);
        assertEquals(List.of("2: I can solo pass this"), alone.said);
        assertEquals(List.of("CHECK 3", "CHECK 2", "CHECK 1", "CHECK 3"), alone.asked, "seat 3 spoke before the line");
        val silent = new Table();
        new TalkRound().hold(List.of(CHECK), List.of(3, 2, 1), silent);
        assertEquals(List.of("CHECK 3", "CHECK 2", "CHECK 1"), silent.asked);
    }

    @Test
    void aCueIsTalkedAboutOnce() {
        val round = new TalkRound();
        assertTrue(round.due(List.of(CHECK)));
        round.hold(List.of(CHECK), List.of(1), new Table());
        assertFalse(round.due(List.of(CHECK)));
        assertFalse(round.due(List.of()));
        assertTrue(round.due(List.of(CHECK, CARDS)));
        val table = new Table().seat(1, new Pledge(1, 0, 0));
        round.hold(List.of(CHECK, CARDS), List.of(1), table);
        assertEquals(List.of("CARDS 1"), table.asked);
    }

    @Test
    void whereOnePlayerOpensTheTalkTheOthersOnlyAnswerHim() {
        val action = new Cue(Kind.ACTION, 1, 2);
        val table = new Table().seat(2, new RollRequest(), new RollRequest()).seat(1, new Offer(STRATEGIC_PLANNING))
                .seat(3, new Offer(STRATEGIC_PLANNING));
        new TalkRound().hold(List.of(action), List.of(3, 2, 1), table);
        assertEquals(List.of("ACTION 2", "ACTION 3", "ACTION 1"), table.asked);
        assertEquals(3, table.said.size());

        val silent = new Table().seat(1, new Offer(STRATEGIC_PLANNING));
        new TalkRound().hold(List.of(action), List.of(3, 2, 1), silent);
        assertEquals(List.of("ACTION 2"), silent.asked);

        val person = new Table().seat(1, new Offer(STRATEGIC_PLANNING));
        new TalkRound().hold(List.of(action), List.of(3, 1), person);
        assertEquals(List.of(), person.asked, "a person's line is a cue of its own");
    }

    // Whoever spoke before the game moved on hears himself in the next round and has nothing to add.
    @Test
    void theTalkEndsOnceTheGameHasMovedOnAndGoesOnAtTheNextPause() {
        val round = new TalkRound();
        val table = new Table().seat(2, new Solo(null)).seat(1, new Pledge(1, 0, 0));
        table.until = 1;
        round.hold(List.of(CHECK, CARDS), List.of(2, 1), table);
        assertEquals(List.of("2: I can solo pass this"), table.said);

        table.until = Integer.MAX_VALUE;
        round.hold(List.of(CHECK, CARDS), List.of(2, 1), table);
        assertEquals(List.of("2: I can solo pass this", "1: I'll add 1 high"), table.said);
        assertFalse(round.due(List.of(CHECK, CARDS)));
    }
}
