package xyz.zlatanov.frakkintoasters.engine.pass;

/**
 * What a toggle does with an offer it covers: ask the player, pass once and ask again after, or always pass.
 * {@link #KEEP_FIRST} is only {@link PassToggles#TIEBREAK_POLICY}'s, which passes nothing but keeps a card.
 */
public enum PassMode {
    ASK,
    PASS_ONCE,
    PASS,
    KEEP_FIRST
}
