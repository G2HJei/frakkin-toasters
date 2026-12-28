package xyz.zlatanov.frakkintoasters.backend.wire;

import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.InterimProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The messages of the game socket as records, so the wire schema lists them: {@code Messages} and
 * {@code GameSocketHandler} write and read them with these fields.
 */
public final class WireMessages {

    private WireMessages() {
    }

    public sealed interface ServerMessage {
    }

    public record GameMessage(String token, GameProjection game) implements ServerMessage {
    }

    /**
     * @param interim the games inside the update, so the table shows each line with its game: the one it ends with comes
     *                with the GameMessage that follows
     */
    public record UpdateMessage(LiveUpdateProjection update, List<InterimProjection> interim) implements ServerMessage {
    }

    public record LogMessage(LiveUpdateProjection log) implements ServerMessage {
    }

    public record RejectedMessage(String reason, String message) implements ServerMessage {
    }

    public record PongMessage() implements ServerMessage {
    }

    public record ReportMessage(GameReport report) implements ServerMessage {
    }

    public record ChatMessage(Chat.ChatLine message) implements ServerMessage {
    }

    /**
     * @param names    the writers of the messages by user id, each once
     * @param lastSeen when the user was last there before this connection, none when he isn't in the game: what was said
     *                 since is new to him
     */
    public record ChatLogMessage(List<Chat.ChatLine> messages, Map<String, String> names, String lastSeen)
            implements ServerMessage {
    }

    public record ChatRejectedMessage(String message) implements ServerMessage {
    }

    public record RoomMessage(Lobby.Room room) implements ServerMessage {
    }

    // why the room's command of this connection was refused
    public record RefusedMessage(String message) implements ServerMessage {
    }

    public record ProblemReportedMessage(long id) implements ServerMessage {
    }

    public record ProblemRefusedMessage(String message) implements ServerMessage {
    }

    // the player's own notes in this game: at the table's connection, and after each save
    public record NotesMessage(String text) implements ServerMessage {
    }

    public record NotesRefusedMessage(String message) implements ServerMessage {
    }

    // what each seat of a live game has left: the connection's own exactly, the others' as everyone may know it
    public record ClockMessage(List<SeatTime> seats) implements ServerMessage {
    }

    /**
     * @param left in milliseconds
     */
    public record SeatTime(int playerNumber, long left) {
    }

    // what the bot answered for a sandbox's asked seat, and why
    public record BotAnsweredMessage(String policy, String reason) implements ServerMessage {
    }

    public sealed interface ClientMessage {
    }

    /**
     * The player's auto-pass toggles in this game, by toggle (a missing one asks). The server sends them at the table's
     * connection and after each change; the client sends them all when he changes one, without a token: they are a
     * setting, not an answer.
     */
    public record AutoPassMessage(Map<String, PassMode> modes) implements ServerMessage, ClientMessage {
    }

    /**
     * The cards the player puts into the skill check under way once he is asked, chosen while the players before him
     * decide: his answer as he would submit it, or none to take them back. No token: a setting, not an answer.
     */
    public record CardsAheadMessage(Event event) implements ClientMessage {
    }

    /**
     * @param active the user used the page since the last ping: a connection whose user doesn't closes after a while
     */
    public record PingMessage(boolean active) implements ClientMessage {
    }

    public record SayMessage(String text) implements ClientMessage {
    }

    public record StatusMessage() implements ClientMessage {
    }

    public record HistoryMessage() implements ClientMessage {
    }

    public record SubmitMessage(String token, Event event) implements ClientMessage {
    }

    public record ChooseMessage(String token, int option) implements ClientMessage {
    }

    public record UndoMessage(String token) implements ClientMessage {
    }

    // the host has the log name whom a secret pause waits for
    public record RevealWaitedForMessage(String token) implements ClientMessage {
    }

    // a sandbox's user lets the bot answer the asked seat once
    public record BotAnswerMessage(String token) implements ClientMessage {
    }

    public record InjectMessage(String token, Event event) implements ClientMessage {
    }

    public record JoinMessage(Lobby.Role as) implements ClientMessage {
    }

    // toBot: a bot of the preset (the default one when null) takes the seat he leaves
    public record LeaveMessage(boolean toBot, BotPreset preset) implements ClientMessage {
    }

    public record StartMessage() implements ClientMessage {
    }

    public record KickMessage(UUID userId, boolean ban) implements ClientMessage {
    }

    public record CancelMessage() implements ClientMessage {
    }

    public record TakeSeatMessage(int playerNumber) implements ClientMessage {
    }

    // the host seats a bot of the preset (the default one when null): in the seat given, or the next free or vacant one
    public record AddBotMessage(BotPreset preset, Integer playerNumber) implements ClientMessage {
    }

    public record RemoveBotMessage(int playerNumber) implements ClientMessage {
    }

