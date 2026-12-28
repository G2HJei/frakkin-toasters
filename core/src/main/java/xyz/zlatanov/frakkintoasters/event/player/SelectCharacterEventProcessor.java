package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.EmotionallyFragileEventProcessor;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MUST_LAUNCH_IN_VIPER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.DISREPUTABLE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.SUPPORT;

public class SelectCharacterEventProcessor extends EventProcessor<SelectCharacterEvent> {

    private Character selectedCharacter;

    @Override
    public void init() {
        selectedCharacter = event.selectedCharacter();
    }

    @Override
    public boolean isValid() {
        return player.character() == null && canBeSelected(game, selectedCharacter)
                && (game.turn().number() > 0 || suitsStartingCylon());
    }

    // The player who starts as a Cylon (GameOptions.startingCylon) is no Cylon Leader. So those who choose before him leave
    // him a human, and the last of them is the Leader of a game that needs one, or he could find no character.
    private boolean suitsStartingCylon() {
        val startingCylon = game.options().startingCylon();
        if (startingCylon == null) {
            return true;
        }
        if (startingCylon == player.number()) {
            return selectedCharacter.type() != CYLON_LEADER;
        }
        if (selectedCharacter.type() == CYLON_LEADER || game.player(startingCylon).character() != null) {
            return true;
        }
        val leaderLeftToOthers = isCylonLeaderSelected(game) || game.players().stream()
                .anyMatch(other -> other.character() == null && other.number() != player.number() && other.number() != startingCylon);
        val humanLeft = Arrays.stream(Character.values())
                .filter(character -> character.type() != CYLON_LEADER && !isBanned(game, character) && !isTaken(game, character))
                .anyMatch(character -> character != selectedCharacter
                        && selectedCharacter.otherVersion().filter(character::equals).isEmpty());
        return humanLeft && (leaderLeftToOthers || !CharacterPool.needsCylonLeader(game.allPlayers().size()));
    }

    /**
     * @return whether a player without a character may select this one: at setup (rule A3.7.2), or after an execution,
     * when he "may choose any character without regard to character type" (rule 7.1). A banned one only after an
     * execution that finds nobody else left, before the humans lose for want of a character (rule 7.2, choices.md)
     */
    public static boolean canBeSelected(GameView game, Character character) {
        if (character == null || isTaken(game, character)) {
            return false;
        }
        if (game.turn().number() > 0) {
            return canReplaceExecuted(game, character)
                    && (!isBanned(game, character) || Arrays.stream(Character.values())
                    .noneMatch(other -> !isBanned(game, other) && canReplaceExecuted(game, other)));
        }
        return !isBanned(game, character) && typeIsMostPlentiful(game, character)
                && respectsCylonLeaderRule(game, character);
    }

    // Cylon Leaders are chosen at setup only.
    private static boolean canReplaceExecuted(GameView game, Character character) {
        return character.type() != CYLON_LEADER && !isTaken(game, character);
    }

    private static boolean isBanned(GameView game, Character character) {
        return game.options().bannedCharacters().contains(character) || game.playerBans().contains(character);
    }

    @Override
    public Followup process() {
        ops.player(player.number()).selectCharacter(selectedCharacter);
        if (game.turn().number() > 0 && EmotionallyFragileEventProcessor.executesAtOnce(game, selectedCharacter)) {
            // "In effect there is no effect except to pick another new character so nothing really changes": the execution
            // under way finishes for that one.
            ops.player(player.number()).removeCharacter();
            return Arrays.stream(Character.values()).noneMatch(character -> canBeSelected(game, character))
                    ? single(new CylonsWinEvent()) // rule 7.2
                    : single(new PlayerDecisionEvent<>(player.number(), SelectCharacterEvent.class));
        }
        // Tom Zarek (alt.)'s "Disreputable": he starts the game holding a Mutiny Card, and draws it at once when he
        // replaces an executed character (rule A2.1.1.18).
        if (!player.hasAbility(DISREPUTABLE)) {
            return startLocation();
        }
        ops.player(player.number()).useAbility(DISREPUTABLE);
        return allOf(startLocation(), single(new DrawMutinyCardEvent(player.number())));
    }

