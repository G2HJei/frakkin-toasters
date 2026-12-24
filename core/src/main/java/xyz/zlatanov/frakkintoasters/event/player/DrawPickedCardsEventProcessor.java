package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;

public class DrawPickedCardsEventProcessor extends EventProcessor<DrawPickedCardsEvent> {

    @Override
    public Followup process() {
        val owed = game.turn().owedDraws();
        val next = playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(player -> owed.containsKey(player.number()))
                .findFirst();
        if (next.isEmpty()) {
            ops.settleDraws();
            return Followup.NONE;
        }
        val number = next.get().number();
        ops.resolveDraw(number);
        return allOf(draw(next.get(), owed.get(number), selection(game.turn().pickedDraws().get(number))), single(event));
    }

    private Followup draw(PlayerView player, OwedDraw owed, Map<SkillCardColor, Integer> picked) {
        val draw = new SkillCardDraw(game, player, drawExactly(owed.count()));
        if (draw.allows(picked)) {
            return single(new DrawSkillCardsEvent(player.number(), picked));
        }
        return draw.nothingLeft() ? Followup.NONE : SimultaneousDraws.ask(player, owed);
    }

    private static Map<SkillCardColor, Integer> selection(List<SkillCardColor> colors) {
        val selection = new EnumMap<SkillCardColor, Integer>(SkillCardColor.class);
        colors.forEach(color -> selection.merge(color, 1, Integer::sum));
        return selection;
    }
}
