package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player discards random Skill Cards, e.g. "The current player discards 3 random Skill Cards."
// headstrong: he would have chosen them, but for "Headstrong".
public record DiscardRandomSkillCardsEvent(int playerNumber, int count, boolean headstrong) implements PlayerEvent {

    public DiscardRandomSkillCardsEvent(int playerNumber, int count) {
        this(playerNumber, count, false);
    }
}
