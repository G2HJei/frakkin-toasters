package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What one arena game's bots did: one thread fills it, the run merges it.
 */
final class ArenaGame {

    /**
     * A bot's answer that something went wrong in: a policy threw or answered something unlisted, or the engine refused
     * what the bot answered.
     */
    record Fallback(int players, long seed, int seat, String kind, String policy, String what, String why) {
    }

    // by the kind of decision, how often each policy answered it
    final Map<String, Map<String, Integer>> decisions = new TreeMap<>();
    final List<Fallback>                    fallbacks = new ArrayList<>();
    final Histogram                         answerTime = new Histogram();
    final Histogram                         foldTime   = new Histogram();
    final int                               players;
    final long                              seed;
    GameReport                              report;
    Team                                    winner;
    // the game stopped with every human in the "Brig", where nobody draws a Crisis Card: a valid stall
    boolean                                 brigStall;
    int                                     turns;
    int                                     distance;

    ArenaGame(int players, long seed) {
        this.players = players;
        this.seed = seed;
    }

    void answered(int seat, String kind, Side side, BotAnswer answer, long nanos) {
        answerTime.add(nanos);
        decisions.computeIfAbsent(kind, ignored -> new TreeMap<>())
                .merge(side.name().toLowerCase() + " " + answer.policy(), 1, Integer::sum);
        for (val fallback : answer.fallbacks()) {
            fallbacks.add(new Fallback(players, seed, seat, kind, fallback.policy(), fallback.kind(), fallback.why()));
        }
    }

    void fallback(int seat, String kind, String what, String why) {
        fallbacks.add(new Fallback(players, seed, seat, kind, "arena", what, why));
    }

    // how the game stood when it stopped, for a single game's printout
    String endState = "";

    void end(GameEngine engine) {
        val view = engine.view();
        val state = new StringBuilder("fuel " + view.boards().galactica().fuel() + ", food "
                + view.boards().galactica().food() + ", morale " + view.boards().galactica().morale() + ", population "
                + view.boards().galactica().population() + ", jump track " + view.boards().galactica().jumpPreparation());
        for (val player : view.players()) {
            state.append("\n    p").append(player.number()).append(" ").append(player.character()).append(" at ")
                    .append(player.character() == null ? null : view.locate(player.character()).orElse(null))
                    .append(player.isRevealedCylon() ? ", revealed Cylon" : player.isHuman() ? ", human" : ", Cylon")
                    .append(", ").append(player.loyaltyCards().cards()).append(", ")
                    .append(player.skillCards().size()).append(" Skill Cards");
        }
        endState = state.toString();
        turns = view.turn().number();
        distance = view.distanceTraveled();
        winner = view.outcome().orElse(null);
        report = GameReport.of(engine.journal().entries()).orElse(null);
        brigStall = winner == null && view.players().stream()
                .filter(PlayerView::isHuman)
                .allMatch(player -> view.locate(player.character()).filter(Location.BRIG::equals).isPresent());
    }
}
