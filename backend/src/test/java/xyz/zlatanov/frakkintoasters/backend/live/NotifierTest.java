package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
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
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

// A game asks player 1, 2, 1 and 2 in turn. Nobody has it open unless the test says so, and the checks come at once
// (frakkin.notifications.delay).
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "frakkin.take-only-answers=false")
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class NotifierTest {

    private static final String P256DH = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH   = "BTBZMqHH6r4Tts7J_aSIgg";

    private static final String YOUR_MOVE   = "Your move in `Colonial One`.";
    private static final String CARDS_AHEAD = "You can pre-play cards into a skill check in `Colonial One`.";

    private static final SkillCard ORDER    = new SkillCard(2, EXECUTIVE_ORDER);
    private static final SkillCard SCOUT    = new SkillCard(3, LAUNCH_SCOUT);
    private static final SkillCard PLANNING = new SkillCard(3, STRATEGIC_PLANNING);

    private static final NotificationSettings ALL  = new NotificationSettings(true, true, true);
    private static final NotificationSettings NONE = new NotificationSettings(true, false, false);

    record Pushed(String endpoint, JsonNode payload) {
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
        public Delivery send(PushSubscription app, String payload) {
            pushed.add(new Pushed(app.endpoint(), JournalCodec.parse(payload)));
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
    JournalCodec              codec;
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
        assertEquals(YOUR_MOVE, mails.getFirst().subject());
        assertTrue(mails.getFirst().text().contains("http://localhost:8080/games/" + game + "\n"), mails.getFirst().text());
        assertTrue(mails.getFirst().text().contains("Unsubscribe: http://localhost:8080/settings#notifications"));
        val push = pushed(app).getFirst();
        assertEquals("Colonial One waits for you", push.payload().get("body").stringValue());
        assertEquals("/games/" + game, push.payload().get("url").stringValue());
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

    // The host takes back the move that brought it to player 2, who is told once it comes to him again.
    @Test
    void whoseMoveAnUndoTookAwayIsToldOfItAgain() {
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(goesOn(1), goesOn(2)))));
        awaitChecks();
        goOn(1);
        assertEquals(List.of(YOUR_MOVE), subjects(2));

        val host = Viewer.player(1);
        assertInstanceOf(Accepted.class, sessions.undo(game, host, id(1), sessions.status(game, host).token()));
        awaitChecks();
        goOn(1);

        assertEquals(List.of(YOUR_MOVE, YOUR_MOVE), subjects(2));
    }

    // Everyone picks his cards at once, so the game waits for each of them, and nobody is told twice as another one picks.
    @Test
    void everyoneWhoPicksAtOnceIsToldThatItIsHisMove() {
        settings(2, ALL);
        settings(3, ALL);
        val phone = app(3);
        val picks = new SimultaneousDecisionsEvent(IntStream.rangeClosed(1, 3)
                .<PlayerDecisionEvent<?>>mapToObj(seat -> new PlayerDecisionEvent<>(seat, PickDrawEvent.class, EventConstraint.MAY_DRAW_2))
                .toList());
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(picks), single(new CylonsWinEvent())))));
        awaitChecks();

        move(1);

        assertEquals(List.of(YOUR_MOVE), subjects(2));
        assertEquals(List.of(YOUR_MOVE), subjects(3));
        assertEquals(1, pushed(phone).size());

        assertInstanceOf(Accepted.class, submit(2, new PickDrawEvent(2, Map.of(), null)));
        awaitChecks();
        sweep();

        assertEquals(List.of(YOUR_MOVE), subjects(2));
        assertEquals(List.of(YOUR_MOVE), subjects(3));
        assertTrue(told(3));
        assertFalse(told(2));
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

        assertEquals(List.of(), mails(2));
        assertEquals(List.of(), pushed(app));
        assertFalse(told(2));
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

    // Player 3 waits for player 2 to put his cards into the check, and may choose his own meanwhile. It isn't his move yet,
    // so he is told of that too once it is.
    @Test
    void whoMayChooseCardsAheadIsToldOfThemAndThenOfHisMove() {
        startTheCheck(SCOUT);
        assertEquals(List.of(YOUR_MOVE), subjects(2));
        assertEquals(List.of(CARDS_AHEAD), subjects(3));
        assertFalse(told(3));

        cardsInto(2, ORDER);
        sweep();

        assertEquals(List.of(CARDS_AHEAD, YOUR_MOVE), subjects(3));
        assertTrue(told(3));
    }

    // he looked at the game before it asked him, not since
    @Test
    void whoSawThatHeMayChooseCardsAheadIsToldOfHisMove() {
        settings(3, NONE);
        startTheCheck(SCOUT);
        clients.get(2).connect(game);
        clients.get(2).nextGame();
        clients.get(2).leavePage();
        awaitAway(3);
        settings(3, ALL);

        cardsInto(2, ORDER);

        assertEquals(List.of(YOUR_MOVE), subjects(3));
    }

    // the engine plays them as it reaches him, and asks player 1
    @Test
    void whoChoseHisCardsAheadIsToldNothingMore() {
        startTheCheck(SCOUT);
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), id(3),
                codec.writeEvent(new PlayCardsIntoSkillCheckEvent(3, List.of(SCOUT)))));

        cardsInto(2, ORDER);
        sweep();

        assertEquals(List.of(CARDS_AHEAD), subjects(3));
        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD, YOUR_MOVE), subjects(1));
    }

    // neither as he waits nor as it reaches him: the engine answers for him, and asks player 1
    @Test
    void whoHasNoCardToPutInIsNotTold() {
        startTheCheck();
        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD), subjects(1));

        cardsInto(2, ORDER);

        assertEquals(List.of(), subjects(3));
        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD, YOUR_MOVE), subjects(1));
    }

    // Player 3's card closes the window that player 2 was told of, too.
    @Test
    void whoseQuestionAnotherPlayersCardClosedIsToldOfHisNextMove() {
        startTheRoll(all(goesOn(1), goesOn(2)));
        assertEquals(List.of(YOUR_MOVE), subjects(2));

        planning(3);
        assertFalse(told(2));
        goOn(1);

        assertEquals(List.of(YOUR_MOVE, YOUR_MOVE), subjects(2));
    }

    // Player 2's card closes the window that player 3 was told of too, and the check after the roll lets him choose his cards
    // ahead at once: the game waits for him all along, but not for his move.
    @Test
    void whoseClosedQuestionLeadsIntoACheckIsToldOfHisMoveInIt() {
        startTheRoll(single(new AdmiralsQuartersEvent(1, 3)));
        assertEquals(List.of(YOUR_MOVE), subjects(3));

        planning(2);
        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD), subjects(3));
        cardsInto(2, ORDER);

        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD, YOUR_MOVE), subjects(3));
    }

    // player 1 puts his cards in last, so he still waits after the restart
    @Test
    void aRestartTellsNobodyTwiceOfTheCardsAhead() {
        startTheCheck(SCOUT);
        restart();

        cardsInto(2, ORDER);

        assertEquals(List.of(YOUR_MOVE, CARDS_AHEAD), subjects(1));
        assertEquals(List.of(CARDS_AHEAD, YOUR_MOVE), subjects(3));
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

    // A restart forgets who waits since when, not who was seen. Player 1, told before it, isn't again. Player 2 saw that
    // the game asks him and left: he isn't told, as without a restart. Nobody could tell him of the next one, which he
    // didn't see: he is told once.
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
        assertEquals(List.of(), mails(2));
        assertFalse(told(2));

        settings(2, NONE);
        move(2);
        move(1);
        assertFalse(told(2));
        settings(2, ALL);
        restart();
        sweep();
        sweep();

        assertEquals(1, mails(2).size());
        assertTrue(told(2));
    }

    private void restart() {
        ((Map<?, ?>) ReflectionTestUtils.getField(notifier, "waits")).clear();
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

    // CardsAheadTest's: player 2 is asked for his cards into the check, then player 3, who holds these, then player 1. The
    // engine takes the only answers, as nobody has a card to play before the check.
    private void startTheCheck(SkillCard... third) {
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(1, new SkillCard(3, EXECUTIVE_ORDER)), new GiveSkillCardEvent(2, ORDER)),
                all(Arrays.stream(third).map(card -> new GiveSkillCardEvent(3, card)).toArray(Event[]::new)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                single(new CylonsWinEvent())))).takeOnlyAnswers());
        awaitChecks();
        assertInstanceOf(Accepted.class, submit(1, new AdmiralsQuartersEvent(1, 3)));
        awaitChecks();
    }

    // A die roll players 2 and 3 are both asked to play a "Strategic Planning" on, then what follows it. The game doesn't
    // wait for interrupt cards, so the first one played leaves the other a pass, which the engine takes.
    private void startTheRoll(Followup next) {
        sessions.start(game, TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(2, PLANNING), new GiveSkillCardEvent(2, ORDER), new GiveSkillCardEvent(3, PLANNING),
                        new GiveSkillCardEvent(3, SCOUT)),
                single(new KeepTabsOnVisitorFailEvent()), next, single(new CylonsWinEvent())))).takeOnlyAnswers());
        awaitChecks();
    }

    private void planning(int seat) {
        assertInstanceOf(Accepted.class, submit(seat, PlayInterruptCardEvent.play(seat, PLANNING)));
        awaitChecks();
    }

    private void cardsInto(int seat, SkillCard card) {
        assertInstanceOf(Accepted.class, submit(seat, new PlayCardsIntoSkillCheckEvent(seat, List.of(card))));
        awaitChecks();
    }

    private void move(int seat) {
        assertInstanceOf(Accepted.class, submit(seat, new NoOpEvent(seat)));
        awaitChecks();
    }

    // The player goes on or ends the game: a pause with two answers, which an undo goes back to and no engine takes.
    private static Followup goesOn(int seat) {
        return one(new NoOpEvent(seat), new CylonsWinEvent());
    }

    private void goOn(int seat) {
        val viewer = Viewer.player(seat);
        assertInstanceOf(Accepted.class, sessions.choose(game, viewer, sessions.status(game, viewer).token(), 0));
        awaitChecks();
    }

    private Object submit(int seat, Event event) {
        val viewer = Viewer.player(seat);
        return sessions.submit(game, viewer, sessions.status(game, viewer).token(), codec.writeEvent(event));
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

    private List<String> subjects(int seat) {
        return mails(seat).stream().map(Sent::subject).toList();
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
