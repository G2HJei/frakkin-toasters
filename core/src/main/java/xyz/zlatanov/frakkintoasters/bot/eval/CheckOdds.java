package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckEffect;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.WaitingFor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.IntToDoubleFunction;

/**
 * The chance of each result of a skill check (agents/bots.md, "Evaluation"). Its total is a sum of contributions, each a
 * normal distribution: the bot's own cards (exact), the cards others put in (their count known, each card's strength
 * from the decks, for the check from a human and against it from a Cylon, mixed by the player's suspicion), the cards
 * the players still to play are expected to put in, and the Destiny cards. Once the cards are divided, the strength
 * is known.
 */
public final class CheckOdds {

    // a check draws two Destiny cards
    public static final int DESTINY_CARDS = 2;
    // the Destiny deck: two cards of each of these
    private static final List<SkillCardColor> DESTINY_COLORS = List.of(SkillCardColor.values());
    // The Destiny cards' total as the bots count it: even in a check of three colors, 6 against one of fewer and 6 for
    // one of more, which leaves the matching cards a margin either way
    private static final int    EVEN_COLORS     = 3;
    private static final double DESTINY_AGAINST = -6;
    private static final double DESTINY_FOR     = 6;
    // who accuses a player at the "Admiral's Quarters" holds the cards for it: this many times his share go in
    private static final double ACCUSER         = 2;

    public record Odds(double pass, double partialPass, double fail) {

        /**
         * The result's average effect.
         */
        public Effect effect(Effect pass, Effect partial, Effect fail) {
            return pass.times(this.pass).plus(partial.times(partialPass)).plus(fail.times(this.fail));
        }
    }

    /**
     * Cards from one source: put in already or expected.
     *
     * @param cards     how many, an expected number for a player still to play
     * @param suspicion the chance that they come from a Cylon, who plays them against the check
     * @param expected  whether their number is an estimate, which spreads the total further
     */
    public record Cards(double cards, double suspicion, boolean expected) {

        public Cards(double cards, double suspicion) {
            this(cards, suspicion, false);
        }
    }

    /**
     * What the estimate is made of.
     *
     * @param zeroColor the color that counts 0 in this check, {@code null} for none
     * @param seen      the cards in the check the bot has seen: its own, and the others' put in face up
     * @param others    the other cards, but the Destiny cards
     * @param known     the strength, once the cards are divided
     * @param onesCount whether a card of strength 1 counts for the check whatever its color ("Inspirational Leader")
     */
    public record Check(int difficulty, Integer partialPass, List<SkillCardColor> colors, SkillCardColor zeroColor,
                        List<SkillCard> seen, List<Cards> others, Integer known, boolean onesCount) {

        public Check(int difficulty, Integer partialPass, List<SkillCardColor> colors, SkillCardColor zeroColor,
                     List<SkillCard> seen, List<Cards> others, Integer known) {
            this(difficulty, partialPass, colors, zeroColor, seen, others, known, false);
        }

        Check with(List<SkillCardColor> colors, List<Cards> others) {
            return new Check(difficulty, partialPass, colors, zeroColor, seen, others, known, onesCount);
        }
    }

    private final Check  check;
    private final int    destiny;
    private final double mean;
    private final double variance;
    private final double committed;

    private CheckOdds(Check check) {
        this(check, DESTINY_CARDS);
    }

    private CheckOdds(Check check, int destiny) {
        this.check = check;
        this.destiny = destiny;
        double mean = check.seen().stream().mapToDouble(this::strength).sum();
        double variance = 0;
        double committed = mean;
        val matching = meanOf(check.colors());
        val against = meanOf(DESTINY_COLORS.stream().filter(color -> !check.colors().contains(color)).toList());
        val spread = DeckStats.variance(SkillCardColor.POLITICS);
        for (val cards : check.others()) {
            val s = cards.suspicion();
            val cardMean = (1 - s) * matching - s * against;
            val cardVariance = spread + (matching + against) * (matching + against) * s * (1 - s);
            mean += cards.cards() * cardMean;
            if (!cards.expected()) {
                committed += cards.cards() * cardMean;
            }
            // a sum of an uncertain number of cards spreads by its mean too
            variance += cards.cards() * (cardVariance + (cards.expected() ? cardMean * cardMean : 0));
        }
        double destinyMean = 0;
        double destinySquare = 0;
        for (val color : DESTINY_COLORS) {
            val strength = (check.colors().contains(color) ? 1 : -1) * DeckStats.mean(color);
            destinyMean += strength / DESTINY_COLORS.size();
            destinySquare += (strength * strength + DeckStats.variance(color)) / DESTINY_COLORS.size();
        }
        val destinyStrength = destiny * destiny(check.colors()) / DESTINY_CARDS;
        this.mean = mean + destinyStrength;
        this.variance = variance + destiny * (destinySquare - destinyMean * destinyMean);
        this.committed = committed + destinyStrength;
    }

