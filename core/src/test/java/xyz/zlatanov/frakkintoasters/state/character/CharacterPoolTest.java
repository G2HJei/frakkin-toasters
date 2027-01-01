package xyz.zlatanov.frakkintoasters.state.character;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

class CharacterPoolTest {

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 7})
    void everyGameStartsWithoutBans(int players) {
        val pool = CharacterPool.without(List.of(), players);

        assertTrue(pool.problem().isEmpty());
        assertTrue(pool.spare() > 0);
    }

    @Test
    void allCylonLeadersCountAsOne() {
        val left = CharacterPool.without(allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAVIL, CAPRICA_SIX), 5);

        assertEquals(4, left.size());
        assertTrue(left.problem().isPresent());
        assertTrue(CharacterPool.without(allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAVIL), 4)
                .problem().isEmpty());
    }

    // "Cylon Leaders may not be used in a three player game" (rule A3.7.2.2)
    @Test
    void aCylonLeaderCountsForNobodyInAThreePlayerGame() {
        assertEquals(3, CharacterPool.without(allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAVIL), 3).size());
    }

    @Test
    void allCylonLeadersMayBeBannedButInASevenPlayerGame() {
        val leaders = Arrays.stream(Character.values()).filter(c -> c.type() == CYLON_LEADER).toList();

        assertTrue(CharacterPool.without(leaders, 6).problem().isEmpty());
        assertTrue(CharacterPool.without(leaders, 7).problem().isPresent());
    }

    @Test
    void oneOfEachRequiredTypeHasToStay() {
        for (val type : List.of(CharacterType.MILITARY_LEADER, CharacterType.POLITICAL_LEADER, CharacterType.PILOT)) {
            val banned = Arrays.stream(Character.values()).filter(c -> c.type() == type).toList();
            assertTrue(CharacterPool.without(banned, 3).problem().isPresent(), type.name());
            assertTrue(CharacterPool.without(banned.subList(1, banned.size()), 3).problem().isEmpty(), type.name());
        }
    }

    // While there are more characters than players somebody can always be banned, and the bans come to an end.
    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 7})
    void thePlayersCanAlwaysBanDownToOneCharacterEach(int players) {
        for (long seed = 0; seed < 50; seed++) {
            val order = new ArrayList<>(List.of(Character.values()));
            Collections.shuffle(order, new Random(seed));
            val banned = new ArrayList<Character>();
            var pool = CharacterPool.without(banned, players);
            while (pool.spare() > 0) {
                banned.add(order.stream().filter(pool::canLose).findFirst().orElseThrow());
                pool = CharacterPool.without(banned, players);
            }
            assertEquals(players, pool.size());
            assertTrue(pool.problem().isEmpty());
        }
    }

    private static List<Character> allBut(Character... left) {
        val kept = List.of(left);
        return Arrays.stream(Character.values()).filter(c -> !kept.contains(c)).toList();
    }
}
