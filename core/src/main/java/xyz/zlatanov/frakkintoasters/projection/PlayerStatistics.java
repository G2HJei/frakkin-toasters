package xyz.zlatanov.frakkintoasters.projection;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Map;

/**
 * What a player did and what happened to him: at one seat of a game, or in all the games they are added up from
 * ({@link Totals}). What nobody did is left out of the maps.
 *
 * @param skillCardsDrawn         from the decks and the discard piles, not the ones another player gave him
 * @param skillCardsPlayed        for their text: as an action or a movement, into an interrupt window, before a skill check
 * @param executiveOrders         how often an "Executive Order" was played on him
 * @param strengthForChecks       what his cards added to the totals of the skill checks, as each counted there
 * @param strengthAgainstChecks   what his cards took from them
 * @param crisisCards             the ones drawn on his turns
 * @param dieRolls                by the face the die showed, a rerolled one too, before anything modified it
 * @param rollsChanged            how often a card or an ability of his changed what a die roll came to ({@link ChangedRolls})
 * @param startingTypes           the type of the character he chose in the setup
 * @param characters              the characters he played, each once per game
 * @param abilitiesUsed           the ones that act by themselves, and the negative ones, each time they took effect
 *                                ("Inspirational Leader" once per check it holds for, whatever its cards). One that only
 *                                forbids something never takes effect, so it isn't here
 * @param locationChecksPassed    the passed skill checks of the locations he activated
 * @param populationLostToJumps   by the jumps he made early from "FTL Control", their Destination Cards aside
 * @param raptorsLostScouting     by "Launch Scout"
 * @param shotDown                how often his viper or assault raptor was damaged or destroyed with him in it
 * @param cylonShipsDestroyed     by his attacks, weapons, nukes and cards
 * @param titlesGained            the setup's included. A title "Manipulative" borrows changes no hands
 * @param turnsWithTitle          the turns, everyone's, that began while he held it
 * @param turnsWithTitleHidden    the ones of those that began with him a Cylon nobody had seen revealed
 * @param mutineer                how often he got the Mutineer card
 * @param brigByVote              by a passed "Admiral's Quarters" skill check. "Detention" is a "Brig" here
 * @param turnsStartedInBrig      his own turns that began in the "Brig" itself, none in "Detention"
 * @param sentToSickbay           or to the "Medical Center", but not as a Cylon who resurrects there
 * @param turnsStartedInSickbay   his own turns that began in "Sickbay" itself, none in the "Medical Center"
 * @param eliminated              by the Trial
 * @param becameCylon             each time he got a "You Are a Cylon" card without holding one
 * @param revealTurns             the turns of the game he was {@code revealed} on, added up
 * @param turnsHidden             how many turns he had been a Cylon by then, added up: one who never revealed isn't in it
 * @param personalGoalsRevealed   as his action, not by an execution
 * @param motiveCardsRevealed     by choice, not as the game ended
 * @param alliesMet               the allies he encountered, whatever token they held
 * @param allyTokens              the trauma tokens those allies held
 */
@Builder(toBuilder = true)
public record PlayerStatistics(Map<SkillCardColor, Integer> skillCardsDrawn,
                               Map<SkillCardType, Integer> skillCardsPlayed,
                               int skillCardsDiscarded,
                               int executiveOrders,
                               Map<SkillCardColor, Integer> cardsBeforeChecks,
                               Map<SkillCardColor, Integer> cardsIntoChecks,
                               int strengthForChecks,
                               int strengthAgainstChecks,
                               int crisisCards,
                               Map<Integer, Integer> dieRolls,
                               int rollsChanged,
                               Map<CharacterType, Integer> startingTypes,
                               Map<Character, Integer> characters,
                               Map<CharacterAbility, Integer> abilitiesUsed,
                               Map<Location, Integer> locationsActivated,
                               Map<Location, Integer> locationChecksPassed,
                               int populationLostToJumps,
                               int raptorsLostScouting,
                               int shotDown,
                               Map<ShipType, Integer> cylonShipsDestroyed,
                               int centurionsDestroyed,
                               int civilianShipsEscorted,
                               Map<Title, Integer> titlesGained,
                               Map<Title, Integer> titlesLost,
                               Map<Title, Integer> turnsWithTitle,
                               Map<Title, Integer> turnsWithTitleHidden,
                               int quorumCardsDrawn,
                               int quorumCardsPlayed,
                               int mutinyCardsDrawn,
                               int mutinyCardsPlayed,
                               int mutineer,
                               int brigByVote,
                               int brigOtherwise,
                               int turnsStartedInBrig,
                               int sentToSickbay,
                               int turnsStartedInSickbay,
                               Map<ExecutionMeans, Integer> executions,
                               int eliminated,
                               Map<CylonOrigin, Integer> becameCylon,
                               Map<Reveal, Integer> revealed,
                               int revealTurns,
                               int turnsHidden,
                               int personalGoalsRevealed,
                               int motiveCardsRevealed,
                               int alliesMet,
                               Map<TraumaToken, Integer> allyTokens,
                               Map<TraumaToken, Integer> traumaDrawn) {

    public static final PlayerStatistics NONE = builder().build();

    public PlayerStatistics {
        skillCardsDrawn = Totals.counts(skillCardsDrawn);
        skillCardsPlayed = Totals.counts(skillCardsPlayed);
        cardsBeforeChecks = Totals.counts(cardsBeforeChecks);
        cardsIntoChecks = Totals.counts(cardsIntoChecks);
        dieRolls = Totals.counts(dieRolls);
        startingTypes = Totals.counts(startingTypes);
        characters = Totals.counts(characters);
        abilitiesUsed = Totals.counts(abilitiesUsed);
        locationsActivated = Totals.counts(locationsActivated);
        locationChecksPassed = Totals.counts(locationChecksPassed);
        cylonShipsDestroyed = Totals.counts(cylonShipsDestroyed);
        titlesGained = Totals.counts(titlesGained);
        titlesLost = Totals.counts(titlesLost);
        turnsWithTitle = Totals.counts(turnsWithTitle);
        turnsWithTitleHidden = Totals.counts(turnsWithTitleHidden);
        executions = Totals.counts(executions);
        becameCylon = Totals.counts(becameCylon);
        revealed = Totals.counts(revealed);
        allyTokens = Totals.counts(allyTokens);
        traumaDrawn = Totals.counts(traumaDrawn);
    }

    public enum ExecutionMeans {
        AIRLOCK,
        RESISTANCE_HQ,
        // abilities of Cally, Helena Cain and Dee
        DISCHARGE_OF_A_FIREARM,
        INTOLERANT,
        EMOTIONALLY_FRAGILE,
        EXECUTE_PRISONER,
        // a Crisis or Super Crisis Card
        CRISIS,
        ALLY,
        CROSSROADS,
        FINAL_FIVE,
        // a disaster token
        TRAUMA,
        // on New Caprica
        LEFT_BEHIND,
        OTHER
    }

    public enum CylonOrigin {
        SETUP,
        SLEEPER_AGENT_PHASE,
        // by another player
        GIVEN,
        // any other card dealt to him, e.g. with a new character
        DEALT_LATER
    }

    public enum Reveal {
        OUTSIDE_BRIG,
        // or in "Detention"
        IN_BRIG,
        BY_EXECUTION,
        BY_TRIAL
    }
}
