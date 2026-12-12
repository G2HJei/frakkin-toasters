package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval.ENCOUNTERED;

public class EncounterAllyEventProcessor extends EventProcessor<EncounterAllyEvent> {

    /**
     * @return the encounter at the end of his Movement step: none when no ally stands with him, the one there, or his pick
     * among several
     */
    public static Followup offer(GameView game, PlayerView player) {
        val allies = alliesWith(game, player);
        if (allies.isEmpty()) {
            return NONE;
        }
        return allies.size() == 1
                ? single(new EncounterAllyEvent(player.number(), allies.getFirst().card()))
                : single(new PlayerDecisionEvent<>(player.number(), EncounterAllyEvent.class));
    }

    // Only a human encounters, an Infiltrating Cylon Leader too (rules 8.3.6, 6.2.1.4).
    private static List<AllyInPlay> alliesWith(GameView game, PlayerView player) {
        if (game.objective() != ObjectiveCard.IONIAN_NEBULA || !player.isHuman()) {
            return List.of();
        }
        return game.locate(player.character()).map(location -> game.allies().at(location)).orElse(List.of());
    }

    @Override
    protected boolean isValid() {
        return event.card() != null && alliesWith(game, player).stream().anyMatch(ally -> ally.card() == event.card());
    }

    // The token is revealed and goes back into the pool, and the ally leaves the board before its result, so a result
    // that damages its location removes no ally twice (rule 8.3.6.1; choices.md). A disaster resolves neither result.
    @Override
    public Followup process() {
        val card = event.card();
        val token = game.allies().ally(card).orElseThrow().token();
        ops.allies().encounter(player.number(), card);
        ops.allies().remove(card, ENCOUNTERED);
        val results = new AllyCardFollowups(game, player.number());
        val result = token == null ? NONE : switch (token) {
            case BENEVOLENT -> results.benevolent(card);
            case ANTAGONISTIC -> results.antagonistic(card);
            case DISASTER -> NONE;
        };
        val draw = single(new DrawAllyEvent(player.number(), true));
        return result == NONE ? draw : all(result, draw);
    }
}
