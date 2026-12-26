package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities.canUseMiracle;
import static xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities.canUseOncePerTurn;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;

/**
 * The character abilities used in an interrupt window on its die roll. "Longshot" and "Hotshot" take the place of the
 * roll, so they are used in a window before it; "ECO Officer" and "FTL Operator" reroll, so in a window after it.
 */
@NoArgsConstructor(access = PRIVATE)
public final class RollAbilities {

    public static final List<CharacterAbility> ABILITIES = List.of(ECO_OFFICER, FTL_OPERATOR, LONGSHOT, HOTSHOT);

    private static final int HOTSHOT_BONUS = 2;

    public static boolean hasAbilityFor(GameView game, PlayerView player, InterruptWindow window) {
        return canUseAny(game, player, window) || mayRollBestOfTheBest(game, player, window);
    }

    public static boolean canUseAny(GameView game, PlayerView player, InterruptWindow window) {
        return ABILITIES.stream().anyMatch(ability -> canUse(game, player, ability, window));
    }

    /**
     * @return the question for the abilities on the window's die roll in a game that asks for them after the cards, none
     * when nobody can use one
     */
    public static Followup askAfterCards(GameView game, InterruptWindow window) {
        return game.players().stream().anyMatch(player -> canUseAny(game, player, window))
                ? single(new OpenRollAbilityWindowEvent(window)) : NONE;
    }

    public static boolean canUse(GameView game, PlayerView player, CharacterAbility ability, InterruptWindow window) {
        val roll = game.turn().dieRoll();
        if (roll == null || ability == null) {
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
            case LONGSHOT -> window.startsDieRoll() && onHisTurn && canUseMiracle(game, player, LONGSHOT);
            // Kat, when she would roll in her own Action step: a discarded card's strength +2 instead.
            case HOTSHOT -> window.startsDieRoll() && canHotshot(game, player)
                    && (player.number() == roll.roller() || playedBestOfTheBest(game, player))
                    && !player.skillCards().cards().isEmpty();
            default -> false;
        };
    }

    private static boolean canHotshot(GameView game, PlayerView player) {
        return game.isTurnOf(player.number()) && game.turn().step() == ACTION && player.hasAbility(HOTSHOT);
    }

    // Whoever plays "Best of the Best" on another player's attack rolls it, so Kat is asked for a "Hotshot" after her
    // cards while she holds one, and a card besides it to discard.
    private static boolean mayRollBestOfTheBest(GameView game, PlayerView player, InterruptWindow window) {
        val cards = player.skillCards().cards();
        return canHotshot(game, player) && cards.size() > 1
                && cards.stream().anyMatch(card -> card.type() == BEST_OF_THE_BEST)
                && PlayInterruptCardEventProcessor.canPlay(game, player, BEST_OF_THE_BEST, window);
    }

    private static boolean playedBestOfTheBest(GameView game, PlayerView player) {
        return game.turn().windowCards().stream()
                .anyMatch(played -> played.playerNumber() == player.number() && played.card().type() == BEST_OF_THE_BEST);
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
