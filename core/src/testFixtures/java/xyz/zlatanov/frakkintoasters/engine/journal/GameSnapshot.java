package xyz.zlatanov.frakkintoasters.engine.journal;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Board;
import xyz.zlatanov.frakkintoasters.state.board.GalacticaBoard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

import java.util.*;

/**
 * Everything that can differ between two games, as plain values that compare with {@code equals} (the components don't:
 * a Viper equals by id only, a Basestar ignores its damage, only Deck has equals). Used to check that a replayed game
 * equals the live one. A failed {@code assertEquals} prints both maps, so the differing entry is easy to find.
 */
public record GameSnapshot(Map<String, Object> values) {

    public static GameSnapshot of(Game game) {
        val s = new TreeMap<String, Object>();
        s.put("objective", game.objective());
        s.put("options", game.options());
        s.put("playerBans", game.playerBans());
        s.put("banPicks", game.allPlayers().stream().map(player -> game.banPicks(player.number())).toList());
        s.put("outcome", game.outcome());
        s.put("winnerPlayerNumbers", new ArrayList<>(game.winners()));
        s.put("destinations", new ArrayList<>(game.destinations()));
        s.put("step", game.turn().step());
        s.put("turn", game.turn().number());
        s.put("currentPlayer", game.turn().currentPlayerNumber());
        s.put("actingPlayer", game.turn().actingPlayerNumber());
        s.put("turnCrisisCards", new ArrayList<>(game.turn().crisisCards()));
        s.put("turnEndedEarly", game.turn().endedEarly());
        s.put("returnsToCrisisStep", game.turn().returnsToCrisisStep());
        s.put("crisisCardsInPlay", new ArrayList<>(game.crisisCardsInPlay()));
        s.put("dieRoll", dieRoll(game.turn().dieRoll()));
        s.put("interruptWindow", game.turn().interruptWindow());
        s.put("windowCards", new ArrayList<>(game.turn().windowCards()));
        s.put("windowAbilities", new ArrayList<>(game.turn().windowAbilities()));
        s.put("tookWindowCardBack", game.turn().tookWindowCardBack());
        s.put("resolvedInterruptCards", new ArrayList<>(game.turn().resolvedInterruptCards()));
        s.put("raidersToMiss", new TreeMap<>(game.turn().raidersToMiss()));
        s.put("playedSkillCards", new ArrayList<>(game.turn().playedSkillCards()));
        s.put("lossReductions", new TreeSet<>(game.turn().lossReductions()));
        s.put("cylonShipsHeld", game.turn().cylonShipsHeld());
        s.put("engineRoomActivated", game.turn().engineRoomActivated());
        s.put("prepareForJumpSkipped", game.turn().prepareForJumpSkipped());
        s.put("cardActivationAdded", game.turn().cardActivationAdded());
        s.put("jumpIconGiven", game.turn().jumpIconGiven().orElse(null));
        s.put("usedTurnLimits", game.turn().usedTurnLimits());
        s.put("usedAbilities", game.turn().usedAbilities());
        s.put("triggeredAbilities", game.turn().triggeredAbilities());
        s.put("borrowedTitles", game.turn().borrowedTitles());
        s.put("remoteActions", game.players().stream()
                .map(p -> p.number() + "=" + game.turn().remoteActionLocation(p.number()).orElse(null)).toList());
        s.put("startLocation", game.turn().startLocation());
        s.put("sentToBrigAtEndOfTurn", new TreeSet<>(game.turn().sentToBrigAtEndOfTurn()));
        s.put("owedDiscards", game.turn().owedDiscards());
        s.put("pickedDiscards", game.turn().pickedDiscards());
        s.put("actionCostPaid", game.players().stream()
                .map(p -> p.number() + "=" + game.turn().actionCostPaid(p.number())).toList());
        s.put("president", game.president());
        s.put("admiral", game.admiral());
        s.put("cag", game.cag());
        s.put("nukes", game.nukes());
        s.put("moraleLostToExecution", game.moraleLostToExecution());
        s.put("presidentHand", deck(game.presidentHand()));
        s.put("quorumCardsInPlay", game.quorumCardsInPlay());
        for (val id : DeckId.values()) {
            s.put("deck." + id, deck(game.decks().deck(id)));
        }
        for (val player : game.allPlayers()) {
            val prefix = "player" + player.number() + ".";
            s.put(prefix + "character", player.character());
            s.put(prefix + "eliminated", player.eliminated());
            s.put(prefix + "eliminatedCharacter", player.eliminatedCharacter());
            for (val pile : PlayerPile.values()) {
                s.put(prefix + pile, deck(player.pile(pile)));
            }
            s.put(prefix + "miracleTokens", player.miracleTokens());
            s.put(prefix + "infiltrating", player.isInfiltrating());
            s.put(prefix + "revealedCivilianShips", new ArrayList<>(player.revealedCivilianShipIds()));
            s.put(prefix + "turns", player.turns());
            s.put(prefix + "lostAbilities", new TreeSet<>(player.lostAbilities()));
            s.put(prefix + "seenLoyaltyCards", new ArrayList<>(player.seenLoyaltyCards()));
            s.put(prefix + "trauma", player.trauma());
        }
        galactica(s, game.boards().galactica());
        val pegasus = game.boards().pegasus();
        s.put("pegasus.characters", new TreeMap<>(characters(pegasus)));
        s.put("pegasus.damagedLocations", sorted(pegasus.damagedLocations()));
        s.put("pegasus.destroyed", pegasus.destroyed());
        val rebelBasestar = game.boards().rebelBasestar();
        s.put("rebelBasestar.characters", new TreeMap<>(characters(rebelBasestar)));
        s.put("rebelBasestar.allegiance", String.valueOf(rebelBasestar.allegiance()));
        s.put("demetrius.characters", new TreeMap<>(characters(game.boards().demetrius())));
        val newCaprica = game.boards().newCaprica();
        s.put("newCaprica.characters", new TreeMap<>(characters(newCaprica)));
        s.put("newCaprica.step", String.valueOf(newCaprica.step()));
        s.put("newCaprica.lockedShips", newCaprica.lockedShips().stream().map(GameSnapshot::describe).toList());
        s.put("newCaprica.preparedShips", newCaprica.preparedShips().stream().map(GameSnapshot::describe).toList());
        s.put("newCaprica.occupationForces", NewCapricaBoardView.OCCUPATION_TRACK.stream().map(newCaprica::occupationForces).toList());
        val missions = game.missions();
        s.put("missions.active", String.valueOf(missions.active()));
        s.put("missions.activeFaceDown", missions.activeFaceDown());
        s.put("missions.outcome", String.valueOf(missions.outcome()));
        s.put("missions.reached", missions.reached());
        s.put("trauma.pool", new TreeMap<>(game.trauma().pool()));
        s.put("trauma.onLocations", new TreeMap<>(game.trauma().onLocations()));
        s.put("allies", game.allies().inPlay());
        val crossroads = game.crossroads();
        if (crossroads != null) {
            s.put("crossroads.step", crossroads.step());
            s.put("crossroads.leaders", List.of(crossroads.humanLeaders(), crossroads.cylonLeaders()));
            s.put("crossroads.cards", new TreeMap<>(crossroads.cards()));
            s.put("crossroads.tokens", new TreeMap<>(crossroads.tokens()));
            s.put("crossroads.revealed", new TreeSet<>(crossroads.revealed()));
            s.put("crossroads.resolving", crossroads.resolving());
            s.put("crossroads.results", new TreeMap<>(crossroads.results()));
            s.put("crossroads.shown", new TreeMap<>(crossroads.shown()));
            s.put("crossroads.trialDiscarded", new TreeMap<>(crossroads.trialDiscarded()));
        }
        val fleet = game.boards().cylonFleet();
        s.put("fleet.pursuit", fleet.pursuitTrack());
        s.put("fleet.characters", new TreeMap<>(characters(fleet)));
        s.put("fleet.ships", shipsIn(fleet.shipsInSpace()));
        s.put("fleet.damagedLocations", sorted(fleet.damagedLocations()));
        val supply = game.cylonShips();
        s.put("supply.basestars", supply.basestars().stream().map(GameSnapshot::describe).toList());
        s.put("supply.raiders", supply.raiders().stream().map(GameSnapshot::describe).toList());
        s.put("supply.heavyRaiders", supply.heavyRaiders().stream().map(GameSnapshot::describe).toList());
        s.put("supply.centurions", supply.centurions());
        s.put("removed", game.removedComponents().items().stream()
                .map(item -> item instanceof Ship ship ? describe(ship) : String.valueOf(item)).toList());
        s.put("skillCheck", skillCheck(game.activeSkillCheck()));
        return new GameSnapshot(s);
    }

