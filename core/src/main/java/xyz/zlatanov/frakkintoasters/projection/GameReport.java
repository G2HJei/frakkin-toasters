package xyz.zlatanov.frakkintoasters.projection;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read from the journal once the game has ended, when nothing is hidden any more, so it is the same for every viewer.
 */
public record GameReport(Team winner,
                         List<Integer> winners,
                         int turns,
                         int distance,
                         List<PlayerReport> players,
                         GameStatistics statistics,
                         List<TurnResources> resources,
                         List<TitleChange> titles,
                         List<Moment> story) {

    public static Optional<GameReport> of(List<JournalEntry> journal) {
        return new GameReporter(journal).report();
    }

    /**
     * @param cylon holds a Cylon Loyalty Card, revealed or not, or plays a Cylon Leader, infiltrating or not: the side
     *              the seat ended on, which the rules' "human" ({@code PlayerView.isHuman}) isn't
     * @param eliminated out of the game by the Trial, which loses whatever his side (rule 16.4)
     */
    public record PlayerReport(int number,
                               Character character,
                               List<Character> formerCharacters,
                               List<LoyaltyCard> loyaltyCards,
                               List<MotiveCard> motiveCards,
                               boolean cylon,
                               Integer revealedOnTurn,
                               PlayerStatistics statistics,
                               boolean eliminated) {
    }

    /**
     * @param executiveOrders how often an "Executive Order" was played on him
     * @param rollsChanged how often a card or an ability of his changed what a die roll came to ({@link ChangedRolls})
     */
    public record PlayerStatistics(int skillCardsGained,
                                   int cardsIntoChecks,
                                   int strengthIntoChecks,
                                   int skillCardsPlayed,
                                   int skillCardsDiscarded,
                                   int crisisCards,
                                   int abilitiesUsed,
                                   int executiveOrders,
                                   int rollsChanged,
                                   int sentToBrig,
                                   int sentToSickbay,
                                   int turnsStartedInSickbay) {
    }

    /**
     * @param crisisCardsWithoutJumpIcon as printed, whatever the "Engine Room" made of them
     * @param jumpPreparationLost the steps the fleet token went back, the jumps' own resets aside
     */
    public record GameStatistics(int crisisCards,
                                 int crisisCardsWithoutJumpIcon,
                                 Map<SkillCheckResult, Integer> skillChecks,
                                 int jumps,
                                 int jumpPreparationLost,
                                 Map<ShipType, Integer> shipsLost,
                                 int vipersDamaged,
                                 int locationsDamaged,
                                 int nukesUsed) {
    }

    public record TurnResources(int turn, boolean end, int fuel, int food, int morale, int population, int distance) {
    }

    /**
     * @param turn 0 for the titles the setup hands out
     * @param character null when nobody takes the title
     */
    public record TitleChange(int turn, Title title, Integer playerNumber, Character character) {
    }

    /**
     * @param distance the fleet's, once the moment has counted
     * @param allegiance the side "Cylon Civil War" put the Rebel Basestar on
     */
    @Builder
    public record Moment(int turn,
                         MomentKind kind,
                         Integer playerNumber,
                         Character character,
                         DestinationCard destination,
                         Integer distance,
                         SuperCrisisCard superCrisis,
                         MissionCard mission,
                         Allegiance allegiance,
                         Team winner) {
    }

    public enum MomentKind {
        JUMPED,
        LEGENDARY_DISCOVERY,
        MISSION_COMPLETED,
        CYLON_CIVIL_WAR,
        CYLON_REVEALED,
        SUPER_CRISIS,
        // by the pass of the "Admiral's Quarters"' skill check
        BRIGGED,
        EXECUTED,
        // by the Trial
        ELIMINATED,
        PEGASUS_DESTROYED,
        GAME_ENDED
    }
}
