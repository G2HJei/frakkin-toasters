package xyz.zlatanov.frakkintoasters.backend.live;

import com.github.benmanes.caffeine.cache.Cache;
import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;
import xyz.zlatanov.frakkintoasters.backend.notify.DevNotificationMail;
import xyz.zlatanov.frakkintoasters.backend.notify.DevNotificationMail.Sent;
import xyz.zlatanov.frakkintoasters.backend.notify.NotificationSettings;
import xyz.zlatanov.frakkintoasters.backend.notify.Notifier;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSender;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSubscription;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSubscriptions;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;

// A game asks player 1, 2, 1 and 2 in turn. Nobody has it open unless the test says so, and the checks come at once
// (frakkin.notifications.delay).
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "frakkin.take-only-answers=false")
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class NotifierTest {

    private static final String P256DH = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH   = "BTBZMqHH6r4Tts7J_aSIgg";

    private static final NotificationSettings ALL  = new NotificationSettings(true, true, true);
    private static final NotificationSettings NONE = new NotificationSettings(true, false, false);

    record Pushed(String endpoint, JsonNode payload, PushSender.Urgency urgency) {
    }

    // the phones' push service
    static class Phones implements PushSender {

        private final List<Pushed>          pushed  = new CopyOnWriteArrayList<>();
        private final Map<String, Delivery> answers = new ConcurrentHashMap<>();

        @Override
        public String publicKey() {
            return P256DH;
        }

        @Override
        public Delivery send(PushSubscription app, String payload, Urgency urgency) {
            pushed.add(new Pushed(app.endpoint(), JournalCodec.parse(payload), urgency));
            return answers.getOrDefault(app.endpoint(), Delivery.SENT);
        }
    }

    @TestConfiguration
    static class Pushes {

        @Bean
        @Primary
        Phones phones() {
            return new Phones();
        }
    }

    @LocalServerPort
    int                       port;
    @Autowired
    Phones                    phones;
    @Autowired
    DevNotificationMail       mail;
    @Autowired
    Notifier                  notifier;
    @Autowired
    Presence                  presence;
    @Autowired
    PushSubscriptions         subscriptions;
    @Autowired
    Users                     users;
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

    private final List<TestClient> clients = new ArrayList<>();
    private final List<String>     names   = new ArrayList<>();
    private final List<UUID>       ids     = new ArrayList<>();
    private       UUID             game;

    @BeforeEach
    void seatThree() {
        for (int seat = 1; seat <= 3; seat++) {
            val client = new TestClient(port);
            val name = List.of("Adama", "Roslin", "Starbuck").get(seat - 1) + " " + UUID.randomUUID().toString().substring(0, 6);
            clients.add(client);
            names.add(name);
            ids.add(client.login(name));
            jdbc.sql("UPDATE app_user SET email = :email WHERE id = :id").param("email", email(seat)).param("id", id(seat)).update();
        }
        game = bundles.create("Colonial One", id(1));
        for (int seat = 1; seat <= 3; seat++) {
            participants.add(game, id(seat), seat);
        }
        bundles.playerCount(game, 3);
    }

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void anAbsentPlayerIsToldOnceUntilHeMoves() {
        settings(2, ALL);
        val app = app(2);
        start();

        move(1);

        val mails = mails(2);
        assertEquals(1, mails.size());
        assertEquals("Your move in Colonial One", mails.getFirst().subject());
        assertTrue(mails.getFirst().text().contains("http://localhost:8080/games/" + game + "\n"), mails.getFirst().text());
        assertTrue(mails.getFirst().text().contains("Unsubscribe: http://localhost:8080/settings#notifications"));
        val push = pushed(app).getFirst();
        assertEquals("Colonial One waits for you", push.payload().get("body").stringValue());
        assertEquals("/games/" + game, push.payload().get("url").stringValue());
        assertEquals(PushSender.Urgency.HIGH, push.urgency());
        assertEquals(1, pushed(app).size());
        assertTrue(told(2));

        sweep();
        assertEquals(1, mails(2).size());

        move(2);
        assertFalse(told(2));
        move(1);
        assertEquals(2, mails(2).size());
        assertEquals(2, pushed(app).size());
        assertEquals(List.of(), mails(3));
    }

    // Push is on, but no app receives it, and he has no email address.
    @Test
    void whoCantBeToldStaysUntold() {
        settings(2, ALL);
        jdbc.sql("UPDATE app_user SET email = NULL WHERE id = :id").param("id", id(2)).update();
        start();

        move(1);
        assertFalse(told(2));

        // he turns an app's pushes on while the game still waits: the sweep tells him
        val app = app(2);
        sweep();
        assertEquals(1, pushed(app).size());
        assertTrue(told(2));
    }

    @Test
    void whoTurnedItOffHearsNothing() {
        settings(1, NONE);
        settings(2, NONE);
        val app = app(2);
        start();

        move(1);
        said(1, "Anyone there?");

        assertEquals(List.of(), mails(2));
        assertEquals(List.of(), pushed(app));
        assertFalse(told(2));
        assertEquals(1, mails(3).size());
    }

    // with a socket open to this game, or seen at it since the game asked him
    @Test
    void whoIsThereOrSawItIsNotTold() {
        start();
        val roslin = clients.get(1);
        roslin.connect(game);
        roslin.nextGame();

        move(1);
        assertEquals(List.of(), mails(2));

        roslin.nextGame();
        roslin.leavePage();
        awaitAway(2);
        sweep();
        assertEquals(List.of(), mails(2));
        assertFalse(told(2));

        // away since: he is told of the next one
        move(2);
        move(1);
        assertEquals(1, mails(2).size());
    }

    // being at another table changes nothing
    @Test
    void whoPlaysElsewhereIsTold() {
        start();
        clients.get(1).connect(clients.get(1).host("Pegasus"));
        clients.get(1).awaitRoom(room -> true);

        move(1);

        assertEquals(1, mails(2).size());
    }

    @Test
    void aSandboxAPracticeGameAndABotTellNobody() {
        jdbc.sql("UPDATE game_bundle SET practice = true WHERE id = :game").param("game", game).update();
        start();
        move(1);
        said(1, "Anyone there?");
        assertEquals(List.of(), List.of(mails(1), mails(2), mails(3)).stream().flatMap(List::stream).toList());

        jdbc.sql("UPDATE game_bundle SET practice = false, mode = 'SANDBOX' WHERE id = :game").param("game", game).update();
        sweep();
        assertEquals(List.of(), mails(2));

        jdbc.sql("UPDATE game_bundle SET mode = 'STANDARD' WHERE id = :game").param("game", game).update();
        jdbc.sql("UPDATE app_user SET bot = 'STEADY' WHERE id = :id").param("id", id(2)).update();
        try {
            sweep();
            assertEquals(List.of(), mails(2));
        } finally {
            jdbc.sql("UPDATE app_user SET bot = NULL WHERE id = :id").param("id", id(2)).update();
        }
        sweep();
        assertEquals(1, mails(2).size()); // a person at a standard game
    }

    // Player 3 waits for player 2 to put his cards into the check, and may choose his own meanwhile.
    @Test
    void whoMayChooseCardsAheadIsTold() {
        sessions.start(game, skillCheck());
        assertInstanceOf(Accepted.class, submit(1, new AdmiralsQuartersEvent(1, 3)));
        awaitChecks();

        assertEquals(1, mails(2).size());
        assertEquals(1, mails(3).size());
        assertTrue(told(3));
    }

    @Test
    void theChatTellsWhoIsAwayOfItsFirstLineOnly() {
        start();
        val adama = clients.getFirst();
        adama.connect(game);
        adama.nextGame();
        val app = app(3);
        settings(3, ALL);

        adama.say("So say we all");
        adama.awaitChat(line -> line.path("text").asString("").equals("So say we all"));
        awaitUntil(() -> mails(3).size() == 1);
        awaitChecks();

        assertEquals(names.getFirst() + " in Colonial One", mails(3).getFirst().subject());
        assertTrue(mails(3).getFirst().text().contains("    So say we all\n"), mails(3).getFirst().text());
        assertEquals("So say we all", pushed(app).getFirst().payload().get("body").stringValue());
        assertEquals(PushSender.Urgency.NORMAL, pushed(app).getFirst().urgency());
        assertFalse(told(3), "he hears of his next move all the same");
        said(1, "So say we all!");
        assertEquals(1, mails(3).size());

        // he looked: the next line is the first again
        clients.get(2).connect(game);
        clients.get(2).nextGame();
        clients.get(2).leavePage();
        awaitAway(3);
        assertEquals(1, mails(3).size());
        said(1, "Anyone there?");
        assertEquals(2, mails(3).size());
    }

    @Test
    void ofTwoLinesAtOnceTheFirstTells() {
        start();

        for (val text : List.of("Action stations!", "Set condition one throughout the ship!")) {
            events.publishEvent(new Chat.Said(game, chat.post(game, id(1), text)));
        }
        awaitChecks();

        assertEquals(1, mails(3).size());
        assertTrue(mails(3).getFirst().text().contains("Action stations!"), mails(3).getFirst().text());
    }

    // Not the writer, though he is away again, nor who knows that the game waits for him.
    @Test
    void theChatLeavesOutItsWriterAndWhoWasTold() {
        start();
        move(1);
        assertTrue(told(2));

        said(3, "Where is everyone?");

        assertEquals(List.of(), mails(3));
        assertEquals(1, mails(2).size());
        // player 1, told at the start, moved since
        assertEquals(List.of("Your move in Colonial One", names.get(2) + " in Colonial One"),
                mails(1).stream().map(Sent::subject).toList());
    }

    @Test
    void theSitesLineTellsAndASeatLineDoesNot() {
        start();

        events.publishEvent(new Chat.Posted(game, chat.seatChanged(game, id(1), 1, Chat.SeatChange.LEFT)));
        awaitChecks();
        assertEquals(List.of(), mails(3));

        events.publishEvent(new Chat.Posted(game, chat.announce(game, "This game will be deleted")));
        awaitChecks();
        assertEquals(List.of("Frakkin Toasters in Colonial One"), mails(3).stream().map(Sent::subject).toList());
    }

    // The service no longer knows one phone and can't be reached for the other: nothing went out, so the sweep tries
    // again.
    @Test
    void aPhoneThatIsGoneIsDroppedAndAFailedPushIsTriedAgain() {
        settings(2, new NotificationSettings(true, true, false));
        val gone = app(2);
        val unreachable = app(2);
        phones.answers.put(gone, PushSender.Delivery.GONE);
        phones.answers.put(unreachable, PushSender.Delivery.FAILED);
        start();

        move(1);
        assertFalse(told(2));
        assertEquals(List.of(unreachable), subscriptions.of(id(2)).stream().map(PushSubscription::endpoint).toList());

        phones.answers.remove(unreachable);
        sweep();
        assertTrue(told(2));
        assertEquals(1, pushed(gone).size());
        assertEquals(2, pushed(unreachable).size());
    }

    // A restart forgets who waits since when and who was seen. Player 2 saw that the game asks him and left: he is told
    // once. Player 1, told before the restart, isn't again.
    @Test
    void afterARestartTheSweepTellsWhoWasNotToldYet() {
        start();
        assertTrue(told(1));
        restart();
        sweep();
        assertEquals(1, mails(1).size());

        clients.get(1).connect(game);
        clients.get(1).nextGame();
        move(1);
        clients.get(1).nextGame();
        clients.get(1).leavePage();
        awaitAway(2);
        assertEquals(List.of(), mails(2));
        restart();

        sweep();
        sweep();

        assertEquals(1, mails(2).size());
        assertTrue(told(2));
    }

    private void restart() {
        ((Map<?, ?>) ReflectionTestUtils.getField(notifier, "waits")).clear();
        ((Cache<?, ?>) ReflectionTestUtils.getField(presence, "seen")).invalidateAll();
        sessions.evict(game);
    }

    private void sweep() {
        notifier.sweep(game);
        awaitChecks();
    }

    private void start() {
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new PlayerDecisionEvent<>(2, NoOpEvent.class)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new PlayerDecisionEvent<>(2, NoOpEvent.class)),
                single(new CylonsWinEvent())))));
        awaitChecks();
    }

    // CardsAheadTest's
    private static GameEngine skillCheck() {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(1, new SkillCard(3, EXECUTIVE_ORDER)),
                        new GiveSkillCardEvent(2, new SkillCard(2, EXECUTIVE_ORDER)),
                        new GiveSkillCardEvent(3, new SkillCard(3, LAUNCH_SCOUT))),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                single(new CylonsWinEvent()))));
    }

    private void move(int seat) {
        assertInstanceOf(Accepted.class, submit(seat, new NoOpEvent(seat)));
        awaitChecks();
    }

    private Object submit(int seat, Event event) {
        val viewer = Viewer.player(seat);
        return sessions.submit(game, viewer, sessions.status(game, viewer).token(), codec.writeEvent(event));
    }

    // as the socket's say does
    private void said(int seat, String text) {
        events.publishEvent(new Chat.Said(game, chat.post(game, id(seat), text)));
        awaitChecks();
    }

    private void settings(int seat, NotificationSettings settings) {
        users.notifications(id(seat), settings);
    }

    private String app(int seat) {
        val endpoint = "https://fcm.googleapis.com/fcm/send/" + UUID.randomUUID();
        subscriptions.save(id(seat), new PushSubscription(endpoint, P256DH, AUTH));
        return endpoint;
    }

    private UUID id(int seat) {
        return ids.get(seat - 1);
    }

    private String email(int seat) {
        return id(seat) + "@example.com";
    }

    private List<Sent> mails(int seat) {
        return mail.sentTo(email(seat));
    }

    private List<Pushed> pushed(String endpoint) {
        return phones.pushed.stream().filter(push -> push.endpoint().equals(endpoint)).toList();
    }

    private boolean told(int seat) {
        return jdbc.sql("SELECT notified_to_move FROM participant WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", game).param("user", id(seat)).query(Boolean.class).single();
    }

    // until the server knows that he left, and looked at what he missed
    private void awaitAway(int seat) {
        awaitUntil(() -> !presence.online(game).contains(id(seat)));
        pause(100); // Presence.Left comes after the room went out
        awaitChecks();
    }

    private void awaitChecks() {
        awaitUntil(notifier::idle);
    }

    private static void awaitUntil(BooleanSupplier condition) {
        for (int i = 0; i < 500 && !condition.getAsBoolean(); i++) {
            pause(20);
        }
        assertTrue(condition.getAsBoolean());
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
