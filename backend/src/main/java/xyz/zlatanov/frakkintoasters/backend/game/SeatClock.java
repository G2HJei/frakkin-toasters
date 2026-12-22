package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.LongUnaryOperator;
import java.util.stream.IntStream;

/**
 * A live game's clock, in milliseconds by seat. Each seat has two numbers: {@code left} is the truth, which only its own
 * player is told, and {@code shown} what everyone else may know. A secret wait takes from everyone's {@code shown}, as
 * the one whose time alone fell would be the one the game asks. The time is the seat's: whoever sits down goes on with
 * what is left of it.
 *
 * @param people the seats a person holds, which alone pay: a vacant seat and a bot's lose nothing
 * @param asked  the seats the game waits for
 * @param secret whether it asks them in secret
 * @param since  up to when the wait is paid
 */
public record SeatClock(List<Long> left, List<Long> shown, Set<Integer> people, Set<Integer> asked, boolean secret,
                        Instant since) {

    private static final long MINUTE = Duration.ofMinutes(1).toMillis();

    public SeatClock {
        left = List.copyOf(left);
        shown = List.copyOf(shown);
        people = Set.copyOf(people);
        asked = Set.copyOf(asked);
    }

    static SeatClock start(int seats, int minutesPerPlayer, Set<Integer> people, Instant at) {
        val each = Collections.nCopies(seats, minutesPerPlayer * MINUTE);
        return new SeatClock(each, each, people, Set.of(), false, at);
    }

    SeatClock at(Instant now) {
        val waited = Math.max(0, Duration.between(since, now).toMillis());
        LongUnaryOperator pay = time -> Math.max(0, time - waited);
        return new SeatClock(
                change(left, seat -> asked.contains(seat) && people.contains(seat), pay),
                change(shown, seat -> people.contains(seat) && (secret || asked.contains(seat)), pay),
                people, asked, secret, since.plusMillis(waited));
    }

    SeatClock asking(Collection<Integer> seats, boolean inSecret, Instant from) {
        return new SeatClock(left, shown, people, Set.copyOf(seats), inSecret, from);
    }

    SeatClock heldBy(Set<Integer> newPeople) {
        return new SeatClock(left, shown, newPeople, asked, secret, since);
    }

    SeatClock plus(int minutes) {
        LongUnaryOperator add = time -> time + minutes * MINUTE;
        return new SeatClock(change(left, seat -> true, add), change(shown, seat -> true, add), people, asked, secret, since);
    }

    // Rounded up, or the only one whose time fell in a turn with one secret wait would be the one it asked.
    SeatClock newTurn() {
        return new SeatClock(left, change(left, seat -> true, time -> (time + MINUTE - 1) / MINUTE * MINUTE), people, asked,
                secret, since);
    }

    boolean outOfTime(int seat) {
        return people.contains(seat) && left.get(seat - 1) == 0;
    }

    List<Integer> outOfTime() {
        return people.stream().filter(this::outOfTime).sorted().toList();
    }

    public List<Long> seenBy(Viewer viewer) {
        return IntStream.rangeClosed(1, left.size())
                .mapToObj(seat -> viewer.is(seat) ? left.get(seat - 1) : shown.get(seat - 1))
                .toList();
    }

    private static List<Long> change(List<Long> times, IntPredicate seats, LongUnaryOperator change) {
        return IntStream.rangeClosed(1, times.size())
                .mapToObj(seat -> seats.test(seat) ? change.applyAsLong(times.get(seat - 1)) : times.get(seat - 1))
                .toList();
    }
}
