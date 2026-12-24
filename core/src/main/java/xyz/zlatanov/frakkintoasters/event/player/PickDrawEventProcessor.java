package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Collections;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;

public class PickDrawEventProcessor extends EventProcessor<PickDrawEvent> {

    @Override
    protected boolean isValid() {
        return new SkillCardDraw(game, player, event.drawLimit()).allows(event.selection());
    }

    @Override
    public Followup process() {
        val colors = SkillCardDraw.colorsOf(event.selection());
        ops.pickDraw(player.number(), colors);
        if (leavesEnoughForTheOthers(colors)) {
            ops.resolveDraw(player.number());
            ops.player(player.number()).drawSkillCards(colors);
        }
        return Followup.NONE;
    }

    // Whatever the others who wait for their cards draw yet. Who has picked may have to pick again, any color.
    private boolean leavesEnoughForTheOthers(List<SkillCardColor> colors) {
        val others = game.turn().owedDraws().entrySet().stream()
                .filter(owed -> owed.getKey() != player.number())
                .map(owed -> new SkillCardDraw(game, game.player(owed.getKey()), drawExactly(owed.getValue().count())))
                .toList();
        return colors.stream()
                .distinct()
                .allMatch(color -> Collections.frequency(colors, color) + others.stream().mapToInt(other -> other.most(color)).sum()
                        <= game.decks().skillCardsLeft(color));
    }
}
