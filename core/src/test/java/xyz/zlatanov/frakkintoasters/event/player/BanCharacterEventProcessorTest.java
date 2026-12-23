package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class BanCharacterEventProcessorTest extends EventTestHarness<BanCharacterEvent> {

    @BeforeEach
    void theOption() {
        setUp(4);
    }

    @Test
    void aBanGoesOnWithTheNextPlayerClockwise() {
        execute(new BanCharacterEvent(4, WILLIAM_ADAMA));

        assertEquals(List.of(WILLIAM_ADAMA), game.playerBans());
        assertFollowup(new PlayerDecisionEvent<>(1, BanCharacterEvent.class));
    }

    @Test
    void theLastBanOfEachPlayerIsTheLast() {
        setUpAfterBans(WILLIAM_ADAMA, SAUL_TIGH, HELENA_CAIN, LOUIS_HOSHI, FELIX_GAETA);

        execute(new BanCharacterEvent(3, ELLEN_TIGH));

        assertFollowup(NONE);
    }

    @Test
    void nobodyBansMoreThanTheOptionSays() {
        setUpAfterBans(WILLIAM_ADAMA, SAUL_TIGH, HELENA_CAIN, LOUIS_HOSHI, FELIX_GAETA, ELLEN_TIGH);

        assertInvalid(new BanCharacterEvent(1, TOM_ZAREK));
    }

    @Test
    void theBansStopWithACharacterForEachPlayer() {
        // the Cylon Leaders count as one, so 4 players keep 5 besides one of these
        setUp(4, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAPRICA_SIX, CAVIL, FELIX_GAETA));

        execute(new BanCharacterEvent(1, FELIX_GAETA));

        assertEquals(NONE, BanCharacterEventProcessor.offer(game, 2));
    }

    @Test
    void theTwoVersionsOfACharacterCountAsOne() {
        setUp(4, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, GAIUS_BALTAR, GAIUS_BALTAR_ALT));

        assertInvalid(new BanCharacterEvent(1, GAIUS_BALTAR));
        assertEquals(NONE, BanCharacterEventProcessor.offer(game, 1));
    }

    @ParameterizedTest
    @EnumSource(names = {"WILLIAM_ADAMA", "LAURA_ROSLIN", "KARA_STARBUCK_THRACE"})
    void theLastOfARequiredTypeIsNotBanned(Character last) {
        setUp(4, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA, CHIEF_GALEN_TYROL));

        assertInvalid(new BanCharacterEvent(1, last));
    }

    @Test
    void theLastCylonLeaderOfASevenPlayerGameIsNotBanned() {
        setUp(7, Arrays.stream(Character.values())
                .filter(c -> c.type() == CAVIL.type() && c != CAVIL).toArray(Character[]::new));

        assertInvalid(new BanCharacterEvent(1, CAVIL));
        assertEquals(single(new PlayerDecisionEvent<>(1, BanCharacterEvent.class)), BanCharacterEventProcessor.offer(game, 1));
    }

    // Nobody may play one there, so the ban would be lost.
    @Test
    void aCylonLeaderIsNotBannedInAThreePlayerGame() {
        setUp(3);

        assertInvalid(new BanCharacterEvent(1, CAVIL));
    }

    @ParameterizedTest
    @EnumSource(names = {"SAUL_TIGH", "WILLIAM_ADAMA"})
    void aBannedCharacterIsNotBannedAgain(Character banned) {
        setUp(4, SAUL_TIGH);
        ops.banCharacter(1, WILLIAM_ADAMA);

        assertInvalid(new BanCharacterEvent(2, banned));
    }

    @Test
    void nobodyBansWithoutTheOption() {
        setUpGame(4);

        assertEquals(NONE, BanCharacterEventProcessor.offer(game, 1));
        assertInvalid(new BanCharacterEvent(1, WILLIAM_ADAMA));
    }

    // 3 players of 2 bans each
    private void setUpAfterBans(Character... banned) {
        setUpGame(Game.builder(3).options(GameOptions.builder().bansPerPlayer(2).build()).build());
        for (int i = 0; i < banned.length; i++) {
            ops.banCharacter(i % 3 + 1, banned[i]);
        }
    }

    private void setUp(int players, Character... banned) {
        setUpGame(Game.builder(players).options(GameOptions.builder()
                .bansPerPlayer(GameOptions.MOST_BANS_PER_PLAYER).bannedCharacters(List.of(banned)).build()).build());
    }

    private static Character[] allBut(Character... left) {
        val kept = List.of(left);
        return Arrays.stream(Character.values()).filter(c -> !kept.contains(c)).toArray(Character[]::new);
    }
}