    private static void galactica(Map<String, Object> s, GalacticaBoard board) {
        s.put("galactica.fuel", board.fuel());
        s.put("galactica.food", board.food());
        s.put("galactica.morale", board.morale());
        s.put("galactica.population", board.population());
        s.put("galactica.jumpPreparation", board.jumpPreparation());
        s.put("galactica.hubDestroyed", board.hubDestroyed());
        s.put("galactica.characters", new TreeMap<>(characters(board)));
        s.put("galactica.damagedLocations", sorted(board.damagedLocations()));
        s.put("galactica.reserves", board.reserves().stream().map(GameSnapshot::describe).sorted().toList());
        s.put("galactica.supply", board.supply().stream().map(GameSnapshot::describe).sorted().toList());
        s.put("galactica.damagedShips", board.damagedShips().stream().map(GameSnapshot::describe).sorted().toList());
        s.put("galactica.ships", shipsIn(board.shipsInSpace()));
        s.put("galactica.boardingParty", new LinkedHashMap<>(board.boardingPartyTrack()));
    }

    private static Map<String, Object> deck(Deck<?> deck) {
        val result = new TreeMap<String, Object>();
        result.put("cards", new ArrayList<>(deck.cards()));
        result.put("discarded", new ArrayList<>(deck.discardedCards()));
        result.put("revealed", new ArrayList<>(deck.revealedCards()));
        return result;
    }

