package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.notes.PlayerNotes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class NotesLiveTest {

    @LocalServerPort
    int port;

    private final List<TestClient> clients = new ArrayList<>();
    private final List<String>     names   = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void aPlayerKeepsHisNotesInEveryTabAndNobodyElseGetsThem() {
        val game = startedGame();
        val adama = clients.getFirst();
        val otherTab = new TestClient(port);
        clients.add(otherTab);
        otherTab.login(names.getFirst());
        otherTab.connect(game);
        assertEquals("", otherTab.nextNotes("notes"));

        adama.saveNotes("Roslin looked at Starbuck's card.\nShe says: human?");

        assertEquals("Roslin looked at Starbuck's card.\nShe says: human?", adama.nextNotes("notes"));
        assertEquals("Roslin looked at Starbuck's card.\nShe says: human?", otherTab.nextNotes("notes"));
        for (val other : clients.subList(1, 4)) {
            other.assertNoNotes();
        }

        adama.saveNotes("");
        assertEquals("", adama.nextNotes("notes"));
        adama.saveNotes("  Starbuck is a Cylon \n");
        assertEquals("  Starbuck is a Cylon \n", adama.nextNotes("notes"));
        adama.connect(game);
        assertEquals("  Starbuck is a Cylon \n", adama.nextNotes("notes"));
    }

    @Test
    void longerNotesAreRefusedAndTheSavedOnesStay() {
        val game = startedGame();
        val adama = clients.getFirst();
        val longest = "x".repeat(PlayerNotes.MAX_LENGTH);
        adama.saveNotes(longest);
        assertEquals(longest, adama.nextNotes("notes"));

        adama.saveNotes(longest + "x");

        assertEquals("Notes have at most 5000 characters", adama.nextNotes("notesRefused"));
        adama.connect(game);
        assertEquals(longest, adama.nextNotes("notes"));
    }

    // the notes are the user's, not the seat's
    @Test
    void whoeverTakesASeatDoesntReadTheNotesOfThePlayerBeforeHim() {
        val game = startedGame();
        val starbuck = clients.get(2);
        val dualla = clients.get(3);
        dualla.saveNotes("An observer has no mat");
        assertEquals("Only a player keeps notes", dualla.nextNotes("notesRefused"));
        starbuck.saveNotes("I am a Cylon");
        starbuck.nextNotes("notes");

        starbuck.leave();
        starbuck.awaitClose();
        starbuck.connect(game);
        starbuck.next("game");
        starbuck.assertNoNotes();
        dualla.takeSeat(3);
        dualla.awaitClose();
        dualla.connect(game);

        assertEquals("", dualla.nextNotes("notes"));
    }

    private UUID startedGame() {
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            val client = new TestClient(port);
            names.add(name + " " + UUID.randomUUID().toString().substring(0, 6));
            client.login(names.getLast());
            clients.add(client);
        }
        val game = TestClient.lobby("Notes", clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        TestClient.start(clients);
        for (val client : List.copyOf(clients)) {
            client.connect(game);
            client.next("game");
        }
        for (val player : clients.subList(0, 3)) {
            assertEquals("", player.nextNotes("notes"));
        }
        clients.get(3).assertNoNotes();
        return game;
    }
}
