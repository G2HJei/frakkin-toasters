package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class CrossroadsPhaseEventProcessor extends EventProcessor<CrossroadsPhaseEvent> {

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA && game.crossroads() == null; // once (choices.md)
    }

    @Override
    public Followup process() {
        val leaders = game.players().stream()
                .filter(player -> player.character() != null && player.character().type() == CYLON_LEADER)
                .toList();
        ops.crossroads().start(leaders.stream().filter(PlayerView::isInfiltrating).map(PlayerView::number).toList(),
                leaders.stream().filter(leader -> !leader.isInfiltrating()).map(PlayerView::number).toList());
        val steps = new ArrayList<Event>();
        steps.add(new SetUpIonianBattleEvent());
        steps.add(new DealCrossroadsCardsEvent());
        // an executed player keeps his card and token, and his new character resolves them (rule 15.3.5)
        playersFrom(game, game.turn().currentPlayerNumber()).forEach(player -> steps.add(new RevealCrossroadsCardEvent(player.number())));
        steps.add(new TrialEvent());
        steps.add(new EndCrossroadsPhaseEvent());
        return all(steps.toArray(Event[]::new));
    }
}
