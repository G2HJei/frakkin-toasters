package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.*;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

public class CrossroadsTargetEventProcessor extends EventProcessor<CrossroadsTargetEvent> {

    static boolean isTarget(GameView game, int playerNumber, CrossroadsCard card, TraumaToken result, int target) {
        if (target < 1 || target > game.allPlayers().size()) {
            return false;
        }
        val player = game.player(target);
        if (player.eliminated() || player.character() == null) {
            return false;
        }
        if (card == TESTIMONY) {
            return target != playerNumber; // "another player"
        }
        if (card == STRANGE_MUSIC && result == ANTAGONISTIC) {
            // "a human", himself too, but no Cylon Leader draws a Loyalty Card (rule 6.2.1.3)
            return CrossroadsSides.onHumanSide(game, player) && player.character().type() != CYLON_LEADER;
        }
        if (card == THE_OPERA_HOUSE && result == BENEVOLENT) {
            return target != playerNumber && DrawTraumaEventProcessor.hasTrauma(game, target);
        }
        return false;
    }

    @Override
    protected boolean isValid() {
        return isTarget(game, player.number(), event.card(), event.result(), event.targetPlayerNumber());
    }

    @Override
    public Followup process() {
        val target = event.targetPlayerNumber();
        if (event.card() == TESTIMONY) {
            return event.result() == BENEVOLENT
                    ? allOf(single(ForcedDiscards.discardRandom(game, target, 2)), CrossroadsCardFollowups.mayDiscardTrauma(game, target, 2))
                    : allOf(single(CrossroadsCardFollowups.drawTwo(target)),
                    DrawTraumaEventProcessor.hasTrauma(game, target) ? single(new DrawTraumaEvent(target, 2)) : NONE);
        }
        return event.card() == STRANGE_MUSIC
                ? single(new DealLoyaltyCardsEvent(target, 1, false))
                : single(new DrawTraumaEvent(target, 3));
    }
}
