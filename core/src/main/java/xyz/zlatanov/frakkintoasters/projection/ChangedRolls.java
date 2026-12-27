package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities.rerolls;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EVASIVE_MANOEUVRES;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.MAXIMUM_FIREPOWER;

/**
 * How often each player's cards and abilities changed what a die roll came to, for better or worse. Each one is judged
 * by the finished roll without it: the modifiers of the others stay, and a reroll gives way to the face it rerolled. A
 * roll is finished once the next one starts, the turn ends or the game does.
 */
final class ChangedRolls {

    /**
     * @param rerolled the face a reroll took away, null for anything else
     * @param replaces it took the place of the roll ("Longshot", "Hotshot") or of what it decides ("Best of the Best"),
     *                 so there is no outcome without it to compare with, and it counts
     */
    private record Play(int playerNumber, int modifier, Integer rerolled, boolean replaces) {
    }

    private final Map<Integer, Integer> changed = new HashMap<>();
    private final List<Play>            plays   = new ArrayList<>();
    // whose card or ability the window just resolved: the facts of the roll don't say it
    private       int                   resolvedBy;

    int by(int playerNumber) {
        return changed.getOrDefault(playerNumber, 0);
    }

    // To call before the fact applies, while the game still holds the roll.
    void read(GameView game, Fact fact) {
        switch (fact) {
            case InterruptFact.InterruptCardResolved(var card) -> resolvedBy = card.playerNumber();
            case InterruptFact.RollAbilityResolved(var used) -> resolvedBy = used.playerNumber();
            case GameFact.DieRollCardPlayed(var card, int modifier) -> plays.add(new Play(resolvedBy, modifier,
                    card == EVASIVE_MANOEUVRES || card == MAXIMUM_FIREPOWER ? game.turn().dieRoll().value() : null,
                    card == BEST_OF_THE_BEST));
            // the other abilities set the face (DieRollReplaced)
            case GameFact.DieRollAbilityUsed(var ability) when rerolls(ability) ->
                    plays.add(new Play(resolvedBy, 0, game.turn().dieRoll().value(), false));
            case GameFact.DieRollReplaced ignored -> plays.add(new Play(resolvedBy, 0, null, true));
            case GameFact.DieRollStarted ignored -> finishRoll(game);
            case GameFact.TurnStarted ignored -> finishRoll(game);
            default -> {
            }
        }
    }

    void finishRoll(GameView game) {
        val roll = game.turn().dieRoll();
        // a roll from before the rolls were labeled doesn't say what it decides
        val labeled = roll != null && (roll.steps() != null || roll.cards().contains(BEST_OF_THE_BEST));
        if (labeled && roll.value() != null) {
            val lastReroll = plays.stream().filter(play -> play.rerolled() != null).reduce((first, second) -> second);
            for (val play : plays) {
                // an earlier reroll's face was rolled again anyway
                val rerolled = lastReroll.filter(last -> last == play).map(Play::rerolled);
                // nothing modifies a face an ability set (rule A2.1.1.13), so only a reroll led to it
                val counts = rerolled.isPresent() || !roll.fixed();
                if (play.replaces()
                        || counts && roll.differsFrom(rerolled.orElse(roll.value()), roll.modifier() - play.modifier())) {
                    changed.merge(play.playerNumber(), 1, Integer::sum);
                }
            }
        }
        plays.clear();
    }
}
