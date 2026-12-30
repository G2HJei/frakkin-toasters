package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.Glance;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Claim;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Denial;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;

import java.util.Optional;

/**
 * What the seat says of the Loyalty Cards it looked at (agents/bots.md, "Talk"), and to who calls it a Cylon. A human
 * says what he saw. A hidden Cylon clears another Cylon, and at times accuses a human.
 */
public final class LoyaltyTalk implements Talker {

    @Override
    public Optional<Line> say(Situation situation, Cue cue) {
        if (cue.kind() == Cue.Kind.LOOK && situation.seat() == cue.opener()) {
            return claim(situation, situation.memory().glances().get(cue.key() - 1));
        }
        return cue.kind() == Cue.Kind.LOOK || cue.kind() == Cue.Kind.CHAT ? denial(situation) : Optional.empty();
    }

    private static Optional<Line> claim(Situation situation, Glance look) {
        val named = situation.player(look.player());
        if (named.character() == null || named.revealedCylon() || claimed(situation, look)) {
            return Optional.empty();
        }
        val cylon = situation.memory().looks().stream()
                .anyMatch(seen -> seen.player() == look.player() && seen.card().isCylon());
        val says = situation.playing() != Side.HIDDEN_CYLON ? cylon : !cylon && lies(situation, look.player());
        return Optional.of(new Claim(named.character(), says));
    }

    // said already, before a restart
    private static boolean claimed(Situation situation, Glance look) {
        return situation.memory().lines().stream().anyMatch(heard -> heard.player() == situation.seat()
                && heard.turn() == look.turn() && heard.line() instanceof Claim(var character, var ignored)
                && character == situation.player(look.player()).character());
    }

    // The table doubts both from then on, so he names nobody it trusts more than him, nor anyone who was cleared.
    private static boolean lies(Situation situation, int human) {
        val suspicion = new Outcomes(situation).suspicion();
        return suspicion.table(situation.seat()) <= suspicion.table(human)
                && situation.memory().claims().stream()
                .noneMatch(claim -> claim.named() == human && !claim.cylon() && claim.seen() > 0)
                && situation.random().nextDouble() < situation.tuning().talk().lying();
    }

    private static Optional<Line> denial(Situation situation) {
        return situation.memory().claims().stream()
                .anyMatch(claim -> claim.named() == situation.seat() && claim.cylon() && !claim.denied())
                ? Optional.of(new Denial()) : Optional.empty();
    }
}
