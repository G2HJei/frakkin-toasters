package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

/**
 * V, how well the humans stand (agents/bots.md, "Evaluation"): a hidden or revealed Cylon plays for −V. Its unit is a
 * resource at 8, so "stakes" read as resources: each resource counts through a concave curve with a cliff at 0, where
 * the humans lose, so the same loss matters more the lower the resource. Stakes are the difference V makes between two
 * outcomes in the current position.
 */
public final class PositionValue {

    /**
     * @return the distance the fleet travels toward: the final jump's, or for New Caprica, which has none, its phase's
     * (the bots' goal there until new-caprica-plan.md's phase 8)
     */
    public static int goalDistance(ObjectiveCard objective) {
        val finalJumpDistance = objective.finalJumpDistance();
        return finalJumpDistance != null ? finalJumpDistance : objective.newCapricaDistance();
    }

    // A resource at this level is worth one unit more than one below it.
    private static final double UNIT_LEVEL     = 8;
    // the sixth damaged location destroys Galactica
    private static final int    DESTROYED_AT   = 6;
    // how much each civilian ship in space adds to the threat of the Cylon ships there
    private static final double EXPOSED_SHIP   = 0.15;
    private static final double SHORT_STEP     = 0.2;

    /**
     * @param resourceScale how quickly a resource's worth falls as it grows: the lower, the more concave
     * @param cliff         a lost game, against the humans' other assets
     * @param distance      a unit of distance at the start; it grows toward the final jump
     */
    public record Weights(double resourceScale,
                          double cliff,
                          double distance,
                          double jump,
                          double galacticaDamage,
                          double pegasusDamage,
                          double centurion,
                          double raider,
                          double heavyRaider,
                          double basestar,
                          double viper,
                          double raptor,
                          double civilianShip,
                          double skillCard,
                          double treachery,
                          double brig,
                          double sickbay,
                          double executed,
                          double nuke) {

        public static final Weights DEFAULT = new Weights(4, 40, 1.5, 1, 1, 0.5, 1, 0.4, 0.8, 2.5, 0.5, 0.4, 0.3,
                0.5, 0.5, 1.5, 0.5, 2, 1.5);
    }

    private PositionValue() {
    }

    public static double value(Position position, Weights weights) {
        double value = 0;
        for (val resource : new Measure[]{Measure.FUEL, Measure.FOOD, Measure.MORALE, Measure.POPULATION}) {
            value += resource(position.level(resource), weights);
        }
        val goal = goalDistance(position.objective());
        val distance = distance(position.level(Measure.DISTANCE), goal);
        value += weights.distance() * distance * (1 + distance / goal);
        value += weights.jump() * position.level(Measure.JUMP);
        val damage = position.level(Measure.GALACTICA_DAMAGE);
        value -= weights.galacticaDamage() * (damage + damage * damage / 4) + (damage >= DESTROYED_AT ? weights.cliff() : 0);
        value -= weights.pegasusDamage() * position.level(Measure.PEGASUS_DAMAGE);
        val centurions = position.level(Measure.CENTURIONS);
        value -= weights.centurion() * (centurions + centurions * centurions / 6);
        value -= (weights.raider() * position.level(Measure.RAIDERS)
                + weights.heavyRaider() * position.level(Measure.HEAVY_RAIDERS)
                + weights.basestar() * position.level(Measure.BASESTARS))
                * (1 + EXPOSED_SHIP * position.civiliansInSpace());
        value += weights.viper() * position.level(Measure.VIPERS)
                + weights.raptor() * position.level(Measure.RAPTORS)
                + weights.civilianShip() * position.level(Measure.CIVILIAN_SHIPS)
                + weights.skillCard() * position.level(Measure.SKILL_CARDS)
                - weights.treachery() * position.level(Measure.TREACHERY)
                - weights.brig() * position.level(Measure.BRIG)
                - weights.sickbay() * position.level(Measure.SICKBAY)
                - weights.executed() * position.level(Measure.EXECUTED)
                + weights.nuke() * position.nukes();
        return value;
    }

    /**
     * How much better the humans stand after {@code a} than after {@code b}.
     */
    public static double stakes(Position position, Effect a, Effect b, Weights weights) {
        return value(position.plus(a), weights) - value(position.plus(b), weights);
    }

    /**
     * How much better the humans stand after the effect than now.
     */
    public static double stakes(Position position, Effect effect, Weights weights) {
        return stakes(position, effect, Effect.NONE, weights);
    }

    // One short of the final jump's distance, the fleet needs a jump to reach it as it does two short, unless both
    // destinations the Admiral draws are of distance 1 (about one time in ten): that last unit counts as SHORT_STEP of
    // one, so saving the fuel for 6 at Kobol beats spending it on 7.
    static double distance(double distance, double goal) {
        val twoShort = goal - 2;
        if (distance <= twoShort || distance >= goal) {
            return distance;
        }
        return twoShort + SHORT_STEP * (distance - twoShort);
    }

    // K(1 - e^(-x/k)), with K so that a unit at UNIT_LEVEL is worth 1; below 1 it slides linearly to the cliff at 0.
    static double resource(double level, Weights weights) {
        val scale = weights.resourceScale();
        val top = scale * Math.exp(UNIT_LEVEL / scale);
        if (level >= 1) {
            return top * (1 - Math.exp(-level / scale));
        }
        val atOne = top * (1 - Math.exp(-1 / scale));
        val above = Math.max(level, 0);
        return above * atOne - (1 - above) * weights.cliff();
    }
}