    public static CheckOdds of(Check check) {
        return new CheckOdds(check);
    }

    /**
     * What the two Destiny cards add to a check of these colors: nothing to one of three, 6 less to one of fewer and 6
     * more to one of more. Their spread stays the decks'.
     */
    static double destiny(List<SkillCardColor> colors) {
        val counted = (int) colors.stream().filter(color -> color != SkillCardColor.TREACHERY).count();
        return counted < EVEN_COLORS ? DESTINY_AGAINST : counted == EVEN_COLORS ? 0 : DESTINY_FOR;
    }

    /**
     * What a Destiny card adds to a check of these colors on average, as the deck holds them ("Trust Instincts").
     */
    public static double destinyCardMean(List<SkillCardColor> colors) {
        return DESTINY_COLORS.stream()
                .mapToDouble(color -> (colors.contains(color) ? 1 : -1) * DeckStats.mean(color))
                .average()
                .orElse(0);
    }

    /**
     * The colors that count for the active check: its own, and those a card played before it or an ability makes
     * count ("Scientific Research", "At Any Cost", the Politics of "Chief of Staff").
     */
    public static List<SkillCardColor> counted(GameProjection.SkillCheckProjection active) {
        val colors = new ArrayList<>(active.colors());
        val effects = active.effects() == null ? List.<SkillCheckEffect>of() : active.effects();
        val more = new ArrayList<SkillCardColor>();
        if (effects.contains(SkillCheckEffect.ENGINEERING_COUNTS_POSITIVE)) {
            more.add(SkillCardColor.ENGINEERING);
        }
        if (effects.contains(SkillCheckEffect.TREACHERY_COUNTS_POSITIVE)) {
            more.add(SkillCardColor.TREACHERY);
        }
        if (active.politicsCountPositive()) {
            more.add(SkillCardColor.POLITICS);
        }
        for (val color : more) {
            if (!colors.contains(color)) {
                colors.add(color);
            }
        }
        return colors;
    }

    /**
     * What the card adds to the active check: once the cards are divided by the pile it lies on (twice an Engineering
     * card's strength after "Establish Network", 1 for a card of 0 after "All Hands on Deck"), otherwise by the colors
     * that count; nothing for the color "Blind Devotion" named.
     */
    public static double strengthIn(GameProjection.SkillCheckProjection active, SkillCard card) {
        val color = card.type().color();
        if (color == active.zeroStrengthColor()) {
            return 0;
        }
        val effects = active.effects() == null ? List.<SkillCheckEffect>of() : active.effects();
        int value = card.value();
        if (value == 0 && effects.contains(SkillCheckEffect.ZERO_STRENGTH_ADDS_ONE)) {
            value = 1;
        } else if (color == SkillCardColor.ENGINEERING && effects.contains(SkillCheckEffect.ENGINEERING_DOUBLED)) {
            value *= 2;
        }
        if (active.matchingPile().contains(card)) {
            return value;
        }
        if (active.nonMatchingPile().contains(card)) {
            return -value;
        }
        val onesCount = effects.contains(SkillCheckEffect.ONE_STRENGTH_COUNTS_POSITIVE) && card.value() == 1;
        return counted(active).contains(color) || onesCount ? value : -value;
    }

