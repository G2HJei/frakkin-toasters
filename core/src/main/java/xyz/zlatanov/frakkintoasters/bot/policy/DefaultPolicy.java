package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;

import java.util.List;
import java.util.Optional;

/**
 * Plays what no other policy plays: it passes what the auto-pass toggles would pass (an interrupt card, the cards
 * before a skill check, an ability offered on a trigger: what costs a card or a token), and otherwise takes a random
 * answer of a random class, as the fuzzer does. A Motive Card is revealed as soon as it may be.
 */
public final class DefaultPolicy implements Policy {

    public static final String NAME = "default";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        if (!situation.anytime().isEmpty()) {
            return List.of(proposal(new BotMove.Anytime(Answers.first(situation.anytime())), "at once"));
        }
        if (situation.decide() != null) {
            return List.of(decide(situation, situation.decide()));
        }
        if (situation.choose() != null) {
            return choose(situation, situation.choose()).stream().toList();
        }
        return List.of(proposal(new BotMove.Wait(), "not asked"));
    }

    // asked alone, its score says nothing
    private static Proposal proposal(BotMove move, String reason) {
        return new Proposal(move, reason, 1);
    }

    private static Proposal decide(Situation situation, Decide decide) {
        // What a pass skips is optional and costs a card or a token; the cards into a check are the check itself.
        if (decide.pass() != null && decide.action() != PlayCardsIntoSkillCheckEvent.class) {
            return proposal(new BotMove.Submit(decide.pass()), "pass");
        }
        val event = Answers.random(decide.answers(), situation.random());
        return proposal(new BotMove.Submit(event), "any answer");
    }

    private static Optional<Proposal> choose(Situation situation, Choose choose) {
        if (choose.passOption() != null) {
            return Optional.of(proposal(new BotMove.Choose(choose.passOption(), null), "pass"));
        }
        val alive = Answers.stableOrder(choose.options()).stream()
                .filter(option -> !situation.dead(option))
                .toList();
        if (alive.isEmpty()) {
            return Optional.empty();
        }
        val option = alive.get(situation.random().nextInt(alive.size()));
        val then = situation.optionAnswers(option)
                .map(answers -> Answers.random(answers, situation.random()))
                .orElse(null);
        return Optional.of(proposal(new BotMove.Choose(option, then), "any option"));
    }

    /**
     * The first listed answer, which is always legal: what a seat answers when every policy failed.
     */
    public static Optional<Proposal> firstListed(Situation situation) {
        if (situation.decide() != null) {
            val event = Answers.first(situation.decide().answers());
            return event == null ? Optional.empty() : Optional.of(proposal(new BotMove.Submit(event), "first answer"));
        }
        if (situation.choose() != null) {
            for (val option : Answers.stableOrder(situation.choose().options())) {
                if (!situation.dead(option)) {
                    val then = situation.optionAnswers(option).map(Answers::first).orElse(null);
                    return Optional.of(proposal(new BotMove.Choose(option, then), "first option"));
                }
            }
            return Optional.empty();
        }
        return Optional.of(proposal(new BotMove.Wait(), "not asked"));
    }
}
