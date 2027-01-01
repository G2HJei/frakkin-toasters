package xyz.zlatanov.frakkintoasters.event;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public enum ComponentRole {

    PLAYER, SHIP, SCOPE, COUNT;

    private static final Pattern SHIP_NAMES = Pattern.compile("(?i).*(shipId|fighterId|raiderId|basestarId|viperIds?|"
            + "centurionId|basestarShipId|raiderShipId|civilianShipId\\d?|shipIds|cylonShipId|escortCivilianShipId|"
            + "knownCivilianShips)");
    private static final Set<String> PLAYER_NAMES = Set.of("playerNumber", "targetPlayerNumber", "targetPlayer",
            "recipientPlayerNumber", "excludedPlayerNumber", "targetHumanPlayer", "ownerPlayerNumber", "otherPlayerNumber",
            "chooser", "actor", "player", "currentPlayer", "actingPlayer", "winnerPlayerNumbers", "winners",
            "waitingForPlayerNumber", "waitedFor", "players", "targetPlayers", "holderPlayerNumber", "administrationPlayerNumber",
            "drawerPlayerNumber", "lookerPlayerNumber", "discarderPlayerNumber", "vacantSeats", "outOfTime", "drawnBy", "placedBy",
            "drawerNumber", "eliminatedPlayerNumber", "humanLeaders", "cylonLeaders", "revealerPlayerNumber", "roller");
    private static final Set<String> SCOPE_NAMES = Set.of("scopeId", "parentId");
    private static final Set<String> COUNT_NAMES = Set.of("count", "amount", "value", "modifier", "distanceBefore",
            "number", "turn", "turns", "size", "discardSize", "basestars", "raiders", "heavyRaiders", "centurions", "vipers", "raptors",
            "civilianShips", "strength", "totalStrength", "difficulty", "partialPass", "failPreventedFrom", "moraleLostAtOrBelow", "miracleFrom", "fuel", "food", "morale", "population", "nukes",
            "distanceTraveled", "playerCount", "calculationsModifier", "handLimit", "option", "passOption", "fuelCost", "moraleCost",
            "populationCost", "result", "formatVersion", "activationsLeft", "delta", "adjustment", "raidersPerBasestar",
            "miracleTokens", "min", "max", "minStrength", "pegasusTokens", "firstCard",
            "otherCount",
            // the Ionian Nebula's trauma: the pool, its kinds, and what a disaster leaves of a draw
            "traumaPool", "benevolent", "antagonistic", "disaster", "left",
            // a die roll's label (RollFor) and where its result stands among the steps
            "steps", "outcome",
            // the report of a finished game (GameReport)
            "distance", "crisisCards", "jumps", "vipersDamaged", "locationsDamaged", "nukesUsed", "revealedOnTurn",
            "cardsIntoChecks", "strengthForChecks", "strengthAgainstChecks", "skillCardsPlayed", "abilitiesUsed",
            "needed", "skillCardsDiscarded",
            "turnsStartedInBrig", "sentToSickbay", "turnsStartedInSickbay", "executiveOrders", "rollsChanged", "cylonSinceTurn",
            "crisisCardsWithoutJumpIcon", "engineRoomActivations", "jumpIconsGiven", "jumpPreparationLost", "rolls", "faces", "raiderAttacks", "raiderHits", "viperAttacks",
            "viperHits",
            // what games add up to (PlayerStatistics, GameTally and the backend's Statistics)
            "dieRolls", "populationLostToJumps", "raptorsLostScouting", "centurionsDestroyed", "civilianShipsEscorted",
            "quorumCardsDrawn", "quorumCardsPlayed", "mutinyCardsDrawn", "mutinyCardsPlayed", "mutineer", "brigByVote",
            "brigOtherwise", "eliminated", "alliesMet", "games", "humanWins", "lengths", "cylonsAtStart",
            "humanWinsByCylonsAtStart", "loneCylonGames", "loneCylonWins", "comebacks", "lostOnGoals", "wonUnrevealed",
            "sandboxes", "live", "bots", "seatsFilled", "playedIn", "playerCounts", "humanWinsByPlayerCount", "shotDown",
            "revealTurns", "turnsHidden", "personalGoalsRevealed", "motiveCardsRevealed", "destinyForChecks",
            "destinyAgainstChecks", "shipsPrepared", "shipsLostOnNewCaprica", "occupationForcesDestroyed",
            // how far a person came with an achievement (the backend's Standing and Unlocked), and with the ranks (its FileSummary)
            "tier", "rank",
            // the occupation forces New Caprica's board has left to place
            "occupationForcesInSupply",
            // the players' bans before they choose (GameOptions)
            "bansPerPlayer", "bansEach",
            // the seats the host closed in a lobby, and what a player of a live game has (the backend's Room)
            "closedSeats", "minutesPerPlayer",
            // the time added to a live game's clock (LiveUpdateProjection.TimeAddedLog)
            "minutes",
            // where in an update an interim game stands (InterimProjection)
            "entry", "facts",
            // the place of a chat line in the log (the backend's ChatLine)
            "after");

    public static Optional<ComponentRole> of(String name) {
        if (PLAYER_NAMES.contains(name)) {
            return Optional.of(PLAYER);
        }
        if (SCOPE_NAMES.contains(name)) {
            return Optional.of(SCOPE);
        }
        if (name.equals("id") || SHIP_NAMES.matcher(name).matches()) {
            return Optional.of(SHIP);
        }
        if (COUNT_NAMES.contains(name)) {
            return Optional.of(COUNT);
        }
        return Optional.empty();
    }
}
