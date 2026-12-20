package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.RESOLUTE;

/**
 * Who takes a "Human Action" and who a "Cylon Action" of a New Caprica location (rule 9.8.1): a human player, an
 * Infiltrating Cylon Leader included, and a Cylon player. "Resolute" takes either, Infiltrating or not (FAQ).
 */
@NoArgsConstructor(access = PRIVATE)
public final class ActionSide {

    public static boolean takesHumanAction(GameView game, PlayerView player) {
        return player.isHuman() || actsByResolute(game, player);
    }

    public static boolean takesCylonAction(GameView game, PlayerView player) {
        return !player.isHuman() || actsByResolute(game, player);
    }

    /**
     * @return whether the player is taking a location's action by "Resolute" right now
     */
    public static boolean actsByResolute(GameView game, PlayerView player) {
        return player.hasAbility(RESOLUTE) && game.turn().remoteActionLocation(player.number()).isPresent();
    }
}
