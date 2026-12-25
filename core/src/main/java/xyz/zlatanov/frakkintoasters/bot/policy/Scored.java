package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
import xyz.zlatanov.frakkintoasters.event.Event;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * An answer with what it is worth to the humans: {@code option} -1 for a decision's event, else the option chosen, with
 * the event that answers it if it asks one.
 *
 * @param own     what it is worth to the seat besides, whatever its side: a Mutiny Card it gets rid of, a
 *                once-per-game use it spends
 * @param pass    whether it lets the offer go
 * @param planned whether the seat moved for it in this turn
 * @param free    whether it spends no card and no once-per-game use
 */
record Scored(int option, Event then, double value, double own, boolean pass, boolean planned, boolean free) {

    // a hidden Cylon's answer: about this share of the best one, so it looks like a human's
    private static final double PLAUSIBLE    = 0.5;
    // a hidden Cylon's visible harm counts this many times over
    static final double         VISIBLE_HARM = 3;

    Scored(int option, Event then, double value) {
        this(option, then, value, 0, false, false, false);
    }

    static Scored submit(Event event, double value) {
        return new Scored(-1, event, value);
    }

    static Scored option(int option, double value) {
        return new Scored(option, null, value);
    }

    static Scored pass(int option) {
        return new Scored(option, null, 0, 0, true, false, false);
    }

    Scored worth(double value, double own) {
        return new Scored(option, then, value, own, pass, planned, free);
    }

    Scored own(double own) {
        return new Scored(option, then, value, own, pass, planned, free);
    }

    Scored planned(boolean planned) {
        return new Scored(option, then, value, own, pass, planned, free);
    }

    Scored free(boolean free) {
        return new Scored(option, then, value, own, pass, planned, free);
    }

    BotMove move() {
        return option < 0 ? new BotMove.Submit(then) : new BotMove.Choose(option, then);
    }

    /**
     * The seat's answers with their scores: a human's by the good they do the humans, a revealed Cylon's (or a Cylon
     * Leader's who plays them) by the harm; a hidden Cylon's by how plausible they look, about half the best, and lowest
     * for one that visibly harms the humans.
     */
    static List<Proposal> proposals(Situation situation, List<Scored> scored, Function<Scored, String> reason) {
        return proposals(situation, scored, situation.playing(), reason);
    }

    /**
     * The answers where nobody sees what they do (the cards a look puts back): a hidden Cylon plays as a revealed one.
     */
    static List<Proposal> unseen(Situation situation, List<Scored> scored, Function<Scored, String> reason) {
        val playing = situation.playing() == Side.HIDDEN_CYLON ? Side.REVEALED_CYLON : situation.playing();
        return proposals(situation, scored, playing, reason);
    }

    /**
     * The same for a choice the table sees but can't blame him for: a hidden Cylon plays it against the humans, and as
     * one of them once he is nearly exposed.
     */
    static List<Proposal> excusable(Situation situation, Outcomes outcomes, List<Scored> scored,
                                    Function<Scored, String> reason) {
        val playing = situation.playing() != Side.HIDDEN_CYLON ? situation.playing()
                : outcomes.nearlyExposed() ? Side.HUMAN : Side.REVEALED_CYLON;
        return proposals(situation, scored, playing, reason);
    }

    private static List<Proposal> proposals(Situation situation, List<Scored> scored, Side playing,
                                            Function<Scored, String> reason) {
        val bestForHumans = scored.stream().mapToDouble(Scored::value).filter(value -> !Double.isNaN(value)).max();
        if (bestForHumans.isEmpty()) {
            return List.of();
        }
        val weighed = new ArrayList<Weighed>();
        for (val score : distinct(scored, playing, bestForHumans.getAsDouble())) {
            weighed.add(new Weighed(score.move(), score.forMe(playing, bestForHumans.getAsDouble()),
                    String.format(Locale.ROOT, "%s (%.2f)", reason.apply(score), score.value() + score.own()),
                    score.pass() && playing != Side.HIDDEN_CYLON, score.planned()));
        }
        return Score.unpassed(Score.of(situation, weighed), moves(scored, Scored::pass), moves(scored, Scored::free));
    }

    private static Set<BotMove> moves(List<Scored> scored, Predicate<Scored> each) {
        return scored.stream().filter(each).map(Scored::move).collect(Collectors.toSet());
    }

    // The best answers for the side, one of each kind: the same play paid with another Skill Card is no other answer.
    private static List<Scored> distinct(List<Scored> scored, Side playing, double bestForHumans) {
        val kinds = new HashSet<String>();
        val distinct = new ArrayList<Scored>();
        val ranked = scored.stream()
                .filter(score -> !Double.isNaN(score.value()))
                .sorted(Comparator.comparingDouble((Scored score) -> -score.forMe(playing, bestForHumans)))
                .toList();
        var plays = 0;
        for (val score : ranked) {
            // the pass stays however far down it is: it sets what isn't worth playing
            if (score.pass() || plays < Score.TOP && kinds.add(score.kind())) {
                distinct.add(score);
                plays += score.pass() ? 0 : 1;
            }
        }
        return distinct;
    }

    private String kind() {
        return option + (then == null ? "" : then.toString().replaceAll("SkillCard\\[[^\\]]*\\]", ""));
    }

    private double forMe(Side playing, double bestForHumans) {
        return own + switch (playing) {
            case HUMAN, CYLON_LEADER -> value;
            case REVEALED_CYLON -> -value;
            case HIDDEN_CYLON -> value < 0 ? VISIBLE_HARM * value
                    : -Math.abs(value - PLAUSIBLE * Math.max(0, bestForHumans));
        };
    }
}
