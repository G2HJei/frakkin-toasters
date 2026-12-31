package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckLimit;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Deal;
import xyz.zlatanov.frakkintoasters.bot.eval.DeckStats;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.CanPass;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a hidden Cylon says about a skill check (agents/bots.md, "Talk"). Where enough is at stake he lies about every
 * second time: cards that he doesn't put in, a check that he doesn't pass alone, or that the cards are better saved. It
 * is a lie that could be true, and worth the suspicion it brings. The cards he puts in for cover he names as they are;
 * those against the check he has to call something else.
 */
final class CheckLies {

    // how strong the cards of a hand are taken to be where a player says that he passes the check alone
    private static final int BELIEVABLE = 4;
    // the most cards he promises and replaces
    private static final int MOST_PROMISED = 2;

    private record Lie(Line line, double worth) {
    }

    private CheckLies() {
    }

    /**
     * @param cards whether the first cards into the check are asked for: before that nobody says which he adds
     */
    static Optional<Line> of(Situation situation, Outcomes outcomes, boolean cards) {
        val talk = situation.tuning().talk();
        val odds = outcomes.odds();
        val check = situation.memory().check();
        // what nobody believes isn't worth saying, and one line has to do: a second could give the first away
        if (odds.isEmpty() || !outcomes.believes(situation.seat()) || outcomes.deal().filter(Deal::stands).isPresent()
                || check.lines().stream().anyMatch(heard -> heard.player() == situation.seat())) {
            return Optional.empty();
        }
        val plan = cards ? SkillCheckPolicy.plan(situation, outcomes).stream().filter(card -> card.value() > 0).toList()
                : List.<SkillCard>of();
        if (!plan.isEmpty() && plan.stream().allMatch(card -> odds.get().strength(card) > 0)) {
            return Optional.of(Pledge.of(plan));
        }
        val results = outcomes.results(situation.projection().skillCheck().type(), SoloPlan.hit(situation));
        val stakes = results[0] - results[2];
        if (stakes < talk.lieFrom() || situation.random().nextDouble() >= talk.lying()) {
            return Optional.empty();
        }
        val lies = new ArrayList<Lie>();
        val words = situation.tuning().suspicion().words();
        val passing = passing(odds.get(), plan, 0);
        if (soloCouldBeTrue(situation)) {
            // those after him see how few cards he puts in, and step in
            val failing = passing(odds.get(), plan, -outcomes.help(player -> !playsAfter(situation, player)));
            lies.add(new Lie(new Solo(null),
                    worth(situation, outcomes, stakes, passing - failing, words.broken() * (1 - failing))));
        }
        if (cards && !check.saved(outcomes::believes)) {
            lies.add(save(situation, outcomes, odds.get(), plan, stakes));
        }
        if (!plan.isEmpty() && CheckWord.holdsColor(situation)) {
            for (val promise : CheckWord.named(Math.min(MOST_PROMISED, plan.size()))) {
                // the humans add less the more he promises
                val leaning = Math.min(outcomes.help(player -> true), talk.leaning() * DeckStats.strength(promise));
                val failing = passing(odds.get(), plan, -leaning);
                lies.add(new Lie(promise, worth(situation, outcomes, stakes, passing - failing,
                        words.missing() * promise.cards() * (1 - failing))));
            }
        }
        return drawn(situation, lies.stream().filter(lie -> lie.worth() > 0).toList()).map(Lie::line);
    }

    /**
     * What he answers to who asks whether the cards are better saved, where a human would say that the check can be
     * passed: about every second time that it can't, as with his other lies.
     */
    static Line advice(Situation situation, Outcomes outcomes) {
        val talk = situation.tuning().talk();
        val odds = outcomes.odds().orElseThrow();
        val results = outcomes.results(situation.projection().skillCheck().type(), SoloPlan.hit(situation));
        val stakes = results[0] - results[2];
        val lie = save(situation, outcomes, odds, List.of(), stakes);
        return stakes >= talk.lieFrom() && outcomes.believes(situation.seat()) && lie.worth() > 0
                && situation.random().nextDouble() < talk.lying() ? lie.line() : new CanPass();
    }

    private static Lie save(Situation situation, Outcomes outcomes, CheckOdds odds, List<SkillCard> plan, double stakes) {
        val failing = passing(odds, plan, -(1 - situation.tuning().talk().saved()) * outcomes.help(player -> true));
        return new Lie(new Save(Reason.CANT_PASS), worth(situation, outcomes, stakes, passing(odds, plan, 0) - failing,
                situation.tuning().suspicion().words().save()));
    }

    /**
     * What he calls the cards he is about to put in. Where one of them hurts the check it is always something else than
     * they are, as many, since who says nothing there gives himself away; but nothing where he promised as many, which
     * they then pass for.
     */
    static Optional<Line> playing(Situation situation, Outcomes outcomes, CheckOdds odds, List<SkillCard> cards) {
        val word = new CheckWord(situation, outcomes);
        if (word.promised(cards.size())) {
            return Optional.empty();
        }
        val results = outcomes.results(situation.projection().skillCheck().type(), SoloPlan.hit(situation));
        val stakes = results[0] - results[2];
        val passing = passing(odds, cards, 0);
        val lies = word.namesOf(cards.size()).stream()
                .map(named -> new Lie(new Playing(named), worth(situation, outcomes, stakes,
                        passing - passing(odds, cards, word.answered(named)),
                        situation.tuning().suspicion().words().misnamed() * word.misnamed(named, cards, odds))))
                .toList();
        val worst = lies.stream().mapToDouble(Lie::worth).min().orElse(0);
        return drawn(situation, lies.stream().map(lie -> new Lie(lie.line(), lie.worth() - worst)).toList()).map(Lie::line);
    }

    // each as likely as it is worth to him, so that nobody knows what to expect
    private static Optional<Lie> drawn(Situation situation, List<Lie> lies) {
        double left = situation.random().nextDouble() * lies.stream().mapToDouble(Lie::worth).sum();
        for (val lie : lies) {
            left -= lie.worth();
            if (left <= 0) {
                return Optional.of(lie);
            }
        }
        return Optional.empty();
    }

    // the chance that the check doesn't fail with his cards and what the others add beyond the estimate
    private static double passing(CheckOdds odds, List<SkillCard> cards, double extra) {
        return 1 - odds.odds(cards, extra).fail();
    }

    private static double worth(Situation situation, Outcomes outcomes, double stakes, double gained, double evidence) {
        return stakes * gained * situation.tuning().sabotageBoldness() - outcomes.exposureCost(evidence, stakes);
    }

    private static boolean soloCouldBeTrue(Situation situation) {
        val needed = SoloPlan.Terms.of(situation).needed(situation.tuning().talk().sure());
        val game = situation.projection();
        return CheckWord.holdsColor(situation)
                && CheckLimit.of(game, game.skillCheck().type(), situation.me()).most() * BELIEVABLE >= needed;
    }

    private static boolean playsAfter(Situation situation, int player) {
        return CheckOdds.playsAfter(situation.projection(), player, situation.seat());
    }
}
