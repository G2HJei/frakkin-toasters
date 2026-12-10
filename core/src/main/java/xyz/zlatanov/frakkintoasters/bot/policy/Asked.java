package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.Optional;

/**
 * The answers of a decision on an action the seat is asked now, or that an option of its choice asks at once: an answer
 * to it is then the option with its intent.
 *
 * @param option {@code null} for the decision itself
 */
record Asked(Integer option, LegalAnswers answers) {

    static Asked of(Situation situation, Class<? extends Event> action) {
        if (situation.decide() != null) {
            return situation.decide().action() == action ? new Asked(null, situation.decide().answers()) : null;
        }
        if (situation.choose() == null) {
            return null;
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.choose().options().get(option) instanceof Followup.Single(PlayerDecisionEvent<?> decision)
                    && decision.action() == action && !situation.dead(option)) {
                val answers = situation.optionAnswers(option);
                if (answers.isPresent()) {
                    return new Asked(option, answers.get());
                }
            }
        }
        return null;
    }

    BotMove move(Event event) {
        return option == null ? new BotMove.Submit(event) : new BotMove.Choose(option, event);
    }

    Optional<Proposal> propose(Event event, String reason) {
        return Optional.of(new Proposal(move(event), reason));
    }

    /**
     * The choice's option that does nothing, {@code null} without one.
     */
    static Integer noOp(Situation situation) {
        if (situation.choose() == null) {
            return null;
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.choose().options().get(option) instanceof Followup.Single(NoOpEvent ignored)) {
                return option;
            }
        }
        return null;
    }
}
