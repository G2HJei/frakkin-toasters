package xyz.zlatanov.frakkintoasters.backend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

/**
 * The context, and with it the database, is shared by the tests, so each test makes its own users and games. A name is
 * one user's, so a user's name is the one given with a suffix of its own.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
public abstract class BackendTest {

    @Autowired
    protected JdbcClient jdbc;

    protected UUID createUser(String name) {
        var id = UUID.randomUUID();
        jdbc.sql("INSERT INTO app_user (id, name) VALUES (:id, :name)")
                .param("id", id)
                .param("name", name + " " + id.toString().substring(0, 6))
                .update();
        return id;
    }

    /** The rows of a game its players won, which the lists and a rematch read: its engine knows nothing of it. */
    protected void won(UUID game) {
        jdbc.sql("UPDATE game_bundle SET status = 'FINISHED', end_reason = 'WON', winner_team = 'HUMANS', ended_at = now() WHERE id = :id")
                .param("id", game)
                .update();
    }
}
