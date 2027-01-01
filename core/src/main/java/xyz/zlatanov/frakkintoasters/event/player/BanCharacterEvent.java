package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;

// One of a player's bans (OpenBansEvent). Nobody learns it before RevealBansEvent, so several may ban the same character.
public record BanCharacterEvent(int playerNumber, Character character) implements PlayerEvent, SecretEvent {
}
