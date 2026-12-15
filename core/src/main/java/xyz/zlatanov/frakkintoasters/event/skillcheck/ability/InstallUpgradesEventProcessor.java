package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.Collections;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.ENGINEERING;

public class InstallUpgradesEventProcessor extends EventProcessor<InstallUpgradesEvent> {

    @Override
    public Followup process() {
        // No card is drawn from a deck whose draw and discard piles are empty (FAQ, rule 8.2.2.5).
        val cards = Math.min(event.skillCheckPassed() ? 2 : 1, game.decks().skillCardsLeft(ENGINEERING));
        ops.player(game.turn().currentPlayerNumber()).drawSkillCards(Collections.nCopies(cards, ENGINEERING));
        return Followup.NONE;
    }
}
