package xyz.zlatanov.frakkintoasters.fuzz;

import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.fuzz.Endings.Ending;
import xyz.zlatanov.frakkintoasters.state.Team;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * @param autoPass whether the seats had auto-pass toggles ({@code -PautoPass})
 * @param rounds the player turns played, divided by the players
 * @param digest the SHA-256 of the journal's facts, so two runs of a seed can be compared
 */
public record PlayoutResult(int players,
                            long seed,
                            ObjectiveCard objective,
                            boolean autoPass,
                            Optional<Team> winner,
                            Optional<Ending> ending,
                            int rounds,
                            int inputCount,
                            Finding stoppedBy,
                            List<Finding> findings,
                            List<String> inputs,
                            Set<String> eventTypes,
                            String digest) {

    public boolean finished() {
        return stoppedBy == null && winner.isPresent();
    }

    public boolean failed() {
        return stoppedBy != null;
    }

    // What a run of thousands of games keeps of each: no inputs, no event types, no pauses.
    PlayoutResult slim() {
        return new PlayoutResult(players, seed, objective, autoPass, winner, ending, rounds, inputCount,
                stoppedBy == null ? null : stoppedBy.withoutPause(),
                findings.stream().map(Finding::withoutPause).toList(), List.of(), Set.of(), digest);
    }
}
