package xyz.zlatanov.frakkintoasters.projection;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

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
     * @param cylonSinceTurn when he got his Cylon Loyalty Card, 0 in the setup: null without one, as for a Cylon Leader
     * @param eliminated out of the game by the Trial, which loses whatever his side (rule 16.4)
     */
    public record PlayerReport(int number,
                               Character character,
                               List<Character> formerCharacters,
                               List<LoyaltyCard> loyaltyCards,
                               List<MotiveCard> motiveCards,
                               boolean cylon,
                               Integer cylonSinceTurn,
                               Integer revealedOnTurn,
                               PlayerStatistics statistics,
                               boolean eliminated) {
    }

    /**
     * @param strengthForChecks     what his cards added to the totals of the skill checks, as each counted there
     * @param strengthAgainstChecks what his cards took from them
     * @param raidersDestroyed      by his attacks, weapons, nukes and cards, as the other Cylon ships
     * @param turnsStartedInBrig    his own turns that began in the "Brig"
     * @param executiveOrders how often an "Executive Order" was played on him
     * @param rollsChanged how often a card or an ability of his changed what a die roll came to ({@link ChangedRolls})
     */
    public record PlayerStatistics(int skillCardsGained,
                                   int cardsIntoChecks,
                                   int strengthForChecks,
                                   int strengthAgainstChecks,
                                   int skillCardsPlayed,
                                   int skillCardsDiscarded,
                                   int crisisCards,
                                   int abilitiesUsed,
                                   int executiveOrders,
                                   int rollsChanged,
                                   int raidersDestroyed,
                                   int heavyRaidersDestroyed,
                                   int basestarsDestroyed,
                                   int turnsStartedInBrig,
                                   int sentToSickbay,
                                   int turnsStartedInSickbay) {
    }

    /**
     * @param crisisCardsWithoutJumpIcon as printed, whatever the "Engine Room" made of them
     * @param jumpIconsGiven the Crisis Cards an "Engine Room" activation gave the jump icon they didn't print: one used up
     *                       on a card that prints it gains nothing
     * @param jumpPreparationLost the steps the fleet token went back, the jumps' own resets aside
     * @param nukesUsed the ones launched, not the ones a card took away
     */
    public record GameStatistics(int crisisCards,
                                 int crisisCardsWithoutJumpIcon,
                                 int engineRoomActivations,
                                 int jumpIconsGiven,
                                 Map<SkillCheckResult, Integer> skillChecks,
                                 int jumps,
                                 int jumpPreparationLost,
                                 Map<ShipType, Integer> shipsLost,
                                 int vipersDamaged,
                                 int locationsDamaged,
                                 int nukesUsed,
                                 DiceStatistics dice) {
    }

    /**
     * @param faces what the rolls showed, added up, before anything modified them
     * @param raiderAttacks on vipers, assault raptors and Galactica; a hit damages or destroys
     */
    public record DiceStatistics(int rolls,
                                 int faces,
                                 int raiderAttacks,
                                 int raiderHits,
                                 int viperAttacks,
                                 int viperHits) {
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
     * @param playerNumber whose doing it is, or whom it happened to; null for nobody's. A jump's is who made a "Blind Jump"
     * @param distance the fleet's, once the moment has counted
     * @param early a jump before the end of the Jump Preparation track
     * @param losses what an early jump or the worst turn cost the fleet
     * @param allegiance the side "Cylon Civil War" put the Rebel Basestar on
     * @param destroyed the ships a nuke destroyed
     * @param basestarDamaged by a nuke, which may have destroyed it after all
     * @param ability the miracle ability used, also a blind jump's
     * @param causes what it came from, or the card a miracle ability was used on; the worst turn and the end may have
     *               several, the other moments have one at most
     * @param furthest the furthest any centurion got in the game, once they had boarded Galactica
     * @param ending how it came to the winner's win, null when the sandbox ended the game
     * @param depleted the resources that ran out, which lost the game
     * @param objective what the humans reached, null when they lost
     */
    @Builder(toBuilder = true)
    public record Moment(int turn,
                         MomentKind kind,
                         Integer playerNumber,
                         Character character,
                         DestinationCard destination,
                         Integer distance,
                         boolean early,
                         Map<Resource, Integer> losses,
                         SuperCrisisCard superCrisis,
                         MissionCard mission,
                         Allegiance allegiance,
                         LoyaltyCard personalGoal,
                         MotiveCard motiveCard,
                         CharacterAbility ability,
                         List<Cause> causes,
                         Map<ShipType, Integer> destroyed,
                         boolean basestarDamaged,
                         BoardingParty furthest,
                         Team winner,
                         Ending ending,
                         List<Resource> depleted,
                         ObjectiveCard objective) {

        public Moment {
            losses = losses == null ? Map.of() : Map.copyOf(losses);
            causes = causes == null ? List.of() : List.copyOf(causes);
            destroyed = destroyed == null ? Map.of() : Map.copyOf(destroyed);
            depleted = depleted == null ? List.of() : List.copyOf(depleted);
        }
    }

    /**
     * The card, ability, location or token a moment came from: one of them is set.
     *
     * @param finalFive the Loyalty Card somebody looked at
     */
    public record Cause(CrisisCard crisis,
                        SuperCrisisCard superCrisis,
                        MissionCard mission,
                        DestinationCard destination,
                        QuorumCard quorumCard,
                        LoyaltyCard finalFive,
                        CharacterAbility ability,
                        Location location,
                        TraumaToken trauma) {

        static Cause of(Enum<?> named) {
            return new Cause(as(CrisisCard.class, named), as(SuperCrisisCard.class, named), as(MissionCard.class, named),
                    as(DestinationCard.class, named), as(QuorumCard.class, named), as(LoyaltyCard.class, named),
                    as(CharacterAbility.class, named), as(Location.class, named), as(TraumaToken.class, named));
        }

        private static <E extends Enum<E>> E as(Class<E> type, Enum<?> named) {
            return type.isInstance(named) ? type.cast(named) : null;
        }
    }

    public enum MomentKind {
        JUMPED,
        LEGENDARY_DISCOVERY,
        MISSION_COMPLETED,
        // as the distance first reaches the objective's, which deals the second Loyalty Cards
        SLEEPER_AGENT_PHASE,
        CYLON_CIVIL_WAR,
        CYLON_REVEALED,
        SUPER_CRISIS,
        // by the pass of the "Admiral's Quarters"' skill check
        BRIGGED,
        EXECUTED,
        // by the Trial
        ELIMINATED,
        PERSONAL_GOAL_REVEALED,
        MOTIVE_CARD_REVEALED,
        // a miracle ability, but for the "Blind Jump" that its jump tells
        MIRACLE_USED,
        NUKE_LAUNCHED,
        // without a nuke
        BASESTAR_DESTROYED,
        // the first centurion in the boarding party
        GALACTICA_BOARDED,
        PEGASUS_DESTROYED,
        // by the Admiral's order, who gave it: the civilian ships it leaves on New Caprica and what they cost
        LEFT_NEW_CAPRICA,
        // the turn that cost the fleet the most resources
        WORST_TURN,
        GAME_ENDED
    }

    public enum Ending {
        OBJECTIVE_REACHED,
        RESOURCES_DEPLETED,
        GALACTICA_DESTROYED,
        GALACTICA_BOARDED,
        // after the Trial
        NO_HUMAN_LEFT,
        // for an executed human to go on with
        NO_CHARACTER_LEFT,
        // the humans' win, which the option gives to a Cylon side short of a Cylon
        CYLON_HANDICAP
    }
}
