package xyz.zlatanov.frakkintoasters.state.ally;

import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

/**
 * The ally the current player encountered this turn, and the token it revealed (rule 8.3.6).
 *
 * @param token null when the ally held none, which resolves neither result
 */
public record AllyEncounter(AllyCard card, TraumaToken token) {
}
