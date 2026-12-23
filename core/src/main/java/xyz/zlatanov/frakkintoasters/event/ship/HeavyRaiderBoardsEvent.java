package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.Event;

// The centurions of a heavy raider at a viper launch icon board Galactica: the current player's choice of which do when
// there are too few centurions for all of them (rules 11.5.3 and 13.4)
public record HeavyRaiderBoardsEvent(int heavyRaiderId) implements Event {
}
