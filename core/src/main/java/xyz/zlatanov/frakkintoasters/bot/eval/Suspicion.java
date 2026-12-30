package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.ClaimMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.DeedType;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.SectionChoice;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.TalkTuning;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyDeckComposition;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntToDoubleFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The chance that each other player is a hidden Cylon, as the seat reads the game (agents/bots.md, "Evaluation"): the
 * deals of the Loyalty deck's Cylon cards that are still possible, weighed by what the seat's log showed of each player
 * in log-odds. The Cylon cards are only so many, so what clears one player speaks against the others. The same model on
 * the seat itself, from what everyone sees, is its exposure: how suspect the others may find it.
 */
public final class Suspicion {

    /**
     * Each piece of evidence in log-odds.
     *
     * @param sabotage     per card against a check beyond those the Destiny cards explain, shared among the players who
     *                     put cards in and can draw its color
     * @param clear        per card put into a check with no more against it than the Destiny cards explain
     * @param shownAgainst per point of a card shown or looked at that went against the check
     * @param shownFor     per point of a card shown or looked at that helped the check
     * @param choice       per resource a chooser's section cost the humans beyond the other one
     * @param accusation   accusing a player the seat knows to be human or sending him to the "Brig" or "Sickbay" by
     *                     choice, less the less it trusts him, and as much less for a Cylon ({@link #accusationEvidence})
     * @param holdBack     helping the checks before the Sleeper Agent phase and holding back after it
     * @param withheld     keeping out of a failed check that counts a color drawn just before
     * @param sleeperDecay how much what a player did before the Sleeper Agent phase still counts after it
     * @param sleeperPress how much what speaks against a player since the Sleeper Agent phase counts: every Cylon is dealt
     *                     by then, and little time is left to find him
     * @param before       per card played before a check, which a Cylon only plays to send a human to the "Brig" or the
     *                     "Airlock"
     * @param committee    playing "Investigative Committee", which would show a Cylon's own cards
     * @param deeds        what a player did for the fleet, each of these against his being a Cylon
     * @param words        what he said about a check and didn't keep
     */
    public record Weights(double sabotage,
                          double clear,
                          double shownAgainst,
                          double shownFor,
                          double choice,
                          double accusation,
                          double holdBack,
                          double withheld,
                          double sleeperDecay,
                          double sleeperPress,
                          double before,
                          double committee,
                          Deeds deeds,
                          Words words) {

        public static final Weights DEFAULT =
                new Weights(0.8, 0.02, 1.2, 0.05, 0.05, 1.2, 0.7, 0.4, 0.25, 1.5, 1.3, 2, Deeds.DEFAULT, Words.DEFAULT);
    }

    /**
     * What a player said, against what he then did: about a check, by the cards that then lay open ({@link WordKept}),
     * and with an "Executive Order" he asked for.
     *
     * @param missing  per card he promised that isn't among them, in full from 2 resources at stake on
     * @param misnamed per card he named as he put his in that isn't among them, whatever is at stake
     * @param broken   that he passes it alone, without the cards for it
     * @param stranger that he was the first to put cards in though somebody else was to pass it alone
     * @param save     that the cards are better saved, on a check that mattered
     * @param vouched  how far the cards he promised still count among those the ones against the check are looked for
     * @param ordered  using an order as he said he would, for him
     * @param misused  using it otherwise though he could have
     * @param witness  the chance that a human who looked at another player's Loyalty Card says what he saw; a Cylon says
     *                 the one as well as the other
     * @param guess    that a human is right about another player he saw nothing of
     */
    public record Words(double missing, double misnamed, double broken, double stranger, double save, double vouched,
                        double ordered, double misused, double witness, double guess) {

        public static final Words DEFAULT = new Words(0.6, 3, 2.2, 0.8, 0.6, 0.2, 0.3, 0.8, 0.97, 0.6);
    }

    /**
     * @param cabin naming a color at "Captain's Cabin", where everyone draws
     * @param roll "Strategic Planning" or "Calculations" for the humans on a die roll, and as much more suspect against
     *             them
     */
    public record Deeds(double executiveOrder,
                        double preventivePolicy,
                        double majorVictory,
                        double changeOfPlans,
                        double cylonShip,
                        double resource,
                        double repair,
                        double cabin,
                        double roll) {

        public static final Deeds DEFAULT = new Deeds(1.3, 1, 0.4, 0.4, 0.4, 0.4, 0.8, 0.3, 1.2);

        double of(DeedType type) {
            return switch (type) {
                case EXECUTIVE_ORDER -> executiveOrder;
                case PREVENTIVE_POLICY -> preventivePolicy;
                case MAJOR_VICTORY -> majorVictory;
                case CHANGE_OF_PLANS -> changeOfPlans;
                case CYLON_SHIP -> cylonShip;
                case RESOURCE -> resource;
                case REPAIR -> repair;
                case CABIN -> cabin;
            };
        }
    }

