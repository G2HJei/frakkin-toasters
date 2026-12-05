package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

public class BridgeEventProcessor extends LocationActionProcessor<BridgeEvent> {

    // Not while a card lies on "Active Mission": it stays until the next jump (rule 9.9.2).
    public static boolean canAct(GameView game, PlayerView player) {
        return game.missions().active() == null && missionsLeft(game) > 0;
    }

    // The draw pile, or the discard pile it is shuffled from when empty (rule A2.3.12).
    static int missionsLeft(GameView game) {
        val deck = game.decks().<MissionCard>deck(DeckId.MISSION);
        return deck.size() + deck.discardSize();
    }

    @Override
    protected Followup act() {
        ops.skipCrisisDraw();
        val card = ops.missions().activate();
        ops.skillCheck().start(card.skillCheckType());
        return FollowupUtils.beforeSkillCheckFollowups(game);
    }
}
