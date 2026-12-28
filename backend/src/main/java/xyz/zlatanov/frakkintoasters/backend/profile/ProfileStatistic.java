package xyz.zlatanov.frakkintoasters.backend.profile;

/**
 * What a person can show of his statistics on his page. The frontend words each and reads its figure from his
 * {@code Statistics}.
 */
public enum ProfileStatistic {
    // the results
    GAMES_WON,
    WON_AS_HUMAN,
    WON_AS_CYLON,
    WON_AS_CYLON_LEADER,
    WON_AS_UNREVEALED_CYLON,
    LONE_CYLON_GAMES,
    WON_FROM_ZERO,
    LOST_TO_PERSONAL_GOALS,

    // in space
    RAIDERS_DESTROYED,
    HEAVY_RAIDERS_DESTROYED,
    BASESTARS_DESTROYED,
    CENTURIONS_DESTROYED,
    CIVILIAN_SHIPS_ESCORTED,
    TIMES_SHOT_DOWN,
    RAPTORS_LOST_SCOUTING,
    POPULATION_LOST_TO_JUMPS,
    DIE_ROLLS,

    // aboard
    LOCATIONS_ACTIVATED,
    ABILITIES_USED,
    SKILL_CARDS_PLAYED,
    CARDS_INTO_SKILL_CHECKS,
    CRISIS_CARDS_DRAWN,

    // Cylons and trouble
    BECAME_CYLON,
    REVEALED_AS_CYLON,
    TURNS_AS_HIDDEN_CYLON,
    PERSONAL_GOALS_REVEALED,
    MOTIVE_CARDS_REVEALED,
    SENT_TO_BRIG,
    SENT_TO_SICKBAY,
    TIMES_EXECUTED,
    TIMES_ELIMINATED,

    // titles
    TIMES_PRESIDENT,
    TIMES_ADMIRAL,
    TIMES_CAG,
    TIMES_MUTINEER,
    QUORUM_CARDS_PLAYED,
    MUTINY_CARDS_PLAYED,
    EXECUTIVE_ORDERS_RECEIVED,

    // the games
    DISTANCE_TRAVELED,
    BOTS_PLAYED_AGAINST,
    VACANT_SEATS_FILLED
}
