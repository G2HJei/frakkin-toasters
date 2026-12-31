package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.Heard;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.GiveOrder;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;

import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Who asks the current player for an "Executive Order" (agents/bots.md, "Talk"): a human with two good actions where he
 * stands, or one that nobody else knows of, and a hidden Cylon who plays next and means to reveal then.
 */
public final class OrderTalk implements Talker {

    // how many ask in a turn
    private static final int MOST = 2;

    @Override
    public Optional<Line> say(Situation situation, Cue cue) {
        val memory = situation.memory();
        val current = situation.projection().turn().currentPlayer();
        if (cue.kind() != Cue.Kind.ORDER || current == situation.seat() || decided(situation, current)
                || memory.request(situation.seat()) != null || memory.lines().stream()
                .filter(heard -> heard.turn() == memory.turn() && heard.line() instanceof OrderRequest).count() >= MOST) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        return switch (situation.playing()) {
            case HUMAN -> OrderUse.of(situation, outcomes)
                    .filter(use -> asks(situation, new ActionValues(situation, outcomes), use))
                    .map(use -> new OrderRequest(use.promise()));
            case HIDDEN_CYLON -> trick(situation, outcomes) ? Optional.of(new OrderRequest(OrderUse.of(situation, outcomes)
                    .map(OrderUse::promise).orElse(new Promise(Promise.Kind.PLAY_CARD)))) : Optional.empty();
            default -> Optional.empty();
        };
    }

    // whether the current player said whom he gives it to, or that he gives none
    private static boolean decided(Situation situation, int current) {
        return situation.memory().lines().stream()
                .filter(heard -> heard.player() == current && heard.turn() == situation.memory().turn())
                .map(Heard::line)
                .anyMatch(line -> line instanceof GiveOrder || line.equals(new Refusal(Refusal.Asked.ORDER)));
    }

    // Where his asking makes nobody choose him he keeps quiet: somebody else is the better choice for everyone all the same.
    private static boolean asks(Situation situation, ActionValues values, OrderUse use) {
        val orders = situation.tuning().talk().orders();
        val seen = values.ordered(situation.me());
        return use.worth() >= (use.worth() >= seen ? orders.unseen() : orders.ask())
                && values.executiveOrder(situation.seat()) + values.asked(situation.me()) >= others(situation, values);
    }

    // what an order for the best of the others is worth
    private static double others(Situation situation, ActionValues values) {
        return situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null && !player.eliminated()
                        && !player.revealedCylon() && player.number() != situation.projection().turn().currentPlayer())
                .mapToDouble(player -> values.executiveOrder(player.number())).max().orElse(Double.NEGATIVE_INFINITY);
    }

    /**
     * Whether an "Executive Order" now is a hidden Cylon's to use against the humans: his own turn is next, and he
     * reveals in it before anyone can act on what he did.
     */
    static boolean trick(Situation situation, Outcomes outcomes) {
        val cards = situation.me().loyaltyCards().cards();
        return situation.playing() == Side.HIDDEN_CYLON && cards != null && next(situation) == situation.seat()
                && RevealPolicy.verdict(situation, outcomes, cards.stream().filter(card -> card.isCylon()).toList())
                .reveals();
    }

    /**
     * Whose turn comes after the current player's.
     */
    static int next(Situation situation) {
        val players = situation.projection().players().size();
        val current = situation.projection().turn().currentPlayer();
        return IntStream.range(0, players).map(step -> (current + step) % players + 1)
                .filter(player -> !situation.player(player).eliminated())
                .findFirst().orElse(current);
    }
}
