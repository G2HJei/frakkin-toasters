package xyz.zlatanov.frakkintoasters.backend.bot;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLine;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.WaitRevealed;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.GUTS_AND_INITIATIVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.JURY_RIGGED;

/**
 * What the bots say at a running game's table, and when. Player 1 is a person, whose action starts a skill check: before
 * it the game asks him and players 2 and 3 at once, who hold a card to play.
 */
class BotTalkTest extends BackendTest {

    private static final long        SEED     = 42L;
    private static final Duration    PATIENCE = Duration.ofSeconds(30);
    private static final Line        SOLO     = new Solo(null);
    private static final String      I_SOLO   = "I can solo pass this";

    @Autowired
    Lobby        lobby;
    @Autowired
    Seats        seats;
    @Autowired
    GameBundles  bundles;
    @Autowired
    GameSessions sessions;
    @Autowired
    JournalCodec codec;
    @Autowired
    BotDriver    driver;
    @Autowired
    Chat         chat;

    private UUID host;
    private UUID game;

    @AfterEach
    void standardBots() {
        driver.bots(preset -> Bot.standard());
    }

    // What he says while the game waits for him still counts for the bots that are asked with him.
    @Test
    void theBotsSpeakBeforeACheckAndAnswerAfterThePerson() {
        startCheck(List.of(), new Saying(Cue.Kind.CHECK, SOLO));

        assertEquals(List.of("4: " + I_SOLO, "3: " + I_SOLO, "2: " + I_SOLO), heard());
        assertEquals(List.of(1, 2, 3), asked());
        assertTrue(chat.history(game).messages().stream().filter(line -> line.seatChange() == null).allMatch(ChatLine::bot));

        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));

        assertTheBotsAnsweredAfterThePerson();
        assertEquals(3, heard().size(), "they don't say it again");
    }

    // Whom the game waits for is a secret, which the host may reveal: the bots wait for the person too.
    @Test
    void theHostIsToldOnlyThatThePersonIsAwaited() {
        startCheck(List.of());

        assertInstanceOf(Accepted.class, sessions.revealWaitedFor(game, Viewer.player(1), host, token(1)));

        assertEquals(new WaitRevealed(1, List.of(1)), sessions.journal(game).entries().getLast());
    }

    // Free text says nothing to the bots, nor does an observer's line.
    @Test
    void aPersonsLineGetsAnAnswer() {
        val observer = createUser("Gaeta");
        startCheck(List.of(), only(2, new Saying(Cue.Kind.CHAT, new Offer(GUTS_AND_INITIATIVE))));
        lobby.join(game, observer, Lobby.Role.OBSERVER);

        chat.post(game, observer, "I can solo pass this if somebody plays Guts and Initiative");
        chat.post(game, host, "I could do this alone, I guess");
        settle();
        assertEquals(List.of(), said());

        chat.post(game, host, "I can solo pass this if somebody plays Guts and Initiative");
        settle();
        assertEquals(List.of("2: I'll play Guts and Initiative"), said());
        assertEquals(List.of(1, 2, 3), asked());
    }

    // The page shows which lines the bots took, whoever said them.
    @Test
    void aLineTheBotsTakeIsMarkedAsOne() {
        val observer = createUser("Gaeta");
        startCheck(List.of(), only(2, new Saying(Cue.Kind.CHAT, new Offer(GUTS_AND_INITIATIVE))));
        lobby.join(game, observer, Lobby.Role.OBSERVER);

        chat.post(game, observer, I_SOLO);
        chat.post(game, host, "Good hunting");
        chat.post(game, host, "Starbuck, can you play Jury Rigged?");
        chat.post(game, host, "Boomer, can you play Jury Rigged?");
        settle();

        assertEquals(List.of("Starbuck, can you play Jury Rigged?", "I'll play Guts and Initiative"),
                chat.history(game).messages().stream().filter(ChatLine::understood).map(ChatLine::text).distinct().toList());
    }

    @Test
    void aTableWithoutBotsMarksNoLine() {
        begin(List.of(createUser("Baltar"), createUser("Roslin"), createUser("Tigh")));

        assertFalse(chat.post(game, host, I_SOLO).understood());
    }

    // The person answers while a bot thinks of what to say: it speaks of where the game stands then.
    @Test
    void aLineThatComesTooLateIsThoughtOfAgain() throws InterruptedException {
        val thinking = new CountDownLatch(1);
        val release = new CountDownLatch(1);
        val saying = new Saying(Cue.Kind.CHECK, SOLO);
        begin(List.of(), (situation, cue) -> {
            if (thinking.getCount() > 0 && cue.kind() == Cue.Kind.CHECK) {
                thinking.countDown();
                await(release);
            }
            return saying.say(situation, cue);
        });
        submit(1, new AdmiralsQuartersEvent(1, 4));
        assertTrue(thinking.await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        submit(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));
        val moved = sessions.journal(game).size();
        release.countDown();
        settle();

        assertEquals(List.of("4: " + I_SOLO, "3: " + I_SOLO, "2: " + I_SOLO), heard());
        assertTrue(sequences().stream().allMatch(sequence -> sequence >= moved), () -> sequences() + " from " + moved);
        assertTheBotsAnsweredAfterThePerson();
    }

    // The lines stay in the chat, but the moves they were about are gone: the bots say them anew as it comes to that again.
    @Test
    void anUndoTakesTheirWordsBack() {
        startCheck(List.of(), new Saying(Cue.Kind.CHECK, SOLO));

        assertInstanceOf(Accepted.class, sessions.undo(game, Viewer.player(1), host, token(1)));
        settle();
        assertEquals(List.of(), heard());
        assertEquals(3, said().size());

        answer(1, new AdmiralsQuartersEvent(1, 4));
        assertEquals(List.of("4: " + I_SOLO, "3: " + I_SOLO, "2: " + I_SOLO), heard());
        assertEquals(6, said().size());
    }

    // The rounds held are lost with the restart: a bot hears its own words in the chat.
    @Test
    void afterARestartTheyDontRepeatThemselves() {
        startCheck(List.of(), new Saying(Cue.Kind.CHECK, SOLO));

        driver.forgetEverything();
        sessions.evict(game);
        driver.sweep(game);
        settle();

        assertEquals(3, said().size());
        assertEquals(List.of(1, 2, 3), asked());
    }

    @Test
    void theirLinesPushNobodysOutOfTheChat() {
        begin(List.of(), new Saying(Cue.Kind.CHECK, SOLO));
        chat.post(game, host, "Good hunting");
        answer(1, new AdmiralsQuartersEvent(1, 4));
        IntStream.range(1, Chat.HISTORY).forEach(n -> chat.announce(game, "Notice " + n));

        val shown = chat.history(game).messages();
        assertEquals("Good hunting", shown.getFirst().text());
        assertEquals(Chat.HISTORY + 3, shown.size());

        chat.announce(game, "One more");
        assertEquals("Notice 1", chat.history(game).messages().getFirst().text());
    }

    // Players 2 and 3 put their cards in one after the other, player 4 has none.
    @Test
    void aBotNamesItsCardsBeforeItPutsThemIn() {
        startCheck(List.of(), new Naming(() -> new Playing(new Pledge(0, 0, 1))));
        assertEquals(List.of(), said());

        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));

        assertEquals(List.of("2: I'm playing 1 low", "3: I'm playing 1 low"), heard());
        assertEquals(List.of(2, 3), sequences().stream().map(this::nextIntoTheCheck).toList());
    }

    @Test
    void aFaultInWhatItSaysOfItsCardsDoesntKeepThemBack() {
        startCheck(List.of(), new Naming(() -> {
            throw new StackOverflowError();
        }));

        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));

        assertEquals(List.of(), said());
        assertEquals(List.of(1), asked());
        assertEquals(2, nextIntoTheCheck(0));
    }

    @Test
    void aFaultInTheTalkCostsOnlyItsLine() {
        startCheck(List.of(), only(4, (situation, cue) -> {
            throw new IllegalStateException("a bug in a talker");
        }), new Saying(Cue.Kind.CHECK, SOLO));

        assertEquals(List.of("3: " + I_SOLO, "2: " + I_SOLO), heard());

        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));
        assertTheBotsAnsweredAfterThePerson();
    }

    @Test
    void anErrorInTheTalkStallsNoBot() {
        startCheck(List.of(), only(4, (situation, cue) -> {
            throw new StackOverflowError();
        }));

        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));

        assertTheBotsAnsweredAfterThePerson();
    }

    // Once only bots are asked nobody waits any more, also where the last person's seat went to one of them.
    @Test
    void theBotsAnswerOnceABotTookTheSeatTheyWaitedFor() {
        val second = createUser("Baltar");
        startCheck(List.of(second), new Saying(Cue.Kind.CHECK, SOLO));
        answer(1, new PlayCardsBeforeSkillCheckEvent(1, List.of()));
        assertEquals(List.of(2, 3), asked());

        lobby.leave(game, second, true, BotPreset.STEADY);
        settle();

        assertTheBotsAnsweredAfterThePerson();
    }

    // Kara Thrace holds the card, but the check would send William Adama to the "Brig".
    @Test
    void theStandardBotsAnswerWhoAsksThemByName() {
        startCheck(List.of(), Bot.standard());

        chat.post(game, host, "Starbuck, can you play Jury Rigged?");
        chat.post(game, host, "Adama, who do you suspect?");
        settle();

        assertEquals(Set.of("3: I won't play Jury Rigged", "4: I suspect nobody"), Set.copyOf(said()));
    }

    private void startCheck(List<UUID> people, Talker... talkers) {
        startCheck(people, Bot.of(talkers));
    }

    private void startCheck(List<UUID> people, Bot bot) {
        begin(people, bot);
        answer(1, new AdmiralsQuartersEvent(1, 4));
        assertFalse(sessions.cached(game).orElseThrow().engine().pendingInput().isEmpty());
    }

    // The game before the person's action, with bots in the seats after the people's.
    private void begin(List<UUID> people, Talker... talkers) {
        begin(people, Bot.of(talkers));
    }

    private void begin(List<UUID> people, Bot bot) {
        // the bots of a game another test left may still play, and would take these for their own
        settle();
        driver.bots(preset -> bot);
        host = createUser("Adama");
        game = lobby.host(host, "Talk").id();
        people.forEach(person -> lobby.join(game, person, Lobby.Role.PLAYER));
        IntStream.range(people.size() + 1, 4).forEach(ignored -> lobby.addBot(game, host, BotPreset.STEADY, null));
        lobby.room(game).players().forEach(player -> seats.take(game, player.playerNumber(), player.userId()));
        bundles.playerCount(game, 4);
        sessions.start(game, TestEngines.start(4, SEED, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, WILLIAM_ADAMA),
                        new CreateDestinyDeckEvent(),
                        new GiveSkillCardEvent(1, new SkillCard(1, JURY_RIGGED)),
                        new GiveSkillCardEvent(2, new SkillCard(2, GUTS_AND_INITIATIVE)),
                        new GiveSkillCardEvent(3, new SkillCard(0, JURY_RIGGED))),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                single(new CylonsWinEvent())))));
        settle();
    }

    private void answer(int seat, Event event) {
        submit(seat, event);
        settle();
    }

    private void submit(int seat, Event event) {
        val result = sessions.submit(game, Viewer.player(seat), token(seat), codec.writeEvent(event));
        assertInstanceOf(Accepted.class, result, result::toString);
    }

    private String token(int seat) {
        return sessions.status(game, Viewer.player(seat)).token();
    }

    private List<Integer> asked() {
        return sessions.cached(game).orElseThrow().engine().pendingInput().orElseThrow().players().stream().sorted().toList();
    }

    // Player 4 holds no card: the engine passes for him.
    private void assertTheBotsAnsweredAfterThePerson() {
        val answered = sessions.journal(game).entries().stream()
                .filter(entry -> entry instanceof ScopeOpened opened && opened.event() instanceof PlayCardsBeforeSkillCheckEvent)
                .map(entry -> ((ScopeOpened) entry).actor())
                .filter(seat -> seat != 4)
                .toList();
        assertEquals(1, answered.getFirst());
        assertEquals(List.of(1, 2, 3), answered.stream().sorted().toList());
    }

    // who puts his cards into the check next, from the sequence on
    private int nextIntoTheCheck(int sequence) {
        return sessions.journal(game).entries().stream().skip(sequence)
                .filter(entry -> entry instanceof ScopeOpened opened && opened.event() instanceof PlayCardsIntoSkillCheckEvent)
                .map(entry -> ((ScopeOpened) entry).actor())
                .findFirst().orElseThrow();
    }

    // the bots' lines, by the seat
    private List<String> said() {
        return lines("");
    }

    // those of them that still have their place in the game
    private List<String> heard() {
        return lines("AND c.sequence IS NOT NULL");
    }

    private List<String> lines(String condition) {
        return jdbc.sql("""
                        SELECT c.player_number || ': ' || c.text FROM chat_message c JOIN app_user u ON u.id = c.user_id
                        WHERE c.game_bundle_id = :game AND u.bot IS NOT NULL AND c.seat_change IS NULL %s ORDER BY c.id"""
                        .formatted(condition))
                .param("game", game).query(String.class).list();
    }

    private List<Integer> sequences() {
        return jdbc.sql("""
                        SELECT c.sequence FROM chat_message c JOIN app_user u ON u.id = c.user_id
                        WHERE c.game_bundle_id = :game AND u.bot IS NOT NULL AND c.seat_change IS NULL ORDER BY c.id""")
                .param("game", game).query(Integer.class).list();
    }

    private void settle() {
        await(driver::idle);
    }

    private static void await(BooleanSupplier condition) {
        val deadline = Instant.now().plus(PATIENCE);
        while (!condition.getAsBoolean()) {
            assertTrue(Instant.now().isBefore(deadline), "the bots don't come to rest");
            pause();
        }
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail("interrupted");
        }
    }

    private static void await(CountDownLatch release) {
        try {
            assertTrue(release.await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Talker only(int seat, Talker talker) {
        return (situation, cue) -> situation.seat() == seat ? talker.say(situation, cue) : Optional.empty();
    }

    // A bot says the line of the cards it puts into the check.
    private record Naming(Supplier<Line> line) implements Talker {

        @Override
        public Optional<Line> say(Situation situation, Cue cue) {
            return Optional.empty();
        }

        @Override
        public Optional<Line> say(Situation situation, BotMove move) {
            return move instanceof BotMove.Submit(PlayCardsIntoSkillCheckEvent ignored) ? Optional.of(line.get()) : Optional.empty();
        }
    }

    // The seat says the line about the check on the cue, once.
    private record Saying(Cue.Kind kind, Line line) implements Talker {

        @Override
        public Optional<Line> say(Situation situation, Cue cue) {
            val check = situation.memory().check();
            return cue.kind() == kind && check != null && check.lines().stream()
                    .noneMatch(heard -> heard.player() == situation.seat() && heard.line().equals(line))
                    ? Optional.of(line) : Optional.empty();
        }
    }
}
