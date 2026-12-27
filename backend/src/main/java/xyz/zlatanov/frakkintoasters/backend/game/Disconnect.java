package xyz.zlatanov.frakkintoasters.backend.game;

/**
 * Why the server closes a user's connections to a game. After a seat change the client connects again at once, and the
 * handshake gives it the viewer of the new seat; the user who is out of the game stays closed, and his page says why.
 */
public enum Disconnect {
    // a seat taken, left or voted out, the start that numbers the seats, or an observer who joined a running game
    SEAT_CHANGED,
    // an observer who left
    LEFT,
    REMOVED,
    BANNED,
    // the host canceled the lobby: everyone's connection closes
    CANCELLED,
    // its players abandoned the game, or its user the sandbox: everyone's
    ABANDONED,
    // a lobby that never started, or a game nobody plays (housekeeping's Cleanup): everyone's
    DELETED
}
