package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;

// A game option (GameOptions.bansPerPlayer): before the characters are chosen, the players take turns to ban one,
// clockwise from the first player, until each has banned that many or there are only as many characters left as players.
public record BanCharacterEvent(int playerNumber, Character character) implements PlayerEvent {
}
