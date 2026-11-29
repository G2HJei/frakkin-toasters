package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Arrays;
import java.util.List;

// Secret: the engine skips a player without a card to play before the check, so whoever is asked holds one.
public record PlayCardsBeforeSkillCheckEvent(int playerNumber, List<SkillCard> skillCards) implements PlayerEvent, SecretEvent {

    public PlayCardsBeforeSkillCheckEvent(int playerNumber, SkillCard... skillCards) {
        this(playerNumber, Arrays.stream(skillCards).toList());
    }
}