    private Followup startLocation() {
        val setup = PlaceInSetupLocationEventProcessor.startLocations(game, selectedCharacter);
        if (setup.size() == 1) {
            moveToSetup(setup.getFirst());
            return NONE;
        } else if (setup.size() > 1) {
            return multipleSetupOptionsFollowup(setup);
        } else {
            return specialSetupFollowup();
        }
    }

    // An executed character "may no longer be used during the game", and neither may his other version.
    private static boolean isTaken(GameView game, Character character) {
        val taken = Stream.concat(
                        selectedCharacters(game).stream(),
                        game.removedComponents().items().stream().filter(Character.class::isInstance).map(Character.class::cast))
                .toList();
        return taken.contains(character) || character.otherVersion().filter(taken::contains).isPresent();
    }

    // The banned characters count too, so the types come up in the order they would without the bans. A type that has
    // nobody left to choose is passed over for the next one, or a player could find no character (choices.md).
    private static boolean typeIsMostPlentiful(GameView game, Character character) {
        val excludedTypes = List.of(SUPPORT, CYLON_LEADER);
        val selectedType = character.type();
        if (excludedTypes.contains(selectedType)) {
            return true;
        }
        val currentlySelectedCharacters = selectedCharacters(game);
        val open = Arrays.stream(Character.values())
                .filter(c -> !isBanned(game, c) && !isTaken(game, c))
                .map(Character::type)
                .collect(Collectors.toSet());
        val mostPlentiful = Arrays.stream(Character.values())
                .filter(c -> !currentlySelectedCharacters.contains(c))
                .map(Character::type)
                .filter(t -> !excludedTypes.contains(t) && open.contains(t))
                .collect(Collectors.groupingBy(t -> t, Collectors.counting()))
                .entrySet().stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getValue,
                        Collectors.mapping(Map.Entry::getKey, Collectors.toList())
                ))
                .entrySet().stream()
                .max(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .orElse(List.of());
        return mostPlentiful.contains(selectedType);
    }

    // "Only one Cylon Leader may be chosen in any game. To play a seven player game, one player must play a Cylon Leader,
    // but Cylon Leaders may not be used in a three player game." (rule A3.7.2.2)
    private static boolean respectsCylonLeaderRule(GameView game, Character character) {
        val playerCount = game.allPlayers().size();
        val cylonLeaderSelected = isCylonLeaderSelected(game);
        if (character.type() != CYLON_LEADER) {
            // The last player to choose in a 7 player game must be the Leader if nobody else is.
            val lastToChoose = selectedCharacters(game).size() == playerCount - 1;
            return !CharacterPool.needsCylonLeader(playerCount) || cylonLeaderSelected || !lastToChoose;
        }
        return CharacterPool.mayHaveCylonLeader(playerCount) && !cylonLeaderSelected;
    }

    private static boolean isCylonLeaderSelected(GameView game) {
        return selectedCharacters(game).stream().anyMatch(character -> character.type() == CYLON_LEADER);
    }

    private static List<Character> selectedCharacters(GameView game) {
        return game.players()
                .stream()
                .map(PlayerView::character)
                .filter(Objects::nonNull)
                .toList();
    }

    private void moveToSetup(Location setupLocation) {
        PlaceInSetupLocationEventProcessor.startAt(ops, selectedCharacter, setupLocation);
    }

    private Followup multipleSetupOptionsFollowup(List<Location> setup) {
        return one(setup.stream()
                .map(loc -> (Event) new PlaceInSetupLocationEvent(event.playerNumber(), loc))
                .toArray(Event[]::new));
    }

    private Followup specialSetupFollowup() {
        return switch (selectedCharacter) {
            case KARL_HELO_AGATHON -> NONE;
            case LEE_APOLLO_ADAMA -> launchApollo();
            default -> throw new FrakCallTheAdmiralException();
        };
    }

    // "Setup: Launch and pilot a viper". Selected after an execution with no viper in the "Reserves", nor an assault
    // raptor, which counts as one (rule 11.3.2.2), he starts on the "Hangar Deck" instead (rule A2.1.1.12).
    private Followup launchApollo() {
        if (galacticaBoard.reserves().stream().noneMatch(HumanFighterView.class::isInstance)) {
            ops.player(selectedCharacter).moveTo(HANGAR_DECK);
            return NONE;
        }
        return single(new PlayerDecisionEvent<>(event.playerNumber(), LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER));
    }
}
