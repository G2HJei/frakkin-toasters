package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class SetupPolicyTest {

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
    void aCylonLeaderIsTheLastPick() {
        val table = List.of(LAURA_ROSLIN, WILLIAM_ADAMA, KARA_STARBUCK_THRACE);

        assertTrue(SetupPolicy.worth(TORY_FOSTER, table) > SetupPolicy.worth(CAVIL, table));
    }
}