    /**
     * The chance of a player the seat knows to be a Cylon: it saw his card or he revealed. Evidence alone stays below it.
     */
    public static final double CERTAIN = 0.999;

    /**
     * What a hidden Cylon takes a costly choice of his to say, by resource: a person at the table holds it against him more
     * than the bots read into it ({@link Weights#choice}), since a human often has to take the costlier section too.
     */
    public static final double CHOICE_JUDGED = 0.3;

    // the most evidence alone says
    private static final double SUSPICIOUS   = 0.99;
    private static final double NEVER        = 0.001;
    // a section's cost below this says nothing: the sections are close, or the table's estimate is
    private static final double TOLERANCE    = 1;
    private static final double MOST_EVIDENCE = 3;
    // the seat suspects a player once what it saw of him doubled his odds of being a Cylon
    private static final double SUSPECTED    = Math.log(2);
    // how far the stakes of a check raise what is done in it
    private static final double STAKES_UNIT  = 4;
    private static final double STAKES_MOST  = 3;
    // the stakes from which a word that wasn't kept counts in full: a hidden Cylon hardly lies for less
    private static final double MATTERS      = 2;
    // what a check with a crisis's top section costs on average, its odds unknown
    private static final double EVEN         = 0.5;
    // the stakes from which keeping out of a failed check says something
    private static final double WITHHELD_STAKES = 1.5;
    // the rounds a card drawn from outside the skill set may still be in the hand
    private static final int    HELD_ROUNDS  = 2;
    // how often a Cylon says of another that he is one, and that he isn't
    private static final double EITHER       = 0.5;
    // how much rarer a human's false word is to who knows that it is false: he can only have picked the wrong line
    private static final double MISTAKEN     = 0.1;

    private final Map<Integer, Double> chances;
    private final Map<Integer, Double> evidence;
    private final Map<Integer, Double> table;
    private final double               exposure;

    private Suspicion(Map<Integer, Double> chances, Map<Integer, Double> evidence, Map<Integer, Double> table,
                      double exposure) {
        this.chances = Collections.unmodifiableMap(chances);
        this.evidence = Collections.unmodifiableMap(evidence);
        this.table = Collections.unmodifiableMap(table);
        this.exposure = exposure;
    }

    public static Suspicion of(GameProjection game, BotMemory memory, int seat, BotTuning tuning) {
        return new Reader(game, memory, seat, tuning).read();
    }

    /**
     * The chance that the player is a hidden Cylon, as the seat reads it; the seat's own exposure for itself.
     */
    public double of(int player) {
        return chances.getOrDefault(player, 0.0);
    }

    public Map<Integer, Double> all() {
        return chances;
    }

    /**
     * Whether the seat suspects the other player: it knows him to be a Cylon, or what it saw of him at least doubled his
     * odds of being one, beyond what his Loyalty Cards alone give him.
     */
    public boolean suspects(int player) {
        return of(player) >= CERTAIN || evidence(player) >= SUSPECTED;
    }

    /**
     * How suspect the player is by what everyone sees and hears.
     */
    public double table(int player) {
        return table.getOrDefault(player, 0.0);
    }

    // what the seat saw and heard speak against him, less what spoke for him, in log-odds
    double evidence(int player) {
        return evidence.getOrDefault(player, 0.0);
    }

    public double exposure() {
        return exposure;
    }

    /**
     * Cards the seat would put into the active check, as the others see them afterwards.
     *
     * @param against      the strength of its cards of colors the check doesn't count
     * @param helping      the strength of its cards the check counts
     * @param cards        how many it puts in
     * @param blamable     how many of them the check doesn't count and the seat can draw, as far as the others know
     * @param blamed       how far its cards count where those against the check are looked for: those it promised less
     * @param otherCards   the same of the others' cards, put in or expected, who can draw those colors too
     * @param destinyCards the Destiny cards face down in the check
     * @param pass         the chance that the check passes with them
     * @param stakes       how much better a pass leaves the humans than a fail
     * @param shown        whether everyone sees the cards as they go in ("Investigative Committee")
     * @param drewTheColor whether the seat drew two cards or more of the check's colors in the round before
     * @param word         what it said about the check, as far as these cards don't keep it
     */
    public record Contribution(List<SkillCardColor> colors, double against, double helping, int cards, int blamable,
                               double blamed, double otherCards, int destinyCards, double pass, double stakes,
                               boolean shown, boolean drewTheColor, Word word) {
    }

