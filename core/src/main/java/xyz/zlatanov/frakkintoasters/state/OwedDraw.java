package xyz.zlatanov.frakkintoasters.state;

/**
 * The Skill Cards a player draws, of the colors he picks at the same time as others pick theirs.
 *
 * @param optional he "may draw" them: all or none
 */
public record OwedDraw(int count, boolean optional) {
}
