package xyz.zlatanov.frakkintoasters.event.player;

// How a player has to discard Skill Cards, for the abilities that make him discard fewer ("Deceitful", "For Love").
public enum DiscardKind {
    CHOSEN,
    AT_ONCE, // chosen at the same time as other players choose theirs (SimultaneousDiscards)
    RANDOM,
    HEADSTRONG, // a choice that "Headstrong" makes random
    HAND, // his whole hand, the count isn't used
    DOWN_TO // all but the count: he keeps that many
}
