package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.RollRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Comparator;
import java.util.Optional;

/**
 * "Strategic Planning" on a roll that matters (agents/bots.md, "Talk"): who is about to roll the die asks for it, and the
 * first who holds one says that he plays it, so that the others keep theirs.
 */
public final class RollTalk implements Talker {

    private final TurnPolicy turns = new TurnPolicy();

    @Override
    public Optional<Line> say(Situation situation, Cue cue) {
        if (situation.playing() != Side.HUMAN) {
            return Optional.empty();
        }
        if (cue.kind() == Cue.Kind.ACTION && situation.seat() == cue.opener()) {
            return ask(situation);
        }
        return cue.kind() == Cue.Kind.ACTION || cue.kind() == Cue.Kind.CHAT ? offer(situation) : Optional.empty();
    }

    private Optional<Line> ask(Situation situation) {
        val ask = situation.memory().rollAsk();
        if (ask != null && !ask.rolled() || situation.holds(SkillCardType.STRATEGIC_PLANNING)) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        if (outcomes.playedByTrusted(SkillCardType.STRATEGIC_PLANNING, 1) < situation.tuning().talk().held()) {
            return Optional.empty();
        }
        val values = new ActionValues(situation, outcomes);
        return turns.propose(situation).stream().max(Comparator.comparingInt(Proposal::score))
                .map(best -> event(best.move()))
                .filter(event -> values.lift(event) >= situation.tuning().talk().orders().lift())
                .map(event -> new RollRequest());
    }

    /**
     * The event the move plays, {@code null} where it only chooses one that is asked for next, or waits.
     */
    static Event event(BotMove move) {
        return switch (move) {
            case BotMove.Submit(var event) -> event;
            case BotMove.Choose(var ignored, var then) -> then;
            case BotMove.Anytime(var event) -> event;
            case BotMove.Wait() -> null;
        };
    }

    private static Optional<Line> offer(Situation situation) {
        val ask = situation.memory().rollAsk();
        val outcomes = new Outcomes(situation);
        return ask == null || ask.rolled() || ask.player() == situation.seat() || !outcomes.believes(ask.player())
                || ask.offered().stream().anyMatch(outcomes::believes) || !situation.holds(SkillCardType.STRATEGIC_PLANNING)
                ? Optional.empty() : Optional.of(new Offer(SkillCardType.STRATEGIC_PLANNING));
    }
}
