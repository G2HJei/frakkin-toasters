package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEventProcessor;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CHANGE_OF_PLANS;

public class KeepChangeOfPlansEventProcessor extends EventProcessor<KeepChangeOfPlansEvent> {

    /**
     * @return the "Change of Plans" in the open window that changes the same pass as "Intolerant" may
     */
    static Optional<PlayedInterruptCard> besideIntolerant(GameView game) {
        return game.turn().windowCards().stream()
                .filter(card -> card.card().type() == CHANGE_OF_PLANS)
                .filter(ignored -> IntolerantEventProcessor.user(game).isPresent())
                .findFirst();
    }

    static boolean played(GameView game, int playerNumber) {
        val card = besideIntolerant(game);
        return card.isPresent() && card.get().playerNumber() == playerNumber;
    }

    @Override
    protected boolean isValid() {
        return played(game, player.number());
    }

    @Override
    public Followup process() {
        return one(new OrderChangeOfPlansEvent(false), new OrderChangeOfPlansEvent(true));
    }
}
