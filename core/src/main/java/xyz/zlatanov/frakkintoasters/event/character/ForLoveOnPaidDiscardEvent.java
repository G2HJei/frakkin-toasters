package xyz.zlatanov.frakkintoasters.event.character;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FOR_LOVE;

// "For Love" on a cost another player pays in the cards he named, e.g. "Selfish"'s: she draws 1 Treachery card and he
// keeps 1 of those cards.
@Source(ability = FOR_LOVE)
public record ForLoveOnPaidDiscardEvent(int playerNumber, int discarderPlayerNumber, List<SkillCard> cards)
        implements PlayerEvent {
}
