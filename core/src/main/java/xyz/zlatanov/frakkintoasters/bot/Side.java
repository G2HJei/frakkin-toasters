package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.List;

/**
 * The side a seat plays for, as its own projection tells it: a seat may change sides in the Sleeper Agent phase.
 */
public enum Side {
    HUMAN,
    // plays for the Cylons and against his exposure
    HIDDEN_CYLON,
    REVEALED_CYLON,
    // plays the side his Motive Cards favour
    CYLON_LEADER;

    public boolean cylon() {
        return this != HUMAN;
    }

    public static Side of(GameProjection projection, int seat) {
        val player = projection.players().stream()
                .filter(candidate -> candidate.number() == seat)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No seat " + seat));
        if (player.character() != null && player.character().type() == CharacterType.CYLON_LEADER) {
            return CYLON_LEADER;
        }
        if (player.revealedCylon()) {
            return REVEALED_CYLON;
        }
        val cards = player.loyaltyCards().cards() == null ? List.<LoyaltyCard>of() : player.loyaltyCards().cards();
        return cards.stream().anyMatch(LoyaltyCard::isCylon) ? HIDDEN_CYLON : HUMAN;
    }
}
