package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;

import java.util.Optional;

/**
 * A Cylon Leader's Motive Card (bots plan, "Cards and windows"): revealed as soon as its requirement is met, ahead of
 * whatever the seat is asked, since a requirement met now may not hold at the next pause. Of several, a card of the
 * team he plays for ({@link Side#leaderTeam}) first.
 */
public final class MotivePolicy implements Policy {

    public static final String NAME = "motive";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val anytime = situation.anytime();
        if (anytime.isEmpty()) {
            return Optional.empty();
        }
        val team = Side.leaderTeam(situation.me());
        val event = anytime.events().stream()
                .filter(each -> each instanceof RevealMotiveCardEvent reveal && reveal.card().allegiance() == team)
                .findFirst()
                .orElseGet(() -> Answers.first(anytime));
        return Optional.of(new Proposal(new BotMove.Anytime(event), "at once"));
    }
}
