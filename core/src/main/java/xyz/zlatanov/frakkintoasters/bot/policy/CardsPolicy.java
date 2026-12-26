package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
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
import xyz.zlatanov.frakkintoasters.event.player.PickDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
    // the starting draw takes every Politics card it can, whatever else it draws
    private static final double STARTING_POLITICS = 10;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            val action = decide.action();
            if (action == DrawSkillCardsEvent.class || action == PickDrawEvent.class) {
                return draw(situation, decide.answers());
            }
            if (action == DiscardSkillCardsEvent.class || action == PickDiscardEvent.class) {
                return discard(situation, decide.answers());
            }
            if (action == DiscardQuorumCardsEvent.class) {
                return discardQuorum(situation, decide.answers());
            }
            if (action == Discard1MutinyCardEvent.class || action == DiscardDownTo1MutinyCardEvent.class) {
                return discardMutiny(situation, decide.answers());
            }
            return List.of();
        }
        if (situation.choose() != null) {
            val draw = chooseDraw(situation);
            if (!draw.isEmpty()) {
                return draw;
            }
            val mutiny = chooseMutinyDiscard(situation);
            return mutiny.isEmpty() ? chooseDiscard(situation) : mutiny;
        }
        return List.of();
    }

    // A draw offered or passed ("Support the People", "Temple of the Five"): either side takes the cards.
    private static List<Proposal> chooseDraw(Situation situation) {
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
                    return List.of();
                }
            }
        }
        return draw == null ? List.of() : Score.only(new BotMove.Choose(draw, null), "draws", 1);
    }

    // The Mutiny Card the "Press Room" lets go: held, it brings the "Brig" nearer, so it goes unless it is worth more.
    private static List<Proposal> chooseMutinyDiscard(Situation situation) {
        val options = situation.choose().options();
        Integer discard = null;
        Integer pass = null;
        for (int at = 0; at < options.size(); at++) {
            val alive = !situation.dead(at);
            switch (options.get(at)) {
                case Followup.Single(PlayerDecisionEvent<?> decision)
                        when decision.action() == Discard1MutinyCardEvent.class && alive -> discard = at;
                case Followup.Single(NoOpEvent ignored) -> pass = at;
                default -> {
                    return List.of();
                }
            }
        }
        val held = situation.me().mutinyCards().cards();
        if (discard == null || pass == null || held == null || held.isEmpty()) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val plays = new ActionValues(situation, outcomes).plays();
        val least = held.stream().mapToDouble(card -> outcomes.forSide(plays.mutiny(card, null))).min().orElse(0);
        return Score.of(situation, List.of(new Weighed(new BotMove.Choose(discard, null),
                        outcomes.mutinyCardPlayed() - Math.max(0, least), "lets a Mutiny Card go"),
                Weighed.pass(new BotMove.Choose(pass, null))));
    }

    private static List<Proposal> draw(Situation situation, LegalAnswers answers) {
        val starting = starting(situation);
        val weighed = new ArrayList<Weighed>();
        for (val event : answers.events()) {
            val selection = switch (event) {
                case DrawSkillCardsEvent draw -> draw.selection();
                case PickDrawEvent pick when !pick.selection().isEmpty() -> pick.selection(); // he may draw, so he does
                default -> null;
            };
            if (selection == null) {
                continue;
            }
            double worth = starting ? STARTING_POLITICS * selection.getOrDefault(SkillCardColor.POLITICS, 0) : 0;
            for (val entry : selection.entrySet()) {
                for (int drawn = 0; drawn < entry.getValue(); drawn++) {
                    worth += drawWorth(situation, entry.getKey(), drawn);
                }
            }
            weighed.add(new Weighed(new BotMove.Submit(event), worth, "draws " + selection));
        }
        return Score.of(situation, weighed);
    }

    // the cards everyone but the first player draws before the first turn, into an empty hand
    private static boolean starting(Situation situation) {
        return situation.projection().turn().number() <= 1 && situation.me().skillCards().count() == 0
                && situation.projection().turn().currentPlayer() != situation.seat()
                && !situation.me().revealedCylon();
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

    private static List<Proposal> discard(Situation situation, LegalAnswers answers) {
        val worth = discardWorth(situation);
        val weighed = new ArrayList<Weighed>();
        for (val shape : answers.shapes()) {
            if (!(shape.pick() instanceof Pick.SkillCardPick pick)) {
                continue;
            }
            val positions = pick.minStrength() > 0 ? Answers.cheapest(pick, pick.min()) : cheapest(pick, worth);
            val filled = positions == null ? null : shape.fill(positions);
            val discarded = discarded(filled);
            if (discarded != null && answers.covers(filled)) {
                weighed.add(discards(filled, discarded, worth));
            }
        }
        for (val event : answers.events()) {
            val discarded = discarded(event);
            if (discarded != null) {
                weighed.add(discards(event, discarded, worth));
            }
        }
        return Score.of(situation, weighed);
    }

    private static Weighed discards(Event event, List<SkillCard> cards, ToDoubleFunction<SkillCard> worth) {
        val cost = total(cards, worth);
        return new Weighed(new BotMove.Submit(event), -cost, String.format(Locale.ROOT, "discards %s, %.2f", cards, cost));
    }

    private static List<SkillCard> discarded(Event event) {
        return switch (event) {
            case DiscardSkillCardsEvent discard -> discard.cards();
            case PickDiscardEvent pick -> pick.cards();
            case null, default -> null;
        };
    }

    // Among options that are each a discard, the one the hand misses least.
    private static List<Proposal> chooseDiscard(Situation situation) {
        val options = situation.choose().options();
        if (options.isEmpty() || !options.stream().allMatch(option ->
                option instanceof Followup.Single(DiscardSkillCardsEvent ignored))) {
            return List.of();
        }
        val worth = discardWorth(situation);
        val weighed = new ArrayList<Weighed>();
        for (val option : Answers.stableOrder(options)) {
            val discard = (DiscardSkillCardsEvent) ((Followup.Single) options.get(option)).event();
            weighed.add(new Weighed(new BotMove.Choose(option, null), -total(discard.cards(), worth), "discards the least"));
        }
        return Score.of(situation, weighed);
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

    // The Quorum Cards that do the side the least good on the board as it stands.
    private static List<Proposal> discardQuorum(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val plays = new ActionValues(situation, outcomes).plays();
        final ToDoubleFunction<QuorumCard> worth = card -> Math.max(0, outcomes.forSide(plays.held(card)));
        val weighed = new ArrayList<Weighed>();
        for (val shape : answers.shapes()) {
            if (!(shape.pick() instanceof Pick.QuorumCardPick pick)) {
                continue;
            }
            val positions = new ArrayList<>(IntStream.range(0, pick.cards().size()).boxed()
                    .sorted(Comparator.comparingDouble((Integer at) -> worth.applyAsDouble(pick.cards().get(at))))
                    .limit(pick.min())
                    .toList());
            positions.sort(Comparator.naturalOrder());
            val filled = shape.fill(positions);
            if (filled instanceof DiscardQuorumCardsEvent event && answers.covers(filled)) {
                weighed.add(discards(event, worth));
            }
        }
        for (val event : answers.events()) {
            if (event instanceof DiscardQuorumCardsEvent discard) {
                weighed.add(discards(discard, worth));
            }
        }
        return Score.of(situation, weighed);
    }

    private static Weighed discards(DiscardQuorumCardsEvent event, ToDoubleFunction<QuorumCard> worth) {
        return new Weighed(new BotMove.Submit(event), -event.cards().stream().mapToDouble(worth).sum(),
                "discards the weakest Quorum Cards");
    }

    // A human keeps the Mutiny Card that harms the humans least on the board as it stands, a Cylon the one that harms
    // them most.
    private static List<Proposal> discardMutiny(Situation situation, LegalAnswers answers) {
        val cylon = situation.playing().cylon();
        val outcomes = new Outcomes(situation);
        val plays = new ActionValues(situation, outcomes).plays();
        val weighed = new ArrayList<Weighed>();
        for (val event : answers.events()) {
            final double kept;
            switch (event) {
                case Discard1MutinyCardEvent discard -> kept = -outcomes.forSide(plays.mutiny(discard.cardToDiscard(), null));
                case DiscardDownTo1MutinyCardEvent keep -> kept = outcomes.forSide(plays.mutiny(keep.cardToKeep(), null));
                default -> {
                    continue;
                }
            }
            weighed.add(new Weighed(new BotMove.Submit(event), kept,
                    cylon ? "keeps the Mutiny Card that harms most" : "keeps the Mutiny Card that harms least"));
        }
        return Score.of(situation, weighed);
    }

    private static List<SkillCard> hand(Situation situation) {
        val cards = situation.me().skillCards().cards();
        return cards == null ? List.of() : cards;
    }
}
