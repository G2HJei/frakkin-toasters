package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;

import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.event.player.BanCharacterEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class SetupPolicyTest extends PolicyHarness {

    @Test
    void aTableWithoutAPilotWantsOne() {
        val table = List.of(LAURA_ROSLIN, WILLIAM_ADAMA, FELIX_GAETA);

        assertTrue(SetupPolicy.worth(KARA_STARBUCK_THRACE, table) > SetupPolicy.worth(SAUL_TIGH, table));
        assertTrue(SetupPolicy.worth(KARA_STARBUCK_THRACE, table) > SetupPolicy.worth(TORY_FOSTER, table));
    }

    @Test
    void anEngineeringDrawerBeatsASecondPoliticalLeader() {
        val table = List.of(LAURA_ROSLIN, WILLIAM_ADAMA, LOUANNE_KAT_KATRAINE);

        assertTrue(SetupPolicy.worth(CHIEF_GALEN_TYROL, table) > SetupPolicy.worth(TORY_FOSTER, table));
    }

    @Test
    void theBanGoesToWhomTheBotWouldChooseLast() {
        setUpGame(Game.builder(4).options(GameOptions.builder().playersBanCharacters(true).build()).build());

        val move = new SetupPolicy().propose(decide(1, BanCharacterEvent.class)).orElseThrow().move();

        val ban = (BanCharacterEvent) ((BotMove.Submit) move).event();
        assertEquals(1, ban.playerNumber());
        assertEquals(CharacterType.CYLON_LEADER, ban.character().type());
    }

    @Test
    void aCylonLeaderIsTheLastPick() {
        val table = List.of(LAURA_ROSLIN, WILLIAM_ADAMA, KARA_STARBUCK_THRACE);

        assertTrue(SetupPolicy.worth(TORY_FOSTER, table) > SetupPolicy.worth(CAVIL, table));
    }
}