    /**
     * What the seat said about the active check and doesn't keep.
     *
     * @param tooFew   how many cards fewer it puts in than it promised, which nobody misses in a passed check
     * @param replaced how many of the others it promised will be missed as its own
     * @param misnamed the same of those it names as it puts its cards in
     * @param broken   whether it said that it passes the check alone, and its cards don't
     * @param stranger whether it puts cards in though somebody else passes it alone
     */
    public record Word(double tooFew, double replaced, double misnamed, boolean broken, boolean stranger) {

        public static final Word KEPT = new Word(0, 0, 0, false, false);
    }

    /**
     * The evidence the others will find in a contribution once the check ends ({@code Reader.checkEvidence}, in
     * log-odds), averaged over the Destiny cards.
     */
    public static double expectedEvidence(Weights weights, Contribution contribution) {
        val word = contribution.word();
        val words = weights.words();
        val fail = 1 - contribution.pass();
        return cardsEvidence(weights, contribution) + (word.stranger() ? words.stranger() : 0)
                + (word.broken() ? fail * words.broken() : 0)
                + words.missing() * mattering(contribution.stakes()) * (fail * word.tooFew() + word.replaced())
                + words.misnamed() * word.misnamed();
    }

    private static double mattering(double stakes) {
        return Math.min(1, Math.abs(stakes) / MATTERS);
    }

    private static double cardsEvidence(Weights weights, Contribution contribution) {
        if (contribution.cards() == 0) {
            // kept out of a check of a color drawn just before, which may fail
            val withheld = contribution.drewTheColor() && stakesScale(contribution.stakes()) >= WITHHELD_STAKES
                    ? weights.withheld() : 0;
            return (1 - contribution.pass()) * withheld;
        }
        if (contribution.shown()) {
            return weights.shownAgainst() * contribution.against() - weights.shownFor() * contribution.helping();
        }
        val chance = nonMatching(contribution.colors());
        val all = contribution.blamed() + contribution.otherCards();
        val share = all == 0 ? 0 : contribution.blamed() / all;
        double evidence = 0;
        for (int destiny = 0; destiny <= contribution.destinyCards(); destiny++) {
            val beyond = contribution.blamable() + destiny - contribution.destinyCards() * chance;
            evidence += binomial(contribution.destinyCards(), destiny, chance)
                    * (beyond > 0 ? weights.sabotage() * beyond * share : -weights.clear() * contribution.cards());
        }
        return evidence;
    }

    /**
     * The chance that each player holds one of the Cylon cards left, dealt at random among the players' hidden cards and
     * the rest of the deck, given the evidence against each.
     *
     * @param hidden     how many cards nobody has seen each player holds
     * @param rest       the cards left that no player holds
     * @param cylonCards how many of all of them are "You Are a Cylon" cards
     * @param said       how likely what the players said of each other is where the players of the set, a bit each, are
     *                   Cylons
     * @param evidence   against each player, in log-odds
     */
    static double[] posterior(int[] hidden, int rest, int cylonCards, double[] evidence, IntToDoubleFunction said) {
        val sets = 1 << hidden.length;
        // the ways to deal every Cylon card to the rest of the deck and players of the set
        val within = new double[sets];
        for (int set = 0; set < sets; set++) {
            int cards = rest;
            for (int at = 0; at < hidden.length; at++) {
                cards += (set & 1 << at) != 0 ? hidden[at] : 0;
            }
            within[set] = ways(cards, cylonCards);
        }
        val chances = new double[hidden.length];
        double total = 0;
        for (int set = 0; set < sets; set++) {
            // those that give each player of the set one: without any of them left out
            double ways = 0;
            for (int part = set; ; part = part - 1 & set) {
                ways += (Integer.bitCount(set ^ part) % 2 == 0 ? 1 : -1) * within[part];
                if (part == 0) {
                    break;
                }
            }
            if (ways < 0.5) {
                continue;
            }
            double against = 0;
            for (int at = 0; at < hidden.length; at++) {
                against += (set & 1 << at) != 0 ? evidence[at] : 0;
            }
            val weight = ways * Math.exp(against) * said.applyAsDouble(set);
            total += weight;
            for (int at = 0; at < hidden.length; at++) {
                chances[at] += (set & 1 << at) != 0 ? weight : 0;
            }
        }
        for (int at = 0; at < hidden.length; at++) {
            chances[at] = total == 0 ? 0 : chances[at] / total;
        }
        return chances;
    }

    private static double ways(int n, int k) {
        double ways = 1;
        for (int i = 0; i < k; i++) {
            ways = ways * (n - i) / (i + 1);
        }
        return Math.max(0, ways);
    }

    private static double binomial(int n, int k, double chance) {
        return ways(n, k) * Math.pow(chance, k) * Math.pow(1 - chance, n - k);
    }

