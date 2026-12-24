package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.List;

public class DrawSkillCardsEventProcessor extends EventProcessor<DrawSkillCardsEvent> {

    @Override
    public boolean isValid() {
        return new SkillCardDraw(game, player, event.drawLimit()).allows(event.selection());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).drawSkillCards(SkillCardDraw.colorsOf(event.selection()));
        return Followup.NONE;
    }

    public static boolean inSkillSet(Character character, List<SkillCardColor> colors) {
        return SkillCardDraw.inSkillSet(character, colors);
    }
}
