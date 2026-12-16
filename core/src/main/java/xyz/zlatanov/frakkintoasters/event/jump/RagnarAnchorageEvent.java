package xyz.zlatanov.frakkintoasters.event.jump;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// "Ragnar Anchorage": "The Admiral may repair up to 3 vipers and 1 raptor. These ships may be damaged or even destroyed."
// The Admiral's choice of how many, offered as options beside a NoOpEvent.
//
// @param vipers  1 to 3, Mark VIIs and assault raptors among them (rule 11.3.2.2), or none
// @param raptors 1, or none
public record RagnarAnchorageEvent(int playerNumber, int vipers, int raptors) implements PlayerEvent {
}
