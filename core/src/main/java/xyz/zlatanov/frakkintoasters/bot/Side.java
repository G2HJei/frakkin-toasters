package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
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

    /**
     * The team a Cylon Leader plays for: the allegiance of most of his Motive Cards, a revealed one counting twice, since
     * he wins with the team that two of his revealed cards favour (rule 16.3.2); the Cylons on a tie.
     */
    public static Team leaderTeam(PlayerProjection leader) {
        int humans = 0;
        for (val card : leader.motiveCards().revealed()) {
            humans += card.allegiance() == Team.HUMANS ? 2 : -2;
        }
        val held = leader.motiveCards().cards() == null ? List.<MotiveCard>of() : leader.motiveCards().cards();
        for (val card : held) {
            humans += card.allegiance() == Team.HUMANS ? 1 : -1;
        }
        return humans > 0 ? Team.HUMANS : Team.CYLONS;
    }
}
