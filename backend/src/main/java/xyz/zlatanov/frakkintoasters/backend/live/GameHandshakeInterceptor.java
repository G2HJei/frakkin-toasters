package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;
import xyz.zlatanov.frakkintoasters.backend.game.Disconnect;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameMode;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Any logged-in user connects, so his page hears over the socket why it can't show the game: a failed handshake tells
 * the browser nothing. Whom the connection lets in, and as what, is its {@link Admission}.
 */
@Component
@RequiredArgsConstructor
public class GameHandshakeInterceptor implements HandshakeInterceptor {

    static final String GAME      = "gameBundleId";
    static final String USER      = "userId";
    static final String ADMISSION = "admission";
    static final String BUILD     = "build";

    private final Participants participants;
    private final GameBundles  bundles;
    private final Seats        seats;

    sealed interface Admission {
    }

    /**
     * @param viewer what the connection sees of the game; none while it gets only the room: for a user who isn't in a
     *               running game, who may join it
     */
    record Admitted(Viewer viewer) implements Admission {
    }

    // a game in its lobby, for anyone: the connection gets the room and the game's chat, and no viewer
    record InLobby() implements Admission {
    }

    // told why, and closed
    record Refused(String reason) implements Admission {
    }

    // out of the game: the close says why
    record Shut(Disconnect why) implements Admission {
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                                   Map<String, Object> attributes) {
        if (!(request.getPrincipal() instanceof AppUserAuthentication authentication)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        val path = request.getURI().getPath();
        final UUID gameBundleId;
        try {
            gameBundleId = UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
        } catch (IllegalArgumentException e) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }
        val userId = authentication.getPrincipal().id();
        attributes.put(GAME, gameBundleId);
        attributes.put(USER, userId);
        attributes.put(ADMISSION, admission(bundles.find(gameBundleId), userId));
        // the frontend's build the page runs (FrontendBuild), which a page from before the stamp doesn't name
        val build = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst(BUILD);
        if (build != null) {
            attributes.put(BUILD, build);
        }
        return true;
    }

    private Admission admission(Optional<GameBundle> found, UUID userId) {
        if (found.isEmpty()) {
            return new Refused("No such game");
        }
        val bundle = found.get();
        if (bundle.endReason() == EndReason.CANCELLED) {
            return new Shut(Disconnect.CANCELLED);
        }
        if (seats.banned(bundle.id(), userId)) {
            return new Shut(Disconnect.BANNED);
        }
        if (bundle.status() == GameStatus.LOBBY) {
            return new InLobby();
        }
        val participant = participants.find(bundle.id(), userId);
        if (participant.isPresent()) {
            return new Admitted(viewer(bundle.mode(), participant.get()));
        }
        // someone else's sandbox is watched without joining, seeing what its user sees, and a finished game as an
        // observer: the table's URL is a read-only link
        if (bundle.mode() == GameMode.SANDBOX) {
            return new Admitted(Viewer.sandboxObserver());
        }
        return new Admitted(bundle.status() == GameStatus.FINISHED ? Viewer.observer() : null);
    }

    static Viewer viewer(GameMode mode, Participants.Participant participant) {
        if (mode == GameMode.SANDBOX) {
            return Viewer.sandbox();
        }
        return participant.isPlayer() ? Viewer.player(participant.playerNumber()) : Viewer.observer();
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                               Exception exception) {
    }
}
