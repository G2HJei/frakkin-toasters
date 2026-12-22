package xyz.zlatanov.frakkintoasters.fuzz;

import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.fuzz.Endings.Ending;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Team;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * @param autoPass whether the seats had auto-pass toggles ({@code -PautoPass})
 * @param rounds the player turns played, divided by the players
 * @param fillings the cap on the ways of a pick tried at each pause, 0 when no answers were tried on copies
 * @param tried the answers tried on copies of the game
 * @param sampledPauses the pauses where a pick had more ways than the cap, so only a sample of them was tried
 * @param digest the SHA-256 of the journal's facts, so two runs of a seed can be compared
 */
public record PlayoutResult(int players,
                            long seed,
                            ObjectiveCard objective,
                            GameOptions gameOptions,
                            boolean autoPass,
                            Optional<Team> winner,
                            Optional<Ending> ending,
                            int rounds,
                            int inputCount,
                            int fillings,
                            long tried,
                            int sampledPauses,
                            Finding stoppedBy,
                            List<Finding> findings,
                            List<String> inputs,
                            Set<String> eventTypes,
                            String digest) {

    // A game that never came to its end: the start or the fuzzer itself threw.
    public static PlayoutResult broken(int players, long seed, Playout.Options options, Finding finding) {
        return new PlayoutResult(players, seed, options.objective(), options.gameOptions(), options.autoPass(),
                Optional.empty(), Optional.empty(), 0, 0, options.fillings(), 0, 0, finding, List.of(finding), List.of(), Set.of(), "");
    }

    public boolean finished() {
        return stoppedBy == null && winner.isPresent();
    }

    public boolean failed() {
        return stoppedBy != null;
    }

    // What a run of thousands of games keeps of each: no inputs, no event types, no pauses.
    PlayoutResult slim() {
        return new PlayoutResult(players, seed, objective, gameOptions, autoPass, winner, ending, rounds, inputCount,
                fillings, tried, sampledPauses, stoppedBy == null ? null : stoppedBy.withoutPause(),
                findings.stream().map(Finding::withoutPause).toList(), List.of(), Set.of(), digest);
    }
}
