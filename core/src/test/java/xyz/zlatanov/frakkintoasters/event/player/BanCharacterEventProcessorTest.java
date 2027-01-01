package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class BanCharacterEventProcessorTest extends EventTestHarness<BanCharacterEvent> {

    @BeforeEach
    void theOption() {
        setUp(4, 2);
    }

    @Test
    void aBanWaitsForTheReveal() {
        execute(new BanCharacterEvent(4, WILLIAM_ADAMA));

        assertEquals(List.of(WILLIAM_ADAMA), game.banPicks(4));
        assertEquals(List.of(), game.playerBans());
        assertFollowup(NONE);
    }

    @Test
    void severalPlayersMayBanTheSameCharacter() {
        ops.pickBan(1, WILLIAM_ADAMA);

        execute(new BanCharacterEvent(2, WILLIAM_ADAMA));

        assertEquals(List.of(WILLIAM_ADAMA), game.banPicks(2));
    }

    @Test
    void nobodyBansMoreThanTheOptionSays() {
        ops.pickBan(1, WILLIAM_ADAMA);
        ops.pickBan(1, SAUL_TIGH);

        assertInvalid(new BanCharacterEvent(1, TOM_ZAREK));
    }

    @Test
    void nobodyBansTheSameCharacterTwice() {
        ops.pickBan(1, WILLIAM_ADAMA);

        assertInvalid(new BanCharacterEvent(1, WILLIAM_ADAMA));
    }

    @Test
    void whomTheHostBannedIsNotBannedAgain() {
        setUp(4, 2, SAUL_TIGH);

        assertInvalid(new BanCharacterEvent(2, SAUL_TIGH));
    }

    // With 5 characters for 4 players each bans one, whatever the option says. The Cylon Leaders count as one.
    @Test
    void thePlayersBanNoMoreThanTheHostLeavesToSpare() {
        setUp(4, 5, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAPRICA_SIX, CAVIL, FELIX_GAETA));

        assertEquals(1, BanCharacterEventProcessor.bansEach(game));
        ops.pickBan(1, FELIX_GAETA);
        assertInvalid(new BanCharacterEvent(1, CAVIL));
    }

    @Test
    void theTwoVersionsOfACharacterCountAsOne() {
        setUp(4, 5, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, GAIUS_BALTAR, GAIUS_BALTAR_ALT));

        assertEquals(0, BanCharacterEventProcessor.bansEach(game));
        assertInvalid(new BanCharacterEvent(1, GAIUS_BALTAR));
    }

    @ParameterizedTest
    @EnumSource(names = {"WILLIAM_ADAMA", "LAURA_ROSLIN", "KARA_STARBUCK_THRACE"})
    void theLastOfARequiredTypeIsNotBanned(Character last) {
        setUp(4, 5, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA, CHIEF_GALEN_TYROL));

        assertInvalid(new BanCharacterEvent(1, last));
    }

    @Test
    void theLastCylonLeaderOfASevenPlayerGameIsNotBanned() {
        setUp(7, 5, Arrays.stream(Character.values())
                .filter(c -> c.type() == CAVIL.type() && c != CAVIL).toArray(Character[]::new));

        assertInvalid(new BanCharacterEvent(1, CAVIL));
    }

    // Nobody may play one there, so the ban would be lost.
    @Test
    void aCylonLeaderIsNotBannedInAThreePlayerGame() {
        setUp(3, 5);

        assertInvalid(new BanCharacterEvent(1, CAVIL));
    }

    @Test
    void nobodyBansWithoutTheOption() {
        setUpGame(4);

        assertEquals(0, BanCharacterEventProcessor.bansEach(game));
        assertInvalid(new BanCharacterEvent(1, WILLIAM_ADAMA));
    }

    private void setUp(int players, int bansEach, Character... banned) {
        setUpGame(Game.builder(players).options(GameOptions.builder()
                .bansPerPlayer(bansEach).bannedCharacters(List.of(banned)).build()).build());
    }

    private static Character[] allBut(Character... left) {
        val kept = List.of(left);
        return Arrays.stream(Character.values()).filter(c -> !kept.contains(c)).toArray(Character[]::new);
    }
}
