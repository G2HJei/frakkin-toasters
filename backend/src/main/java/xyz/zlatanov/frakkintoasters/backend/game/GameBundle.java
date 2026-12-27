package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Only the journal is the game's state; the rest is a summary, written with the entries.
 *
 * @param formatVersion          the journal's, set by the start with its first entries: none in the lobby
 * @param seed                   a restore needs it to go on like the original
 * @param waitingForPlayerNumbers a secret input's too, whose players the lobby names to nobody: it only tells a user
 *                               whether the game waits for him
 * @param startedAt              when it left its lobby, none before
 * @param endedAt                none while it runs
 * @param objective              the host's choice in the lobby, which the game starts with
 * @param options                the host's choices in the lobby too, which the game starts with
 * @param practice               hosted with "Practice vs bots", or a rematch of such a game
 * @param closedSeats            the lobby's seats the host closed, its highest free ones; none count once it started
 * @param pace                   the host's choice in the lobby; a practice game and a sandbox are always {@code PBEM}
 * @param minutesPerPlayer       what each player of a live game has for the whole of it
 * @param timeLeft               what each seat of a live game had left as its clock was stored last, in milliseconds by
 *                               seat ({@link SeatClock}): none before the start, nor in a {@code PBEM} game
 * @param timeShown              what the others were shown of it then
 */
public record GameBundle(UUID id,
                         String name,
                         GameStatus status,
                         int turn,
                         UUID hostUserId,
                         Team winnerTeam,
                         List<Integer> waitingForPlayerNumbers,
                         Instant createdAt,
                         Instant updatedAt,
                         Integer formatVersion,
                         GameMode mode,
                         Long seed,
                         EndReason endReason,
                         UUID rematchId,
                         Integer playerCount,
                         Instant startedAt,
                         Instant endedAt,
                         ObjectiveCard objective,
                         GameOptions options,
                         boolean practice,
                         int closedSeats,
                         Pace pace,
                         int minutesPerPlayer,
                         List<Long> timeLeft,
                         List<Long> timeShown) {

    public enum GameMode {
        STANDARD,
        SANDBOX
    }

    // what the players know as the game type: "play by email", at any pace, or live, against a clock
    public enum Pace {
        PBEM,
        LIVE
    }

    public enum GameStatus {
        LOBBY,
        RUNNING,
        FINISHED
    }

    public enum EndReason {
        WON,
        // kept only for the problem reported from it
        ABANDONED,
        CANCELLED
    }

    public boolean outOfTime(int seat) {
        return timeLeft != null && seat <= timeLeft.size() && timeLeft.get(seat - 1) == 0;
    }

    public boolean abandoned() {
        return endReason == EndReason.ABANDONED;
    }

    // A game that never left its lobby has no journal for this version to misread. One that did without a format was
    // started by a version from before V15, during the rollback of a failed deploy, so nothing says what it wrote.
    public boolean openable() {
        return startedAt == null || Integer.valueOf(JournalCodec.FORMAT_VERSION).equals(formatVersion);
    }
}
