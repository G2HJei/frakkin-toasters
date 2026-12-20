package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.character.Character;

// The President's Title Card: "When you play a Quorum Card while on a New Caprica location, roll a die. If 3 or less, you
// are sent to "Detention"" (rule 9.8.2.1).
// president: who played the card, whom the card itself may have executed since.
@Source(title = Title.PRESIDENT)
public record PresidentDetentionRollEvent(int playerNumber, Character president) implements PlayerEvent {
}
