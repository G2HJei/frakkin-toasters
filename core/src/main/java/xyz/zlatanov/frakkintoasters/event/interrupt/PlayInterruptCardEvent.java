package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

/**
 * A player's answer to an interrupt window he holds a card for: a card he plays, face down, or his ability on the window's
 * die roll, or neither to pass. Who has only an ability for the window answers with a {@link UseRollAbilityEvent}.
 *
 * @param cards                the card, or none. A game from before journal format 87 may hold one of each type
 * @param calculationsModifier +1 or -1 for a "Calculations" card, otherwise {@code null}
 * @param discard              the Skill Card "Hotshot" discards, otherwise {@code null}
 * @param result               the result "Longshot" chooses (1 to 8), otherwise {@code null}
 */
public record PlayInterruptCardEvent(int playerNumber, List<SkillCard> cards, Integer calculationsModifier,
                                     CharacterAbility ability, SkillCard discard, Integer result)
        implements PlayerEvent, SecretEvent {

    public static PlayInterruptCardEvent pass(int playerNumber) {
        return play(playerNumber);
    }

    public static PlayInterruptCardEvent play(int playerNumber, SkillCard... cards) {
        return new PlayInterruptCardEvent(playerNumber, List.of(cards), null, null, null, null);
    }

    public static PlayInterruptCardEvent play(int playerNumber, int calculationsModifier, SkillCard... cards) {
        return new PlayInterruptCardEvent(playerNumber, List.of(cards), calculationsModifier, null, null, null);
    }

    public PlayInterruptCardEvent with(CharacterAbility ability, SkillCard discard, Integer result) {
        return new PlayInterruptCardEvent(playerNumber, cards, calculationsModifier, ability, discard, result);
    }

    /**
     * @return the ability he uses, {@code null} for none
     */
    public UsedRollAbility usedAbility() {
        return ability == null ? null : new UsedRollAbility(playerNumber, ability, discard, result);
    }
}
