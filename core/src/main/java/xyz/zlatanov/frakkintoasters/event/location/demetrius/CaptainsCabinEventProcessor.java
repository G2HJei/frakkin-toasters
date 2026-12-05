package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class CaptainsCabinEventProcessor extends LocationActionProcessor<CaptainsCabinEvent> {

    // Treachery too, as "Consolidate Power" may draw it.
    public static boolean canAct(GameView game, PlayerView player) {
        return Arrays.stream(SkillCardColor.values()).anyMatch(color -> game.decks().skillCardsLeft(color) > 0);
    }

    @Override
    protected boolean isValidAction() {
        return event.color() != null && game.decks().skillCardsLeft(event.color()) > 0;
    }

    // From the current player clockwise, while the deck has a card left (rule 13.4).
    @Override
    protected Followup act() {
        for (val drawer : playersFrom(game, game.turn().currentPlayerNumber())) {
            if (game.decks().skillCardsLeft(event.color()) > 0) {
                ops.player(drawer.number()).drawSkillCards(event.color());
            }
        }
        return NONE;
    }
}
