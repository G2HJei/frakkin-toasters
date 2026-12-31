package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckEffect;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.WaitingFor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.IntPredicate;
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
     * @param promised  the strength of each on average as their player said it, {@code null} where he didn't
     */
    public record Cards(double cards, double suspicion, boolean expected, Double promised) {

        public Cards(double cards, double suspicion) {
            this(cards, suspicion, false);
        }

        public Cards(double cards, double suspicion, boolean expected) {
            this(cards, suspicion, expected, null);
        }

        // their number is a guess, not a promise
        private boolean guessed() {
            return expected && promised == null;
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
    private final In     in;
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
        double uncertain = 0;
        val matching = meanOf(check.colors());
        val against = meanOf(DESTINY_COLORS.stream().filter(color -> !check.colors().contains(color)).toList());
        val spread = DeckStats.variance(SkillCardColor.POLITICS);
        for (val cards : check.others()) {
            val s = cards.suspicion();
            val matches = cards.promised() == null ? matching : cards.promised();
            val cardMean = (1 - s) * matches - s * against;
            val cardVariance = (cards.promised() == null ? spread : DeckStats.PROMISED_VARIANCE)
                    + (matches + against) * (matches + against) * s * (1 - s);
            mean += cards.cards() * cardMean;
            if (!cards.expected()) {
                committed += cards.cards() * cardMean;
                uncertain += cards.cards() * cardVariance;
            }
            // a sum of an uncertain number of cards spreads by its mean too
            variance += cards.cards() * (cardVariance + (cards.guessed() ? cardMean * cardMean : 0));
        }
        double destinyMean = 0;
        double destinySquare = 0;
        for (val color : DESTINY_COLORS) {
            val strength = (check.colors().contains(color) ? 1 : -1) * DeckStats.mean(color);
            destinyMean += strength / DESTINY_COLORS.size();
            destinySquare += (strength * strength + DeckStats.variance(color)) / DESTINY_COLORS.size();
        }
        val destinyStrength = destiny * destinyCardMean(check.colors());
        this.mean = mean + destinyStrength;
        this.variance = variance + destiny * (destinySquare - destinyMean * destinyMean);
        this.in = new In(committed, Math.sqrt(uncertain));
        this.committed = committed + destinyStrength;
    }

    public static CheckOdds of(Check check) {
        return new CheckOdds(check);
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
        return of(game, memory, seat, tuning, suspicion,
                player -> player == seat || suspicion.applyAsDouble(player) < tuning.talk().trusted());
    }

    /**
     * @param believed whose word about the check counts, for the seat or, to a Cylon, for the table
     */
    public static Optional<CheckOdds> of(GameProjection game, BotMemory memory, int seat, BotTuning tuning,
                                         IntToDoubleFunction suspicion, IntPredicate believed) {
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
        val talk = tuning.talk();
        val talked = remembered != null && !remembered.lines().isEmpty();
        val deal = talked ? Deal.of(game, memory, talk, believed).filter(Deal::stands) : Optional.<Deal>empty();
        // what who passes it alone puts in at least
        val alone = deal.isEmpty() ? 0
                : Destiny.needed(active.difficulty(), counted(active), destinyCards(memory), talk.sure());
        val stranger = deal.isEmpty() ? null : Deal.stranger(remembered, talk).orElse(null);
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
                val s = stranger != null && stranger == player
                        ? Math.max(talk.stranger(), suspicion.applyAsDouble(player)) : suspicion.applyAsDouble(player);
                val pledge = pledge(game, memory, remembered, player, believed);
                val promised = pledge == null ? 0 : Math.min(in - faceUp, pledge.cards());
                if (deal.isPresent() && deal.get().soloist() == player && remembered.playing(player) == null) {
                    others.add(new Cards(in - faceUp, s, false, (double) alone / in));
                } else {
                    if (promised > 0) {
                        val strength = remembered.playing(player) == null ? DeckStats.strength(pledge)
                                : DeckStats.played(pledge);
                        others.add(new Cards(promised, s, false, strength / pledge.cards()));
                    }
                    if (in - faceUp > promised) {
                        others.add(new Cards(in - faceUp - promised, s));
                    }
                }
            }
            attributed += Math.max(in, faceUp);
        }
        val destiny = remembered != null ? remembered.destinyCards() : Math.min(DESTINY_CARDS, active.cards().count());
        // cards the log didn't say the source of: from anyone but the seat
        val unknown = active.cards().count() + shown - attributed - destiny;
        if (unknown > 0) {
            others.add(new Cards(unknown, averageSuspicion(game, seat, suspicion)));
        }
        // somebody says that he passes it alone, and only the others may believe him
        val doubted = talked && deal.isEmpty()
                && Deal.of(game, memory, talk, player -> true).filter(Deal::stands).isPresent();
        val saved = talked && remembered.saved(believed);
        for (val player : stillToPlay(game, seat)) {
            val accuser = active.type() == SkillCheckType.ADMIRALS_QUARTERS
                    && player.number() == game.turn().currentPlayer();
            val expected = (accuser ? ACCUSER : 1) * expectedCards(game, active.type(), player, tuning);
            val s = suspicion.applyAsDouble(player.number());
            val pledge = pledge(game, memory, remembered, player.number(), believed);
            if (deal.isEmpty() && pledge != null) {
                others.add(new Cards(pledge.cards(), s, true, DeckStats.strength(pledge) / pledge.cards()));
            } else if (deal.isEmpty()) {
                val quiet = talked && playsAfter(game, player.number(), seat)
                        && memory.checks().stream()
                        .anyMatch(check -> check != remembered && check.promised(player.number()));
                val refused = talked && believed.test(player.number()) && remembered.refused(player.number());
                others.add(expected(expected, s, refused ? 0
                        : saved ? talk.saved() : doubted ? talk.doubted() : quiet ? talk.quiet() : 1));
            } else if (deal.get().soloist() == player.number()) {
                others.add(new Cards(alone / meanOf(counted(active)), s, true));
            } else {
                others.add(expected(expected, s, 0));
            }
        }
        // before the shuffle the projection's strength is only what the face up cards add up to
        val divided = active.totalStrength() != null || !active.matchingPile().isEmpty()
                || !active.nonMatchingPile().isEmpty();
        val known = divided ? active.strength() : null;
        val onesCount = active.effects() != null && active.effects().contains(SkillCheckEffect.ONE_STRENGTH_COUNTS_POSITIVE);
        return Optional.of(new CheckOdds(new Check(active.difficulty(), active.partialPass(), counted(active),
                active.zeroStrengthColor(), seen, others, known, onesCount), destinyCards(memory)));
    }

    /**
     * The strength those of the players still to play who may be human are expected to add, by what they said or by their
     * hands: what the check loses where they keep it.
     */
    public static double help(GameProjection game, BotMemory memory, int seat, BotTuning tuning,
                              IntToDoubleFunction suspicion, IntPredicate believed, IntPredicate who) {
        val matching = meanOf(counted(game.skillCheck()));
        double help = 0;
        for (val player : stillToPlay(game, seat)) {
            if (who.test(player.number())) {
                val pledge = pledge(game, memory, memory.check(), player.number(), believed);
                help += (1 - suspicion.applyAsDouble(player.number()))
                        * (pledge == null ? expectedCards(game, game.skillCheck().type(), player, tuning) * matching
                        : DeckStats.strength(pledge));
            }
        }
        return help;
    }

    // The cards expected of a player as far as he is human, down to a share of them; a Cylon's sabotage doesn't follow.
    private static Cards expected(double cards, double suspicion, double share) {
        if (share == 1) {
            return new Cards(cards, suspicion, true);
        }
        val kept = suspicion + (1 - suspicion) * share;
        return new Cards(cards * kept, kept == 0 ? 0 : suspicion / kept, true);
    }

    // What the player said that he adds to the check, or did as he put it in, null for nothing, as when he can hold no
    // card that counts for it.
    private static Pledge pledge(GameProjection game, BotMemory memory, CheckMemory check, int player,
                                 IntPredicate believed) {
        val pledge = check == null ? null : check.cards(player, believed);
        if (pledge == null) {
            return null;
        }
        val him = game.players().stream().filter(each -> each.number() == player).findFirst().orElseThrow();
        return counted(game.skillCheck()).stream()
                .anyMatch(color -> Suspicion.canHold(game, memory, him, color, game.turn().number())) ? pledge : null;
    }

    /**
     * Whether the player puts his cards into the active check after the other one: he speaks before him.
     */
    public static boolean playsAfter(GameProjection game, int player, int other) {
        val order = inOrder(game).stream().map(PlayerProjection::number).toList();
        return order.indexOf(player) > order.indexOf(other);
    }

    /**
     * A check not started yet, as the seat expects it: everyone but a revealed Cylon puts in his share, the seat too.
     *
     * @param suspicion the chance that each player, the seat included, plays against the check
     */
    public static CheckOdds prospective(SkillCheckType type, GameProjection game, BotTuning tuning,
                                        IntToDoubleFunction suspicion) {
        val everyone = game.players().stream()
                .map(player -> new Cards(expectedCards(game, type, player, tuning),
                        suspicion.applyAsDouble(player.number()), true))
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
     * The same without those their players said they put in, which count only so far.
     */
    public double otherCards(double promised) {
        return check.others().stream()
                .mapToDouble(cards -> cards.promised() == null ? cards.cards() : promised * cards.cards()).sum();
    }

    /**
     * Whether the card is one its player can name as he puts it in: it helps the check, or its strength is 0 and it goes
     * in for its ability.
     */
    public boolean nameable(SkillCard card) {
        return card.value() == 0 || strength(card) > 0;
    }

    /**
     * The same estimate with the humans still to play following the seat's lead: each puts in that many times the
     * cards expected of him, as far as he is human (a Cylon's sabotage doesn't follow). Who said what he adds keeps to
     * that.
     */
    public CheckOdds following(double lead) {
        val others = check.others().stream()
                .map(cards -> cards.guessed()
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
                .map(cards -> cards.expected()
                        ? new Cards(cards.cards() * (1 - cards.suspicion()), 0, true, cards.promised()) : cards)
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
     * What the players' cards in the check already add to it, the Destiny cards apart.
     *
     * @param sd how far it may be off
     */
    public record In(double strength, double sd) {
    }

    public In in() {
        return in;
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
    static double atLeast(int threshold, double mean, double sd) {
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

    /**
     * Who is asked for his cards into the check, {@code null} when nobody is.
     */
    public static Integer asked(GameProjection game) {
        return switch (game.input()) {
            case Decide decide when decide.action() == PlayCardsIntoSkillCheckEvent.class -> decide.player();
            case WaitingFor waiting when waiting.action() == PlayCardsIntoSkillCheckEvent.class -> waiting.players().getFirst();
            case null, default -> null;
        };
    }

    // The players after the one asked to play, the current player last; everyone but the seat before the first.
    private static List<PlayerProjection> stillToPlay(GameProjection game, int seat) {
        val asked = asked(game);
        if (asked == null && game.skillCheck().cards().count() > 0) {
            return List.of();
        }
        val order = inOrder(game);
        val from = asked == null ? 0 : order.stream().map(PlayerProjection::number).toList().indexOf(asked)
                + (asked == seat ? 1 : 0);
        return order.subList(Math.max(from, 0), order.size()).stream()
                .filter(player -> player.number() != seat)
                .toList();
    }

    // the players in the order they put their cards in: from the left of the current player, who is the last
    private static List<PlayerProjection> inOrder(GameProjection game) {
        val order = new ArrayList<PlayerProjection>();
        val players = game.players();
        val current = game.turn().currentPlayer();
        for (int i = 1; i <= players.size(); i++) {
            val number = (current - 1 + i) % players.size() + 1;
            players.stream().filter(player -> player.number() == number).findFirst().ifPresent(order::add);
        }
        return order;
    }

    /**
     * Whether the player's turn to put cards into the active check is over.
     */
    public static boolean played(GameProjection game, int player) {
        val asked = asked(game);
        if (asked == null) {
            return game.skillCheck().cards().count() > 0;
        }
        val order = inOrder(game).stream().map(PlayerProjection::number).toList();
        return order.indexOf(player) < order.indexOf(asked);
    }

    /**
     * The active check's Destiny cards: none after "Guts and Initiative".
     */
    public static int destinyCards(BotMemory memory) {
        return memory.check() != null && memory.check().playedBefore(SkillCardType.GUTS_AND_INITIATIVE) ? 0 : DESTINY_CARDS;
    }

    // A revealed Cylon plays no cards into a check.
    static double expectedCards(GameProjection game, SkillCheckType type, PlayerProjection player, BotTuning tuning) {
        return player.revealedCylon() ? 0
                : Math.min(CheckLimit.of(game, type, player).most(), tuning.helpRate() * player.skillCards().count());
    }

    private static double averageSuspicion(GameProjection game, int seat, IntToDoubleFunction suspicion) {
        return game.players().stream()
                .filter(player -> player.number() != seat)
                .mapToDouble(player -> suspicion.applyAsDouble(player.number()))
                .average()
                .orElse(0);
    }
}
