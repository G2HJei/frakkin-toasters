package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.state.Team;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Only the journal is the game's state; the rest is a summary, written with the entries.
 *
 * @param seed                   a restore needs it to go on like the original
 * @param waitingForPlayerNumbers a secret input's too: the lobby only tells a user whether a game waits for him
 * @param startedAt              when it left its lobby, none before
 * @param endedAt                none while it runs, also after an undo took back its ending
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
                         int formatVersion,
                         GameMode mode,
                         Long seed,
                         EndReason endReason,
                         UUID rematchId,
                         Integer playerCount,
                         Instant startedAt,
                         Instant endedAt) {

    public enum GameMode {
        STANDARD,
        SANDBOX
    }

    public enum GameStatus {
        LOBBY,
        RUNNING,
        FINISHED
    }

    public enum EndReason {
        WON,
        ABANDONED,
        CANCELLED
    }

    public boolean abandoned() {
        return endReason == EndReason.ABANDONED;
    }
}