    /**
     * The active skill check as the seat sees it, empty without one.
     *
     * @param suspicion the chance that each player is a Cylon who plays against the check
     */
    public static Optional<CheckOdds> of(GameProjection game, BotMemory memory, int seat, BotTuning tuning,
                                         IntToDoubleFunction suspicion) {
        val active = game.skillCheck();
        if (active == null) {
            return Optional.empty();
        }
        val remembered = memory.check() != null && memory.check().type() == active.type() ? memory.check() : null;
        // "Investigative Committee": the cards put in face up count as they are, the seat's own among its own
        val seen = new ArrayList<SkillCard>(remembered == null ? List.of() : remembered.ownCards());
        val shownBy = new HashMap<Integer, Integer>();
        int shown = 0;
        for (val cards : active.shownCards()) {
            shownBy.put(cards.player(), cards.cards().size());
            shown += cards.cards().size();
            if (cards.player() != seat) {
                seen.addAll(cards.cards());
            }
        }
        val others = new ArrayList<Cards>();
        val players = new TreeSet<>(shownBy.keySet());
        if (remembered != null) {
            players.addAll(remembered.cardsIn().keySet());
        }
        int attributed = 0;
        for (val player : players) {
            val in = remembered == null ? 0 : remembered.cardsIn(player);
            val faceUp = shownBy.getOrDefault(player, 0);
            if (player != seat && in > faceUp) {
                others.add(new Cards(in - faceUp, suspicion.applyAsDouble(player)));
            }
            attributed += Math.max(in, faceUp);
        }
        val destiny = remembered != null ? remembered.destinyCards() : Math.min(DESTINY_CARDS, active.cards().count());
        // cards the log didn't say the source of: from anyone but the seat
        val unknown = active.cards().count() + shown - attributed - destiny;
        if (unknown > 0) {
            others.add(new Cards(unknown, averageSuspicion(game, seat, suspicion)));
        }
        for (val player : stillToPlay(game, seat)) {
            val accuser = active.type() == SkillCheckType.ADMIRALS_QUARTERS
                    && player.number() == game.turn().currentPlayer();
            others.add(new Cards((accuser ? ACCUSER : 1) * expectedCards(player, tuning),
                    suspicion.applyAsDouble(player.number()), true));
        }
        // before the shuffle the projection's strength is only what the face up cards add up to
        val divided = active.totalStrength() != null || !active.matchingPile().isEmpty()
                || !active.nonMatchingPile().isEmpty();
        val known = divided ? active.strength() : null;
        val onesCount = active.effects() != null && active.effects().contains(SkillCheckEffect.ONE_STRENGTH_COUNTS_POSITIVE);
        return Optional.of(new CheckOdds(new Check(active.difficulty(), active.partialPass(), counted(active),
                active.zeroStrengthColor(), seen, others, known, onesCount)));
    }

    /**
     * A check not started yet, as the seat expects it: everyone but a revealed Cylon puts in his share, the seat too.
     *
     * @param suspicion the chance that each player, the seat included, plays against the check
     */
    public static CheckOdds prospective(SkillCheckType type, GameProjection game, BotTuning tuning,
                                        IntToDoubleFunction suspicion) {
        val everyone = game.players().stream()
                .map(player -> new Cards(expectedCards(player, tuning), suspicion.applyAsDouble(player.number()), true))
                .toList();
        return new CheckOdds(new Check(type.difficulty(), type.partialPass(), type.skillCheckColors(), null, List.of(),
                everyone, null));
    }

    /**
     * The cards the others put in or are expected to, without the Destiny cards.
     */
    public double otherCards() {
        return check.others().stream().mapToDouble(Cards::cards).sum();
    }

    /**
     * The same estimate with the humans still to play following the seat's lead: each puts in that many times the
     * cards expected of him, as far as he is human (a Cylon's sabotage doesn't follow).
     */
    public CheckOdds following(double lead) {
        val others = check.others().stream()
                .map(cards -> cards.expected()
                        ? new Cards(cards.cards() * (1 + (lead - 1) * (1 - cards.suspicion())), cards.suspicion(), true)
                        : cards)
                .toList();
        return new CheckOdds(check.with(check.colors(), others), destiny);
    }

    /**
     * The same estimate with the cards going in face up ("Investigative Committee"): a Cylon still to play puts in
     * nothing rather than show his sabotage.
     */
    public CheckOdds inSight() {
        val others = check.others().stream()
                .map(cards -> cards.expected() ? new Cards(cards.cards() * (1 - cards.suspicion()), 0, true) : cards)
                .toList();
        return new CheckOdds(check.with(check.colors(), others), destiny);
    }

    /**
     * The same estimate with the color counting for the check too ("Scientific Research", "At Any Cost").
     */
    public CheckOdds counting(SkillCardColor color) {
        val colors = new ArrayList<>(check.colors());
        if (!colors.contains(color)) {
            colors.add(color);
        }
        return new CheckOdds(check.with(colors, check.others()), destiny);
    }

    /**
     * The same estimate without the Destiny cards ("Guts and Initiative").
     */
    public CheckOdds withoutDestiny() {
        return new CheckOdds(check, 0);
    }

    public double mean() {
        return mean;
    }

    /**
     * The colors that count in this estimate.
     */
    public List<SkillCardColor> colors() {
        return check.colors();
    }

    public double sd() {
        return Math.sqrt(variance);
    }

    /**
     * The strength the check holds already as the bot counts it: the cards it has seen, the others' cards put in at
     * their expected strength and the Destiny cards; none of the players still to play.
     */
    public double committed() {
        return check.known() != null ? check.known() : committed;
    }

