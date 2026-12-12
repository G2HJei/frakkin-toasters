package xyz.zlatanov.frakkintoasters.state.ally;

// Why a drawn Ally Card leaves the game instead of coming into play (rule 8.3.6.1; choices.md).
public enum AllySkip {
    CHARACTER_IN_PLAY,
    CHARACTER_EXECUTED,
    LOCATION_GONE
}
