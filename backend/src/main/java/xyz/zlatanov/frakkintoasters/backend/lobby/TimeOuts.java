package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;

import java.util.UUID;

/**
 * Takes the seats of the live games' players who ran out of time. Until it comes such a player keeps his seat, though
 * the game takes no answer of his, and time added meanwhile saves it.
 */
@Slf4j
@Component
public class TimeOuts {

    private final GameSessions sessions;
    private final Lobby        lobby;
    private final boolean      sweeping;

    public TimeOuts(GameSessions sessions, Lobby lobby, @Value("${frakkin.clock.sweeping:true}") boolean sweeping) {
        this.sessions = sessions;
        this.lobby = lobby;
        this.sweeping = sweeping;
    }

    @Scheduled(fixedDelayString = "${frakkin.clock.sweep:1m}", initialDelayString = "${frakkin.clock.sweep:1m}")
    void scheduledSweep() {
        if (sweeping) {
            sweep();
        }
    }

    public void sweep() {
        sessions.outOfTime().forEach((game, seats) -> seats.forEach(seat -> timeOut(game, seat)));
    }

    // one game's failure leaves the others their sweep
    private void timeOut(UUID gameBundleId, int seat) {
        try {
            lobby.timeOut(gameBundleId, seat);
        } catch (RuntimeException e) {
            log.error("Seat {} of game {} couldn't be vacated out of time", seat, gameBundleId, e);
        }
    }
}
