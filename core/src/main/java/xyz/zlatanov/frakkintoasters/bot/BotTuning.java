package xyz.zlatanov.frakkintoasters.bot;

import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;

import java.util.Random;

/**
 * The weights and thresholds of a bot's heuristics. The presets ({@link BotPreset}) differ in a few of them, and each
 * seat plays a copy jittered a little from its seed, so two bots of a preset don't play alike.
 *
 * @param temperature      the noise on the scores of the answers: 0 always takes the best one
 * @param helpRate         the cards a player still to play is expected to put into a skill check, per card in his hand
 * @param thrift           how much a card kept is worth early in the game, against spending it now
 * @param riskAppetite     how readily the bot takes a gamble: an early jump's population roll
 * @param sabotageBoldness how far a hidden Cylon goes to flip a skill check
 * @param stealth          how much a hidden Cylon's exposure costs him, and how often he helps a check for cover
 * @param revealPatience   the exposure from which a hidden Cylon reveals while his power still counts
 * @param quietTurns       the turns after the Sleeper Agent phase without a revealed Cylon before an untitled one reveals
 * @param accuse           the suspicion from which a human accuses a player
 * @param slips            the share of its answers the bot leaves to the default policy, as a new player slips: the
 *                         weights above change how a bot plays more than how often it wins
 * @param value            how much each part of the humans' position counts ({@link PositionValue})
 * @param suspicion        how much each piece of evidence counts ({@link Suspicion})
 */
public record BotTuning(double temperature,
                        double helpRate,
                        double thrift,
                        double riskAppetite,
                        double sabotageBoldness,
                        double stealth,
                        double revealPatience,
                        int quietTurns,
                        double accuse,
                        double slips,
                        PositionValue.Weights value,
                        Suspicion.Weights suspicion) {

    private static final double JITTER = 0.1;

    public BotTuning(double temperature, double helpRate, double thrift, double riskAppetite, double sabotageBoldness,
                     double stealth, double revealPatience, int quietTurns, double accuse) {
        this(temperature, helpRate, thrift, riskAppetite, sabotageBoldness, stealth, revealPatience, quietTurns, accuse,
                0);
    }

    public BotTuning(double temperature, double helpRate, double thrift, double riskAppetite, double sabotageBoldness,
                     double stealth, double revealPatience, int quietTurns, double accuse, double slips) {
        this(temperature, helpRate, thrift, riskAppetite, sabotageBoldness, stealth, revealPatience, quietTurns, accuse,
                slips, PositionValue.Weights.DEFAULT, Suspicion.Weights.DEFAULT);
    }

    /**
     * The same tuning with each of the first weights moved by up to 10% either way; the slips and the weights of the
     * position and the evidence stay.
     */
    public BotTuning jittered(Random random) {
        return new BotTuning(jitter(temperature, random), jitter(helpRate, random), jitter(thrift, random),
                jitter(riskAppetite, random), jitter(sabotageBoldness, random), jitter(stealth, random),
                jitter(revealPatience, random), quietTurns, jitter(accuse, random), slips, value, suspicion);
    }

    private static double jitter(double value, Random random) {
        return value * (1 + JITTER * (2 * random.nextDouble() - 1));
    }
}
