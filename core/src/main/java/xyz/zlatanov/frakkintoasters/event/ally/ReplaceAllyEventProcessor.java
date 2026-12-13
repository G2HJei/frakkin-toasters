package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class ReplaceAllyEventProcessor extends EventProcessor<ReplaceAllyEvent> {

    /**
     * @return the Cylon players who hold the most trauma, from the current player on, none when no Cylon holds any. A
     * "Cylon player" is one who isn't human (choices.md)
     */
    static List<Integer> mostTraumaCylons(GameView game) {
        val cylons = playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(p -> p.character() != null && !p.isHuman() && !p.trauma().isEmpty())
                .toList();
        val most = cylons.stream().mapToInt(p -> p.trauma().size()).max().orElse(0);
        return cylons.stream().filter(p -> p.trauma().size() == most).map(PlayerView::number).toList();
    }

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    // The Cylon with the most trauma draws it and puts a token of his on it, the current player picking among tied
    // ones; with none, the current player draws it with an unseen pool token (rule 7.5.1). In the Crossroads phase, the
    // player whose card resolves is the current player here (choices.md).
    @Override
    public Followup process() {
        val current = game.decidingPlayerNumber();
        val drawers = mostTraumaCylons(game);
        if (drawers.isEmpty()) {
            return single(new DrawAllyEvent(current, false));
        }
        if (drawers.size() == 1) {
            return single(new DrawAllyEvent(drawers.getFirst(), true));
        }
        return one(drawers.stream().map(drawer -> new ChooseAllyDrawerEvent(current, drawer)).toArray(Event[]::new));
    }
}