    /**
     * The chance that a Destiny card is of none of the colors: the deck holds as many cards of each color.
     */
    private static double nonMatching(List<SkillCardColor> colors) {
        val all = SkillCardColor.values();
        return (double) Arrays.stream(all).filter(color -> !colors.contains(color)).count() / all.length;
    }

    private static double stakesScale(double stakes) {
        return Math.clamp(1 + Math.abs(stakes) / STAKES_UNIT, 1, STAKES_MOST);
    }

    /**
     * Whether the player can hold a card of the color, as far as everyone knows: his skill set has it, or he drew one in
     * the last two rounds.
     */
    public static boolean canHold(GameProjection game, BotMemory memory, PlayerProjection player, SkillCardColor color,
                                  int turn) {
        return player.character() != null
                && player.character().skillSet().stream().anyMatch(option -> option.colors().contains(color))
                || memory.draws().stream().anyMatch(draw -> draw.player() == player.number() && draw.color() == color
                && draw.turn() <= turn && draw.turn() > turn - HELD_ROUNDS * game.players().size());
    }

    /**
     * The evidence a section choice gives, in log-odds.
     *
     * @param weight     of each resource it cost
     * @param cost       what the section chosen cost the humans beyond the other one
     * @param checkOnTop whether the other section is a skill check, whose odds nobody knows afterwards
     */
    public static double choiceEvidence(double weight, double cost, boolean checkOnTop) {
        val certainty = checkOnTop ? EVEN : 1;
        return cost <= TOLERANCE ? 0 : Math.min(MOST_EVIDENCE, weight * certainty * (cost - TOLERANCE));
    }

    /**
     * The evidence an accusation gives against the accuser, in log-odds.
     *
     * @param weight of accusing a player surely human
     * @param target the chance that the player he chose is a Cylon
     * @param others that of the most suspect player he could have picked instead where he had to pick one: only sparing
     *               him says something then. {@code null} where nothing made him accuse anyone
     */
    public static double accusationEvidence(double weight, double target, Double others) {
        return weight * (others == null ? 1 - 2 * target : Math.clamp(2 * (others - target), 0, 1));
    }

    private static final class Reader {

        private final GameProjection game;
        private final BotMemory      memory;
        private final int            seat;
        private final Weights        weights;
        private final TalkTuning     talk;
        private final Position       position;
        private final EffectTable    table = EffectTable.standard();
        private final PositionValue.Weights values;
        // what the seat saw of each other player, in log-odds
        private final Map<Integer, Double> evidence = new TreeMap<>();
        // the chance of each player by everything but the accusations, which are judged by it; null while it is reckoned
        private Map<Integer, Double> accused;
        // what was said about each check, as the seat reads it and as the others do
        private final Map<CheckMemory, WordKept> words       = new IdentityHashMap<>();
        private final Map<CheckMemory, WordKept> othersWords = new IdentityHashMap<>();

        Reader(GameProjection game, BotMemory memory, int seat, BotTuning tuning) {
            this.game = game;
            this.memory = memory;
            this.seat = seat;
            this.weights = tuning.suspicion();
            this.talk = tuning.talk();
            this.values = tuning.value();
            this.position = Position.of(game);
        }

        Suspicion read() {
            val chances = chances(false);
            val table = chances(true);
            // as the others may read the seat: no card of its own known, unless one of them looked at a Cylon card of it
            val seen = isCylon() && memory.looksAtMe().stream().anyMatch(look -> look.card().isCylon());
            val exposure = seen ? CERTAIN : table.get(seat);
            chances.put(seat, exposure);
            return new Suspicion(chances, evidence, table, exposure);
        }

        private boolean isCylon() {
            return cards(player(seat)).stream().anyMatch(LoyaltyCard::isCylon);
        }

        private Map<Integer, Double> chances(boolean exposure) {
            accused = null;
            if (!memory.accusations().isEmpty()) {
                val before = deals(exposure);
                if (!exposure) {
                    before.put(seat, isCylon() ? CERTAIN : 0);
                }
                accused = before;
            }
            return deals(exposure);
        }

