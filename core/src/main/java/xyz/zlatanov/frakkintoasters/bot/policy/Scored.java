package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.event.Event;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * An answer with what it is worth to the humans: {@code option} -1 for a decision's event, else the option chosen, with
 * the event that answers it if it asks one.
 */
record Scored(int option, Event then, double value) {

    // a hidden Cylon's answer: about this share of the best one, so it looks like a human's
    private static final double PLAUSIBLE    = 0.5;
    // a hidden Cylon's visible harm counts this many times over
    private static final double VISIBLE_HARM = 3;
    private static final double NOISE        = 0.1;

    static Scored submit(Event event, double value) {
        return new Scored(-1, event, value);
    }

    static Scored option(int option, double value) {
        return new Scored(option, null, value);
    }

    BotMove move() {
        return option < 0 ? new BotMove.Submit(then) : new BotMove.Choose(option, then);
    }

    Proposal proposal(String reason) {
        return new Proposal(move(), String.format(Locale.ROOT, "%s (%.2f)", reason, value));
    }

    /**
     * The seat's pick: a human the best for the humans, a revealed Cylon (or a Cylon Leader playing them) the worst; a
     * hidden Cylon a plausible one, about half the best, and never one that visibly harms the humans unless they all do.
     */
    static Optional<Scored> best(Situation situation, Outcomes outcomes, List<Scored> scored) {
        return best(situation, outcomes, scored, situation.playing());
    }

    /**
     * The pick where nobody sees what it does (the cards a look puts back): a hidden Cylon plays as a revealed one.
     */
    static Optional<Scored> unseen(Situation situation, Outcomes outcomes, List<Scored> scored) {
        val playing = situation.playing() == Side.HIDDEN_CYLON ? Side.REVEALED_CYLON : situation.playing();
        return best(situation, outcomes, scored, playing);
    }

    private static Optional<Scored> best(Situation situation, Outcomes outcomes, List<Scored> scored, Side playing) {
        val bestForHumans = scored.stream().mapToDouble(Scored::value).filter(value -> !Double.isNaN(value)).max();
        if (bestForHumans.isEmpty()) {
            return Optional.empty();
        }
        Scored best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (val score : scored) {
            val value = score.value();
            if (Double.isNaN(value)) {
                continue;
            }
            double forMe = switch (playing) {
                case HUMAN, CYLON_LEADER -> value;
                case REVEALED_CYLON -> -value;
                case HIDDEN_CYLON -> value < 0 ? VISIBLE_HARM * value
                        : -Math.abs(value - PLAUSIBLE * Math.max(0, bestForHumans.getAsDouble()));
            };
            forMe += NOISE * outcomes.noise();
            if (forMe > most) {
                most = forMe;
                best = score;
            }
        }
        return Optional.ofNullable(best);
    }
}
