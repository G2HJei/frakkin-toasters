package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Room;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.LeaveReason;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.SeatHolder;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BotSeatsTest extends BackendTest {

    @Autowired
    Lobby       lobby;
    @Autowired
    GameBundles bundles;
    @Autowired
    Users        users;
    @Autowired
    ProfileStore profiles;
    @Autowired
    PassSettings passSettings;

    @Test
    void theHostSeatsBotsInHisLobbyAndRemovesThem() {
        val host = createUser("Adama");
        val tigh = createUser("Tigh");
        val room = lobby.host(host, "Galactica");
        lobby.join(room.id(), tigh, Role.PLAYER);

        assertRefused(() -> lobby.addBot(room.id(), tigh, BotPreset.STEADY, null)); // not the host
        val steady = lobby.addBot(room.id(), host, null, null);
        val bold = lobby.addBot(room.id(), host, BotPreset.BOLD, 6);

        assertEquals(BotPreset.STEADY, seat(steady, 3).bot());
        assertTrue(seat(steady, 3).name().startsWith("Steady Bot "));
        assertEquals(BotPreset.BOLD, seat(bold, 6).bot());
        assertNull(seat(bold, 1).bot());
        assertRefused(() -> lobby.addBot(room.id(), host, BotPreset.WARY, 6)); // taken
        assertRefused(() -> lobby.removeBot(room.id(), host, 2)); // a person's seat

        val removed = lobby.removeBot(room.id(), host, 3);

        assertEquals(List.of(1, 2, 6), seatsOf(removed));
        assertTrue(removed.observers().isEmpty(), "a bot never observes");
    }

    // A bot passes what a new user's defaults pass, in a lobby's seat and in a running game's.
    @Test
    void aBotsSeatHasTheRecommendedAutoPassToggles() {
        val game = runningGame(3);
        lobby.leave(game.id(), game.users().get(2), true, BotPreset.WARY);
        val gaeta = createUser("Gaeta");
        val lobbyRoom = lobby.addBot(lobby.host(gaeta, "Colonial One").id(), gaeta, BotPreset.STEADY, null);

        val running = lobby.room(game.id());
        assertEquals(Optional.of(PassModes.RECOMMENDED), passSettings.of(game.id(), seat(running, 3).userId()));
        assertEquals(Optional.of(PassModes.RECOMMENDED), passSettings.of(lobbyRoom.id(), seat(lobbyRoom, 2).userId()));
    }

    @Test
    void aGameNeedsAPerson() {
        val host = createUser("Cain");
        val room = lobby.host(host, "Pegasus");
        lobby.join(room.id(), host, Role.OBSERVER);
        for (int bot = 1; bot <= 6; bot++) {
            lobby.addBot(room.id(), host, BotPreset.WARY, null);
        }

        assertRefused(() -> lobby.addBot(room.id(), host, BotPreset.WARY, null));
        assertRefused(() -> lobby.start(room.id(), host));
    }

    @Test
    void aBotSitsInAVacantSeatOfARunningGameUntilTheHostRemovesIt() {
        val game = runningGame(4);
        val roslin = game.users().get(1);
        lobby.leave(game.id(), roslin);
        assertRefused(() -> lobby.addBot(game.id(), game.users().get(2), BotPreset.STEADY, 2)); // not the host
        assertRefused(() -> lobby.addBot(game.id(), game.users().getFirst(), BotPreset.STEADY, 3)); // held

        val seated = lobby.addBot(game.id(), game.users().getFirst(), BotPreset.ROOKIE, 2);

        assertEquals(List.of(), seated.vacantSeats());
        assertEquals(BotPreset.ROOKIE, seat(seated, 2).bot());
        assertRefused(() -> lobby.takeSeat(game.id(), roslin, 2)); // the seat is taken
        assertRefused(() -> lobby.vote(game.id(), game.users().get(2), VoteKind.VACATE, 2)); // the host removes a bot
        assertRefused(() -> lobby.kick(game.id(), game.users().getFirst(), seat(seated, 2).userId(), false));

        val removed = lobby.removeBot(game.id(), game.users().getFirst(), 2);

        assertEquals(List.of(2), removed.vacantSeats());
        val second = history(removed, 2);
        assertEquals(LeaveReason.REMOVED, second.getLast().reason());
        assertEquals(roslin, lobby.takeSeat(game.id(), roslin, 2).players().get(1).userId());
    }

    @Test
    void aPlayerLeavesHisSeatToABot() {
        val game = runningGame(3);
        val starbuck = game.users().get(2);
        assertRefused(() -> lobby.leave(game.id(), createUserIn(game.id()), true, null)); // an observer holds no seat

        val left = lobby.leave(game.id(), starbuck, true, BotPreset.BOLD);

        assertEquals(BotPreset.BOLD, seat(left, 3).bot());
        assertTrue(left.observers().stream().anyMatch(observer -> observer.userId().equals(starbuck)));
        assertEquals(List.of(starbuck, seat(left, 3).userId()), history(left, 3).stream().map(SeatHolder::userId).toList());
        assertEquals(LeaveReason.LEFT, history(left, 3).getFirst().reason());
        assertEquals(GameStatus.RUNNING, left.status());
    }

    @Test
    void theLastPersonToLeaveHisSeatAbandonsTheGame() {
        val left = gameOfOneAndBots();
        assertNull(lobby.leave(left.id(), left.users().getFirst()));
        assertTrue(bundles.find(left.id()).isEmpty());

        val toBot = gameOfOneAndBots();
        assertNull(lobby.leave(toBot.id(), toBot.users().getFirst(), true, null));
        assertTrue(bundles.find(toBot.id()).isEmpty());
    }

    @Test
    void theHostWhoWatchesAbandonsTheGameByRemovingTheLastPerson() {
        for (val how : List.of("vote", "kick", "ban")) {
            val game = runningGame(3);
            val host = game.users().getFirst();
            val last = game.users().get(1);
            lobby.leave(game.id(), host, true, null);
            lobby.leave(game.id(), game.users().get(2), true, null);
            assertEquals(GameStatus.RUNNING, lobby.room(game.id()).status(), "one person still plays");

            switch (how) {
                case "vote" -> lobby.vote(game.id(), host, VoteKind.VACATE, 2);
                case "kick" -> lobby.kick(game.id(), host, last, false);
                default -> lobby.kick(game.id(), host, last, true);
            }

            assertTrue(bundles.find(game.id()).isEmpty(), how);
        }
    }

    // A person who is only disconnected still holds his seat: the bots wait for him.
    @Test
    void aDisconnectedPersonKeepsTheGameGoing() {
        val game = gameOfOneAndBots();

        assertEquals(GameStatus.RUNNING, bundles.find(game.id()).orElseThrow().status());
    }

    @Test
    void theBotsNeitherVoteNorCountAmongTheVoters() {
        val game = runningGame(4);
        val host = game.users().getFirst();
        lobby.leave(game.id(), game.users().get(2), true, null);
        lobby.leave(game.id(), game.users().get(3), true, null);

        // two people are seated: an abandon needs both, the bots counting for nothing
        val voted = lobby.vote(game.id(), game.users().get(1), VoteKind.ABANDON, 0);

        assertEquals(2, voted.votes().getFirst().needed(), "more than half of the two people");
        lobby.vote(game.id(), host, VoteKind.ABANDON, 0);
        assertTrue(bundles.find(game.id()).isEmpty());
    }

    @Test
    void aBotPlaysAnyNumberOfGamesAndComesBackForTheRematch() {
        val games = new ArrayList<UUID>();
        for (int i = 0; i < 10; i++) {
            val host = createUser("Host");
            val room = lobby.host(host, "Practice");
            lobby.addBot(room.id(), host, BotPreset.STEADY, null);
            games.add(room.id());
        }
        val bot = seat(lobby.room(games.getFirst()), 2).userId();
        assertTrue(games.stream().allMatch(game -> seat(lobby.room(game), 2).userId().equals(bot)));

        val host = createUser("Host");
        val game = lobby.practice(host, "Practice", null);
        won(game.id());
        val rematch = lobby.rematch(game.id(), host);

        assertEquals(3, rematch.players().size());
        assertEquals(2, rematch.players().stream().filter(player -> player.bot() != null).count());
    }

    @Test
    void nobodyCanTakeABotsName() {
        val listed = profiles.list().stream().map(ProfileStore.Listed::name).toList();
        assertTrue(listed.stream().noneMatch(name -> name.matches("(Steady|Bold|Wary|Rookie) Bot \\d")));
        val user = createUser("Gaeta");

        assertThrows(DuplicateKeyException.class,
                () -> users.update(user, "rookie bot 4", JsonNodeFactory.instance.objectNode()));
    }

    private record Running(UUID id, List<UUID> users) {
    }

    private Running runningGame(int players) {
        val names = List.of("Adama", "Roslin", "Starbuck", "Apollo", "Tigh", "Helo", "Athena");
        val people = new ArrayList<UUID>();
        people.add(createUser(names.getFirst()));
        val room = lobby.host(people.getFirst(), "Galactica");
        for (int i = 1; i < players; i++) {
            people.add(createUser(names.get(i)));
            lobby.join(room.id(), people.getLast(), Role.PLAYER);
        }
        lobby.start(room.id(), people.getFirst());
        return new Running(room.id(), people);
    }

    private Running gameOfOneAndBots() {
        val host = createUser("Laura");
        val room = lobby.host(host, "Practice");
        lobby.addBot(room.id(), host, BotPreset.STEADY, null);
        lobby.addBot(room.id(), host, BotPreset.BOLD, null);
        lobby.start(room.id(), host);
        return new Running(room.id(), List.of(host));
    }

    private UUID createUserIn(UUID game) {
        val user = createUser("Dualla");
        lobby.join(game, user, Role.OBSERVER);
        return user;
    }

    private static Participant seat(Room room, int seat) {
        return room.players().stream().filter(player -> player.playerNumber() == seat).findFirst().orElseThrow();
    }

    private static List<Integer> seatsOf(Room room) {
        return room.players().stream().map(Participant::playerNumber).toList();
    }

    private static List<SeatHolder> history(Room room, int seat) {
        return room.seatHistory().stream().filter(holder -> holder.playerNumber() == seat).toList();
    }

    private static void assertRefused(Runnable call) {
        assertThrows(ResponseStatusException.class, call::run);
    }
}
