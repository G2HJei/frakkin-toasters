package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.BanDropped;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.CharacterBanned;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class RevealBansEventProcessorTest extends EventTestHarness<RevealBansEvent> {

    @Test
    void aBanOfSeveralPlayersIsToldOfEachAndCountsOnce() {
        setUp(2);
        pick(1, WILLIAM_ADAMA, ROMO_LAMPKIN);
        pick(2, ROMO_LAMPKIN, SAUL_TIGH);
        pick(3, ROMO_LAMPKIN, WILLIAM_ADAMA);

        reveal();

        assertEquals(List.of(WILLIAM_ADAMA, ROMO_LAMPKIN, SAUL_TIGH), game.playerBans());
        assertEquals(List.of(
                new CharacterBanned(1, WILLIAM_ADAMA), new CharacterBanned(1, ROMO_LAMPKIN),
                new CharacterBanned(2, ROMO_LAMPKIN), new CharacterBanned(2, SAUL_TIGH),
                new CharacterBanned(3, ROMO_LAMPKIN), new CharacterBanned(3, WILLIAM_ADAMA)), revealed());
        assertFollowup(NONE);
    }

    // 6 characters for 4 players: two bans count, and the first player's first is one of them wherever he sits.
    @Test
    void aBanThatLeavesSomebodyWithoutACharacterDoesNotCount() {
        setUp(1, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, SAUL_TIGH, CHIEF_GALEN_TYROL, FELIX_GAETA));
        ops.changeCurrentPlayer(3);
        pick(1, CHIEF_GALEN_TYROL);
        pick(2, FELIX_GAETA);
        pick(3, SAUL_TIGH);
        pick(4, SAUL_TIGH);

        reveal();

        assertEquals(List.of(SAUL_TIGH, CHIEF_GALEN_TYROL), game.playerBans());
        assertEquals(List.of(new CharacterBanned(3, SAUL_TIGH), new CharacterBanned(4, SAUL_TIGH),
                new CharacterBanned(1, CHIEF_GALEN_TYROL), new BanDropped(2, FELIX_GAETA)), revealed());
    }

    @Test
    void everyonesFirstBanComesBeforeAnyonesSecond() {
        setUp(2, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, SAUL_TIGH, CHIEF_GALEN_TYROL, FELIX_GAETA));
        pick(1, SAUL_TIGH, CHIEF_GALEN_TYROL);
        pick(2, FELIX_GAETA, SAUL_TIGH);
        pick(3, SAUL_TIGH, FELIX_GAETA);
        pick(4, FELIX_GAETA, CHIEF_GALEN_TYROL);

        reveal();

        assertEquals(List.of(SAUL_TIGH, FELIX_GAETA), game.playerBans());
    }

    // Each bans another of them, as nobody knows the others' bans.
    @Test
    void theLastOfARequiredTypeStays() {
        setUp(1, allBut(WILLIAM_ADAMA, HELENA_CAIN, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CHIEF_GALEN_TYROL, ANASTASIA_DEE_DUALLA));
        pick(1, WILLIAM_ADAMA);
        pick(2, HELENA_CAIN);
        pick(3, CHIEF_GALEN_TYROL);
        pick(4, ANASTASIA_DEE_DUALLA);

        reveal();

        assertEquals(List.of(WILLIAM_ADAMA, CHIEF_GALEN_TYROL), game.playerBans());
    }

    private void reveal() {
        execute(new RevealBansEvent());
    }

    private void pick(int player, Character... characters) {
        for (val character : characters) {
            ops.pickBan(player, character);
        }
    }

    private List<?> revealed() {
        return journal.facts().stream().filter(fact -> fact instanceof CharacterBanned || fact instanceof BanDropped).toList();
    }

    private void setUp(int bansPerPlayer, Character... banned) {
        setUpGame(Game.builder(banned.length == 0 ? 3 : 4).options(GameOptions.builder()
                .bansPerPlayer(bansPerPlayer).bannedCharacters(List.of(banned)).build()).build());
    }

    private static Character[] allBut(Character... left) {
        val kept = List.of(left);
        return Arrays.stream(Character.values()).filter(c -> !kept.contains(c)).toArray(Character[]::new);
    }
}
