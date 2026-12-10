package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * The cards into a skill check and before it (agents/bots.md, "Policies"). A human weighs each set of his matching
 * cards by the check's odds with them and what each result leaves the humans, less what the cards cost; a hidden Cylon
 * weighs every set by the humans' loss and the exposure it adds; a revealed Cylon puts in at most one card (rule
 * 6.1.2.3), against the check where that matters.
 */
public final class SkillCheckPolicy implements Policy {

    public static final String NAME = "skill check";

    // the most cards whose sets are weighed: the strongest
    private static final int    MOST_CARDS   = 10;
    // the stakes from which a hidden Cylon gives himself away with a Treachery card
    private static final double DECISIVE     = 10;
    // the suspicion of another player that makes "Investigative Committee" worth its card
    private static final double SUSPECT      = 0.35;
    // "Jury Rigged": the difficulty drops by 4
    private static final int    JURY_RIGGED_REDUCTION = 4;
    // what a card played for its ability is worth against its strength alone
    private static final double ABILITY      = 2;
    // how far the humans still to play follow a human's lead into a check: some help even when he holds back, and
    // none puts in more than twice his share
    private static final double LEAST_LEAD   = 0.3;
    private static final double MOST_LEAD    = 2;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null && decide.action() == PlayCardsIntoSkillCheckEvent.class) {
            return intoCheck(situation, decide.answers());
        }
        if (decide != null && decide.action() == PlayCardsBeforeSkillCheckEvent.class) {
            return beforeCheck(situation, decide);
        }
        if (situation.choose() != null) {
            return tiebreak(situation, situation.choose());
        }
        return Optional.empty();
    }

    private record Candidate(Event event, ShapedAnswer shape, List<Integer> positions, List<SkillCard> cards,
                             double score, String reason) {

        Candidate scored(double score, String reason) {
            return new Candidate(event, shape, positions, cards, score, reason);
        }
    }

    private Optional<Proposal> intoCheck(Situation situation, LegalAnswers answers) {
        val game = situation.projection();
        val active = game.skillCheck();
        if (active == null) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val odds = CheckOdds.of(game, situation.memory(), situation.seat(), situation.tuning(), outcomes::cylon)
                .orElseThrow();
        val hit = active.targetPlayer() != null ? active.targetPlayer() : game.turn().currentPlayer();
        val results = outcomes.results(active.type(), hit);
        val stakes = results[0] - results[2];
        final Predicate<SkillCard> usable = switch (situation.playing()) {
            case HUMAN -> card -> odds.strength(card) > 0;
            // a Treachery card says who played it, unless the check decides the game
            case HIDDEN_CYLON -> card -> odds.strength(card) != 0
                    && (card.type().color() != SkillCardColor.TREACHERY || Math.abs(stakes) >= DECISIVE);
            default -> card -> odds.strength(card) != 0;
        };
        val drewTheColor = drewTheColor(situation, active.colors());
        val scored = new ArrayList<Candidate>();
        val share = situation.tuning().helpRate() * situation.me().skillCards().count();
        for (val candidate : candidates(answers, odds, usable)) {
            val chances = odds.odds(candidate.cards());
            val expected = Outcomes.expected(chances, results);
            val cost = outcomes.cost(candidate.cards());
            final double score;
            final String reason;
            switch (situation.playing()) {
                case HUMAN -> {
                    // The humans still to play follow his lead: they put in about as much of their hands as he did.
                    // Each weighs his own cards' cost as he puts them in, so the lead doesn't count it again: counted
                    // here too, the first players held back and the table passed fewer checks.
                    val lead = Math.clamp(candidate.cards().size() / Math.max(1, share), LEAST_LEAD, MOST_LEAD);
                    val followed = odds.following(lead).odds(candidate.cards());
                    score = Outcomes.expected(followed, results) - cost;
                    reason = String.format(Locale.ROOT, "%d in, pass %.0f%%", candidate.cards().size(),
                            100 * followed.pass());
                }
                case HIDDEN_CYLON -> {
                    val against = candidate.cards().stream()
                            .filter(card -> !active.colors().contains(card.type().color()))
                            .mapToInt(SkillCard::value).sum();
                    val helping = candidate.cards().stream()
                            .filter(card -> active.colors().contains(card.type().color()))
                            .mapToInt(SkillCard::value).sum();
                    val evidence = Suspicion.expectedEvidence(situation.tuning().suspicion(),
                            new Suspicion.Contribution(active.colors(), against, helping, candidate.cards().size(),
                                    odds.otherCards(), chances.pass(), stakes, active.investigated(), drewTheColor));
                    score = -expected * situation.tuning().sabotageBoldness() - outcomes.exposureCost(evidence, stakes)
                            - cost;
                    reason = String.format(Locale.ROOT, "%d against, %d for, pass %.0f%%", against, helping,
                            100 * chances.pass());
                }
                default -> {
                    score = -expected - cost;
                    reason = String.format(Locale.ROOT, "%d in, pass %.0f%%", candidate.cards().size(),
                            100 * chances.pass());
                }
            }
            scored.add(candidate.scored(score + outcomes.noise(), reason));
        }
        return best(answers, scored);
    }

    // The sets of the usable cards, by position in the hand, within the pick's sizes; an answer listed as is too.
    private static List<Candidate> candidates(LegalAnswers answers, CheckOdds odds, Predicate<SkillCard> usable) {
        val candidates = new ArrayList<Candidate>();
        for (val event : answers.events()) {
            if (event instanceof PlayCardsIntoSkillCheckEvent play) {
                candidates.add(new Candidate(play, null, null, play.skillCards(), 0, null));
            }
        }
        for (val shape : answers.shapes()) {
            if (!(shape.pick() instanceof Pick.SkillCardPick pick)
                    || !(shape.example() instanceof PlayCardsIntoSkillCheckEvent)) {
                continue;
            }
            val cards = pick.cards();
            val positions = IntStream.range(0, cards.size()).boxed()
                    .filter(at -> usable.test(cards.get(at)))
                    .sorted(Comparator.comparingDouble((Integer at) -> -Math.abs(odds.strength(cards.get(at)))))
                    .limit(MOST_CARDS)
                    .toList();
            for (int mask = 0; mask < 1 << positions.size(); mask++) {
                val size = Integer.bitCount(mask);
                if (size < pick.min() || size > pick.max()) {
                    continue;
                }
                val chosen = new ArrayList<Integer>();
                for (int bit = 0; bit < positions.size(); bit++) {
                    if ((mask & 1 << bit) != 0) {
                        chosen.add(positions.get(bit));
                    }
                }
                chosen.sort(Comparator.naturalOrder());
                candidates.add(new Candidate(null, shape, chosen, chosen.stream().map(cards::get).toList(), 0, null));
            }
        }
        return candidates;
    }

    // The best scored answer the decision covers: a filling a rule refuses (one Reckless card) gives way to the next.
    private static Optional<Proposal> best(LegalAnswers answers, List<Candidate> scored) {
        scored.sort(Comparator.comparingDouble((Candidate candidate) -> -candidate.score()));
        for (val candidate : scored) {
            val event = candidate.event() != null ? candidate.event() : candidate.shape().fill(candidate.positions());
            if (event != null && answers.covers(event)) {
                return Optional.of(new Proposal(new BotMove.Submit(event), candidate.reason()));
            }
        }
        return Optional.empty();
    }

    // He drew two cards or more of the check's colours in the round before it: keeping them out says something.
    private static boolean drewTheColor(Situation situation, List<SkillCardColor> colors) {
        val turn = situation.projection().turn().number();
        val round = situation.projection().players().size();
        return situation.memory().draws().stream()
                .filter(draw -> draw.player() == situation.seat() && colors.contains(draw.color())
                        && draw.turn() <= turn && draw.turn() > turn - round)
                .mapToInt(draw -> draw.count())
                .sum() >= 2;
    }

    // "Investigative Committee" on a check worth it while a suspect is still to play, "Jury Rigged" when it carries the
    // check; the others are passed. A Cylon never helps.
    private Optional<Proposal> beforeCheck(Situation situation, Decide decide) {
        val pass = decide.pass() != null ? decide.pass()
                : new PlayCardsBeforeSkillCheckEvent(situation.seat(), List.of());
        val active = situation.projection().skillCheck();
        if (situation.playing() != Side.HUMAN || active == null) {
            return Optional.of(new Proposal(new BotMove.Submit(pass), "pass"));
        }
        val outcomes = new Outcomes(situation);
        val odds = CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(),
                outcomes::cylon).orElseThrow();
        val hit = active.targetPlayer() != null ? active.targetPlayer() : situation.projection().turn().currentPlayer();
        val results = outcomes.results(active.type(), hit);
        val stakes = results[0] - results[2];
        val now = Outcomes.expected(odds.odds(), results);
        val suspect = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && !player.revealedCylon())
                .mapToDouble(player -> outcomes.cylon(player.number()))
                .max()
                .orElse(0);
        val scored = new ArrayList<Candidate>();
        for (val shape : decide.answers().shapes()) {
            if (!(shape.pick() instanceof Pick.SkillCardPick pick)
                    || !(shape.example() instanceof PlayCardsBeforeSkillCheckEvent)) {
                continue;
            }
            for (int at = 0; at < pick.cards().size(); at++) {
                val card = pick.cards().get(at);
                val gain = switch (card.type()) {
                    // the cards go in face up: a Cylon still to play can't sabotage unseen
                    case INVESTIGATIVE_COMMITTEE -> stakes >= Outcomes.HIGH_STAKES && suspect >= SUSPECT
                            ? suspect * stakes / 2 : 0;
                    case JURY_RIGGED -> Outcomes.expected(odds.odds(List.of(), JURY_RIGGED_REDUCTION), results) - now;
                    default -> 0;
                };
                val cost = ABILITY * outcomes.cost(List.of(card));
                if (gain > cost) {
                    scored.add(new Candidate(null, shape, List.of(at), List.of(card), gain - cost + outcomes.noise(),
                            String.format(Locale.ROOT, "%s, worth %.1f", card.type(), gain)));
                }
            }
        }
        return best(decide.answers(), scored).or(() -> Optional.of(new Proposal(new BotMove.Submit(pass), "pass")));
    }

    // Which of the conflicting cards before a check stay: a human keeps those of the players he trusts, a Cylon those
    // of the players he takes for Cylons.
    private Optional<Proposal> tiebreak(Situation situation, Choose choose) {
        val options = choose.options();
        if (options.isEmpty() || !options.stream().allMatch(option ->
                option instanceof Followup.Single(TiebreakCardsBeforeSkillCheckEvent ignored))) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        Integer best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int option = 0; option < options.size(); option++) {
            if (situation.dead(option)) {
                continue;
            }
            val tiebreak = (TiebreakCardsBeforeSkillCheckEvent) ((Followup.Single) options.get(option)).event();
            double score = outcomes.noise();
            for (val kept : tiebreak.keptCards()) {
                val cylon = outcomes.cylon(kept.playerNumber());
                score += situation.playing() == Side.HUMAN ? 1 - cylon : cylon;
            }
            if (score > bestScore) {
                bestScore = score;
                best = option;
            }
        }
        return best == null ? Optional.empty()
                : Optional.of(new Proposal(new BotMove.Choose(best, null), "keep the trusted players' cards"));
    }
}
