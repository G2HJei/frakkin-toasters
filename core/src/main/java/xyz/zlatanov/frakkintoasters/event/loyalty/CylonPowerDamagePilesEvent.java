package xyz.zlatanov.frakkintoasters.event.loyalty;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// "Can damage Galactica" with Pegasus in play: the current player chooses, of the tokens the revealer draws, how many
// are Pegasus' and how many Galactica's (FAQ). The revealer then resolves 2 of them.
public record CylonPowerDamagePilesEvent(int playerNumber, int revealerPlayerNumber, int pegasusTokens)
        implements PlayerEvent {
}