    /**
     * The chance that the total reaches the threshold if the bot puts these cards in too ("A Second Chance"'s miracle
     * token).
     */
    public double chance(int threshold, List<SkillCard> added) {
        if (check.known() != null) {
            return check.known() >= threshold ? 1 : 0;
        }
        val total = mean + added.stream().mapToDouble(this::strength).sum();
        val sd = sd();
        if (sd < 1e-9) {
            return Math.round(total) >= threshold ? 1 : 0;
        }
        return atLeast(threshold, total, sd);
    }

    public Odds odds() {
        return odds(List.of());
    }

    /**
     * The odds if the bot puts these cards in too.
     */
    public Odds odds(List<SkillCard> added) {
        return odds(added, 0);
    }

    /**
     * The odds if the bot puts these cards in and the check gains this strength besides (a lower difficulty).
     */
    public Odds odds(List<SkillCard> added, double extra) {
        if (check.known() != null) {
            return exactly((int) Math.round(check.known() + extra));
        }
        val total = mean + extra + added.stream().mapToDouble(this::strength).sum();
        val sd = sd();
        if (sd < 1e-9) {
            return exactly((int) Math.round(total));
        }
        val pass = atLeast(check.difficulty(), total, sd);
        val partial = check.partialPass() == null ? 0 : atLeast(check.partialPass(), total, sd) - pass;
        return new Odds(pass, partial, Math.max(0, 1 - pass - partial));
    }

    /**
     * What a card adds to this check: its strength for a color the check counts, against it otherwise.
     */
    public double strength(SkillCard card) {
        val color = card.type().color();
        if (color == check.zeroColor()) {
            return 0;
        }
        return check.colors().contains(color) || check.onesCount() && card.value() == 1 ? card.value() : -card.value();
    }

    private Odds exactly(int strength) {
        val result = strength >= check.difficulty() ? SkillCheckResult.PASS
                : check.partialPass() != null && strength >= check.partialPass() ? SkillCheckResult.PARTIAL_PASS
                : SkillCheckResult.FAIL;
        return new Odds(result == SkillCheckResult.PASS ? 1 : 0, result == SkillCheckResult.PARTIAL_PASS ? 1 : 0,
                result == SkillCheckResult.FAIL ? 1 : 0);
    }

    // P(total >= threshold) for a whole-numbered total
    private static double atLeast(int threshold, double mean, double sd) {
        return 1 - phi((threshold - 0.5 - mean) / sd);
    }

    // the standard normal distribution (Abramowitz and Stegun 7.1.26)
    static double phi(double x) {
        val t = 1 / (1 + 0.3275911 * Math.abs(x) / Math.sqrt(2));
        val erf = 1 - t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))))
                * Math.exp(-x * x / 2);
        return x >= 0 ? (1 + erf) / 2 : (1 - erf) / 2;
    }

    private static double meanOf(List<SkillCardColor> colors, SkillCardColor... more) {
        val all = new ArrayList<>(colors);
        all.addAll(List.of(more));
        return all.stream().mapToDouble(DeckStats::mean).average().orElse(0);
    }

    // The players after the one asked to play, the current player last; everyone but the seat before the first.
    private static List<PlayerProjection> stillToPlay(GameProjection game, int seat) {
        val asked = switch (game.input()) {
            case Decide decide when decide.action() == PlayCardsIntoSkillCheckEvent.class -> decide.player();
            case WaitingFor waiting when waiting.action() == PlayCardsIntoSkillCheckEvent.class -> waiting.players().getFirst();
            case null, default -> null;
        };
        if (asked == null && game.skillCheck().cards().count() > 0) {
            return List.of();
        }
        val order = new ArrayList<PlayerProjection>();
        val players = game.players();
        val current = game.turn().currentPlayer();
        for (int i = 1; i <= players.size(); i++) {
            val number = (current - 1 + i) % players.size() + 1;
            players.stream().filter(player -> player.number() == number).findFirst().ifPresent(order::add);
        }
        val from = asked == null ? 0 : order.stream().map(PlayerProjection::number).toList().indexOf(asked)
                + (asked == seat ? 1 : 0);
        return order.subList(Math.max(from, 0), order.size()).stream()
                .filter(player -> player.number() != seat)
                .toList();
    }

    // A revealed Cylon plays no cards into a check, a character in the "Brig" one at most.
    static double expectedCards(PlayerProjection player, BotTuning tuning) {
        if (player.revealedCylon()) {
            return 0;
        }
        val expected = tuning.helpRate() * player.skillCards().count();
        return player.location() == Location.BRIG ? Math.min(1, expected) : expected;
    }

    private static double averageSuspicion(GameProjection game, int seat, IntToDoubleFunction suspicion) {
        return game.players().stream()
                .filter(player -> player.number() != seat)
                .mapToDouble(player -> suspicion.applyAsDouble(player.number()))
                .average()
                .orElse(0);
    }
}
