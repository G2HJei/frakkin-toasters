package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

/**
 * How many cards a player may put into a check where he puts in any, as everyone can tell: 1 at most in the "Brig" or as a
 * Cylon, 2 when Infiltrating (rules 6.1.2.3 and 6.2.3.2) or in "Detention" (rule 10.3.1), and what his character's abilities
 * change, none for a Super Crisis.
 */
public record CheckLimit(int least, int most) {

    private static final int MISGUIDED = 3;

    public static CheckLimit of(GameProjection game, SkillCheckType type, PlayerProjection player) {
        val held = player.skillCards().count();
        val free = player.location() != Location.BRIG && player.location() != Location.DETENTION;
        val human = Boolean.TRUE.equals(player.human());
        val most = player.location() == Location.BRIG || !human ? 1 : player.infiltrating() || !free ? 2 : held;
        if (type.isSuperCrisis()) {
            return new CheckLimit(1, Math.min(most, held));
        }
        if (has(player, CharacterAbility.VANITY) && game.turn().step() == GameStep.ACTION
                && game.turn().currentPlayer() != player.number()) {
            return new CheckLimit(1, 0);
        }
        val able = has(player, CharacterAbility.CALCULATING) && free ? player.infiltrating() ? 3 : 2
                : has(player, CharacterAbility.MISGUIDED) ? Math.min(most, MISGUIDED) : most;
        return new CheckLimit(has(player, CharacterAbility.IMPULSIVE) && free ? 2 : 1, Math.min(able, held));
    }

    public boolean allows(int cards) {
        return cards == 0 || cards >= least && cards <= most;
    }

    // a revealed Cylon has his character's abilities no more
    private static boolean has(PlayerProjection player, CharacterAbility ability) {
        return player.character() == ability.character() && !player.revealedCylon();
    }
}
