package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Dice;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.DieRollProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckProjection;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The interrupt windows (agents/bots.md, "Policies"): each card the window takes is worth what it changes for the
 * seat's side, against what the card is worth kept. "Strategic Planning" and "Calculations" by the outcomes of the roll
 * they move (its steps, a human's rolls better high, a Cylon ship's attack worse), "Evasive Maneuvers" by the hit it may
 * undo, "Run Interference" and "Best of the Best" by the raiders in the area, "Major Victory" by its morale, "Declare
 * Emergency" by the result it brings, "Change of Plans" by the cards against a pass that does little. A roll's outcomes
 * are worth what the effect table measured for what rolls it (its RollSource), and where it measured nothing, its
 * steps at what a step of its kind is worth. A hidden Cylon
 * leaves the helpful cards to others and plays a harmful one only where it decides the game, since the card shows. The
 * roll abilities reroll a bad result, "Longshot" names the best face and "Hotshot" lays a card where its face is worth
 * it. Everything else passes, explicitly.
 */
public final class InterruptPolicy implements Policy {

    public static final String NAME = "interrupt";

    // "Declare Emergency": the difficulty drops by 2, never the partial pass number
    private static final int    DECLARE_EMERGENCY_REDUCTION = 2;
    // how much more than the card a play has to bring: "Declare Emergency" is worth twice its card
    private static final double DECLARE_EMERGENCY_FACTOR    = 2;
    private static final double PLAY_FACTOR                 = 1.2;
    private static final int    STRATEGIC_PLANNING          = 2;
    // a hidden Cylon plays a card against the humans only where it decides this much
    private static final double DECISIVE                    = 2 * Outcomes.HIGH_STAKES;
    // "Evasive Maneuvers" rerolls a raider's attack on a piloted viper 2 lower
    private static final int    EVASIVE_MANEUVERS           = -2;
    // "Hotshot": the card's strength plus 2 is the face
    private static final int    HOTSHOT                     = 2;
    // "Major Victory": 1 morale on a 5 or more
    private static final double MAJOR_VICTORY_CHANCE        = 0.5;
    // a miracle token, spent once a game
    private static final double MIRACLE                     = 0.6;
    // what a raider's attack does to the ships in its area, and how much more with civilian ships there
    private static final double RAIDER_ATTACK               = 0.25;
    private static final double CIVILIANS                   = 1.5;
    // what an outcome step of each roll is worth to the humans: a raider, a heavy raider, a basestar's damage, a
    // fighter, Galactica's damage, and the others (a centurion, a nuke); "FTL Control"'s by the population it saves
    private static final double RAIDER_STEP                 = 0.4;
    private static final double HEAVY_RAIDER_STEP           = 0.8;
    private static final double BASESTAR_STEP               = 0.9;
    private static final double FIGHTER_STEP                = 0.5;
    private static final double GALACTICA_STEP              = 1;
    private static final double OTHER_STEP                  = 1;
    // a viper's attack on a raider hits on 3 or more
    private static final double VIPER_HITS_RAIDER           = 6 / 8.0;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null && decide.action() == PlayInterruptCardEvent.class) {
            return cards(situation, decide.answers());
        }
        if (decide != null && decide.action() == UseRollAbilityEvent.class) {
            return ability(situation, decide.answers());
        }
        val choose = situation.choose();
        if (choose != null && !choose.options().isEmpty()) {
            if (all(choose.options(), TiebreakInterruptCardsEvent.class)) {
                return tiebreak(situation);
            }
            if (all(choose.options(), PoliticalProwessEvent.class)) {
                return prowess(situation);
            }
        }
        return Optional.empty();
    }

    private static boolean all(List<Followup> options, Class<? extends Event> type) {
        return options.stream().allMatch(option -> option instanceof Followup.Single(Event event) && type.isInstance(event));
    }

    private static Optional<Proposal> cards(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val pass = PlayInterruptCardEvent.pass(situation.seat());
        Event best = answers.covers(pass) ? pass : null;
        double most = 0;
        String why = "pass";
        for (val event : answers.events()) {
            if (!(event instanceof PlayInterruptCardEvent play) || play.cards().isEmpty()
                    || keepsThePass(situation, outcomes, play)) {
                continue;
            }
            double humans = 0;
            double factor = PLAY_FACTOR;
            for (val card : play.cards()) {
                humans += humans(situation, outcomes, card, play.calculationsModifier());
                if (card.type() == SkillCardType.DECLARE_EMERGENCY) {
                    factor = DECLARE_EMERGENCY_FACTOR;
                }
            }
            val score = forSide(situation, outcomes, humans) - factor * outcomes.cost(play.cards());
            if (score > most) {
                most = score;
                best = event;
                why = String.format(Locale.ROOT, "%s, worth %.1f", names(play.cards()), outcomes.forSide(humans));
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new Proposal(new BotMove.Submit(best), why));
    }

    // A hidden Cylon plays against the humans only where it decides the game, and helps them never.
    private static double forSide(Situation situation, Outcomes outcomes, double humans) {
        val side = outcomes.forSide(humans);
        if (situation.playing() == Side.HIDDEN_CYLON && side < DECISIVE) {
            return Double.NEGATIVE_INFINITY;
        }
        return side;
    }

    private static String names(List<SkillCard> cards) {
        return String.join(" and ", cards.stream().map(card -> card.type().name()).toList());
    }

    /**
     * What the card changes for the humans in the open window.
     */
    private static double humans(Situation situation, Outcomes outcomes, SkillCard card, Integer modifier) {
        val turn = situation.projection().turn();
        val roll = turn.dieRoll();
        return switch (card.type()) {
            case STRATEGIC_PLANNING -> roll == null ? 0 : shiftBefore(roll, values(situation, outcomes, roll), STRATEGIC_PLANNING);
            case CALCULATIONS -> roll == null || roll.value() == null || modifier == null ? 0
                    : shift(roll, values(situation, outcomes, roll), modifier);
            case EVASIVE_MANOEUVRES -> evasive(situation, roll);
            case RUN_INTERFERENCE -> interference(situation);
            case BEST_OF_THE_BEST -> bestOfTheBest(situation);
            case MAJOR_VICTORY -> MAJOR_VICTORY_CHANCE * outcomes.gain(Measure.MORALE, 1);
            case DECLARE_EMERGENCY -> declareEmergency(situation, outcomes);
            case CHANGE_OF_PLANS -> changeOfPlans(situation, outcomes);
            case POLITICAL_PROWESS -> politicalProwess(situation, outcomes);
            default -> 0;
        };
    }

    // "Political Prowess", before a location's check: the result the seat's side would choose, against what the check
    // is expected to bring. So a prisoner it trusts leaves the "Brig", the seat itself above all (Outcomes.value), and an
    // accused one it trusts stays out of it.
    private static double politicalProwess(Situation situation, Outcomes outcomes) {
        val active = situation.projection().skillCheck();
        if (active == null || !active.type().triggeredByLocation()) {
            return 0;
        }
        val odds = CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(),
                outcomes::cylon);
        if (odds.isEmpty()) {
            return 0;
        }
        val results = outcomes.results(active.type(), target(situation, active));
        val chosen = outcomes.forSide(results[0]) >= outcomes.forSide(results[2]) ? results[0] : results[2];
        return chosen - Outcomes.expected(odds.get().odds(), results);
    }

    // What adding the modifier gains the humans before the roll, on the average of the faces: before a reroll too, whose
    // die still shows the face it takes back.
    private static double shiftBefore(DieRollProjection roll, double[] values, int modifier) {
        val steps = roll.steps();
        return Dice.expected(steps, values, roll.modifier() + modifier) - Dice.expected(steps, values, roll.modifier());
    }

    // What adding the modifier gains the humans after the roll.
    private static double shift(DieRollProjection roll, double[] values, int modifier) {
        val steps = roll.steps();
        val result = roll.value() + roll.modifier();
        return values[Dice.outcome(steps, result + modifier)] - values[Dice.outcome(steps, result)];
    }

    // What each outcome of the roll is worth to the humans, from the lowest results up: as the effect table measured
    // what rolls it, its crisis hitting the current player; or else each step at what a step of its kind is worth (an
    // attack's, a roll the table holds no outcome of, or one from before the sources).
    private static double[] values(Situation situation, Outcomes outcomes, DieRollProjection roll) {
        val count = roll.steps() == null ? 1 : roll.steps().size() + 1;
        val measured = outcomes.roll(roll.source(), count, situation.projection().turn().currentPlayer());
        if (measured != null) {
            return measured;
        }
        val step = Dice.forHumans(roll.kind()) * step(situation, outcomes, roll);
        val values = new double[count];
        for (int outcome = 0; outcome < count; outcome++) {
            values[outcome] = outcome * step;
        }
        return values;
    }

    // What a step of the roll is worth to the humans: "FTL Control"'s safe jump saves the population it would lose.
    private static double step(Situation situation, Outcomes outcomes, DieRollProjection roll) {
        if (!ftlControlRoll(situation, roll)) {
            return step(roll.kind());
        }
        val lost = situation.projection().galactica().jumpPreparation().lostPopulation();
        return -outcomes.gain(Measure.POPULATION, -lost);
    }

    // "FTL Control"'s roll, which the window after it names too, as in a game from before the sources.
    private static boolean ftlControlRoll(Situation situation, DieRollProjection roll) {
        return roll.source() == RollSource.FTL_CONTROL
                || situation.projection().turn().interruptWindow() instanceof InterruptWindow.AfterFtlControlRoll;
    }

    private static double step(RollKind kind) {
        return switch (kind) {
            case ATTACK_ON_RAIDER -> RAIDER_STEP;
            case ATTACK_ON_HEAVY_RAIDER -> HEAVY_RAIDER_STEP;
            case ATTACK_ON_BASESTAR -> BASESTAR_STEP;
            case RAIDER_ATTACK -> FIGHTER_STEP;
            case BASESTAR_ATTACK -> GALACTICA_STEP;
            case OTHER -> OTHER_STEP;
            case CYLON_FLEET_PLACEMENT -> 0;
        };
    }

    // The reroll of a hit on the viper, 2 lower: worth what the hit did beyond what the reroll is expected to do.
    private static double evasive(Situation situation, DieRollProjection roll) {
        if (roll == null || roll.value() == null || !(situation.projection().turn().interruptWindow()
                instanceof InterruptWindow.AfterViperAttacked)) {
            return 0;
        }
        val steps = roll.steps();
        val now = Dice.outcome(steps, roll.value() + roll.modifier());
        val rerolled = Dice.expected(steps, roll.modifier() + EVASIVE_MANEUVERS);
        return Math.max(0, now - rerolled) * FIGHTER_STEP * 1.5;
    }

    // The raiders that will miss in the area of the seat's viper.
    private static double interference(Situation situation) {
        val area = viperArea(situation);
        if (area == null) {
            return 0;
        }
        val ships = situation.projection().galactica().ships();
        val raiders = ships.stream().filter(ship -> ship.location() == area && ship.type() == ShipType.RAIDER).count();
        val civilians = ships.stream().anyMatch(ship -> ship.location() == area && ship.type() == ShipType.CIVILIAN);
        return raiders * RAIDER_ATTACK * (civilians ? CIVILIANS : 1);
    }

    // The die's roll in raiders of the area destroyed instead of the attack's one, the most dangerous first; more as the
    // battle goes badly.
    private static double bestOfTheBest(Situation situation) {
        val area = viperArea(situation);
        if (area == null) {
            return 0;
        }
        val board = Board.of(situation.projection(), situation.tuning().value());
        val kills = situation.projection().galactica().ships().stream()
                .filter(ship -> ship.location() == area && ship.type() == ShipType.RAIDER)
                .map(board::kill)
                .sorted(Comparator.reverseOrder())
                .toList();
        if (kills.isEmpty()) {
            return 0;
        }
        double rolled = 0;
        for (int face = 1; face <= Dice.FACES; face++) {
            rolled += kills.stream().limit(face).mapToDouble(Double::doubleValue).sum() / Dice.FACES;
        }
        return Math.max(0, board.pressure() * (rolled - VIPER_HITS_RAIDER * kills.getFirst()));
    }

    private static Location viperArea(Situation situation) {
        val character = situation.me().character();
        return situation.projection().galactica().ships().stream()
                .filter(ship -> character != null && Objects.equals(ship.pilot(), character))
                .map(ShipProjection::location)
                .findFirst()
                .orElse(null);
    }

    private static double declareEmergency(Situation situation, Outcomes outcomes) {
        val active = situation.projection().skillCheck();
        if (active == null || active.totalStrength() == null || active.result() != null) {
            return 0;
        }
        val preventedFrom = active.failPreventedFrom() == null ? null
                : active.failPreventedFrom() - DECLARE_EMERGENCY_REDUCTION;
        return value(outcomes, active, situation, active.difficulty() - DECLARE_EMERGENCY_REDUCTION, preventedFrom)
                - value(outcomes, active, situation, active.difficulty(), active.failPreventedFrom());
    }

    // What the strength gets against this difficulty, for the humans: no effect at all where "Iron Will" prevents a fail.
    private static double value(Outcomes outcomes, SkillCheckProjection active, Situation situation, int difficulty,
                                Integer failPreventedFrom) {
        val strength = active.totalStrength();
        val result = strength >= difficulty ? SkillCheckResult.PASS
                : active.partialPass() != null && strength >= active.partialPass() ? SkillCheckResult.PARTIAL_PASS
                : SkillCheckResult.FAIL;
        if (result == SkillCheckResult.FAIL && failPreventedFrom != null && strength >= failPreventedFrom) {
            return outcomes.value();
        }
        return outcomes.check(active.type(), result, target(situation, active));
    }

    private static int target(Situation situation, SkillCheckProjection active) {
        return active.targetPlayer() != null ? active.targetPlayer() : situation.projection().turn().currentPlayer();
    }

    // 2 Skill Cards for each human instead of what the pass does.
    private static double changeOfPlans(Situation situation, Outcomes outcomes) {
        if (situation.projection().skillCheck() == null) {
            return 0;
        }
        val humans = situation.projection().players().stream().filter(player -> !player.revealedCylon()).count();
        return outcomes.gain(Measure.SKILL_CARDS, 2.0 * humans) - passGain(situation, outcomes);
    }

    // A human plays "Change of Plans" only where the pass does little, worth no more than one Skill Card: the cards of
    // the whole table outweigh in the position value any pass, a step of the jump track too. On the "Brig"'s pass he
    // plays it where he suspects the prisoner (Suspicion.suspects), and keeps anyone else's release.
    private static boolean keepsThePass(Situation situation, Outcomes outcomes, PlayInterruptCardEvent play) {
        if (situation.playing() != Side.HUMAN
                || play.cards().stream().noneMatch(card -> card.type() == SkillCardType.CHANGE_OF_PLANS)) {
            return false;
        }
        val active = situation.projection().skillCheck();
        if (active != null && active.type() == SkillCheckType.BRIG) {
            return !outcomes.suspicion().suspects(target(situation, active));
        }
        return passGain(situation, outcomes) > situation.tuning().value().skillCard();
    }

    // What the active check's pass does for the humans; nothing for a check the effect table holds no pass of.
    private static double passGain(Situation situation, Outcomes outcomes) {
        val active = situation.projection().skillCheck();
        return active == null ? 0
                : outcomes.check(active.type(), SkillCheckResult.PASS, target(situation, active)) - outcomes.value();
    }

    // A reroll where the result is worse than a roll is expected to be; "Longshot"'s best face; "Hotshot"'s card.
    private static Optional<Proposal> ability(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val roll = situation.projection().turn().dieRoll();
        val pass = UseRollAbilityEvent.pass(situation.seat());
        Event best = answers.covers(pass) ? pass : null;
        double most = 0;
        for (val event : answers.events()) {
            if (!(event instanceof UseRollAbilityEvent use) || use.ability() == null || roll == null) {
                continue;
            }
            val gain = outcomes.forSide(rollAbility(roll, values(situation, outcomes, roll), use))
                    - abilityCost(outcomes, use);
            if (gain > most) {
                most = gain;
                best = event;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        val reason = best == pass ? "pass" : String.format(Locale.ROOT, "%s, worth %.1f",
                ((UseRollAbilityEvent) best).ability(), most);
        return Optional.of(new Proposal(new BotMove.Submit(best), reason));
    }

    private static double rollAbility(DieRollProjection roll, double[] values, UseRollAbilityEvent use) {
        val steps = roll.steps();
        val expected = Dice.expected(steps, values, roll.modifier());
        if (use.result() != null) {
            return values[Dice.outcome(steps, use.result())] - expected;
        }
        if (use.card() != null) {
            return values[Dice.outcome(steps, use.card().value() + HOTSHOT + roll.modifier())] - expected;
        }
        return roll.value() == null ? 0 : expected - values[Dice.outcome(steps, roll.value() + roll.modifier())];
    }

    private static double abilityCost(Outcomes outcomes, UseRollAbilityEvent use) {
        if (use.card() != null) {
            return outcomes.cost(List.of(use.card()));
        }
        return use.result() != null ? MIRACLE : 0;
    }

    // Two cards of a type conflict: keep the one that does the side the most good, and of equal ones spend the card of
    // the player the side would rather see without it.
    private static Optional<Proposal> tiebreak(Situation situation) {
        val outcomes = new Outcomes(situation);
        val options = situation.choose().options();
        int best = -1;
        double most = Double.NEGATIVE_INFINITY;
        for (val option : Answers.stableOrder(options)) {
            val kept = ((TiebreakInterruptCardsEvent) ((Followup.Single) options.get(option)).event()).keptCards();
            double score = 0;
            for (val card : kept) {
                score += outcomes.forSide(humans(situation, outcomes, card.card(), card.calculationsModifier()));
                val cylon = outcomes.cylon(card.playerNumber());
                score += 0.01 * (situation.playing().cylon() ? 1 - cylon : cylon);
            }
            if (score > most) {
                most = score;
                best = option;
            }
        }
        return best < 0 ? Optional.empty() : Optional.of(new Proposal(new BotMove.Choose(best, null), "keeps the better card"));
    }

    // "Political Prowess": the result of the location's check that is worth more to the side.
    private static Optional<Proposal> prowess(Situation situation) {
        val active = situation.projection().skillCheck();
        if (active == null) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val options = situation.choose().options();
        int best = -1;
        double most = Double.NEGATIVE_INFINITY;
        for (val option : Answers.stableOrder(options)) {
            val pass = ((PoliticalProwessEvent) ((Followup.Single) options.get(option)).event()).pass();
            val value = outcomes.forSide(outcomes.check(active.type(),
                    pass ? SkillCheckResult.PASS : SkillCheckResult.FAIL, target(situation, active)));
            if (value > most) {
                most = value;
                best = option;
            }
        }
        return best < 0 ? Optional.empty() : Optional.of(new Proposal(new BotMove.Choose(best, null), "the better result"));
    }
}
