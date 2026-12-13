package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.loyalty.FinalFiveCards;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.DETECTOR_SABOTAGE;

public class LookAtLoyaltyCardEventProcessor extends EventProcessor<LookAtLoyaltyCardEvent> {

    // Only another human's Loyalty Cards are examined: a player sees his own, and a revealed Cylon is no longer hidden.
    // The distinction matters, as only another player's examination resolves a Final Five card (rule 5.4.1.1).
    public static boolean canExamine(GameView game, int playerNumber, int targetPlayerNumber) {
        return targetPlayerNumber != playerNumber && game.player(targetPlayerNumber).isHuman();
    }

    public static boolean anyoneToExamine(GameView game, int playerNumber) {
        return game.players().stream().anyMatch(other -> canExamine(game, playerNumber, other.number()));
    }

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && canExamine(game, player.number(), event.targetPlayerNumber());
    }

    @Override
    public Followup process() {
        if (game.crisisCardsInPlay().contains(DETECTOR_SABOTAGE)) {
            return Followup.NONE; // "Players may not look at other players' Loyalty Cards."
        }
        val seen = ops.player(player.number()).lookAtLoyaltyCard(event.targetPlayerNumber());
        return seen.map(card -> FinalFiveCards.seen(player.number(), event.targetPlayerNumber(), List.of(card)))
                .orElse(Followup.NONE);
    }
}
