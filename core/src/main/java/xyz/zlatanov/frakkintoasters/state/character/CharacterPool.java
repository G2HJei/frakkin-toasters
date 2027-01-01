package xyz.zlatanov.frakkintoasters.state.character;

import lombok.val;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.MILITARY_LEADER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.PILOT;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.POLITICAL_LEADER;

/**
 * The characters the bans leave for the players to choose from as a game starts, and whether everybody finds one.
 *
 * @param characters without the Cylon Leaders where none may be played (rule A3.7.2.2)
 */
public record CharacterPool(Set<Character> characters, int playerCount) {

    private static final int                 NO_LEADER_PLAYERS  = 3;
    private static final int                 ONE_LEADER_PLAYERS = 7;
    // the types rule A3.7.2 has the players choose from by turns
    private static final List<CharacterType> REQUIRED_TYPES     = List.of(MILITARY_LEADER, POLITICAL_LEADER, PILOT);

    public static CharacterPool without(Collection<Character> banned, int playerCount) {
        val characters = EnumSet.allOf(Character.class);
        characters.removeAll(banned);
        if (!mayHaveCylonLeader(playerCount)) {
            characters.removeIf(character -> character.type() == CYLON_LEADER);
        }
        return new CharacterPool(characters, playerCount);
    }

    public static boolean mayHaveCylonLeader(int playerCount) {
        return playerCount > NO_LEADER_PLAYERS;
    }

    public static boolean needsCylonLeader(int playerCount) {
        return playerCount >= ONE_LEADER_PLAYERS;
    }

    /**
     * @return how many players find a character: only one Cylon Leader and one version of a character may be in a game
     * (rules A3.7.2.1, A3.7.2.2), so the Leaders count as one, and so do two versions
     */
    public int size() {
        val people = characters.stream()
                .filter(character -> character.type() != CYLON_LEADER)
                .filter(character -> character.otherVersion()
                        .filter(other -> other.compareTo(character) < 0 && characters.contains(other)).isEmpty())
                .count();
        return (int) people + (hasCylonLeader() ? 1 : 0);
    }

    /**
     * @return why the players of the game can't all choose a character, empty when they can
     */
    public Optional<String> problem() {
        val missing = REQUIRED_TYPES.stream()
                .filter(type -> characters.stream().noneMatch(character -> character.type() == type))
                .findFirst();
        if (missing.isPresent()) {
            return Optional.of("A " + missing.get().name().toLowerCase().replace('_', ' ')
                    + " has to stay unbanned, as at least one military leader, political leader and pilot");
        }
        if (needsCylonLeader(playerCount) && !hasCylonLeader()) {
            return Optional.of("A game of " + playerCount + " players needs a Cylon Leader: one has to stay unbanned");
        }
        if (size() < playerCount) {
            return Optional.of("The bans leave characters for " + size() + " players, and there are " + playerCount
                    + ": the Cylon Leaders count as one, and so do both versions of a character");
        }
        return Optional.empty();
    }

    /**
     * @return whether the character may be banned too, so that every player still finds one to choose
     */
    public boolean canLose(Character character) {
        if (!characters.contains(character)) {
            return false;
        }
        val left = EnumSet.copyOf(characters);
        left.remove(character);
        return new CharacterPool(left, playerCount).problem().isEmpty();
    }

    /**
     * @return how many players more would find a character. While there is one to spare, some character can be banned
     */
    public int spare() {
        return size() - playerCount;
    }

    private boolean hasCylonLeader() {
        return characters.stream().anyMatch(character -> character.type() == CYLON_LEADER);
    }
}
