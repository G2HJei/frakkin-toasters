package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.InterimProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ProjectionSink {

    /**
     * Called under the game's lock, after the command's entries were stored, so the connections get the commands in the
     * order they ran. The sink only queues what it gets, it must not send under the lock.
     */
    void publish(UUID gameBundleId, Publication publication);

    default void disconnect(UUID gameBundleId, UUID userId, Disconnect why) {
    }

    default void disconnectEveryone(UUID gameBundleId, Disconnect why) {
    }

    /**
     * The user's auto-pass toggles in the game, to his connections at its table: after a change or a pass that used one
     * up. Under the game's lock too, so they arrive in the order they changed.
     */
    default void passModes(UUID gameBundleId, UUID userId, PassModes modes) {
    }

    /**
     * A live game's clock, to everyone at its table, each as his viewer may know it ({@link SeatClock#seenBy}): with a
     * new turn and with added time, never at another moment, which would tell of a secret wait. Under the game's lock
     * too.
     */
    default void clock(UUID gameBundleId, SeatClock clock) {
    }

    default Set<UUID> connected(UUID gameBundleId) {
        return Set.of();
    }

    /**
     * @return the users connected to any game
     */
    default Set<UUID> connected() {
        return Set.of();
    }

    interface Publication {

        Optional<Frames> forViewer(Viewer viewer);

        default boolean replacesLog() {
            return false;
        }
    }

    /**
     * @param interim the games inside the update, none with a whole log
     */
    record Frames(LiveUpdateProjection update, List<InterimProjection> interim, LiveUpdateProjection log, GameMessage game,
                  GameReport report) {

        static Frames ofUpdate(LiveUpdateProjection update, List<InterimProjection> interim, GameMessage game,
                               GameReport report) {
            return new Frames(update, interim, null, game, report);
        }

        static Frames ofLog(LiveUpdateProjection log, GameMessage game, GameReport report) {
            return new Frames(null, List.of(), log, game, report);
        }
    }

    record GameMessage(String token, GameProjection game) {
    }

    ProjectionSink NONE = (gameBundleId, publication) -> {
    };
}
