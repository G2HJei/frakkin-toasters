package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.DiscardDownTo1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.OweDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Draws and discards (agents/bots.md, "Policies"). A draw offered is taken, and takes the colors the Crisis deck's
 * checks count most, fewer of a color the hand already holds; a revealed Cylon draws Treachery, or else the color the
 * checks count least.
 * A discard lets go of what the side's hand misses least ({@link CardWorth}, at the strength a discard counts each card
 * at): a human his Treachery of some strength first, a hidden Cylon his weak matching cards before the strong ones of
 * other colors. The President discards his weakest Quorum
 * Cards; of two Mutiny Cards a human keeps the one that harms the humans least, a Cylon the one that harms them most.
 */
public final class CardsPolicy implements Policy {

    public static final String NAME = "cards";

    // how much each card of a color in hand lowers the worth of drawing another of it
    private static final double BALANCE     = 0.25;
    // what a revealed Cylon's Treachery draw is worth, against a color no check counts
    private static final double TREACHERY   = 1;
    // what a point of strength adds to a card kept, besides its worth in the checks
    private static final double STRENGTH    = 0.12;
    // a human's Treachery of some strength, below what any card or pair of cards is worth, so it goes first
    private static final double FIRST       = -10;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            val action = decide.action();
            if (action == DrawSkillCardsEvent.class) {
                return draw(situation, decide.answers());
            }
            if (action == DiscardSkillCardsEvent.class || action == PickDiscardEvent.class) {
                return discard(situation, decide.answers());
            }
            if (action == DiscardQuorumCardsEvent.class) {
                return discardQuorum(decide.answers());
            }
            if (action == Discard1MutinyCardEvent.class || action == DiscardDownTo1MutinyCardEvent.class) {
                return discardMutiny(situation, decide.answers());
            }
            return Optional.empty();
        }
        if (situation.choose() != null) {
            return chooseDraw(situation).or(() -> chooseDiscard(situation)).or(() -> ignoreDiscard(situation));
        }
        return Optional.empty();
    }

    // A draw offered or passed ("Support the People", "Temple of the Five"): either side takes the cards.
    private static Optional<Proposal> chooseDraw(Situation situation) {
        val options = situation.choose().options();
        Integer draw = null;
        for (int at = 0; at < options.size(); at++) {
            val alive = !situation.dead(at);
            switch (options.get(at)) {
                case Followup.Single(PlayerDecisionEvent<?> decision)
                        when decision.action() == DrawSkillCardsEvent.class && alive -> draw = at;
                case Followup.Single(NoOpEvent ignored) -> {
                }
                default -> {
                    return Optional.empty();
                }
            }
        }
        return Optional.ofNullable(draw).map(at -> new Proposal(new BotMove.Choose(at, null), "draws"));
    }

    private static Optional<Proposal> draw(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        DrawSkillCardsEvent best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (val event : answers.events()) {
            if (!(event instanceof DrawSkillCardsEvent draw)) {
                continue;
            }
            double score = outcomes.noise() * 0.1;
            for (val entry : draw.selection().entrySet()) {
                for (int drawn = 0; drawn < entry.getValue(); drawn++) {
                    score += drawWorth(situation, entry.getKey(), drawn);
                }
            }
            if (score > most) {
                most = score;
                best = draw;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new Proposal(new BotMove.Submit(best), "draws " + best.selection()));
    }

    /**
     * What drawing a card of the color is worth to the seat's side.
     *
     * @param drawn the cards of the color the same draw takes before it
     */
    static double drawWorth(Situation situation, SkillCardColor color, int drawn) {
        if (situation.playing() == Side.REVEALED_CYLON) {
            return color == SkillCardColor.TREACHERY ? TREACHERY : 1 - CardWorth.need(color);
        }
        val held = hand(situation).stream().filter(card -> card.type().color() == color).count();
        return CardWorth.need(color) / (1 + BALANCE * (held + drawn));
    }

    private static Optional<Proposal> discard(Situation situation, LegalAnswers answers) {
        val worth = discardWorth(situation);
        Event best = null;
        double least = Double.POSITIVE_INFINITY;
        for (val shape : answers.shapes()) {
            if (!(shape.pick() instanceof Pick.SkillCardPick pick)) {
                continue;
            }
            val positions = pick.minStrength() > 0 ? Answers.cheapest(pick, pick.min()) : cheapest(pick, worth);
            val filled = positions == null ? null : shape.fill(positions);
            val discarded = discarded(filled);
            if (discarded != null && answers.covers(filled)) {
                val cost = total(discarded, worth);
                if (cost < least) {
                    least = cost;
                    best = filled;
                }
            }
        }
        for (val event : answers.events()) {
            val discarded = discarded(event);
            if (discarded != null && total(discarded, worth) < least) {
                least = total(discarded, worth);
                best = event;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new Proposal(new BotMove.Submit(best), String.format(Locale.ROOT, "discards %s, %.2f",
                discarded(best), least)));
    }

    private static List<SkillCard> discarded(Event event) {
        return switch (event) {
            case DiscardSkillCardsEvent discard -> discard.cards();
            case PickDiscardEvent pick -> pick.cards();
            case null, default -> null;
        };
    }

    // Among options that are each a discard, the one the hand misses least.
    private static Optional<Proposal> chooseDiscard(Situation situation) {
        val options = situation.choose().options();
        if (options.isEmpty() || !options.stream().allMatch(option ->
                option instanceof Followup.Single(DiscardSkillCardsEvent ignored))) {
            return Optional.empty();
        }
        val worth = discardWorth(situation);
        int best = -1;
        double least = Double.POSITIVE_INFINITY;
        for (val option : Answers.stableOrder(options)) {
            val discard = (DiscardSkillCardsEvent) ((Followup.Single) options.get(option)).event();
            val cost = total(discard.cards(), worth);
            if (cost < least) {
                least = cost;
                best = option;
            }
        }
        return Optional.of(new Proposal(new BotMove.Choose(best, null), "discards the least"));
    }

    // A revealed Cylon may ignore a discard he owes with the others (rule 6.1.2.1).
    private static Optional<Proposal> ignoreDiscard(Situation situation) {
        val pass = Asked.noOp(situation);
        val owes = situation.choose().options().stream()
                .anyMatch(option -> option instanceof Followup.Single(OweDiscardEvent ignored));
        return owes && pass != null
                ? Optional.of(new Proposal(new BotMove.Choose(pass, null), "keeps his cards"))
                : Optional.empty();
    }

    // What a card is worth to the seat's side in its hand, at the strength a discard counts it at
    // (Outcomes.discardStrength), a Piloting card more to a human pilot, and a stronger card more than a weaker one of
    // about the same worth: the weak cards go first, a human's Treachery of some strength before all. A chosen discard
    // of "Bait" or "Dradis Contact" costs a Mutiny Card besides, the "Brig" for a player who holds one already.
    private static ToDoubleFunction<SkillCard> discardWorth(Situation situation) {
        val outcomes = new Outcomes(situation);
        val mutinyCard = outcomes.mutinyCardDrawn();
        val character = situation.me().character();
        val human = situation.playing() == Side.HUMAN || situation.playing() == Side.CYLON_LEADER;
        final ToDoubleFunction<SkillCard> worth = switch (situation.playing()) {
            case HUMAN -> character != null && character.canPilot() ? CardWorth::pilot : CardWorth::human;
            case CYLON_LEADER -> CardWorth::human;
            case HIDDEN_CYLON -> CardWorth::hidden;
            case REVEALED_CYLON -> CardWorth::cylon;
        };
        return card -> {
            val strength = outcomes.discardStrength(card);
            if (strength < 0) {
                return FIRST;
            }
            return worth.applyAsDouble(new SkillCard(strength, card.type()))
                    + (Outcomes.drawsMutinyCard(card) ? mutinyCard : 0)
                    + (human && card.type().color() == SkillCardColor.TREACHERY ? 0 : STRENGTH * strength);
        };
    }

    // The positions of the pick's fewest elements it allows, those the hand misses least.
    private static List<Integer> cheapest(Pick.SkillCardPick pick, ToDoubleFunction<SkillCard> worth) {
        val cards = pick.cards();
        val positions = new ArrayList<>(IntStream.range(0, cards.size()).boxed()
                .sorted(Comparator.comparingDouble((Integer at) -> worth.applyAsDouble(cards.get(at))))
                .limit(pick.min())
                .toList());
        positions.sort(Comparator.naturalOrder());
        return positions;
    }

    private static double total(List<SkillCard> cards, ToDoubleFunction<SkillCard> worth) {
        return cards.stream().mapToDouble(worth).sum();
    }

    private static Optional<Proposal> discardQuorum(LegalAnswers answers) {
        Event best = null;
        double least = Double.POSITIVE_INFINITY;
        for (val shape : answers.shapes()) {
            if (!(shape.pick() instanceof Pick.QuorumCardPick pick)) {
                continue;
            }
            val positions = new ArrayList<>(IntStream.range(0, pick.cards().size()).boxed()
                    .sorted(Comparator.comparingDouble((Integer at) -> CardValues.quorum(pick.cards().get(at))))
                    .limit(pick.min())
                    .toList());
            positions.sort(Comparator.naturalOrder());
            val filled = shape.fill(positions);
            if (filled instanceof DiscardQuorumCardsEvent event && answers.covers(filled)) {
                val cost = quorumTotal(event.cards());
                if (cost < least) {
                    least = cost;
                    best = filled;
                }
            }
        }
        for (val event : answers.events()) {
            if (event instanceof DiscardQuorumCardsEvent discard && quorumTotal(discard.cards()) < least) {
                least = quorumTotal(discard.cards());
                best = event;
            }
        }
        return best == null ? Optional.empty()
                : Optional.of(new Proposal(new BotMove.Submit(best), "discards the weakest Quorum Cards"));
    }

    private static double quorumTotal(List<QuorumCard> cards) {
        return cards.stream().mapToDouble(CardValues::quorum).sum();
    }

    // A human keeps the Mutiny Card that harms the humans least, a Cylon the one that harms them most.
    private static Optional<Proposal> discardMutiny(Situation situation, LegalAnswers answers) {
        val cylon = situation.playing().cylon();
        Event best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (val event : answers.events()) {
            final double kept;
            switch (event) {
                case Discard1MutinyCardEvent discard -> kept = -CardValues.mutinyHarm(discard.cardToDiscard());
                case DiscardDownTo1MutinyCardEvent keep -> kept = CardValues.mutinyHarm(keep.cardToKeep());
                default -> {
                    continue;
                }
            }
            val score = cylon ? kept : -kept;
            if (score > most) {
                most = score;
                best = event;
            }
        }
        return best == null ? Optional.empty() : Optional.of(new Proposal(new BotMove.Submit(best),
                cylon ? "keeps the Mutiny Card that harms most" : "keeps the Mutiny Card that harms least"));
    }

    private static List<SkillCard> hand(Situation situation) {
        val cards = situation.me().skillCards().cards();
        return cards == null ? List.of() : cards;
    }
}
