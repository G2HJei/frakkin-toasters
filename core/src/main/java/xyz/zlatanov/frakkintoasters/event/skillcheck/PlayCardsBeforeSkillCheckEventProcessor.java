package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.HashSet;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.ENGINEERING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;

public class PlayCardsBeforeSkillCheckEventProcessor extends EventProcessor<PlayCardsBeforeSkillCheckEvent> {

    @Override
    protected boolean isValid() {
        if (!holdsSkillCards(event.skillCards())) {
            return false;
        }
        if (!event.skillCards().isEmpty() && !player.isHuman()) {
            return false; // revealed Cylons can't use the abilities of Skill Cards (rules 6.1.2.3, 6.2.1)
        }
        if (!event.skillCards().isEmpty() && game.onMission()) {
            return false; // no card ability touches a mission (rule 9.9.3.1)
        }
        val playableBeforeSkillCheck = event.skillCards().stream()
                .allMatch(card -> canPlay(game, card.type()));
        val noDuplicates = event.skillCards().size() == new HashSet<>(event.skillCards()).size();
        val recklessAndRestoreOrderCards = event.skillCards().stream()
                .filter(c -> c.type().recklessOrRestoreOrder())
                .count();
        return playableBeforeSkillCheck
                && noDuplicates
                && recklessAndRestoreOrderCards <= 1;
    }

    @Override
    public Followup process() {
        ops.skillCheck().playBeforeSkillCheck(event.playerNumber(), event.skillCards());
        return Followup.NONE;
    }

    /**
     * Whether a card is played before the active check: one of those cards, unless all it does is count a color
     * positive that the check names already.
     */
    public static boolean canPlay(GameView game, SkillCardType type) {
        if (!type.playableBeforeSkillCheck()) {
            return false;
        }
        return switch (type) {
            // Engineering cards count positive
            case SCIENTIFIC_RESEARCH -> !names(game, ENGINEERING);
            // Treachery cards count positive, which the "Airlock" names. Its Reckless draw goes with it.
            case AT_ANY_COST -> !names(game, TREACHERY);
            default -> true;
        };
    }

    private static boolean names(GameView game, SkillCardColor color) {
        return game.activeSkillCheck().type().skillCheckColors().contains(color);
    }
}