    private static Object dieRoll(DieRollView dieRoll) {
        return dieRoll == null ? null : List.of(String.valueOf(dieRoll.value()), dieRoll.cards(), dieRoll.modifier(),
                dieRoll.abilities(), dieRoll.replaced(), dieRoll.fixed());
    }

    private static Object skillCheck(SkillCheck check) {
        if (check == null) {
            return null;
        }
        val result = new TreeMap<String, Object>();
        result.put("type", check.type());
        result.put("target", check.targetPlayerNumber());
        result.put("playedBy", check.playedBy());
        result.put("playedBefore", new TreeMap<>(playedBefore(check)));
        result.put("playedBeforeRevealed", check.playedBeforeRevealed());
        result.put("cardsDivided", check.cardsDivided());
        result.put("shownCards", new TreeMap<>(shownCards(check)));
        for (val pile : SkillCheckPile.values()) {
            result.put("pile." + pile, deck(check.pile(pile)));
        }
        result.put("resolvedAbilities", new ArrayList<>(check.resolvedAbilities()));
        result.put("emergencyDeclared", check.emergencyDeclared());
        result.put("difficultyAdjustment", check.difficultyAdjustment());
        result.put("politicsCountPositive", check.politicsCountPositive());
        result.put("zeroStrengthColor", check.zeroStrengthColor());
        result.put("totalStrength", check.totalStrength());
        result.put("result", check.result());
        result.put("passResultReplaced", check.passResultReplaced());
        result.put("failResultPrevented", check.failResultPrevented());
        return result;
    }

    private static Map<Integer, Object> shownCards(SkillCheck check) {
        val result = new HashMap<Integer, Object>();
        for (int player = 1; player <= 8; player++) {
            val cards = check.shownCards(player);
            if (!cards.isEmpty()) {
                result.put(player, new ArrayList<>(cards));
            }
        }
        return result;
    }

    private static Map<Integer, Object> playedBefore(SkillCheck check) {
        val result = new HashMap<Integer, Object>();
        for (int player = 1; player <= 8; player++) {
            val cards = check.playedBeforeSkillCheck(player);
            if (!cards.isEmpty()) {
                result.put(player, new ArrayList<>(cards));
            }
        }
        return result;
    }

    private static Map<String, Object> characters(Board board) {
        val result = new HashMap<String, Object>();
        board.characters().forEach((character, location) -> result.put(character.name(), location));
        return result;
    }

    private static Map<String, Object> shipsIn(Map<Ship, ?> ships) {
        val result = new TreeMap<String, Object>();
        ships.forEach((ship, location) -> result.put(describe(ship), location));
        return result;
    }

    private static List<String> sorted(Collection<?> values) {
        return values.stream().map(Object::toString).sorted().toList();
    }

    /**
     * A ship with the parts that its own equals ignores: the pilot of a fighter and the damage of a basestar.
     */
    private static String describe(Ship ship) {
        val base = ship.getClass().getSimpleName() + "#" + ship.id();
        if (ship instanceof HumanFighter fighter) {
            return base + " pilot=" + fighter.pilot();
        }
        if (ship instanceof Basestar basestar) {
            return base + " damage=" + basestar.damage();
        }
        return base;
    }
}
