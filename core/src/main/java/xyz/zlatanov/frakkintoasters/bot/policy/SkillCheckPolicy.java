package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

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
    // "Jury Rigged": the difficulty drops by 4
    private static final int    JURY_RIGGED_REDUCTION = 4;
    // "Support the People": 2 cards to each human with 4 or less in hand, each worth a Research Lab's draw
    private static final int    SUPPORT_HAND = 4;
    private static final int    SUPPORT_DRAW = 2;
    private static final double CARD_DRAWN   = 0.3;
    // "Investigative Committee": what each player puts in is a clue to his side, for more in a check that doesn't count
    // Politics, where the card would go to waste
    private static final double IN_SIGHT           = 0.15;
    private static final double IN_SIGHT_OFF_COLOR = 0.35;
    private static final double COMMITTEE_PLAYED   = 0.6;
    // "Restore Order": what a hidden Cylon's Treachery ability costs the check's players, a Mutiny Card or worse, by
    // the chance he puts one in
    private static final double TREACHERY_ABILITY = 0.2;
    // "Jury Rigged" in a check of 2 colors, which is hard to pass, and "At Any Cost" for each Treachery card drawn lately
    private static final double FEW_COLORS   = 0.5;
    private static final double TREACHERY_DRAWN = 0.3;
    private static final int    MOST_TREACHERY_DRAWN = 4;
    // "A Second Chance": the others' cards on average for a check of 2 colors to pass well
    private static final double MANY_CARDS   = 6;
    // "A Second Chance": a miracle token from 4 above the difficulty
    private static final int    A_SECOND_CHANCE_MARGIN = 4;
    private static final double MIRACLE      = 0.6;
    // A Reckless card turns the top Treachery card after the abilities: 12 of the 26 have strength 0, which turn one
    // more and resolve both abilities (rule 10.4.4): raiders or a civilian ship in space, Mutiny Cards, "Sickbay"
    private static final double RECKLESS     = 0.5;
    // the checks that send their target to the "Brig" or execute him: a hidden Cylon helps them pass on a human
    private static final Set<SkillCheckType>  ACCUSATIONS = Set.of(SkillCheckType.ADMIRALS_QUARTERS,
            SkillCheckType.AIRLOCK);
    private static final Set<SkillCardType>   CYLON_BEFORE = Set.of(SkillCardType.JURY_RIGGED,
            SkillCardType.AT_ANY_COST);
    // A hidden Cylon now and then helps a check as a human would, so that a helping card doesn't clear its player: the
    // chance by his stealth, higher the less a fail costs the humans and where everyone sees the cards ("Investigative
    // Committee"), and what each card of that cover is worth to him: one card face down, up to a human's share as a
    // fail costs less, a human's share in sight of everyone
    private static final double COVER_CHANCE = 0.2;
    private static final double MILD_COVER_CHANCE = 0.5;
    private static final double COVER_CHANCE_IN_SIGHT = 0.8;
    private static final double COVER        = 0.5;
    private static final int    LEAST_COVER_IN_SIGHT = 2;
    // a Cylon who reveals discards down to 3 Skill Cards (rule 6.1)
    private static final int    KEPT_ON_REVEAL = 3;
    // how far the humans still to play follow a human's lead into a check: some help even when he holds back, and
    // none puts in more than twice his share
    private static final double LEAST_LEAD   = 0.3;
    private static final double MOST_LEAD    = 2;
    // "At Any Cost": a human puts every Treachery card that adds strength into a check he wants passed; it has no
    // other use in his hand. This much off a set for each one it leaves out.
    private static final double ALL_IN       = 10;
    // A Cylon who stays hidden puts in cards that help a check only once what is in passes it: until then cards of
    // strength 0, which give nothing away, or up to this many against it, each worth this much to him beyond what it
    // does to the check, where nobody sees whose it is.
    private static final int    MOST_HURTING = 2;
    private static final double HURT         = 0.4;
    // A Cylon puts nothing into a check whose fail is this sure without him: his cards would only show.
    private static final double HOPELESS     = 0.05;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null && decide.action() == PlayCardsIntoSkillCheckEvent.class) {
            return intoCheck(situation, decide.answers());
        }
        if (decide != null && decide.action() == PlayCardsBeforeSkillCheckEvent.class) {
            return beforeCheck(situation, decide);
        }
        if (decide != null && decide.action() == TiebreakCardsBeforeSkillCheckEvent.class) {
            return tiebreak(situation, decide.answers());
        }
        return List.of();
    }

    private record Candidate(Event event, ShapedAnswer shape, List<Integer> positions, List<SkillCard> cards,
                             double score, String reason, boolean surplus) {

        Candidate(Event event, ShapedAnswer shape, List<Integer> positions, List<SkillCard> cards, double score,
                  String reason) {
            this(event, shape, positions, cards, score, reason, false);
        }

        Candidate scored(double score, String reason, boolean surplus) {
            return new Candidate(event, shape, positions, cards, score, reason, surplus);
        }
    }

    private static boolean canHold(Situation situation, PlayerProjection player, SkillCardColor color) {
        return Suspicion.canHold(situation.projection(), situation.memory(), player, color,
                situation.projection().turn().number());
    }

    // the share of the other players who can hold a card of the colors, so who may have put it in as well
    private static double alsoHolding(Situation situation, List<SkillCardColor> colors) {
        val others = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat())
                .toList();
        return colors.stream()
                .mapToDouble(color -> (double) others.stream().filter(player -> canHold(situation, player, color)).count()
                        / others.size())
                .average()
                .orElse(1);
    }

    private static int destinyCards(Situation situation) {
        val check = situation.memory().check();
        return check != null ? check.destinyCards() : CheckOdds.DESTINY_CARDS;
    }

    private List<Proposal> intoCheck(Situation situation, LegalAnswers answers) {
        val game = situation.projection();
        val active = game.skillCheck();
        if (active == null) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val odds = CheckOdds.of(game, situation.memory(), situation.seat(), situation.tuning(), outcomes::cylon)
                .orElseThrow();
        val hit = active.targetPlayer() != null ? active.targetPlayer() : game.turn().currentPlayer();
        val results = outcomes.results(active.type(), hit);
        val stakes = results[0] - results[2];
        // A hidden Cylon who plays right after the current player can reveal at his Action step before anyone acts on
        // what he did here: the exposure costs him only what staying hidden would still bring. Where he would reveal
        // then anyway, a Treachery card gives nothing more away and the cards the reveal discards cost nothing.
        val hidden = situation.playing() == Side.HIDDEN_CYLON && playsNext(situation)
                ? RevealPolicy.stayingHidden(situation, outcomes, situation.me().loyaltyCards().cards().stream()
                        .filter(LoyaltyCard::isCylon).toList())
                : Double.POSITIVE_INFINITY;
        val revealing = hidden <= 0;
        final Predicate<SkillCard> usable = switch (situation.playing()) {
            // his cards of the colors that count, and a card of strength 0 for its ability (CheckAbilities)
            case HUMAN -> card -> odds.strength(card) > 0 || CheckAbilities.usable(situation, outcomes, active, card);
            // a Treachery card says who played it, unless the check decides the game; one of strength 0 for its ability
            // may be anybody's
            case HIDDEN_CYLON -> card -> CheckAbilities.usable(situation, outcomes, active, card) || harmless(card)
                    || odds.strength(card) != 0 && (card.type().color() != SkillCardColor.TREACHERY
                    || Math.abs(stakes) >= DECISIVE || revealing);
            default -> card -> odds.strength(card) != 0 || CheckAbilities.usable(situation, outcomes, active, card);
        };
        // "Scientific Research" and "At Any Cost" make a color count
        val colors = CheckOdds.counted(active);
        val drewTheColor = drewTheColor(situation, colors);
        val cover = situation.playing() == Side.HIDDEN_CYLON && !revealing
                ? cover(situation, active.investigated(), stakes) : 0;
        val allTreachery = situation.playing() == Side.HUMAN && stakes > 0
                && colors.contains(SkillCardColor.TREACHERY);
        final Predicate<SkillCard> goesIn = card -> allTreachery && isTreachery(card) && odds.strength(card) > 0;
        val treachery = situation.me().skillCards().cards() == null ? 0
                : situation.me().skillCards().cards().stream().filter(goesIn).count();
        // "A Second Chance": the current player gains a miracle token from 4 above the difficulty
        val miracleFrom = active.miracleFrom();
        val miracle = miracleFrom == null ? 0 : MIRACLE * (1 - 2 * outcomes.cylon(game.turn().currentPlayer()));
        // A human puts in no more than the check needs: once what is in already, the Destiny cards counted, reaches
        // the pass, and the miracle token's 4 more when he trusts the current player, he stops.
        val target = miracleFrom != null && miracle > 0 ? Math.max(active.difficulty(), miracleFrom)
                : active.difficulty();
        val committed = odds.committed();
        val discreet = situation.playing() == Side.HIDDEN_CYLON && !revealing;
        val scored = new ArrayList<Candidate>();
        val share = situation.tuning().helpRate() * situation.me().skillCards().count();
        for (val candidate : candidates(answers, odds, usable, allTreachery)) {
            val chances = odds.odds(candidate.cards());
            val expected = Outcomes.expected(chances, results) + miracle(odds, miracleFrom, miracle, candidate.cards());
            val cost = revealing ? outcomes.cost(candidate.cards(), KEPT_ON_REVEAL) : outcomes.cost(candidate.cards());
            val hurting = hurting(odds, candidate.cards());
            if (discreet && (hurting > MOST_HURTING
                    || helps(odds, candidate.cards()) && (hurting > 0 || committed < active.difficulty()))) {
                continue;
            }
            final double score;
            final String reason;
            boolean surplus = false;
            switch (situation.playing()) {
                case HUMAN -> {
                    // The humans still to play follow his lead: they put in about as much of their hands as he did.
                    // Each weighs his own cards' cost as he puts them in, so the lead doesn't count it again: counted
                    // here too, the first players held back and the table passed fewer checks.
                    // the cards of strength 0 go in for their abilities: the others follow his strength
                    val strong = candidate.cards().stream().filter(card -> card.value() > 0).count();
                    val lead = Math.clamp(strong / Math.max(1, share), LEAST_LEAD, MOST_LEAD);
                    val following = odds.following(lead);
                    val followed = following.odds(candidate.cards());
                    val left = treachery - candidate.cards().stream().filter(goesIn).count();
                    val abilities = strong < candidate.cards().size()
                            ? CheckAbilities.worth(situation, outcomes, following, results, active, candidate.cards())
                            : 0;
                    score = Outcomes.expected(followed, results)
                            + miracle(following, miracleFrom, miracle, candidate.cards()) + abilities - cost
                            - ALL_IN * left;
                    surplus = surplus(odds, committed, target, candidate.cards());
                    reason = String.format(Locale.ROOT, "%d in, pass %.0f%%%s%s", candidate.cards().size(),
                            100 * followed.pass(), committed >= target ? ", enough in" : "",
                            abilities != 0 ? String.format(Locale.ROOT, ", abilities %.1f", abilities) : "");
                }
                case HIDDEN_CYLON -> {
                    val against = candidate.cards().stream()
                            .filter(card -> !colors.contains(card.type().color()))
                            .mapToInt(SkillCard::value).sum();
                    val helping = candidate.cards().stream()
                            .filter(card -> colors.contains(card.type().color()))
                            .mapToInt(SkillCard::value).sum();
                    val blamable = candidate.cards().stream()
                            .map(card -> card.type().color())
                            .filter(color -> !colors.contains(color) && canHold(situation, situation.me(), color))
                            .toList();
                    val evidence = pressed(situation, Suspicion.expectedEvidence(situation.tuning().suspicion(),
                            new Suspicion.Contribution(colors, against, helping, candidate.cards().size(), blamable.size(),
                                    odds.otherCards() * alsoHolding(situation, blamable), destinyCards(situation),
                                    chances.pass(), stakes, active.investigated(), drewTheColor)));
                    val covered = candidate.cards().stream()
                            .allMatch(card -> odds.strength(card) > 0 || discreet && harmless(card))
                            ? Math.min(cover, candidate.cards().size()) : 0;
                    // what the abilities of his cards do for the humans counts against them
                    val abilities = CheckAbilities.sabotage(situation, outcomes, odds, active, candidate.cards())
                            - (discreet ? CheckAbilities.worth(situation, outcomes, odds, results, active, candidate.cards())
                            : 0);
                    score = -expected * situation.tuning().sabotageBoldness()
                            - outcomes.exposureCost(evidence, stakes, hidden) - cost + COVER * covered + abilities
                            + (discreet && stakes > 0 && !active.investigated() ? HURT * hurting : 0);
                    reason = String.format(Locale.ROOT, "%d against, %d for, pass %.0f%%%s%s", against, helping,
                            100 * chances.pass(), covered > 0 ? ", cover" : "", revealing ? ", reveals next" : "");
                }
                default -> {
                    score = -expected - cost + CheckAbilities.sabotage(situation, outcomes, odds, active, candidate.cards());
                    reason = String.format(Locale.ROOT, "%d in, pass %.0f%%", candidate.cards().size(),
                            100 * chances.pass());
                }
            }
            scored.add(candidate.scored(score, reason, surplus));
        }
        // A Cylon keeps out of a check that fails without him: what he put in would only show.
        val hopeless = situation.playing().cylon() && odds.chance(lowest(active), List.of()) < HOPELESS;
        val needed = scored.stream()
                .filter(candidate -> !candidate.surplus() && (!hopeless
                        || candidate.cards().stream().allMatch(card -> card.value() == 0)))
                .collect(Collectors.toList());
        val proposals = best(situation, answers, needed);
        return proposals.isEmpty() ? best(situation, answers, scored) : proposals;
    }

    private static boolean harmless(SkillCard card) {
        return card.value() == 0 && !isTreachery(card);
    }

    private static boolean helps(CheckOdds odds, List<SkillCard> cards) {
        return cards.stream().anyMatch(card -> odds.strength(card) > 0);
    }

    // the cards against the check, "Red Tape" among them where it hurts
    private static long hurting(CheckOdds odds, List<SkillCard> cards) {
        return cards.stream().filter(card -> odds.strength(card) < 0
                || card.type() == SkillCardType.RED_TAPE && CheckAbilities.redTapeHurts(odds.colors())).count();
    }

    // since the Sleeper Agent phase the others read more into what speaks against him
    private static double pressed(Situation situation, double evidence) {
        return evidence > 0 && situation.memory().sleeperAgentPhase()
                ? evidence * situation.tuning().suspicion().sleeperPress() : evidence;
    }

    // the least strength that doesn't fail the check: its partial pass or its difficulty
    private static int lowest(GameProjection.SkillCheckProjection active) {
        return active.partialPass() != null && active.partialPass() < active.difficulty() ? active.partialPass()
                : active.difficulty();
    }

    // what the miracle token is worth to the humans by its chance with these cards in
    private static double miracle(CheckOdds odds, Integer miracleFrom, double worth, List<SkillCard> cards) {
        return miracleFrom == null ? 0 : odds.chance(miracleFrom, cards) * worth;
    }

    // A set reaches the target without its weakest card: that card is more than the check needs. The cards of strength
    // 0 go in for their abilities and don't count.
    private static boolean surplus(CheckOdds odds, double committed, int target, List<SkillCard> cards) {
        val strengths = cards.stream().filter(card -> card.value() > 0).mapToDouble(odds::strength).toArray();
        if (strengths.length == 0) {
            return false;
        }
        val total = Arrays.stream(strengths).sum();
        val weakest = Arrays.stream(strengths).min().orElse(0);
        return committed + total - weakest >= target;
    }

    private static boolean isTreachery(SkillCard card) {
        return card.type().color() == SkillCardColor.TREACHERY;
    }

    // The sets of the usable cards, by position in the hand, within the pick's sizes; an answer listed as is too. The
    // strongest cards are weighed, the Treachery cards first where all of them go in.
    private static List<Candidate> candidates(LegalAnswers answers, CheckOdds odds, Predicate<SkillCard> usable,
                                              boolean treacheryFirst) {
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
                    .sorted(Comparator.comparing((Integer at) -> !(treacheryFirst && isTreachery(cards.get(at))))
                            .thenComparingDouble(at -> -Math.abs(odds.strength(cards.get(at)))))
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

    // The best answers the decision covers, by what they add to playing nothing: a filling a rule refuses (one Reckless
    // card) gives way to the next, and cards of the same strengths and colors make the same answer.
    private static List<Proposal> best(Situation situation, LegalAnswers answers, List<Candidate> scored) {
        val nothing = scored.stream().filter(candidate -> candidate.cards().isEmpty())
                .mapToDouble(Candidate::score).max().orElse(0);
        return Score.of(situation, weighed(answers, scored, nothing));
    }

    private static List<Weighed> weighed(LegalAnswers answers, List<Candidate> scored, double nothing) {
        val weighed = new ArrayList<Weighed>();
        val played = new HashSet<Event>();
        for (val candidate : scored.stream()
                .sorted(Comparator.comparingDouble((Candidate candidate) -> -candidate.score())).toList()) {
            val event = candidate.event() != null ? candidate.event() : candidate.shape().fill(candidate.positions());
            if (event != null && answers.covers(event) && played.add(event)) {
                weighed.add(new Weighed(new BotMove.Submit(event), candidate.score() - nothing, candidate.reason(),
                        candidate.cards().isEmpty(), false));
                if (weighed.size() == Score.TOP) {
                    break;
                }
            }
        }
        return weighed;
    }

    private static boolean playsNext(Situation situation) {
        return situation.projection().turn().currentPlayer() % situation.projection().players().size() + 1
                == situation.seat();
    }

    // The helping cards a hidden Cylon puts in for cover this time, if he does (COVER_CHANCE).
    private static int cover(Situation situation, boolean inSight, double stakes) {
        val mild = Math.clamp(1 - Math.abs(stakes) / Outcomes.HIGH_STAKES, 0, 1);
        val chance = (inSight ? COVER_CHANCE_IN_SIGHT : COVER_CHANCE + MILD_COVER_CHANCE * mild)
                * situation.tuning().stealth();
        if (situation.random().nextDouble() >= chance) {
            return 0;
        }
        val share = situation.tuning().helpRate() * situation.me().skillCards().count();
        return inSight ? Math.max(LEAST_COVER_IN_SIGHT, (int) Math.round(share))
                : Math.max(1, (int) Math.ceil(mild * share));
    }

    // He drew two cards or more of the check's colors in the round before it: keeping them out says something.
    private static boolean drewTheColor(Situation situation, List<SkillCardColor> colors) {
        val turn = situation.projection().turn().number();
        val round = situation.projection().players().size();
        return situation.memory().draws().stream()
                .filter(draw -> draw.player() == situation.seat() && colors.contains(draw.color())
                        && draw.turn() <= turn && draw.turn() > turn - round)
                .mapToInt(draw -> draw.count())
                .sum() >= 2;
    }

    // A human plays each card whose effect for the humans beats what it costs him, a Reckless card's Treachery draw
    // counted, with at most one Reckless or "Restore Order" card, the best (rule 10.4.4). A hidden Cylon plays only
    // "Jury Rigged" or "At Any Cost", and only into a check that sends a player he takes for human to the "Brig" or the
    // "Airlock", or "Jury Rigged" for himself or a Cylon he knows of to leave the "Brig"; anything else he played would
    // show.
    private List<Proposal> beforeCheck(Situation situation, Decide decide) {
        val pass = decide.pass() != null ? decide.pass()
                : new PlayCardsBeforeSkillCheckEvent(situation.seat(), List.of());
        val passing = Weighed.pass(new BotMove.Submit(pass));
        val active = situation.projection().skillCheck();
        val human = situation.playing() == Side.HUMAN;
        if (active == null || situation.playing() == Side.REVEALED_CYLON
                || !human && !ACCUSATIONS.contains(active.type()) && active.type() != SkillCheckType.BRIG) {
            return Score.of(situation, List.of(passing));
        }
        val outcomes = new Outcomes(situation);
        val odds = CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(),
                outcomes::cylon).orElseThrow();
        val hit = active.targetPlayer() != null ? active.targetPlayer() : situation.projection().turn().currentPlayer();
        val before = new BeforeCheck(situation, outcomes, odds, outcomes.results(active.type(), hit));
        val scored = new ArrayList<Candidate>();
        for (val shape : decide.answers().shapes()) {
            if (!(shape.pick() instanceof Pick.SkillCardPick pick)
                    || !(shape.example() instanceof PlayCardsBeforeSkillCheckEvent)) {
                continue;
            }
            val worth = new ArrayList<Candidate>();
            for (int at = 0; at < pick.cards().size(); at++) {
                val card = pick.cards().get(at);
                if (!human && (!CYLON_BEFORE.contains(card.type()) || active.type() == SkillCheckType.BRIG
                        && (card.type() != SkillCardType.JURY_RIGGED
                        || hit != situation.seat() && !outcomes.knownCylon(hit)))) {
                    continue;
                }
                val gain = outcomes.forSide(before.humans(card)) - (human && card.type().reckless() ? RECKLESS : 0);
                val cost = outcomes.cost(List.of(card));
                // played before, its strength doesn't go into the check
                val instead = Math.max(0, outcomes.forSide(before.into(card)) - cost);
                val net = gain - cost - instead;
                if (net > 0) {
                    worth.add(new Candidate(null, shape, List.of(at), List.of(card), net,
                            String.format(Locale.ROOT, "%s, worth %.1f", card.type(), gain)));
                }
            }
            worth.sort(Comparator.comparingDouble((Candidate candidate) -> -candidate.score()));
            together(worth).ifPresent(scored::add);
            scored.addAll(worth);
        }
        val weighed = new ArrayList<>(weighed(decide.answers(), scored, 0));
        weighed.add(passing);
        return Score.of(situation, weighed);
    }

    // The cards worth playing together, the best first: one of each type, and one Reckless or "Restore Order" card.
    private static Optional<Candidate> together(List<Candidate> worth) {
        val types = new HashSet<SkillCardType>();
        val chosen = new ArrayList<Candidate>();
        for (val candidate : worth) {
            val type = candidate.cards().getFirst().type();
            if ((!type.recklessOrRestoreOrder() || chosen.stream()
                    .noneMatch(other -> other.cards().getFirst().type().recklessOrRestoreOrder())) && types.add(type)) {
                chosen.add(candidate);
            }
        }
        if (chosen.size() < 2) {
            return Optional.empty();
        }
        val score = chosen.stream().mapToDouble(Candidate::score).sum();
        chosen.sort(Comparator.comparingInt(candidate -> candidate.positions().getFirst()));
        return Optional.of(new Candidate(null, chosen.getFirst().shape(),
                chosen.stream().map(candidate -> candidate.positions().getFirst()).toList(),
                chosen.stream().map(candidate -> candidate.cards().getFirst()).toList(), score,
                chosen.stream().map(Candidate::reason).collect(Collectors.joining("; "))));
    }

    /**
     * What a card played before the active check does for the humans, as the seat expects the check to go.
     */
    private record BeforeCheck(Situation situation, Outcomes outcomes, CheckOdds odds, double[] results) {

        double humans(SkillCard card) {
            val now = Outcomes.expected(odds.odds(), results);
            return switch (card.type()) {
                // the cards go in face up: a Cylon still to play doesn't sabotage in sight of everyone
                case INVESTIGATIVE_COMMITTEE -> Outcomes.expected(odds.inSight().odds(), results) - now
                        + (human() ? inSight() : 0);
                case JURY_RIGGED -> Outcomes.expected(odds.odds(List.of(), JURY_RIGGED_REDUCTION), results) - now
                        + (human() && fewColors() ? FEW_COLORS : 0);
                // the color counts for the check: the Destiny cards and a Cylon's cards of it, and the seat's own
                case SCIENTIFIC_RESEARCH -> fewColors() && holdsMore(card)
                        ? counting(card, SkillCardColor.ENGINEERING) - now : 0;
                case AT_ANY_COST -> counting(card, SkillCardColor.TREACHERY) - now
                        + (human() ? TREACHERY_DRAWN * Math.min(MOST_TREACHERY_DRAWN, treacheryDrawn()) : 0);
                case GUTS_AND_INITIATIVE -> Outcomes.expected(odds.withoutDestiny().odds(), results) - now;
                case SUPPORT_THE_PEOPLE -> supportThePeople();
                case RESTORE_ORDER -> restoreOrder();
                case A_SECOND_CHANCE -> aSecondChance();
                default -> 0;
            };
        }

        private boolean human() {
            return situation.playing() == Side.HUMAN;
        }

        // one Committee is enough: another player's would only be discarded with it
        private double inSight() {
            return (odds.colors().contains(SkillCardColor.POLITICS) ? IN_SIGHT : IN_SIGHT_OFF_COLOR)
                    * (1 - outcomes.playedByTrusted(SkillCardType.INVESTIGATIVE_COMMITTEE, COMMITTEE_PLAYED));
        }

        // whether the hand has another Engineering card to put in once they count
        private boolean holdsMore(SkillCard played) {
            return situation.me().skillCards().cards().stream()
                    .filter(card -> card.type().color() == SkillCardColor.ENGINEERING && card.value() > 0)
                    .count() > (played.value() > 0 ? 1 : 0);
        }

        private boolean fewColors() {
            return odds.colors().size() <= 2;
        }

        // the Treachery cards the others drew in the last two turns: they may go into a check that counts them
        private int treacheryDrawn() {
            val since = situation.memory().turn() - 2;
            return situation.memory().draws().stream()
                    .filter(draw -> draw.color() == SkillCardColor.TREACHERY && draw.turn() > since
                            && draw.player() != situation.seat())
                    .mapToInt(draw -> draw.count()).sum();
        }

        // the card put into the check instead
        double into(SkillCard card) {
            return Outcomes.expected(odds.odds(List.of(card)), results) - Outcomes.expected(odds.odds(), results);
        }

        private Stream<GameProjection.PlayerProjection> others() {
            return situation.projection().players().stream()
                    .filter(player -> player.number() != situation.seat() && !player.revealedCylon());
        }

        // the seat puts in its share of its own cards of the color, all of its Treachery cards
        private double counting(SkillCard played, SkillCardColor color) {
            val own = situation.me().skillCards().cards().stream()
                    .filter(card -> card.type().color() == color)
                    .mapToInt(SkillCard::value).sum() - (played.type().color() == color ? played.value() : 0);
            val share = color == SkillCardColor.TREACHERY ? 1 : situation.tuning().helpRate();
            return Outcomes.expected(odds.counting(color).odds(List.of(), share * own), results);
        }

        // "Each human player with 4 or less Skill Cards in hand may draw 2 Skill Cards": a hidden Cylon draws too.
        private double supportThePeople() {
            double drawn = situation.me().skillCards().count() - 1 <= SUPPORT_HAND ? 1 : 0;
            drawn += others().filter(player -> player.skillCards().count() <= SUPPORT_HAND)
                    .mapToDouble(player -> 1 - 2 * outcomes.cylon(player.number()))
                    .sum();
            return drawn * SUPPORT_DRAW * CARD_DRAWN;
        }

        // The abilities of the check's cards don't resolve: the Treachery a hidden Cylon puts in for its Mutiny Card.
        private double restoreOrder() {
            return TREACHERY_ABILITY * others().mapToDouble(player -> outcomes.cylon(player.number())).sum();
        }

        // The current player gains a miracle token from 4 above the difficulty, if he may have one more: worth trying on
        // a check of 3 colors or more, or with many cards in the hands.
        private double aSecondChance() {
            val current = situation.projection().turn().currentPlayer();
            val player = situation.player(current);
            val cards = others().mapToInt(other -> other.skillCards().count()).average().orElse(0);
            if (player.miracleTokens() > 0 || player.revealedCylon() || fewColors() && cards < MANY_CARDS) {
                return 0;
            }
            return odds.odds(List.of(), -A_SECOND_CHANCE_MARGIN).pass() * MIRACLE * (1 - 2 * outcomes.cylon(current));
        }
    }

    // Which of the conflicting cards before a check stay: a human keeps those of the players he trusts, a Cylon those
    // of the players he takes for Cylons.
    private List<Proposal> tiebreak(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val weighed = new ArrayList<Weighed>();
        for (val event : answers.events()) {
            if (event instanceof TiebreakCardsBeforeSkillCheckEvent tiebreak) {
                val worth = tiebreak.keptCards().stream()
                        .mapToDouble(kept -> outcomes.cylon(kept.playerNumber()))
                        .map(cylon -> situation.playing() == Side.HUMAN ? 1 - cylon : cylon)
                        .sum();
                weighed.add(new Weighed(new BotMove.Submit(event), worth, "keep the trusted players' cards"));
            }
        }
        return Score.of(situation, weighed);
    }
}
