package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.BARREN_PLANET;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.BINARY_STAR;

class JumpPolicyTest extends PolicyHarness {

    private static final int ADAMA = 3;

    private final JumpPolicy policy = new JumpPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // Both go 2 distance: "Barren Planet" for 2 fuel, "Binary Star" for 1.
    @Test
    void theAdmiralJumpsAsFarForLessFuel() {
        assertEquals(new BotMove.Choose(1, null), move(choose(ADAMA,
                new ChooseDestinationEvent(ADAMA, BARREN_PLANET, List.of(BINARY_STAR)),
                new ChooseDestinationEvent(ADAMA, BINARY_STAR, List.of(BARREN_PLANET)))));
    }

    // "Tylium Planet": 2 fuel on 3 or more, a raptor lost otherwise.
    @Test
    void theAdmiralRisksARaptorForTwoFuel() {
        assertEquals(new BotMove.Choose(0, null), move(choose(ADAMA,
                new RiskShipsEvent(ADAMA, RiskShipsEvent.Risk.TYLIUM_PLANET), new NoOpEvent(ADAMA))));
    }
}
