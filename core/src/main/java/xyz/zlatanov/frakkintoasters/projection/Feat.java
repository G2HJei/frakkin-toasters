package xyz.zlatanov.frakkintoasters.projection;

/**
 * What someone did in a game that no statistic counts: the achievements ask for it.
 */
public enum Feat {
    LAUNCHED_A_NUKE,
    /**
     * A nuke destroys them only on an 8 (rule 11.6.1).
     */
    NUKED_HUMAN_SHIPS,
    DESTROYED_FIVE_RAIDERS_IN_ONE_ATTACK,
    /**
     * By the "Airlock" he activated, as the next one.
     */
    AIRLOCKED_A_HIDDEN_CYLON,
    AIRLOCKED_A_HUMAN,
    /**
     * Not one "Manipulative" borrows.
     */
    WAS_ADMIRAL_AND_PRESIDENT,
    /**
     * A Cylon Leader isn't one, Infiltrating or not.
     */
    EXECUTED_AS_A_HUMAN,
    EXECUTED_BY_A_FINAL_FIVE_CARD_HE_LOOKED_AT,
    SURVIVED_THE_TRIAL_AS_A_HIDDEN_CYLON,
    LEFT_NEW_CAPRICA_WITH_EVERY_SHIP,
    PRESIDENT_AT_THE_END,
    /**
     * Everyone's at the end of a game with two Cylons or more, a Cylon Leader aside: each of them was in the "Brig" (or
     * "Detention") or executed while he was hidden.
     */
    CAUGHT_EVERY_CYLON_HIDDEN
}
