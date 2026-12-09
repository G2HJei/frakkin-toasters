package xyz.zlatanov.frakkintoasters.engine.pass;

import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

/**
 * The cards a seat may choose now to put into the skill check under way once he is asked: his decision, queued after
 * another player's input, and the cards the engine answers it with (none until he chose some).
 */
public record CardsAhead(PlayerDecisionEvent<?> decision, List<SkillCard> cards) {

    public CardsAhead {
        cards = List.copyOf(cards);
    }
}
