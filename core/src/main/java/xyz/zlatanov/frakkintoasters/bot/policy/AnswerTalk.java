package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.Heard;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Deal;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.CanPass;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.GiveOrder;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal.Asked;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Suspect;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What the seat answers to a person's question or request (agents/bots.md, "Talk"). Whoever is asked by name always
 * answers; of a question to everyone only who has something to say. No answer tells a reason.
 */
public final class AnswerTalk implements Talker {

    @Override
    public Optional<Line> say(Situation situation, Cue cue) {
        if (cue.kind() != Cue.Kind.CHAT) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        return situation.memory().questions().stream()
                .flatMap(asked -> answer(situation, outcomes, asked).stream())
                .findFirst();
    }

    /**
     * Whom it gives the "Executive Order" somebody asked for, as it takes its action: only then is it decided.
     */
    @Override
    public Optional<Line> say(Situation situation, BotMove move) {
        if (!Cue.asksAction(situation.projection()) || situation.projection().turn().currentPlayer() != situation.seat()
                || situation.memory().questions().stream().noneMatch(asked -> asked.line() instanceof OrderRequest)) {
            return Optional.empty();
        }
        return Optional.ofNullable(RollTalk.event(move)).map(event ->
                event instanceof ExecutiveOrderEvent order && order.targetPlayerNumber() != null
                        ? new GiveOrder(situation.player(order.targetPlayerNumber()).character())
                        : new Refusal(Asked.ORDER));
    }

    private static Optional<Line> answer(Situation situation, Outcomes outcomes, Heard asked) {
        return switch (asked.line()) {
            case Question question -> {
                val byName = question.to() != null;
                yield switch (question.about()) {
                    case ADD -> added(situation, outcomes).or(() -> refused(byName, new Refusal(Asked.ADD)));
                    case SAVE -> advice(situation, outcomes)
                            .filter(line -> byName || !saidSince(situation, asked, line));
                    case SUSPECT -> suspect(situation, outcomes).or(() -> refused(byName, new Suspect(null)));
                    case PLAY -> (before(situation) ? CardAsk.offer(situation, outcomes, asked) : Optional.<Line>empty())
                            .or(() -> refused(byName, new Refusal(Asked.PLAY, question.card())));
                };
            }
            // an "Executive Order" is decided as he takes his action
            default -> Optional.empty();
        };
    }

    private static Optional<Line> refused(boolean byName, Line line) {
        return byName ? Optional.of(line) : Optional.empty();
    }

    // whether the cards before the check are still to come
    private static boolean before(Situation situation) {
        val active = situation.projection().skillCheck();
        return active != null && !active.playedBeforeRevealed() && CheckOdds.asked(situation.projection()) == null;
    }

    private static Optional<Line> added(Situation situation, Outcomes outcomes) {
        if (situation.projection().skillCheck() == null || CheckOdds.played(situation.projection(), situation.seat())) {
            return Optional.empty();
        }
        return situation.playing() == Side.HUMAN ? CheckTalk.cards(situation, outcomes)
                : CheckLies.of(situation, outcomes, true);
    }

    private static Optional<Line> advice(Situation situation, Outcomes outcomes) {
        val active = situation.projection().skillCheck();
        if (active == null) {
            return Optional.empty();
        }
        val talk = situation.tuning().talk();
        val results = outcomes.results(active.type(), SoloPlan.hit(situation));
        if (results[0] - results[2] < talk.little()) {
            return Optional.of(new Save(Reason.COSTS_LITTLE));
        }
        val mine = CheckOdds.played(situation.projection(), situation.seat()) ? List.<SkillCard>of()
                : SkillCheckPolicy.helping(situation, outcomes);
        if (outcomes.deal().filter(Deal::stands).isEmpty()
                && SkillCheckPolicy.chance(situation, outcomes, mine) < talk.hopeless()) {
            return Optional.of(new Save(Reason.CANT_PASS));
        }
        return Optional.of(situation.playing() == Side.HUMAN ? new CanPass() : CheckLies.advice(situation, outcomes));
    }

    // one answer of a kind is enough where everyone was asked
    private static boolean saidSince(Situation situation, Heard asked, Line line) {
        val lines = situation.memory().check().lines();
        return lines.subList(lines.lastIndexOf(asked), lines.size()).stream().anyMatch(heard -> heard.line().equals(line));
    }

    // A human names whom he suspects the most, and a hidden Cylon the human the table does.
    private static Optional<Line> suspect(Situation situation, Outcomes outcomes) {
        val suspicion = outcomes.suspicion();
        val others = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null
                        && !player.revealedCylon() && !player.eliminated());
        return (situation.playing() == Side.HUMAN
                ? others.filter(player -> suspicion.suspects(player.number()))
                        .max(Comparator.comparingDouble(player -> suspicion.of(player.number())))
                : others.filter(player -> !outcomes.knownCylon(player.number())
                                && suspicion.table(player.number()) >= situation.tuning().talk().trusted())
                        .max(Comparator.comparingDouble(player -> suspicion.table(player.number()))))
                .map(PlayerProjection::character)
                .map(Suspect::new);
    }
}