        // Every player's chance, but the seat's own for itself: the ways to deal the "You Are a Cylon" cards nobody
        // showed to the players and the rest of the Loyalty deck, each as likely as the evidence against those it makes
        // Cylons.
        private Map<Integer, Double> deals(boolean exposure) {
            val chances = new TreeMap<Integer, Double>();
            val unknown = new ArrayList<PlayerProjection>();
            int cylonsSeen = 0;
            for (val player : game.players()) {
                if (!exposure && player.number() == seat) {
                    continue;
                }
                val revealed = player.revealedCylon() || memory.revealedCylons().contains(player.number());
                if (revealed || !exposure && seenCylon(player.number())) {
                    chances.put(player.number(), CERTAIN);
                    cylonsSeen += revealed ? 0 : 1;
                } else if (player.character() != null && player.character().type() == CharacterType.CYLON_LEADER) {
                    // his side is in his Motive Cards
                    chances.put(player.number(), Math.clamp(1 / (1 + Math.exp(-weigh(player, exposure))), NEVER, SUSPICIOUS));
                } else if (hiddenCards(player) - (exposure ? 0 : humanLooks(player.number())) <= 0) {
                    chances.put(player.number(), NEVER);
                } else {
                    unknown.add(player);
                }
            }
            val hidden = unknown.stream()
                    .mapToInt(player -> hiddenCards(player) - (exposure ? 0 : humanLooks(player.number()))).toArray();
            val seen = unknown.stream().mapToDouble(player -> weigh(player, exposure)).toArray();
            val left = left(exposure);
            val rest = Math.max(0, left.size() - cylonsSeen - Arrays.stream(hidden).sum());
            val cylonCards = Math.max(0, left.cylonCards() - cylonsSeen);
            val silent = posterior(hidden, rest, cylonCards, seen, set -> 1);
            val posterior = memory.claims().isEmpty() ? silent
                    : posterior(hidden, rest, cylonCards, seen, set -> claimed(chances, unknown, set, exposure));
            for (int at = 0; at < hidden.length; at++) {
                // certain where no other deal is left
                val number = unknown.get(at).number();
                chances.put(number, posterior[at] > 1 - 1e-9 ? CERTAIN : Math.clamp(posterior[at], NEVER, SUSPICIOUS));
                if (!exposure && posterior != silent) {
                    evidence.merge(number, logOdds(posterior[at]) - logOdds(silent[at]), Double::sum);
                }
            }
            return chances;
        }

        private static double logOdds(double chance) {
            val clamped = Math.clamp(chance, NEVER, SUSPICIOUS);
            return Math.log(clamped / (1 - clamped));
        }

        /**
         * How likely the players are to say of each other what they did, where the unknown ones of the set and those known
         * to be Cylons are the Cylons.
         */
        private double claimed(Map<Integer, Double> known, List<PlayerProjection> unknown, int set, boolean exposure) {
            val cylons = new HashMap<>(known);
            if (!exposure) {
                cylons.put(seat, isCylon() ? 1.0 : 0);
            }
            cylons.replaceAll((player, chance) -> chance >= CERTAIN ? 1 : chance <= NEVER ? 0 : chance);
            for (int at = 0; at < unknown.size(); at++) {
                cylons.put(unknown.get(at).number(), (set & 1 << at) != 0 ? 1.0 : 0);
            }
            double likely = 1;
            for (val claim : memory.claims()) {
                if (cylons.containsKey(claim.speaker()) && cylons.containsKey(claim.named())) {
                    likely *= claimed(claim, cylons.get(claim.speaker()), cylons.get(claim.named()),
                            unknown.stream().noneMatch(player -> player.number() == claim.named()), exposure);
                }
            }
            return likely;
        }

        // A human says what he saw, or takes a guess; a Cylon says the one as well as the other.
        private double claimed(ClaimMemory claim, double speaker, double named, boolean known, boolean exposure) {
            final double human;
            if (claim.seen() == 0) {
                val right = claim.cylon() ? named : 1 - named;
                human = right * weights.words().guess() + (1 - right) * (1 - weights.words().guess());
            } else {
                val saw = claim.named() == seat && !exposure ? sawMine(claim)
                        : named * share(claim.seen(), claim.named(), claim.held(), claim.beforeSleeperAgents());
                val right = claim.cylon() ? saw : 1 - saw;
                val wrong = (1 - weights.words().witness()) * (known ? MISTAKEN : 1);
                human = right * (1 - wrong) + (1 - right) * wrong;
            }
            val then = speaker * share(claim.own(), claim.speaker(), claim.own(), claim.beforeSleeperAgents());
            return then * EITHER + (1 - then) * human;
        }

        // the seat knows which of its cards were looked at
        private double sawMine(ClaimMemory claim) {
            return memory.looksAtMe().stream()
                    .anyMatch(look -> look.looker() == claim.speaker() && look.card().isCylon()) ? 1 : 0;
        }

        // The chance that a Cylon's "You Are a Cylon" card was among these when he held that many: the Sleeper Agent phase
        // may have dealt it since.
        private double share(int cards, int player, int held, boolean beforeSleeperAgents) {
            val dealt = held + (beforeSleeperAgents && memory.sleeperAgentTurn() != null ? 1 : 0);
            return Math.min(1, (double) cards / Math.max(1, Math.max(dealt, player(player).loyaltyCards().count())));
        }

        private double weigh(PlayerProjection player, boolean exposure) {
            val seen = evidence(player.number(), exposure);
            if (!exposure) {
                evidence.put(player.number(), seen);
            }
            return seen;
        }

