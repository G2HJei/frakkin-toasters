package xyz.zlatanov.frakkintoasters.event.loyalty;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEventProcessor.isHumanWithLoyalty;

public class ChooseExtraLoyaltyCardEventProcessor extends EventProcessor<ChooseExtraLoyaltyCardEvent> {

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && isHumanWithLoyalty(game.player(event.targetPlayerNumber()));
    }

    @Override
    public Followup process() {
        return single(new DealLoyaltyCardsEvent(event.targetPlayerNumber(), 1, true));
    }
}
