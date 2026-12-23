package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_ARBITRATOR;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;

public class UseArbitratorEventProcessor extends EventProcessor<UseArbitratorEvent> {

    static final int ADJUSTMENT = 3;

    public static Followup offer(GameView game) {
        return game.quorumCardHolder(ASSIGN_ARBITRATOR)
                .filter(holder -> canUse(game, holder))
                .map(holder -> one(new UseArbitratorEvent(holder, ADJUSTMENT),
                        new UseArbitratorEvent(holder, -ADJUSTMENT), new NoOpEvent(holder)))
                .orElse(NONE);
    }

    private static boolean canUse(GameView game, int playerNumber) {
        return game.quorumCardHolder(ASSIGN_ARBITRATOR).equals(Optional.of(playerNumber))
                && game.activeSkillCheck() != null
                && game.activeSkillCheck().type() == ADMIRALS_QUARTERS;
    }

    @Override
    protected boolean isValid() {
        return Math.abs(event.adjustment()) == ADJUSTMENT && canUse(game, event.playerNumber());
    }

    @Override
    public Followup process() {
        ops.skillCheck().adjustDifficulty(event.adjustment());
        ops.titles().discardFromPlay(ASSIGN_ARBITRATOR);
        return NONE;
    }
}
