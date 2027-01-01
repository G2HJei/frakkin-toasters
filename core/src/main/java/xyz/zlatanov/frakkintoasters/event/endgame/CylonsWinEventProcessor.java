package xyz.zlatanov.frakkintoasters.event.endgame;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;

public class CylonsWinEventProcessor extends EventProcessor<CylonsWinEvent> {

    @Override
    public Followup process() {
        // they decide nothing here, but a Cylon Leader's Motive Cards read the resources they leave (rule 16.3.1)
        EndGame.takePersonalGoals(game, ops);
        EndGame.end(game, ops, CYLONS); // the engine runs nothing after it
        return NONE;
    }
}
