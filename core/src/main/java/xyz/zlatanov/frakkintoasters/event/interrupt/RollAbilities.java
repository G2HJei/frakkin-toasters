package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities.canUseMiracle;
import static xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities.canUseOncePerTurn;
import static xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor.isClosed;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;

/**
 * The character abilities used in an interrupt window on its die roll. "Longshot" and "Hotshot" take the place of the
 * roll, so they are used in a window before it, or before a reroll; "ECO Officer" and "FTL Operator" reroll, so in a
 * window after it.
 */
@NoArgsConstructor(access = PRIVATE)
public final class RollAbilities {

    public static final List<CharacterAbility> ABILITIES = List.of(ECO_OFFICER, FTL_OPERATOR, LONGSHOT, HOTSHOT);

    private static final int HOTSHOT_BONUS  = 2;
    private static final int LOWEST_RESULT  = 1;
    private static final int HIGHEST_RESULT = 8;

    public static boolean hasAbilityFor(GameView game, PlayerView player, InterruptWindow window) {
        return ABILITIES.stream().anyMatch(ability -> canUse(game, player, ability, window));
    }

    /**
     * @return whether the player may use the ability so in the window. Its discard is his to hold
     */
    public static boolean isUse(GameView game, PlayerView player, UsedRollAbility used, InterruptWindow window) {
        if (!canUse(game, player, used.ability(), window)) {
            return false;
        }
        return switch (used.ability()) {
            case HOTSHOT -> used.card() != null && used.result() == null;
            case LONGSHOT -> used.card() == null && used.result() != null
                    && used.result() >= LOWEST_RESULT && used.result() <= HIGHEST_RESULT;
            default -> used.card() == null && used.result() == null;
        };
    }

    private static boolean canUse(GameView game, PlayerView player, CharacterAbility ability, InterruptWindow window) {
        val roll = game.turn().dieRoll();
        // Only a window that opened before one question took both (journal format 87) asks him for his ability twice.
        val usedOne = game.turn().windowAbilities().stream().anyMatch(used -> used.playerNumber() == player.number());
        if (roll == null || isClosed(game) || usedOne) {
            return false;
        }
        val onHisTurn = game.isTurnOf(player.number()); // not in the Crossroads phase, which interrupts the turn
        return switch (ability) {
            // Helo, during his turn, once a turn: reroll the die just rolled.
            case ECO_OFFICER -> window.followsDieRoll() && canReroll(roll) && onHisTurn
                    && canUseOncePerTurn(game, player, ECO_OFFICER);
            // Gaeta, whenever "FTL Control" is activated: reroll its die, once for each activation.
            case FTL_OPERATOR -> window instanceof AfterFtlControlRoll && canReroll(roll)
                    && player.hasAbility(FTL_OPERATOR) && !roll.abilities().contains(FTL_OPERATOR);
            // Anders, once a game, on his turn: choose a roll's result instead of rolling.
            case LONGSHOT -> window.precedesDieRoll() && onHisTurn && canUseMiracle(game, player, LONGSHOT);
            // Kat, when she would roll in her own Action step: a discarded card's strength +2 instead. On another player's
            // attack she does once her "Best of the Best" has resolved.
            case HOTSHOT -> window.precedesDieRoll() && onHisTurn && game.turn().step() == ACTION
                    && player.hasAbility(HOTSHOT)
                    && player.number() == roll.roller()
                    && !player.skillCards().cards().isEmpty();
            default -> false;
        };
    }

    // A face an ability set ("Hotshot", "Longshot") has no die to reroll.
    public static boolean canReroll(DieRollView roll) {
        return roll.value() != null && !roll.replaced();
    }

    public static boolean rerolls(CharacterAbility ability) {
        return ability == ECO_OFFICER || ability == FTL_OPERATOR;
    }

    public static int hotshotResult(SkillCard card) {
        return card.value() + HOTSHOT_BONUS;
    }
}
