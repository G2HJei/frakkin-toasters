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
import java.util.List;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;
import java.util.stream.Stream;

/**
 * The chance of each result of a skill check (agents/bots.md, "Evaluation"). Its total is a sum of contributions, each a
 * normal distribution: the bot's own cards (exact), the cards others put in (their count known, each card's strength
 * from the decks, for the check from a human and against it from a Cylon, mixed by the player's suspicion), the cards
 * the players still to play are expected to put in, and the Destiny cards. Once the cards are divided, the strength
 * is known.
 */
public final class CheckOdds {

    // a check draws two Destiny cards
    static final int DESTINY_CARDS = 2;
    // the Destiny deck: two cards of each of these
    private static final List<SkillCardColor> DESTINY_COLORS = List.of(SkillCardColor.POLITICS,
            SkillCardColor.LEADERSHIP, SkillCardColor.TACTICS, SkillCardColor.PILOTING, SkillCardColor.ENGINEERING);
    // the Destiny cards' total in a check of three colours is taken as even, this much off with fewer or more
    private static final int    EVEN_COLORS   = 3;
    private static final double DESTINY_SHIFT = 2;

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
     * @param zeroColor the colour that counts 0 in this check, {@code null} for none
     * @param own       the bot's own cards in the check
     * @param others    the other cards, but the Destiny cards
     * @param known     the strength, once the cards are divided
     */
    public record Check(int difficulty, Integer partialPass, List<SkillCardColor> colors, SkillCardColor zeroColor,
                        List<SkillCard> own, List<Cards> others, Integer known) {
    }

    private final Check  check;
    private final int    destiny;
    private final double mean;
    private final double variance;

    private CheckOdds(Check check) {
        this(check, DESTINY_CARDS);
    }

    private CheckOdds(Check check, int destiny) {
        this.check = check;
        this.destiny = destiny;
        double mean = check.own().stream().mapToDouble(this::strength).sum();
        double variance = 0;
        val matching = meanOf(check.colors());
        val against = meanOf(Stream.concat(DESTINY_COLORS.stream(), Stream.of(SkillCardColor.TREACHERY))
                .filter(color -> !check.colors().contains(color)).toList());
        val spread = DeckStats.variance(SkillCardColor.POLITICS);
        for (val cards : check.others()) {
            val s = cards.suspicion();
            val cardMean = (1 - s) * matching - s * against;
            val cardVariance = spread + (matching + against) * (matching + against) * s * (1 - s);
            mean += cards.cards() * cardMean;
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
        this.mean = mean + destiny * destiny(check.colors()) / DESTINY_CARDS;
        this.variance = variance + destiny * (destinySquare - destinyMean * destinyMean);
    }

    public static CheckOdds of(Check check) {
        return new CheckOdds(check);
    }

    /**
     * What the two Destiny cards add to a check of these colours: nothing to one of three, 2 less to one of fewer and 2
     * more to one of more. Their spread stays the decks'.
     */
    static double destiny(List<SkillCardColor> colors) {
        val counted = (int) DESTINY_COLORS.stream().filter(colors::contains).count();
        return DESTINY_SHIFT * Integer.signum(counted - EVEN_COLORS);
    }

    /**
     * The colours that count for the active check: its own, and those a card played before it or an ability makes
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
        val others = new ArrayList<Cards>();
        int attributed = 0;
        int destiny = 0;
        if (remembered != null) {
            for (val entry : remembered.cardsIn().entrySet()) {
                if (entry.getKey() != seat) {
                    others.add(new Cards(entry.getValue(), suspicion.applyAsDouble(entry.getKey())));
                }
                attributed += entry.getValue();
            }
            destiny = remembered.destinyCards();
        } else {
            destiny = Math.min(DESTINY_CARDS, active.cards().count());
        }
        // cards the log didn't say the source of: from anyone but the seat
        val unknown = active.cards().count() - attributed - destiny;
        if (unknown > 0) {
            others.add(new Cards(unknown, averageSuspicion(game, seat, suspicion)));
        }
        for (val player : stillToPlay(game, seat)) {
            others.add(new Cards(expectedCards(player, tuning), suspicion.applyAsDouble(player.number()), true));
        }
        val known = active.totalStrength() != null ? active.totalStrength() : active.strength();
        val own = remembered == null ? List.<SkillCard>of() : remembered.ownCards();
        return Optional.of(new CheckOdds(new Check(active.difficulty(), active.partialPass(), counted(active),
                active.zeroStrengthColor(), own, others, known)));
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
        return new CheckOdds(new Check(check.difficulty(), check.partialPass(), check.colors(), check.zeroColor(),
                check.own(), others, check.known()), destiny);
    }

    /**
     * The same estimate with the cards going in face up ("Investigative Committee"): a Cylon still to play puts in
     * nothing rather than show his sabotage.
     */
    public CheckOdds inSight() {
        val others = check.others().stream()
                .map(cards -> cards.expected() ? new Cards(cards.cards() * (1 - cards.suspicion()), 0, true) : cards)
                .toList();
        return new CheckOdds(new Check(check.difficulty(), check.partialPass(), check.colors(), check.zeroColor(),
                check.own(), others, check.known()), destiny);
    }

    /**
     * The same estimate with the colour counting for the check too ("Scientific Research", "At Any Cost").
     */
    public CheckOdds counting(SkillCardColor color) {
        val colors = new ArrayList<>(check.colors());
        if (!colors.contains(color)) {
            colors.add(color);
        }
        return new CheckOdds(new Check(check.difficulty(), check.partialPass(), colors, check.zeroColor(), check.own(),
                check.others(), check.known()), destiny);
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

    public double sd() {
        return Math.sqrt(variance);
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
     * What a card adds to this check: its strength for a colour the check counts, against it otherwise.
     */
    public double strength(SkillCard card) {
        val color = card.type().color();
        if (color == check.zeroColor()) {
            return 0;
        }
        return check.colors().contains(color) ? card.value() : -card.value();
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
            case WaitingFor waiting when waiting.action() == PlayCardsIntoSkillCheckEvent.class -> waiting.player();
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
