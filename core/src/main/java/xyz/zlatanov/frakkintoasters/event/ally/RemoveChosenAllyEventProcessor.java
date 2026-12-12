package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval.CHARACTER_CHOSEN;

public class RemoveChosenAllyEventProcessor extends EventProcessor<RemoveChosenAllyEvent> {

    /**
     * @return the ally on the board that stands for his character, in any version
     */
    public static Optional<AllyCard> allyOf(GameView game, PlayerView player) {
        if (game.objective() != ObjectiveCard.IONIAN_NEBULA || player.character() == null) {
            return Optional.empty();
        }
        return game.allies().inPlay().stream()
                .map(AllyInPlay::card)
                .filter(card -> card.characters().contains(player.character()))
                .findFirst();
    }

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA && player.character() != null;
    }

    // Queued when his character is chosen; nothing when the ally left the board meanwhile.
    @Override
    public Followup process() {
        val ally = allyOf(game, player);
        if (ally.isEmpty()) {
            return Followup.NONE;
        }
        ops.allies().remove(ally.get(), CHARACTER_CHOSEN);
        return Followup.single(new ReplaceAllyEvent());
    }
}
