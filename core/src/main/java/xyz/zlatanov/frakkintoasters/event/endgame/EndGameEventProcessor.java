package xyz.zlatanov.frakkintoasters.event.endgame;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Resource;

import java.util.Arrays;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.Team.HUMANS;

public class EndGameEventProcessor extends EventProcessor<EndGameEvent> {

    @Override
    public Followup process() {
        EndGame.takePersonalGoals(game, ops);
        // The humans win unless a resource is at 0 afterwards (rule 16.2).
        val depleted = Arrays.stream(Resource.values()).anyMatch(resource -> galacticaBoard.level(resource) <= 0);
        EndGame.end(game, ops, depleted || WinChecks.humansFallShort(game) ? CYLONS : HUMANS);
        return NONE;
    }
}