        private boolean seenCylon(int player) {
            return memory.looks().stream().anyMatch(look -> look.player() == player && look.card().isCylon());
        }

        // The Loyalty deck without the cards revealed, the seat's own and the human ones it saw.
        private LoyaltyDeckComposition left(boolean exposure) {
            val withLeader = game.players().stream()
                    .anyMatch(p -> p.character() != null && p.character().type() == CharacterType.CYLON_LEADER);
            val extra = (int) game.players().stream()
                    .filter(p -> p.character() != null && LoyaltyDeckComposition.CHARACTERS_WITH_EXTRA_CARDS.contains(p.character()))
                    .count();
            val deck = LoyaltyDeckComposition.of(game.players().size(), withLeader, extra);
            int known = 0;
            int cylon = 0;
            for (val player : game.players()) {
                val revealed = player.loyaltyCards().revealed() == null ? List.<LoyaltyCard>of() : player.loyaltyCards().revealed();
                known += revealed.size();
                cylon += (int) revealed.stream().filter(LoyaltyCard::isCylon).count();
                if (!exposure && player.number() != seat) {
                    known += Math.min(hiddenCards(player), humanLooks(player.number()));
                }
            }
            if (!exposure) {
                val own = cards(player(seat));
                known += own.size();
                cylon += (int) own.stream().filter(LoyaltyCard::isCylon).count();
            }
            return new LoyaltyDeckComposition(Math.max(0, deck.size() - known - deck.cylonCards() + cylon),
                    Math.max(0, deck.cylonCards() - cylon), false);
        }

        // his cards not revealed
        private int hiddenCards(PlayerProjection player) {
            val revealed = player.loyaltyCards().revealed() == null ? 0 : player.loyaltyCards().revealed().size();
            return Math.max(0, player.loyaltyCards().count() - revealed);
        }

        // the "You Are Not a Cylon" cards of his the seat saw since he was last dealt one
        private int humanLooks(int player) {
            val dealt = memory.sleeperAgentTurn() == null ? 0 : memory.sleeperAgentTurn();
            return (int) memory.looks().stream()
                    .filter(look -> look.player() == player && look.turn() >= dealt && !look.card().isCylon())
                    .count();
        }

        private double evidence(int player, boolean exposure) {
            double sum = 0;
            for (val check : memory.checks()) {
                sum += weighed(check.turn(), checkEvidence(check, player, exposure) + wordEvidence(check, player, exposure));
            }
            for (val choice : memory.sectionChoices()) {
                if (choice.chooser() == player) {
                    sum += weighed(choice.turn(), choiceEvidence(choice));
                }
            }
            sum += accusations(player);
            for (val deed : memory.deeds()) {
                if (deed.player() == player) {
                    sum += weighed(deed.turn(), -weights.deeds().of(deed.type()));
                }
            }
            for (val order : memory.orders()) {
                if (order.target() == player && order.over() && order.promise() != null) {
                    sum += weighed(order.turn(), order.kept() ? -weights.words().ordered()
                            : order.possible() ? weights.words().misused() : 0);
                }
            }
            sum += holdBack(player) + withheld(player) + before(player) + rolls(player);
            return Math.clamp(sum, -MOST_EVIDENCE * 2, MOST_EVIDENCE * 2);
        }

        // before the Sleeper Agent phase it says less, and since then what speaks against him says more
        private double weighed(int turn, double evidence) {
            val sleeper = memory.sleeperAgentTurn();
            if (sleeper == null) {
                return evidence;
            }
            return turn < sleeper ? evidence * weights.sleeperDecay()
                    : evidence > 0 ? evidence * weights.sleeperPress() : evidence;
        }

