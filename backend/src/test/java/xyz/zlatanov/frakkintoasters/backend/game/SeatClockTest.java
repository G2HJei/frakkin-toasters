package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

// Three seats of 30 minutes, held by people but where a test says otherwise. The times are in seconds.
class SeatClockTest {

    private static final Instant      START = Instant.parse("2026-12-22T12:00:00Z");
    private static final Set<Integer> ALL   = Set.of(1, 2, 3);

    private final SeatClock clock = SeatClock.start(3, 30, ALL, START);

    @Test
    void aPublicWaitTakesTimeFromWhoeverIsAskedAlone() {
        val waited = clock.asking(List.of(2), false, START).at(after(90));

        assertEquals(seconds(1800, 1710, 1800), waited.left());
        assertEquals(waited.left(), waited.shown());
    }

    @Test
    void aSecretWaitTakesFromWhatEveryoneShowsAndOnlyFromWhatTheAskedOneHas() {
        val waited = clock.asking(List.of(2), true, START).at(after(90));

        assertEquals(seconds(1800, 1710, 1800), waited.left());
        assertEquals(seconds(1710, 1710, 1710), waited.shown());
    }

    // The wait goes on in secret for who is left, so what everyone shows falls on alike.
    @Test
    void aSetTakesFromEachUntilHisOwnAnswer() {
        val answered = clock.asking(List.of(2, 3), true, START).at(after(10)).asking(List.of(3), true, after(10)).at(after(30));

        assertEquals(seconds(1800, 1790, 1770), answered.left());
        assertEquals(seconds(1770, 1770, 1770), answered.shown());
    }

    @Test
    void aVacantSeatAndABotsPayNothing() {
        val waited = clock.heldBy(Set.of(1, 3)).asking(List.of(2, 3), true, START).at(after(60));

        assertEquals(seconds(1800, 1800, 1740), waited.left());
        assertEquals(seconds(1740, 1800, 1740), waited.shown());
    }

    @Test
    void timeIsPaidOnce() {
        val asking = clock.asking(List.of(1), false, START);

        assertEquals(asking.at(after(75)), asking.at(after(20)).at(after(50)).at(after(75)));
        assertEquals(asking.at(after(75)).left(), asking.at(after(75)).at(after(40)).left(), "a clock set back gives nothing");
    }

    @Test
    void nobodyPaysWhileTheGameAsksNobody() {
        val waited = clock.at(after(3600));

        assertEquals(clock.left(), waited.left());
        assertEquals(clock.shown(), waited.shown());
    }

    // 1800, 1710 and 1799 seconds left: the others see 30, 29 and 30 minutes, and his own stays exact.
    @Test
    void aNewTurnShowsWhatIsLeftRoundedUpToTheMinute() {
        val turn = clock.asking(List.of(2), true, START).at(after(90)).asking(List.of(3), true, after(90)).at(after(91)).newTurn();

        assertEquals(seconds(1800, 1710, 1799), turn.left());
        assertEquals(seconds(1800, 1740, 1800), turn.shown());
        assertEquals(seconds(1800, 1710, 1800), turn.seenBy(Viewer.player(2)));
        assertEquals(seconds(1800, 1740, 1799), turn.seenBy(Viewer.player(3)));
        assertEquals(turn.shown(), turn.seenBy(Viewer.observer()));
    }

    @Test
    void noTimeFallsBelowZeroAndMoreTimeOpensItAgain() {
        val out = clock.asking(List.of(2), true, START).at(after(4000));

        assertEquals(seconds(1800, 0, 1800), out.left());
        assertEquals(seconds(0, 0, 0), out.shown());
        assertEquals(List.of(2), out.outOfTime());
        assertTrue(out.outOfTime(2));
        assertFalse(out.outOfTime(1));

        val more = out.plus(30);

        assertEquals(seconds(3600, 1800, 3600), more.left());
        assertEquals(seconds(1800, 1800, 1800), more.shown());
        assertEquals(List.of(), more.outOfTime());
    }

    @Test
    void onlyAPersonRunsOutOfTime() {
        assertEquals(List.of(), clock.asking(List.of(2), false, START).at(after(1800)).heldBy(Set.of(1, 3)).outOfTime());
    }

    private static Instant after(int seconds) {
        return START.plus(Duration.ofSeconds(seconds));
    }

    private static List<Long> seconds(long... times) {
        return Arrays.stream(times).mapToObj(time -> time * 1000).toList();
    }
}
