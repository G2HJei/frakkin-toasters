package xyz.zlatanov.frakkintoasters.backend.housekeeping;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.bot.BotDriver;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.live.ConnectionPool;

/**
 * What the server holds, for the operator: the games in memory, the open connections and the bots at work.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ActivityLog {

    private final GameSessions   sessions;
    private final ConnectionPool pool;
    private final BotDriver      bots;

    @Scheduled(fixedRateString = "${frakkin.activity-log:5m}", initialDelayString = "${frakkin.activity-log:5m}")
    void summary() {
        val connections = pool.summary();
        log.info("Activity: {} games cached; {} connections of {} users to {} games, {} of them at a table",
                sessions.cachedGames(), connections.connections(), connections.users(), connections.games(),
                connections.atTable());
        val bots = this.bots.activity();
        log.info("Bots: {} seats in {} games, {} of them with a task; {} stale answers, {} refused", bots.seats(),
                bots.games(), bots.tasks(), bots.stale(), bots.refused());
    }
}
