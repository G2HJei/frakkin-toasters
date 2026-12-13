package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEventProcessor;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class AllyTargetEventProcessor extends EventProcessor<AllyTargetEvent> {

    static boolean isTarget(GameView game, int playerNumber, AllyCard card, int target) {
        if (target == playerNumber || target < 1 || target > game.allPlayers().size()
                || game.player(target).character() == null) { // an eliminated player has none
            return false;
        }
        return switch (card) {
            case HELENA_CAIN -> ExecuteEventProcessor.canBeExecuted(game, target); // never a revealed Cylon (errata)
            case SAUL_TIGH -> SendToBrigEventProcessor.canBeSentToBrig(game, target);
            case GAIUS_BALTAR -> LookAtLoyaltyCardEventProcessor.canExamine(game, playerNumber, target)
                    && !game.player(target).loyaltyCards().isEmpty();
            default -> false;
        };
    }

    @Override
    protected boolean isValid() {
        return event.card() != null && isTarget(game, player.number(), event.card(), event.targetPlayerNumber());
    }

    @Override
    public Followup process() {
        return switch (event.card()) {
            case HELENA_CAIN -> single(new ExecuteEvent(event.targetPlayerNumber()));
            case SAUL_TIGH -> single(new SendToBrigEvent(event.targetPlayerNumber()));
            case GAIUS_BALTAR -> single(new LookAtLoyaltyCardEvent(player.number(), event.targetPlayerNumber()));
            default -> throw new FrakCallTheAdmiralException(event.card() + " picks no player");
        };
    }
}
