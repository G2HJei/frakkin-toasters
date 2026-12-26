package xyz.zlatanov.frakkintoasters.engine.pass;

/**
 * What a toggle does with an offer it covers: ask the player, or pass. {@link #PASS_ONCE}, which asks again after, is
 * only {@link PassToggles#CARDS_INTO_CHECK}'s, and {@link #KEEP_FIRST} only {@link PassToggles#TIEBREAK_POLICY}'s, which
 * passes nothing but keeps a card.
 */
public enum PassMode {
    ASK,
    PASS_ONCE,
    PASS,
    KEEP_FIRST
}
