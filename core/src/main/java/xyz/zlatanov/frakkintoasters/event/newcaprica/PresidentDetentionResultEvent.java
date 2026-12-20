package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.Title;

// After the die roll for a Quorum Card played on New Caprica: on 3 or less its President goes to "Detention".
@Source(title = Title.PRESIDENT)
public record PresidentDetentionResultEvent(int playerNumber) implements PlayerEvent {
}
