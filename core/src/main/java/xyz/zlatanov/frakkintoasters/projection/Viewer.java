package xyz.zlatanov.frakkintoasters.projection;

public sealed interface Viewer {

    record PlayerViewer(int playerNumber) implements Viewer {
    }

    record Observer() implements Viewer {
    }

    /**
     * The one user of a sandbox, who plays every seat: he sees what everyone sees once the game has ended, plus the draw
     * piles in order, every input in full and every scope and fact as recorded.
     */
    record Sandbox() implements Viewer {
    }

    /**
     * Anyone else at a sandbox: he sees what its user sees, but answers nothing, so he is asked nothing either. The
     * input shows him whom the user answers for.
     */
    record SandboxObserver() implements Viewer {
    }

    static Viewer player(int playerNumber) {
        return new PlayerViewer(playerNumber);
    }

    static Viewer observer() {
        return new Observer();
    }

    static Viewer sandbox() {
        return new Sandbox();
    }

    static Viewer sandboxObserver() {
        return new SandboxObserver();
    }

    // a sandbox's user and its observers, as everyone once the game has ended
    default boolean seesEverything() {
        return this instanceof Sandbox || this instanceof SandboxObserver;
    }

    default boolean is(int playerNumber) {
        return this instanceof PlayerViewer(int number) && number == playerNumber;
    }
}
