package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ResolveCapricaCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseSuperCrisisSectionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The choices among Crisis Cards and their sections (agents/bots.md, "Policies"): a section by its check's
 * expected value or its row of the table, a card to resolve by what it is expected to do. A human takes the better one
 * for the humans, and a Crisis Card's section without its check unless that one is really bad; a hidden Cylon the worse
 * one where the others can't tell or the gap pays for the exposure; a revealed Cylon ("Caprica") always the worse.
 */
public final class CrisisPolicy implements Policy {

    public static final String NAME = "crisis";

    // the evidence, in log-odds, that a hidden Cylon's choice may give at most: about a section 2 worse than the other
    private static final double ALLOWANCE = 0.3;
    // how much less he allows himself at the end of the game than at its start
    private static final double LATE      = 0.5;
    // a gap that decides the game (a resource emptied) is worth any exposure
    private static final double DECISIVE  = 10;
    // A human leaves a crisis's check alone, which takes about 4 of the table's Skill Cards and may fail, for the other
    // section unless that costs the humans this much: about 2 resources at 8, or 1 at 4 or less.
    private static final double REALLY_BAD = 2.5;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val choose = situation.choose();
        if (choose == null || choose.options().isEmpty()) {
            return Optional.empty();
        }
        val events = new ArrayList<Event>();
        for (val option : choose.options()) {
            if (!(option instanceof Followup.Single(Event event))) {
                return Optional.empty();
            }
            events.add(event);
        }
        val outcomes = new Outcomes(situation);
        val first = events.getFirst();
        return switch (first) {
            case ChooseCrisisSectionEvent section when same(events, first) -> sections(situation, outcomes, events,
                    event -> outcomes.section(section.card(), ((ChooseCrisisSectionEvent) event).section()),
                    section.card().skillCheck() != null);
            case ChooseSuperCrisisSectionEvent section when same(events, first) -> sections(situation, outcomes, events,
                    event -> outcomes.section(section.card(), ((ChooseSuperCrisisSectionEvent) event).section()), false);
            // nobody sees the card put at the bottom: a hidden Cylon's pick says nothing
            case ReligiousVisionsEvent ignored when same(events, first) -> cards(situation, outcomes, events,
                    event -> outcomes.crisis(((ReligiousVisionsEvent) event).crisisCardToPlay()));
            case ResolveCapricaCrisisCardEvent ignored when same(events, first) -> cards(situation, outcomes, events,
                    event -> outcomes.crisis(((ResolveCapricaCrisisCardEvent) event).crisisCardToPlay()));
            default -> Optional.empty();
        };
    }

    private static boolean same(List<Event> events, Event first) {
        return events.stream().allMatch(event -> event.getClass() == first.getClass());
    }

    private interface Valuation {
        double humans(Event event);
    }

    // A human takes the better section; a hidden Cylon the worse one when what it gains for the Cylons beats the
    // exposure the choice adds (Suspicion reads a costly choice), a revealed Cylon always.
    private static Optional<Proposal> sections(Situation situation, Outcomes outcomes, List<Event> events,
                                               Valuation valuation, boolean checkOnTop) {
        val values = values(situation, events, valuation);
        val best = extreme(situation, values, true);
        val worst = extreme(situation, values, false);
        if (best == null) {
            return Optional.empty();
        }
        val gap = values[best] - values[worst];
        return switch (situation.playing()) {
            case HUMAN -> {
                val other = checkOnTop ? withoutCheck(events, values) : null;
                if (other != null && outcomes.value() - values[other] < REALLY_BAD) {
                    yield choose(other, "the section without the check, which costs %.1f",
                            outcomes.value() - values[other]);
                }
                yield choose(best, "the better section by %.1f", gap);
            }
            case HIDDEN_CYLON -> {
                if (gap >= DECISIVE) {
                    yield choose(worst, "the worse section by %.1f, decisive", gap);
                }
                val evidence = Suspicion.choiceEvidence(situation.tuning().suspicion(), gap, checkOnTop);
                val tuning = situation.tuning();
                val allowance = ALLOWANCE * tuning.sabotageBoldness() / tuning.stealth()
                        * (1 - outcomes.suspicion().exposure()) * (1 - LATE * outcomes.progress());
                yield evidence <= allowance + outcomes.noise()
                        ? choose(worst, "the worse section by %.1f, a judgment call", gap)
                        : choose(best, "the better section by %.1f, to look human", gap);
            }
            default -> choose(worst, "the worse section by %.1f", gap);
        };
    }

    // the Crisis Card's section without its check, null where it isn't listed
    private static Integer withoutCheck(List<Event> events, double[] values) {
        for (int option = 0; option < events.size(); option++) {
            if (events.get(option) instanceof ChooseCrisisSectionEvent section && section.section() != Section.TOP
                    && !Double.isNaN(values[option])) {
                return option;
            }
        }
        return null;
    }

    // The card to resolve: the better one for a human, the worse one for a Cylon.
    private static Optional<Proposal> cards(Situation situation, Outcomes outcomes, List<Event> events,
                                            Valuation valuation) {
        val values = values(situation, events, valuation);
        for (int option = 0; option < values.length; option++) {
            values[option] += outcomes.noise();
        }
        val human = situation.playing() == Side.HUMAN;
        val pick = extreme(situation, values, human);
        if (pick == null) {
            return Optional.empty();
        }
        val other = extreme(situation, values, !human);
        return choose(pick, human ? "the better card by %.1f" : "the worse card by %.1f",
                Math.abs(values[pick] - values[other]));
    }

    private static double[] values(Situation situation, List<Event> events, Valuation valuation) {
        val values = new double[events.size()];
        for (int option = 0; option < events.size(); option++) {
            values[option] = situation.dead(option) ? Double.NaN : valuation.humans(events.get(option));
        }
        return values;
    }

    // The option best or worst for the humans, among those alive.
    private static Integer extreme(Situation situation, double[] values, boolean best) {
        Integer pick = null;
        for (int option = 0; option < values.length; option++) {
            if (Double.isNaN(values[option])) {
                continue;
            }
            if (pick == null || (best ? values[option] > values[pick] : values[option] < values[pick])) {
                pick = option;
            }
        }
        return pick;
    }

    private static Optional<Proposal> choose(int option, String reason, double gap) {
        return Optional.of(new Proposal(new BotMove.Choose(option, null), String.format(Locale.ROOT, reason, gap)));
    }
}
