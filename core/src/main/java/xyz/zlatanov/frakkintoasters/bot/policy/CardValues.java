package xyz.zlatanov.frakkintoasters.bot.policy;

import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

/**
 * Rough worths of the Quorum and Mutiny Cards, in resources at 8, read from what each card's processor queues: an
 * estimate for a heuristic, not a second copy of the card text. A card whose worth depends on its target (an arrest, an
 * execution) is worth nothing here: the target's policy weighs it.
 */
final class CardValues {

    private CardValues() {
    }

    /**
     * What playing the Quorum Card does for the humans.
     */
    static double quorum(QuorumCard card) {
        return switch (card) {
            case ASSIGN_ARBITRATOR, ASSIGN_CHIEF_OF_STAFF, ASSIGN_MISSION_SPECIALIST, ASSIGN_VICE_PRESIDENT,
                 AUTHORIZATION_OF_BRUTAL_FORCE, EULOGY, INSPIRATIONAL_SPEECH -> 0.5;
            case FOOD_RATIONING, RELEASE_CYLON_MUGSHOTS, RESOURCES_FOR_GALACTICA -> 0.4;
            case ACCEPT_PROPHECY, CIVILIAN_SELF_DEFENSE, CONSULT_THE_ORACLE, ENACT_PRODUCTION_QUOTAS -> 0.3;
            case ESTABLISH_DOGSVILLE, PRESIDENTIAL_ORDER, PROBATION, UNSAVORY_CONNECTIONS -> 0.2;
            case PRESIDENTIAL_PARDON, ENCOURAGE_MUTINY -> 0.1;
            case ARREST_ORDER, EXECUTE_PRISONER -> 0;
            case RESIGNATION -> -0.3;
        };
    }

    /**
     * What playing the Mutiny Card costs the humans: most of them take a resource, a title or a ship, a few help.
     */
    static double mutinyHarm(MutinyCard card) {
        return switch (card) {
            // two Treachery cards into the Destiny deck, the vipers back to the "Reserves", the jump track back by 2
            case BAIT_AND_SWITCH, CLIPPED_WINGS, FEED_THE_PEOPLE -> 1;
            // the Admiral or the President to "Sickbay" or the "Brig", morale, raiders placed
            case ARMED_RESISTANCE, PEACEFUL_RESISTANCE, CONTROVERSIAL_SPEECH, NECESSARY_RISK -> 0.6;
            // a title taken, cards taken, a player to the "Brig"
            case ASSUME_COMMAND, IMPEACHMENT, BLACKMAIL, RUINED_REPUTATION, VIOLENT_PROTEST, UNAUTHORIZED_USAGE -> 0.4;
            case SELFISH_ACT, MAKE_A_DEAL, PANIC, BETRAYAL_OF_TRUST, SET_THE_AGENDA -> 0.2;
            case SCAVENGING_FOR_PARTS, THE_STRONG_SURVIVE -> 0;
            // a centurion attacked, an assault raptor built
            case SEND_A_MESSAGE, WEAPONS_ARMED -> -0.3;
        };
    }
}
