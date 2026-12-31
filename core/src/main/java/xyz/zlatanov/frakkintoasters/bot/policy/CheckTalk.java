package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.DeckStats;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What a bot says about a skill check (agents/bots.md, "Talk"): that it passes the check alone, with a card of the
 * others' or without one, that it plays the card another asked for or one that helps him, that it wants a card played
 * before the check, which cards it adds, that the cards are better saved, and which cards it puts in, as it does.
 */
public final class CheckTalk implements Talker {

    @Override
    public Optional<Line> say(Situation situation, Cue cue) {
        val check = situation.memory().check();
        // a person's line may come once the seat's cards are in
        if (check == null || situation.projection().skillCheck() == null
                || CheckOdds.played(situation.projection(), situation.seat())) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val asked = CheckOdds.asked(situation.projection()) != null;
        if (situation.playing() != Side.HUMAN) {
            return situation.playing() == Side.HIDDEN_CYLON ? CheckLies.of(situation, outcomes, asked) : Optional.empty();
        }
        // the cards before the check are still to come
        val open = !situation.projection().skillCheck().playedBeforeRevealed() && !asked;
        return Stream.<Supplier<Optional<Line>>>of(
                        () -> open ? offer(situation, outcomes) : Optional.empty(),
                        () -> open ? CardAsk.offer(situation, outcomes) : Optional.empty(),
                        () -> solo(situation, outcomes, open),
                        () -> open ? CardAsk.of(situation, outcomes) : Optional.empty(),
                        () -> costsLittle(situation, outcomes),
                        () -> asked ? cards(situation, outcomes) : Optional.empty())
                .flatMap(line -> line.get().stream())
                .findFirst();
    }

    /**
     * The cards it puts in, right before it does: those after it know what is in. Nothing where they are just those it
     * promised, and nothing where everyone sees them ("Investigative Committee").
     */
    @Override
    public Optional<Line> say(Situation situation, BotMove move) {
        val check = situation.memory().check();
        val active = situation.projection().skillCheck();
        if (check == null || active == null || active.investigated()
                || !(move instanceof BotMove.Submit(PlayCardsIntoSkillCheckEvent(var ignored, var cards)))
                || cards.isEmpty()) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val odds = outcomes.odds().orElseThrow();
        val named = cards.stream().filter(odds::nameable).toList();
        val line = situation.playing() == Side.HIDDEN_CYLON && named.size() < cards.size()
                ? CheckLies.playing(situation, outcomes, odds, cards)
                : Optional.of(named).filter(his -> !his.isEmpty()).map(Pledge::of)
                        .filter(his -> !his.equals(check.pledge(situation.seat(), outcomes::believes)))
                        .map(his -> (Line) new Playing(his));
        // it was about to when the server stopped
        return line.filter(said -> !check.said(situation.seat(), said));
    }

    private static Optional<Line> offer(Situation situation, Outcomes outcomes) {
        return outcomes.deal()
                .filter(deal -> deal.soloist() != situation.seat())
                .flatMap(deal -> SoloHelp.of(situation, outcomes, deal))
                .filter(SoloHelp::said)
                .map(help -> (Line) new Offer(help.card()))
                .filter(line -> !situation.memory().check().said(situation.seat(), line));
    }

    // A check against a player is worth to each what he makes of that player: nobody speaks for the table there. Who
    // means to put cards in all the same doesn't say so.
    private static Optional<Line> costsLittle(Situation situation, Outcomes outcomes) {
        val active = situation.projection().skillCheck();
        val check = situation.memory().check();
        if (active.targetPlayer() != null || check.saved(outcomes::believes)
                || check.solos().stream().anyMatch(said -> outcomes.believes(said.player()))) {
            return Optional.empty();
        }
        val results = outcomes.results(active.type(), SoloPlan.hit(situation));
        return results[0] - results[2] < situation.tuning().talk().little() && strong(situation, outcomes).isEmpty()
                ? once(situation, new Save(Reason.COSTS_LITTLE)) : Optional.empty();
    }

    // somebody may have said since that the check can be passed: he heard the advice
    private static Optional<Line> once(Situation situation, Save advice) {
        return situation.memory().check().said(situation.seat(), advice) ? Optional.empty() : Optional.of(advice);
    }

    // the cards it means to put in for their strength
    private static List<SkillCard> strong(Situation situation, Outcomes outcomes) {
        return SkillCheckPolicy.plan(situation, outcomes).stream().filter(card -> card.value() > 0).toList();
    }

    // The cards it means to put in as it plays them, once it has said so only more; or, where it means to put in none,
    // that what the others say they add isn't enough even with all of its own.
    static Optional<Line> cards(Situation situation, Outcomes outcomes) {
        if (outcomes.deal().isPresent()) {
            return Optional.empty();
        }
        val check = situation.memory().check();
        val talk = situation.tuning().talk();
        val cards = strong(situation, outcomes);
        val saved = check.saved(outcomes::believes);
        if (cards.isEmpty()) {
            val promised = situation.projection().players().stream().map(PlayerProjection::number)
                    .anyMatch(player -> player != situation.seat() && outcomes.believes(player)
                            && check.pledge(player, outcomes::believes) != null);
            return promised && !saved && SkillCheckPolicy.chance(situation, outcomes,
                    SkillCheckPolicy.helping(situation, outcomes)) < talk.hopeless()
                    ? once(situation, new Save(Reason.CANT_PASS)) : Optional.empty();
        }
        // against the advice to save them only one who can add enough
        if (saved && (check.saved(speaker -> speaker == situation.seat())
                || SkillCheckPolicy.chance(situation, outcomes, cards) < talk.enough())) {
            return Optional.empty();
        }
        val said = check.pledge(situation.seat(), outcomes::believes);
        val pledge = Pledge.of(cards);
        return said == null || DeckStats.strength(pledge) > DeckStats.strength(said) ? Optional.of(pledge)
                : Optional.empty();
    }

    // He says it only where nobody he believes does, or that one still waits for a card nobody plays.
    private static Optional<Line> solo(Situation situation, Outcomes outcomes, boolean open) {
        val deal = outcomes.deal();
        if (deal.isPresent() && (deal.get().stands() || deal.get().soloist() == situation.seat())) {
            return Optional.empty();
        }
        return SoloPlan.of(situation, outcomes, open && deal.isEmpty())
                .map(plan -> (Line) new Solo(plan.own() ? null : plan.before()))
                .filter(line -> !situation.memory().check().said(situation.seat(), line));
    }
}
