package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * The participants' auto-pass toggles ({@code participant.auto_pass}, which {@code Participants.add} copies from the
 * user's defaults): a seat's are its player's, and a sandbox's one row is every seat's.
 */
@Repository
@RequiredArgsConstructor
public class PassSettings {

    private final JdbcClient jdbc;

    /**
     * @param shared a sandbox's: one user's toggles for every seat
     * @param bySeat the toggles of each seat that has a player
     */
    public record Seats(boolean shared, Map<Integer, PassModes> bySeat) {
    }

    public Seats load(UUID gameBundleId, int playerCount) {
        val sandbox = jdbc.sql("SELECT mode FROM game_bundle WHERE id = :game")
                .param("game", gameBundleId)
                .query(String.class)
                .optional()
                .filter("SANDBOX"::equals)
                .isPresent();
        if (sandbox) {
            val modes = jdbc.sql("SELECT auto_pass::text FROM participant WHERE game_bundle_id = :game LIMIT 1")
                    .param("game", gameBundleId)
                    .query(String.class)
                    .optional()
                    .map(PassSettings::read)
                    .orElse(PassModes.NONE);
            val bySeat = new HashMap<Integer, PassModes>();
            IntStream.rangeClosed(1, playerCount).forEach(seat -> bySeat.put(seat, modes));
            return new Seats(true, bySeat);
        }
        val bySeat = new HashMap<Integer, PassModes>();
        jdbc.sql("""
                        SELECT player_number, auto_pass::text AS auto_pass FROM participant
                        WHERE game_bundle_id = :game AND player_number IS NOT NULL""")
                .param("game", gameBundleId)
                .query((row, ignored) -> bySeat.put(row.getInt("player_number"), read(row.getString("auto_pass"))))
                .list();
        return new Seats(false, bySeat);
    }

    // the holder of the seat, or a sandbox's user for any seat
    public Optional<UUID> holder(UUID gameBundleId, int seat, boolean shared) {
        return jdbc.sql(shared
                        ? "SELECT user_id FROM participant WHERE game_bundle_id = :game LIMIT 1"
                        : "SELECT user_id FROM participant WHERE game_bundle_id = :game AND player_number = :seat")
                .param("game", gameBundleId)
                .param("seat", seat)
                .query(UUID.class)
                .optional();
    }

    public Optional<PassModes> of(UUID gameBundleId, UUID userId) {
        return jdbc.sql("SELECT auto_pass::text FROM participant WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .query(String.class)
                .optional()
                .map(PassSettings::read);
    }

    public void save(UUID gameBundleId, UUID userId, PassModes modes) {
        jdbc.sql("UPDATE participant SET auto_pass = :modes::jsonb WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("modes", write(modes))
                .update();
    }

    /**
     * A stored toggle that this version doesn't know, or a mode it can't read, asks: the catalog may have lost it.
     */
    public static PassModes read(String json) {
        val node = JournalCodec.parse(json);
        val modes = new LinkedHashMap<String, PassMode>();
        if (node != null && node.isObject()) {
            for (val entry : node.properties()) {
                val mode = modeOf(entry.getValue());
                if (PassToggles.isKnown(entry.getKey()) && mode != null) {
                    modes.put(entry.getKey(), mode);
                }
            }
        }
        return new PassModes(modes);
    }

    /**
     * What a client sends: every toggle has to be one of the catalog, with a mode it takes.
     */
    public static PassModes validated(JsonNode node) {
        if (node == null || !node.isObject()) {
            throw new CodecException("The auto-pass toggles are an object of toggles and their modes");
        }
        val modes = new LinkedHashMap<String, PassMode>();
        for (val entry : node.properties()) {
            if (!PassToggles.isKnown(entry.getKey())) {
                throw new CodecException("No auto-pass toggle " + entry.getKey());
            }
            val mode = modeOf(entry.getValue());
            if (mode == null) {
                throw new CodecException("The toggle " + entry.getKey() + " needs one of " + PassToggles.modesOf(entry.getKey()));
            }
            if (!PassToggles.allows(entry.getKey(), mode)) {
                throw new CodecException("The toggle " + entry.getKey() + " takes no " + mode);
            }
            modes.put(entry.getKey(), mode);
        }
        return new PassModes(modes);
    }

    /**
     * A user's defaults, as {@link #validated}: each asks or passes for good, as a "Pass once" is for one game's toggles.
     */
    public static PassModes validatedDefaults(JsonNode node) {
        val modes = validated(node);
        for (val entry : modes.modes().entrySet()) {
            if (entry.getValue() == PassMode.PASS_ONCE) {
                throw new CodecException("The default of " + entry.getKey() + " needs ASK or PASS: PASS_ONCE is for a game");
            }
        }
        return modes;
    }

    public static String write(PassModes modes) {
        return JournalCodec.stringify(json(modes));
    }

    // sorted, so the same toggles are the same JSON
    public static JsonNode json(PassModes modes) {
        val node = JsonNodeFactory.instance.objectNode();
        new TreeMap<>(modes.modes()).forEach((toggle, mode) -> node.put(toggle, mode.name()));
        return node;
    }

    private static PassMode modeOf(JsonNode value) {
        if (value == null || !value.isString()) {
            return null;
        }
        try {
            return PassMode.valueOf(value.stringValue());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
