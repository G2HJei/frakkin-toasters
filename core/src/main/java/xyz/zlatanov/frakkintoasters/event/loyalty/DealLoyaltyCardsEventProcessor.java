package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class DealLoyaltyCardsEventProcessor extends EventProcessor<DealLoyaltyCardsEvent> {

    /**
     * @return whether the player is a human who takes Loyalty Cards: "Cylon Leaders do not receive Loyalty Cards" (rule
     * 6.2.2), an Infiltrating one neither
     */
    public static boolean isHumanWithLoyalty(PlayerView player) {
        return player.isHuman() && player.character().type() != CYLON_LEADER;
    }

    @Override
    protected boolean isValid() {
        return event.count() >= 0 && player.character() != null && player.character().type() != CYLON_LEADER;
    }

    @Override
    public Followup process() {
        val count = Math.min(event.count(), game.decks().loyaltyCardsLeft());
        if (count == 0) {
            return NONE;
        }
        val dealt = ops.player(player.number()).drawLoyaltyCards(count);
        // A Cylon who is dealt the card doesn't reveal it, he passes it on (rule 5.5.2.2): the Sleeper Agent phase does.
        return dealt.contains(MUTINEER) && player.isHuman()
                ? single(new RevealMutineerEvent(player.number(), !event.extra()))
                : NONE;
    }
}
