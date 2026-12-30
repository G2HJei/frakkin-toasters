package xyz.zlatanov.frakkintoasters.state;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PracticeOptionsTest {

    @Test
    void thePracticeOptionsGiveMoreResourcesByTheObjectiveAndNoCylonLeaders() {
        val resources = Map.of(
                ObjectiveCard.KOBOL, new ResourceModifiers(0, 1, 1, 2),
                ObjectiveCard.EARTH, new ResourceModifiers(1, 1, 1, 2),
                ObjectiveCard.IONIAN_NEBULA, new ResourceModifiers(0, 1, 2, 2),
                ObjectiveCard.NEW_CAPRICA, new ResourceModifiers(0, 1, 2, 3));
        val cylonLeaders = Stream.of(Character.values())
                .filter(character -> character.type() == CharacterType.CYLON_LEADER).toList();

        for (val objective : ObjectiveCard.values()) {
            val options = PracticeOptions.of(objective);
            assertEquals(GameOptions.builder().bannedCharacters(cylonLeaders).resources(resources.get(objective)).build(), options);
            assertTrue(options.problem(6).isEmpty(), "only a 7 player game needs a Leader");
        }
    }
}
