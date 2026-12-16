package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.CloseStatus;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.backend.notify.DevNotificationMail;
import xyz.zlatanov.frakkintoasters.backend.notify.DevNotificationMail.Sent;
import xyz.zlatanov.frakkintoasters.backend.notify.Notifier;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

// A phone that locks stops its page, which says nothing more, but its connection stays open until the server gives it
// up. What happens at the game meanwhile isn't seen by anyone. NotifierTest: the rest of who is told.
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = {"frakkin.take-only-answers=false",
        "frakkin.socket-silence=2s", "frakkin.socket-sweep=250ms"})
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class LockedPhoneTest {

    @LocalServerPort
    int                       port;
    @Autowired
    DevNotificationMail       mail;
    @Autowired
    Notifier                  notifier;
    @Autowired
    GameSessions              sessions;
    @Autowired
    GameBundles               bundles;
    @Autowired
    Participants              participants;
    @Autowired
    Chat                      chat;
    @Autowired
    JournalCodec              codec;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    JdbcClient                jdbc;

    private TestClient phone;
    private UUID       adama;
    private UUID       roslin;
    private UUID       game;

    // player 1 is asked first, then player 2, whose phone has the game open
    @BeforeEach
    void startAGame() {
        phone = new TestClient(port);
        roslin = phone.login("Roslin " + UUID.randomUUID().toString().substring(0, 6));
        jdbc.sql("UPDATE app_user SET email = :email WHERE id = :id").param("email", email()).param("id", roslin).update();
        try (val other = new TestClient(port)) {
            adama = other.login("Adama " + UUID.randomUUID().toString().substring(0, 6));
        }
        game = bundles.create("Colonial One", adama);
        participants.add(game, adama, 1);
        participants.add(game, roslin, 2);
        bundles.playerCount(game, 3);
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new PlayerDecisionEvent<>(2, NoOpEvent.class)),
                single(new CylonsWinEvent())))));
        phone.connect(game);
        phone.nextGame();
    }

    @AfterEach
    void close() {
        phone.close();
    }

    @Test
    void theMoveIsToldOnceTheServerGivesTheConnectionUp() throws Exception {
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), codec.writeEvent(new NoOpEvent(1))));
        awaitChecks();
        assertFalse(phone.closedByServer());
        assertEquals(List.of(), subjects());

        assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), phone.awaitClose());
        awaitAMail();

        assertEquals(List.of("Your move in Colonial One"), subjects());
    }

    @Test
    void theChatIsToldOnceTheServerGivesTheConnectionUp() throws Exception {
        for (val text : List.of("Jump!", "Jump now!")) {
            events.publishEvent(new Chat.Said(game, chat.post(game, adama, text)));
        }
        awaitChecks();
        assertFalse(phone.closedByServer());
        assertEquals(List.of(), subjects());

        assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), phone.awaitClose());
        awaitAMail();

        assertEquals(1, subjects().size());
        assertTrue(mail.sentTo(email()).getFirst().text().contains("Jump now!"), "the newest line");
    }

    private void awaitAMail() throws InterruptedException {
        for (int i = 0; i < 250 && subjects().isEmpty(); i++) {
            Thread.sleep(20);
        }
        awaitChecks();
    }

    private void awaitChecks() throws InterruptedException {
        for (int i = 0; i < 250 && !notifier.idle(); i++) {
            Thread.sleep(20);
        }
        assertTrue(notifier.idle());
    }

    private List<String> subjects() {
        return mail.sentTo(email()).stream().map(Sent::subject).toList();
    }

    private String email() {
        return roslin + "@example.com";
    }
}
