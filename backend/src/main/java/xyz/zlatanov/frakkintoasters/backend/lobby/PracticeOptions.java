package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.Arrays;

/**
 * The options recommended for a practice game: none of them on, no Cylon Leaders, and an easier start for the objective.
 * Its lobby starts with Kobol's, and its page sets the picked objective's with one click, from the wire schema.
 */
public final class PracticeOptions {

    private PracticeOptions() {
    }

    public static GameOptions of(ObjectiveCard objective) {
        val cylonLeaders = Arrays.stream(Character.values())
                .filter(character -> character.type() == CharacterType.CYLON_LEADER)
                .toList();
        return GameOptions.builder()
                .bannedCharacters(cylonLeaders)
                .resources(resources(objective))
                .build();
    }

    private static ResourceModifiers resources(ObjectiveCard objective) {
        return switch (objective) {
            case KOBOL -> new ResourceModifiers(0, 1, 1, 2);
            case EARTH -> new ResourceModifiers(1, 1, 1, 2);
            case IONIAN_NEBULA -> new ResourceModifiers(0, 1, 2, 2);
            case NEW_CAPRICA -> new ResourceModifiers(0, 1, 2, 3);
        };
    }
}
