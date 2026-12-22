package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;

// A game option (GameOptions.playersBanCharacters): before the characters are chosen, the players take turns to ban one
// each, clockwise from the first player, until there are as many characters left as players.
public record BanCharacterEvent(int playerNumber, Character character) implements PlayerEvent {
}
