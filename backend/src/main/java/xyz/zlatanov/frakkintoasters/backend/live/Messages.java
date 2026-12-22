package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLine;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLog;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.Frames;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.GameMessage;
import xyz.zlatanov.frakkintoasters.backend.game.SeatClock;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.journal.WireCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Room;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.InterimProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class Messages {

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private final WireCodec  codec;
    private final JsonMapper json;

    public List<String> of(Frames frames) {
        val messages = new ArrayList<String>();
        if (frames.update() != null) {
            messages.add(update(frames.update(), frames.interim()));
        }
        if (frames.game() != null) {
            messages.add(game(frames.game()));
        }
        if (frames.log() != null) {
            messages.add(log(frames.log()));
        }
        if (frames.report() != null) {
            messages.add(report(frames.report()));
        }
        return messages;
    }

    public String game(GameMessage game) {
        val message = NODES.objectNode();
        message.put("type", "game");
        message.put("token", game.token());
        message.set("game", codec.game(game.game()));
        return JournalCodec.stringify(message);
    }

    public String update(LiveUpdateProjection update, List<InterimProjection> interim) {
        val message = NODES.objectNode();
        message.put("type", "update");
        message.set("update", codec.update(update));
        if (!interim.isEmpty()) {
            message.set("interim", codec.interim(interim));
        }
        return JournalCodec.stringify(message);
    }

    public String report(GameReport report) {
        val message = NODES.objectNode();
        message.put("type", "report");
        message.set("report", codec.report(report));
        return JournalCodec.stringify(message);
    }

    public String log(LiveUpdateProjection log) {
        val message = NODES.objectNode();
        message.put("type", "log");
        message.set("log", codec.update(log));
        return JournalCodec.stringify(message);
    }

    // as Spring's JsonMapper writes it, as the REST answers are: the page reads it as the Room of api/queries.ts
    public String room(Room room) {
        val message = NODES.objectNode();
        message.put("type", "room");
        message.set("room", json.valueToTree(room));
        return JournalCodec.stringify(message);
    }

    public String chat(ChatLine line) {
        val message = NODES.objectNode();
        message.put("type", "chat");
        message.set("message", codec.values().write(line, ChatLine.class));
        return JournalCodec.stringify(message);
    }

    /**
     * @param lastSeen when the connection's user was last there before it, null when he isn't in the game
     */
    public String chatLog(ChatLog log, Instant lastSeen) {
        val message = NODES.objectNode();
        message.put("type", "chatLog");
        message.setAll((ObjectNode) codec.values().write(log, ChatLog.class));
        if (lastSeen != null) {
            message.put("lastSeen", lastSeen.toString());
        }
        return JournalCodec.stringify(message);
    }

    public String chatRejected(String text) {
        val message = NODES.objectNode();
        message.put("type", "chatRejected");
        message.put("message", text);
        return JournalCodec.stringify(message);
    }

    public String pong() {
        val message = NODES.objectNode();
        message.put("type", "pong");
        return JournalCodec.stringify(message);
    }

    public String problemReported(long id) {
        val message = NODES.objectNode();
        message.put("type", "problemReported");
        message.put("id", id);
        return JournalCodec.stringify(message);
    }

    public String botAnswered(String policy, String reason) {
        val message = NODES.objectNode();
        message.put("type", "botAnswered");
        message.put("policy", policy);
        message.put("reason", reason);
        return JournalCodec.stringify(message);
    }

    public String problemRefused(String text) {
        val message = NODES.objectNode();
        message.put("type", "problemRefused");
        message.put("message", text);
        return JournalCodec.stringify(message);
    }

    public String notes(String text) {
        val message = NODES.objectNode();
        message.put("type", "notes");
        message.put("text", text);
        return JournalCodec.stringify(message);
    }

    public String notesRefused(String text) {
        val message = NODES.objectNode();
        message.put("type", "notesRefused");
        message.put("message", text);
        return JournalCodec.stringify(message);
    }

    public String autoPass(PassModes modes) {
        val message = NODES.objectNode();
        message.put("type", "autoPass");
        message.set("modes", PassSettings.json(modes));
        return JournalCodec.stringify(message);
    }

    public String clock(SeatClock clock, Viewer viewer) {
        val times = clock.seenBy(viewer);
        val message = NODES.objectNode();
        message.put("type", "clock");
        val seats = message.putArray("seats");
        for (int seat = 1; seat <= times.size(); seat++) {
            seats.addObject().put("playerNumber", seat).put("left", times.get(seat - 1));
        }
        return JournalCodec.stringify(message);
    }

    public String refused(String text) {
        val message = NODES.objectNode();
        message.put("type", "refused");
        message.put("message", text);
        return JournalCodec.stringify(message);
    }

    public String rejected(Rejected rejected) {
        return rejected(rejected.reason().name(), rejected.message());
    }

    public String rejected(String reason, String text) {
        val message = NODES.objectNode();
        message.put("type", "rejected");
        message.put("reason", reason);
        message.put("message", text);
        return JournalCodec.stringify(message);
    }
}
