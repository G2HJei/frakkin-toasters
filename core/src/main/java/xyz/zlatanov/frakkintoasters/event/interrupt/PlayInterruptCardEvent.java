package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

/**
 * A player's answer to an interrupt window: the cards he plays for it, face down, at most one of each type, or none to
 * pass.
 *
 * @param calculationsModifier +1 or -1 for the "Calculations" card among them, otherwise {@code null}
 */
public record PlayInterruptCardEvent(int playerNumber, List<SkillCard> cards, Integer calculationsModifier)
        implements PlayerEvent, SecretEvent {

    public static PlayInterruptCardEvent pass(int playerNumber) {
        return new PlayInterruptCardEvent(playerNumber, List.of(), null);
    }

    public static PlayInterruptCardEvent play(int playerNumber, SkillCard... cards) {
        return new PlayInterruptCardEvent(playerNumber, List.of(cards), null);
    }

    public static PlayInterruptCardEvent play(int playerNumber, int calculationsModifier, SkillCard... cards) {
        return new PlayInterruptCardEvent(playerNumber, List.of(cards), calculationsModifier);
    }
}
