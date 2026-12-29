package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import static xyz.zlatanov.frakkintoasters.state.card.MissionCard.THE_SEARCH_FOR_HOME;

/**
 * The missions of an Earth game. The humans look for "The Search for Home" at the "Tactical Plot" and keep it on top,
 * and attempt no mission before the Sleeper Agent phase, which its 2 distance would bring on sooner.
 */
record Missions(Situation situation, Outcomes outcomes) {

    private static final double MISSION   = 1;
    // a look at a Mission Card, one that may be "The Search for Home", and its chance to be that one
    private static final double LOOK      = 0.2;
    private static final double SEARCH    = 1.5;
    private static final double FOUND     = 2;
    // "The Search for Home" on top, with the humans' hands full enough to pass it
    private static final double TRIGGERED = 4;
    // what a card in a trusted player's hand adds to it on average
    private static final double HAND_CARD = 0.75 * 2.3;

    /**
     * Whether "The Search for Home" is still in the Mission deck.
     */
    static boolean searching(Situation situation) {
        val missions = situation.projection().missions();
        return missions != null && missions.active() != THE_SEARCH_FOR_HOME
                && !missions.reached().contains(THE_SEARCH_FOR_HOME);
    }

    /**
     * Whether the "Bridge" waits for the Sleeper Agent phase.
     */
    boolean held() {
        return searching(situation) && !situation.memory().sleeperAgentPhase();
    }

    double bridge() {
        val missions = situation.projection().missions();
        if (missions == null || missions.active() != null || held()) {
            return 0;
        }
        if (!searching(situation)) {
            return MISSION;
        }
        val onTop = searchOnTop();
        val strength = situation.projection().players().stream().filter(player -> !player.revealedCylon())
                .mapToDouble(player -> HAND_CARD * player.skillCards().count() * (1 - outcomes.cylon(player.number())))
                .sum();
        val ready = Math.clamp(strength / SkillCheckType.MISSION_THE_SEARCH_FOR_HOME.difficulty(), 0, 1);
        return onTop * TRIGGERED * ready + (1 - onTop) * MISSION;
    }

    double tacticalPlot() {
        if (situation.playing() != Side.HUMAN || !searching(situation)) {
            return LOOK;
        }
        val memory = situation.memory();
        if (memory.missionOnTop() == THE_SEARCH_FOR_HOME) {
            return 0;
        }
        // one another player left there is worth a look by how little the seat trusts him
        return memory.missionKeptBy() != null ? SEARCH * (1 - searchOnTop()) : SEARCH + FOUND * searchOnTop();
    }

    // The chance that "The Search for Home" is on top: the seat saw it there, a player it trusts looked and left it
    // there, or it is any of the cards that didn't go under.
    private double searchOnTop() {
        val memory = situation.memory();
        if (memory.missionOnTop() != null) {
            return memory.missionOnTop() == THE_SEARCH_FOR_HOME ? 1 : 0;
        }
        if (memory.missionKeptBy() != null) {
            return 1 - outcomes.cylon(memory.missionKeptBy());
        }
        val size = situation.projection().decks().stream().filter(deck -> deck.deck() == DeckId.MISSION)
                .mapToInt(deck -> deck.size()).sum();
        val left = size - memory.missionsUnder();
        return 1.0 / Math.max(1, left > 0 ? left : size);
    }
}
