package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * A resource offered for another (agents/bots.md, "Policies"): "A Civilian Convoy"'s fuel for morale, an ally's trade. A
 * human takes the one that is lower, a Cylon the one that hurts the humans.
 */
public final class TradePolicy implements Policy {

    public static final String NAME = "trade";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        if (situation.choose() == null) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val options = situation.choose().options();
        val scored = new ArrayList<Scored>();
        boolean trades = false;
        for (int at = 0; at < options.size(); at++) {
            switch (options.get(at)) {
                case Followup.Single(NoOpEvent ignored) -> scored.add(Scored.pass(at));
                case Followup.AllOf(List<Followup> each) when !each.isEmpty()
                        && each.stream().allMatch(TradePolicy::resource) -> {
                    trades = true;
                    scored.add(Scored.option(at, each.stream()
                            .mapToDouble(single -> worth(outcomes, ((Followup.Single) single).event())).sum()));
                }
                default -> {
                    return List.of();
                }
            }
        }
        return trades ? Scored.excusable(situation, outcomes, scored,
                each -> each.pass() ? "no trade" : "trades") : List.of();
    }

    private static boolean resource(Followup followup) {
        return followup instanceof Followup.Single(Event event)
                && (event instanceof LoseResourceEvent || event instanceof GainResourceEvent);
    }

    private static double worth(Outcomes outcomes, Event event) {
        return switch (event) {
            case LoseResourceEvent lose -> outcomes.gain(ActionValues.measure(lose.resource()), -lose.amount());
            case GainResourceEvent gain -> outcomes.gain(ActionValues.measure(gain.resource()), gain.amount());
            default -> 0;
        };
    }
}