        // The cards against a check beyond those its Destiny cards explain, shared among those who put cards in and can
        // hold their colors by how many each put in. A check without any speaks for whoever put cards in.
        private double checkEvidence(CheckMemory check, int player, boolean exposure) {
            if (!check.divided() || !check.ended()) {
                return 0;
            }
            val against = new ArrayList<>(check.nonMatching().stream().filter(check::against).toList());
            check.openDestiny().forEach(against::remove);
            if (!exposure) {
                check.ownCards().forEach(against::remove);
            }
            // the cards each put in whose face the seat doesn't know
            val unknown = new TreeMap<>(check.cardsIn());
            double direct = 0;
            // the seat's own look at another player's cards isn't what the others see of it
            for (val faces : exposure ? List.of(check.shown()) : List.of(check.shown(), check.lookedAt())) {
                for (val entry : faces.entrySet()) {
                    if (!exposure && entry.getKey() == seat) {
                        continue;
                    }
                    entry.getValue().forEach(against::remove);
                    unknown.merge(entry.getKey(), -entry.getValue().size(), Integer::sum);
                    if (entry.getKey() == player) {
                        direct += weights.shownAgainst() * strength(check, entry.getValue(), check::against)
                                - weights.shownFor() * strength(check, entry.getValue(), check::helping);
                    }
                }
            }
            if (!exposure) {
                unknown.remove(seat);
            }
            val mine = unknown.getOrDefault(player, 0);
            if (mine <= 0) {
                return direct;
            }
            // how far each one's cards count where those against the check are looked for: all alike in silence
            val word = check.lines().isEmpty() ? null : word(check, exposure);
            val blamed = new TreeMap<Integer, Double>();
            unknown.forEach((other, cards) -> blamed.put(other, word == null || cards <= 0 ? cards
                    : word.blamable(other, cards, weights.words().vouched())));
            // a color nobody who put cards in can hold came from the Destiny deck
            val holders = new EnumMap<SkillCardColor, Double>(SkillCardColor.class);
            for (val card : against) {
                holders.computeIfAbsent(card.type().color(), color -> blamed.entrySet().stream()
                        .filter(entry -> entry.getValue() > 0 && canHold(entry.getKey(), color, check.turn()))
                        .mapToDouble(Map.Entry::getValue).sum());
            }
            val blamable = against.stream().filter(card -> holders.get(card.type().color()) > 0).toList();
            val explained = Math.max(0, check.destinyCards() - (against.size() - blamable.size()))
                    * nonMatching(check.counted());
            val beyond = blamable.size() - explained;
            if (beyond <= 0) {
                return direct - weights.clear() * mine;
            }
            double share = 0;
            for (val card : blamable) {
                if (canHold(player, card.type().color(), check.turn())) {
                    share += blamed.get(player) / holders.get(card.type().color()) / blamable.size();
                }
            }
            return direct + weights.sabotage() * beyond * share;
        }

        // What he said about the check and didn't keep.
        private double wordEvidence(CheckMemory check, int player, boolean exposure) {
            if (check.lines().isEmpty() || !check.divided() || !check.ended()) {
                return 0;
            }
            val word = word(check, exposure);
            val stakes = stakes(check);
            val said = weights.words();
            return (word.brokenSolo(player) ? said.broken() : 0) + (word.stranger(player) ? said.stranger() : 0)
                    + (word.falseSave(player, Math.abs(stakes), MATTERS) ? said.save() : 0)
                    + said.missing() * mattering(stakes) * word.missing(player) + said.misnamed() * word.misnamed(player);
        }

        private WordKept word(CheckMemory check, boolean exposure) {
            return (exposure ? othersWords : words).computeIfAbsent(check, ignored -> {
                val known = new TreeMap<Integer, List<SkillCard>>(check.shown());
                if (!exposure) {
                    check.lookedAt().forEach((player, cards) -> known.merge(player, cards,
                            (shown, seen) -> Stream.concat(shown.stream(), seen.stream()).toList()));
                    known.put(seat, check.ownCards());
                }
                return new WordKept(check, talk, game.players().stream().map(PlayerProjection::number)
                        .filter(player -> exposure || player != seat).toList(), known);
            });
        }

        private boolean canHold(int player, SkillCardColor color, int turn) {
            return Suspicion.canHold(game, memory, player(player), color, turn);
        }

        private double stakesScale(CheckMemory check) {
            return Suspicion.stakesScale(stakes(check));
        }

        private double stakes(CheckMemory check) {
            return PositionValue.stakes(position, table.effect(EffectKey.check(check.type(), SkillCheckResult.FAIL)),
                    table.effect(EffectKey.check(check.type(), SkillCheckResult.PASS)), values);
        }

        private static double strength(CheckMemory check, List<SkillCard> cards, Predicate<SkillCard> counted) {
            return cards.stream().filter(counted).mapToInt(check::strength).sum();
        }

        // A section that cost the humans well beyond the other one, by the table in the current position.
        private double choiceEvidence(SectionChoice choice) {
            val chosen = sectionEffect(choice, choice.section());
            val other = sectionEffect(choice, choice.section() == Section.TOP ? Section.BOTTOM : Section.TOP);
            val cost = PositionValue.stakes(position, other, chosen, values);
            return Suspicion.choiceEvidence(weights.choice(), cost, choice.crisis() != null && choice.crisis().skillCheck() != null);
        }

        private Effect sectionEffect(SectionChoice choice, Section section) {
            if (choice.superCrisis() != null) {
                return table.effect(EffectKey.superCrisis(choice.superCrisis(), section));
            }
            val card = choice.crisis();
            if (section == Section.TOP && card.skillCheck() != null) {
                // the skill check, its odds unknown afterwards
                return table.effect(EffectKey.check(card.skillCheck(), SkillCheckResult.PASS)).times(EVEN)
                        .plus(table.effect(EffectKey.check(card.skillCheck(), SkillCheckResult.FAIL)).times(EVEN));
            }
            return table.effect(EffectKey.crisis(card, section));
        }