    // playerNumber 0 for an abandon and for extra time
    public record VoteMessage(Seats.VoteKind kind, int playerNumber) implements ClientMessage {
    }

    public record WithdrawVoteMessage(Seats.VoteKind kind, int playerNumber) implements ClientMessage {
    }

    public record RematchMessage() implements ClientMessage {
    }

    // the host's pick of the Objective Card in the lobby
    public record ObjectiveMessage(ObjectiveCard objective) implements ClientMessage {
    }

    // the host's pick of the options in the lobby, all of them at once
    public record OptionsMessage(GameOptions options) implements ClientMessage {
    }

    // the host's pick of the game type in the lobby, with what each player of a live game has for the whole of it
    public record PaceMessage(Pace pace, int minutesPerPlayer) implements ClientMessage {
    }

    // the host's pick of who starts as a Cylon, in the lobby of a practice game: null for nobody
    public record StartingCylonMessage(Integer playerNumber) implements ClientMessage {
    }

    // how many of the lobby's seats the host closes, its highest free ones: 0 opens them all
    public record CloseSeatsMessage(int count) implements ClientMessage {
    }

    // "Report a problem" at the table
    public record ReportProblemMessage(String text) implements ClientMessage {
    }

    // all of the player's notes, in place of those he saved before
    public record SaveNotesMessage(String text) implements ClientMessage {
    }

    public static final java.util.Map<Class<?>, String> TYPES = java.util.Map.ofEntries(
            java.util.Map.entry(GameMessage.class, "game"),
            java.util.Map.entry(UpdateMessage.class, "update"),
            java.util.Map.entry(LogMessage.class, "log"),
            java.util.Map.entry(RejectedMessage.class, "rejected"),
            java.util.Map.entry(PongMessage.class, "pong"),
            java.util.Map.entry(ReportMessage.class, "report"),
            java.util.Map.entry(ChatMessage.class, "chat"),
            java.util.Map.entry(ChatLogMessage.class, "chatLog"),
            java.util.Map.entry(ChatRejectedMessage.class, "chatRejected"),
            java.util.Map.entry(RoomMessage.class, "room"),
            java.util.Map.entry(RefusedMessage.class, "refused"),
            java.util.Map.entry(ProblemReportedMessage.class, "problemReported"),
            java.util.Map.entry(ProblemRefusedMessage.class, "problemRefused"),
            java.util.Map.entry(NotesMessage.class, "notes"),
            java.util.Map.entry(NotesRefusedMessage.class, "notesRefused"),
            java.util.Map.entry(ClockMessage.class, "clock"),
            java.util.Map.entry(BotAnsweredMessage.class, "botAnswered"),
            java.util.Map.entry(AutoPassMessage.class, "autoPass"),
            java.util.Map.entry(CardsAheadMessage.class, "cardsAhead"),
            java.util.Map.entry(PingMessage.class, "ping"),
            java.util.Map.entry(SayMessage.class, "say"),
            java.util.Map.entry(StatusMessage.class, "status"),
            java.util.Map.entry(HistoryMessage.class, "history"),
            java.util.Map.entry(SubmitMessage.class, "submit"),
            java.util.Map.entry(ChooseMessage.class, "choose"),
            java.util.Map.entry(UndoMessage.class, "undo"),
            java.util.Map.entry(RevealWaitedForMessage.class, "revealWaitedFor"),
            java.util.Map.entry(BotAnswerMessage.class, "botAnswer"),
            java.util.Map.entry(InjectMessage.class, "inject"),
            java.util.Map.entry(JoinMessage.class, "join"),
            java.util.Map.entry(LeaveMessage.class, "leave"),
            java.util.Map.entry(StartMessage.class, "start"),
            java.util.Map.entry(KickMessage.class, "kick"),
            java.util.Map.entry(CancelMessage.class, "cancel"),
            java.util.Map.entry(TakeSeatMessage.class, "takeSeat"),
            java.util.Map.entry(AddBotMessage.class, "addBot"),
            java.util.Map.entry(RemoveBotMessage.class, "removeBot"),
            java.util.Map.entry(VoteMessage.class, "vote"),
            java.util.Map.entry(WithdrawVoteMessage.class, "withdrawVote"),
            java.util.Map.entry(RematchMessage.class, "rematch"),
            java.util.Map.entry(ObjectiveMessage.class, "objective"),
            java.util.Map.entry(OptionsMessage.class, "options"),
            java.util.Map.entry(PaceMessage.class, "pace"),
            java.util.Map.entry(StartingCylonMessage.class, "startingCylon"),
            java.util.Map.entry(CloseSeatsMessage.class, "closeSeats"),
            java.util.Map.entry(ReportProblemMessage.class, "reportProblem"),
            java.util.Map.entry(SaveNotesMessage.class, "saveNotes"));

}
