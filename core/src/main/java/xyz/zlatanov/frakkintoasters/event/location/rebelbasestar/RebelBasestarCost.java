package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static lombok.AccessLevel.PRIVATE;

/**
 * What a Rebel Basestar location costs: a miracle token or a Super Crisis Card of the player's. The event names it: a
 * Super Crisis Card, or null for the token. It is paid before the action. Paying with the token uses no miracle ability,
 * so "The Farm" doesn't stop it (A2.3.10.1).
 */
@NoArgsConstructor(access = PRIVATE)
public final class RebelBasestarCost {

    public static boolean canPay(PlayerView player) {
        return canPayAfterSpending(player, 0);
    }

    /**
     * Whether he can still pay once an ability that takes him there spent its miracle tokens ("Organized", "Resolute").
     */
    public static boolean canPayAfterSpending(PlayerView player, int spentTokens) {
        return player.miracleTokens() > spentTokens || !player.superCrisisCards().isEmpty();
    }

    public static boolean canPay(PlayerView player, SuperCrisisCard superCrisisCard) {
        return superCrisisCard == null
                ? player.hasMiracleToken()
                : player.superCrisisCards().cards().contains(superCrisisCard);
    }

    public static void pay(GameOps ops, PlayerView player, SuperCrisisCard superCrisisCard) {
        if (superCrisisCard == null) {
            ops.player(player.number()).spendMiracleToken();
        } else {
            ops.player(player.number()).discardSuperCrisisCard(superCrisisCard);
        }
    }
}