        // Whom he chose to accuse or to send to the "Brig" or "Sickbay", by what the seat makes of them now.
        private double accusations(int player) {
            double sum = 0;
            for (val accusation : memory.accusations()) {
                if (accused == null || accusation.accuser() != player) {
                    continue;
                }
                val others = accusation.others() == null ? null : accusation.others().stream()
                        .mapToDouble(other -> accused.getOrDefault(other, 0.0)).max().orElse(0);
                sum += weighed(accusation.turn(), accusationEvidence(weights.accusation(),
                        accused.getOrDefault(accusation.target(), 0.0), others));
            }
            return sum;
        }

        // The cards he played on die rolls, for the humans or against them.
        private double rolls(int player) {
            double sum = 0;
            for (val card : memory.rollCards()) {
                if (card.player() == player) {
                    sum += weighed(card.turn(), -weights.deeds().roll() * Math.signum(card.modifier() * higher(card.roll())));
                }
            }
            return sum;
        }

        // whether the humans want the roll high (above 0) or low, by the table where it knows its outcomes
        private double higher(RollFor roll) {
            if (roll.source() != null && roll.steps() != null) {
                val worst = EffectKey.roll(roll.source(), 0);
                val best = EffectKey.roll(roll.source(), roll.steps().size());
                if (table.has(worst) && table.has(best)) {
                    return PositionValue.stakes(position, table.effect(best), table.effect(worst), values);
                }
            }
            return Dice.forHumans(roll.kind());
        }

        // He helped the checks before the Sleeper Agent phase and holds back since.
        private double holdBack(int player) {
            val sleeper = memory.sleeperAgentTurn();
            if (sleeper == null) {
                return 0;
            }
            val asked = memory.checks().stream().filter(check -> !check.toldToKeepOut(player)).toList();
            val before = asked.stream().filter(check -> check.turn() < sleeper).toList();
            val after = asked.stream().filter(check -> check.turn() >= sleeper && check.ended()).toList();
            if (before.size() < 2 || after.size() < 2) {
                return 0;
            }
            val helpedBefore = before.stream().mapToInt(check -> check.cardsIn(player)).average().orElse(0);
            val helpedAfter = after.stream().mapToInt(check -> check.cardsIn(player)).average().orElse(0);
            return helpedBefore >= 1 && helpedAfter < 0.4 * helpedBefore ? weighed(sleeper, weights.holdBack()) : 0;
        }

        // The cards he played before a check, which help the humans: a Cylon plays only "Jury Rigged" or "At Any Cost",
        // and only to send a human to the "Brig" or the "Airlock".
        private double before(int player) {
            double sum = 0;
            for (val check : memory.checks()) {
                val accusation = check.type() == SkillCheckType.ADMIRALS_QUARTERS
                        || check.type() == SkillCheckType.AIRLOCK;
                for (val card : check.revealedBefore().getOrDefault(player, List.of())) {
                    if (accusation
                            && (card.type() == SkillCardType.JURY_RIGGED || card.type() == SkillCardType.AT_ANY_COST)) {
                        continue;
                    }
                    sum += weighed(check.turn(), card.type() == SkillCardType.INVESTIGATIVE_COMMITTEE
                            ? -weights.committee() : -weights.before());
                }
            }
            return sum;
        }

        // He drew a color the check counts in the round before it, and kept out of it while it failed with much at stake.
        private double withheld(int player) {
            double sum = 0;
            val round = game.players().size();
            for (val check : memory.checks()) {
                if (check.result() != SkillCheckResult.FAIL || check.cardsIn(player) > 0 || check.toldToKeepOut(player)
                        || stakesScale(check) < WITHHELD_STAKES) {
                    continue;
                }
                val colors = check.counted();
                val drawn = memory.draws().stream()
                        .filter(draw -> draw.player() == player && colors.contains(draw.color())
                                && draw.turn() <= check.turn() && draw.turn() > check.turn() - round)
                        .mapToInt(BotMemory.Draw::count)
                        .sum();
                if (drawn >= 2) {
                    sum += weighed(check.turn(), weights.withheld());
                }
            }
            return sum;
        }

        private PlayerProjection player(int number) {
            return game.players().stream().filter(player -> player.number() == number).findFirst().orElseThrow();
        }

        private static List<LoyaltyCard> cards(PlayerProjection player) {
            return player.loyaltyCards().cards() == null ? List.of() : player.loyaltyCards().cards();
        }
    }
}
