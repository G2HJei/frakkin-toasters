package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Execute the player's character, e.g. after passing the "Airlock" skill check (rule 7.1). The player of the executed
// character carries out the steps, so he is the player of the event.
// withoutMoraleLoss: the execution of a human costs no morale, as Anastasia "Dee" Dualla's "Emotionally Fragile" says.
// handDiscarded: "For Love" was asked about his hand's discard, which is done (FAQ).
// cylonToo: the effect names a Cylon player too, who ignores any other execution (rule 6.1.2.1): "Resistance HQ" and
// "Resistance Bombings" (rule A2.3.11.1).
// leftBehind: Galactica left him on New Caprica (rule 14.6), and the game ends, so he chooses no new character.
public record ExecuteEvent(int playerNumber, boolean withoutMoraleLoss, boolean handDiscarded, boolean cylonToo,
                           boolean leftBehind) implements PlayerEvent {

    public ExecuteEvent(int playerNumber) {
        this(playerNumber, false);
    }

    public ExecuteEvent(int playerNumber, boolean withoutMoraleLoss) {
        this(playerNumber, withoutMoraleLoss, false, false);
    }

    public ExecuteEvent(int playerNumber, boolean withoutMoraleLoss, boolean handDiscarded, boolean cylonToo) {
        this(playerNumber, withoutMoraleLoss, handDiscarded, cylonToo, false);
    }
}
