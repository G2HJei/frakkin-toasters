package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.SectionChoice;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyDeckComposition;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The chance that each other player is a hidden Cylon, as the seat reads the game (agents/bots.md, "Evaluation"): a prior
 * from the Loyalty deck's composition and the cards each player holds, moved in log-odds by what the seat's log
 * showed. The same model on the seat itself, from what everyone sees, is its exposure: how suspect the others may
 * find it.
 */
public final class Suspicion {

    /**
     * Each piece of evidence in log-odds.
     *
     * @param sabotage     per point of strength against a check that the Destiny cards and the known cards don't explain,
     *                     shared among those who put cards in
     * @param clear        per card put into a check that passed with nothing against it unexplained
     * @param shownAgainst per point of a card shown or looked at that went against the check
     * @param shownFor     per point of a card shown or looked at that helped the check
     * @param choice       per resource a chooser's section cost the humans beyond the other one
     * @param accusation   sending to the "Brig" a player the seat knows to be human
     * @param holdBack     helping the checks before the Sleeper Agent phase and holding back after it
     * @param withheld     keeping out of a failed check that counts a color drawn just before
     * @param sleeperDecay how much what a player did before the Sleeper Agent phase still counts after it
     * @param before       per card played before a check, which a Cylon only plays to send a human to the "Brig" or the
     *                     "Airlock" ("Investigative Committee", which would show his own cards, counts twice)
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
                          double before) {

        public static final Weights DEFAULT = new Weights(0.25, 0.08, 0.6, 0.15, 0.3, 1.2, 0.7, 0.4, 0.5, 0.3);
    }

    /**
     * The chance of a player the seat knows to be a Cylon: it saw his card or he revealed. No evidence reaches it.
     */
    public static final double CERTAIN = 0.999;

    private static final double NEVER        = 0.001;
    // a section's cost below this says nothing: the sections are close, or the table's estimate is
    private static final double TOLERANCE    = 1;
    private static final double MOST_EVIDENCE = 3;
    // the seat suspects a player once what it saw of him doubled his odds of being a Cylon
    private static final double SUSPECTED    = Math.log(2);
    // how far the stakes of a check raise what is done in it
    private static final double STAKES_UNIT  = 4;
    private static final double STAKES_MOST  = 3;
    // what a check with a crisis's top section costs on average, its odds unknown
    private static final double EVEN         = 0.5;
    // the stakes from which keeping out of a failed check says something
    private static final double WITHHELD_STAKES = 1.5;
    private static final List<SkillCardColor> FIVE = List.of(SkillCardColor.POLITICS, SkillCardColor.LEADERSHIP,
            SkillCardColor.TACTICS, SkillCardColor.PILOTING, SkillCardColor.ENGINEERING);

    private final Map<Integer, Double> chances;
    private final Map<Integer, Double> evidence;
    private final double               exposure;

    private Suspicion(Map<Integer, Double> chances, Map<Integer, Double> evidence, double exposure) {
        this.chances = Collections.unmodifiableMap(chances);
        this.evidence = Collections.unmodifiableMap(evidence);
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
        return of(player) >= CERTAIN || evidence.getOrDefault(player, 0.0) >= SUSPECTED;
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
     * @param otherCards   the cards the others put in or are expected to, the Destiny cards not counted
     * @param pass         the chance that the check passes with them
     * @param stakes       how much better a pass leaves the humans than a fail
     * @param shown        whether everyone sees the cards as they go in ("Investigative Committee")
     * @param drewTheColor whether the seat drew two cards or more of the check's colors in the round before
     */
    public record Contribution(List<SkillCardColor> colors, double against, double helping, int cards,
                               double otherCards, double pass, double stakes, boolean shown, boolean drewTheColor) {
    }

    /**
     * The evidence the others will find in a contribution once the check ends ({@code Reader.checkEvidence}, in
     * log-odds), averaged over the Destiny cards and the result.
     */
    public static double expectedEvidence(Weights weights, Contribution contribution) {
        val direct = contribution.shown()
                ? weights.shownAgainst() * contribution.against() - weights.shownFor() * contribution.helping()
                : 0;
        val stakesScale = Math.clamp(1 + Math.abs(contribution.stakes()) / STAKES_UNIT, 1, STAKES_MOST);
        if (contribution.cards() == 0) {
            // kept out of a check of a color drawn just before, which may fail
            val withheld = contribution.drewTheColor() && stakesScale >= WITHHELD_STAKES ? weights.withheld() : 0;
            return direct + (1 - contribution.pass()) * withheld;
        }
        // the others take the Destiny cards' average off: what is left is the seat's, and their spread
        val sd = Math.sqrt(CheckOdds.DESTINY_CARDS * destinyVariance(contribution.colors()));
        val against = contribution.against();
        val unexplained = sd < 1e-9 ? Math.max(0, against)
                : against * CheckOdds.phi(against / sd) + sd * Math.exp(-against * against / (2 * sd * sd)) / Math.sqrt(2 * Math.PI);
        val clean = sd < 1e-9 ? (against <= 1 ? 1 : 0) : CheckOdds.phi((1 - against) / sd);
        val share = contribution.cards() / Math.max(contribution.cards(), contribution.cards() + contribution.otherCards());
        val blamed = weights.sabotage() * unexplained * share * stakesScale;
        val cleared = -weights.clear() * Math.min(contribution.cards(), 3);
        val passed = clean * cleared + (1 - clean) * blamed;
        return direct + contribution.pass() * passed + (1 - contribution.pass()) * blamed;
    }

    /**
     * The evidence a section choice gives, in log-odds.
     *
     * @param cost       what the section chosen cost the humans beyond the other one
     * @param checkOnTop whether the other section is a skill check, whose odds nobody knows afterwards
     */
    public static double choiceEvidence(Weights weights, double cost, boolean checkOnTop) {
        val certainty = checkOnTop ? EVEN : 1;
        return cost <= TOLERANCE ? 0 : Math.min(MOST_EVIDENCE, weights.choice() * certainty * (cost - TOLERANCE));
    }

    // the spread of what one Destiny card puts against a check of these colors
    private static double destinyVariance(List<SkillCardColor> colors) {
        double mean = 0;
        double square = 0;
        for (val color : FIVE) {
            if (!colors.contains(color)) {
                mean += DeckStats.mean(color) / FIVE.size();
                square += (DeckStats.variance(color) + DeckStats.mean(color) * DeckStats.mean(color)) / FIVE.size();
            }
        }
        return square - mean * mean;
    }

    private static final class Reader {

        private final GameProjection game;
        private final BotMemory      memory;
        private final int            seat;
        private final Weights        weights;
        private final Position       position;
        private final EffectTable    table = EffectTable.standard();
        private final PositionValue.Weights values;
        // what the seat saw of each other player, in log-odds
        private final Map<Integer, Double> evidence = new TreeMap<>();

        Reader(GameProjection game, BotMemory memory, int seat, BotTuning tuning) {
            this.game = game;
            this.memory = memory;
            this.seat = seat;
            this.weights = tuning.suspicion();
            this.values = tuning.value();
            this.position = Position.of(game);
        }

        Suspicion read() {
            val chances = new TreeMap<Integer, Double>();
            for (val player : game.players()) {
                if (player.number() != seat) {
                    chances.put(player.number(), chance(player, false));
                }
            }
            val exposure = exposure();
            chances.put(seat, exposure);
            return new Suspicion(chances, evidence, exposure);
        }

        // As the others may read the seat: no card of its own known, unless one of them looked at a Cylon card of it.
        private double exposure() {
            val me = player(seat);
            val cylon = cards(me).stream().anyMatch(LoyaltyCard::isCylon);
            if (cylon && memory.looksAtMe().stream().anyMatch(look -> look.card().isCylon())) {
                return CERTAIN;
            }
            return chance(me, true);
        }

        private double chance(PlayerProjection player, boolean exposure) {
            if (player.revealedCylon() || memory.revealedCylons().contains(player.number())) {
                return CERTAIN;
            }
            if (!exposure && seenCylon(player.number())) {
                return CERTAIN;
            }
            val prior = prior(player, exposure);
            if (prior <= NEVER) {
                return NEVER;
            }
            val seen = evidence(player.number(), exposure);
            if (!exposure) {
                evidence.put(player.number(), seen);
            }
            val logOdds = Math.log(prior / (1 - prior)) + seen;
            return Math.clamp(1 / (1 + Math.exp(-logOdds)), NEVER, CERTAIN);
        }

        private boolean seenCylon(int player) {
            return memory.looks().stream().anyMatch(look -> look.player() == player && look.card().isCylon());
        }

        // The chance that one of his cards nobody has shown the seat is a Cylon card.
        private double prior(PlayerProjection player, boolean exposure) {
            if (player.character() != null && player.character().type() == CharacterType.CYLON_LEADER) {
                return EVEN; // his side is in his Motive Cards
            }
            val withLeader = game.players().stream()
                    .anyMatch(p -> p.character() != null && p.character().type() == CharacterType.CYLON_LEADER);
            val extra = (int) game.players().stream()
                    .filter(p -> p.character() != null && LoyaltyDeckComposition.CHARACTERS_WITH_EXTRA_CARDS.contains(p.character()))
                    .count();
            val deck = LoyaltyDeckComposition.of(game.players().size(), withLeader, extra);
            int known = 0;
            int knownCylon = 0;
            for (val other : game.players()) {
                val revealed = other.loyaltyCards().revealed() == null ? List.<LoyaltyCard>of() : other.loyaltyCards().revealed();
                known += revealed.size();
                knownCylon += (int) revealed.stream().filter(LoyaltyCard::isCylon).count();
            }
            if (!exposure) {
                val own = cards(player(seat));
                known += own.size();
                knownCylon += (int) own.stream().filter(LoyaltyCard::isCylon).count();
            }
            val unknownCards = Math.max(1, deck.size() - known);
            val perCard = Math.clamp((double) (deck.cylonCards() - knownCylon) / unknownCards, 0, 1);
            val hidden = hiddenCards(player) - (exposure ? 0 : humanLooks(player.number()));
            if (hidden <= 0) {
                return NEVER;
            }
            return 1 - Math.pow(1 - perCard, hidden);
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
                sum += decayed(check.turn(), checkEvidence(check, player, exposure));
            }
            for (val choice : memory.sectionChoices()) {
                if (choice.chooser() == player) {
                    sum += decayed(choice.turn(), choiceEvidence(choice));
                }
            }
            if (!exposure) {
                sum += accusations(player);
            }
            sum += holdBack(player) + withheld(player) - before(player);
            return Math.clamp(sum, -MOST_EVIDENCE * 2, MOST_EVIDENCE * 2);
        }

        private double decayed(int turn, double evidence) {
            val sleeper = memory.sleeperAgentTurn();
            return sleeper != null && turn < sleeper ? evidence * weights.sleeperDecay() : evidence;
        }

        // What went against a divided check that nothing known explains, shared by the cards each put in.
        private double checkEvidence(CheckMemory check, int player, boolean exposure) {
            if (!check.divided() || !check.ended()) {
                return 0;
            }
            double against = against(check, check.nonMatching());
            if (!exposure) {
                against -= against(check, check.ownCards());
            }
            against -= check.destinyCards() * destinyAgainst(check.counted());
            double direct = 0;
            for (val shown : List.of(check.shown(), check.lookedAt())) {
                for (val entry : shown.entrySet()) {
                    val cardsAgainst = against(check, entry.getValue());
                    against -= cardsAgainst;
                    if (entry.getKey() == player) {
                        direct += weights.shownAgainst() * cardsAgainst - weights.shownFor() * helping(check, entry.getValue());
                    }
                }
            }
            val contributors = check.cardsIn().entrySet().stream()
                    .filter(entry -> exposure || entry.getKey() != seat)
                    .mapToInt(Map.Entry::getValue)
                    .sum();
            val mine = check.cardsIn(player);
            if (contributors == 0 || mine == 0) {
                return direct;
            }
            val share = (double) mine / contributors;
            if (against <= 1 && check.result() == SkillCheckResult.PASS) {
                return direct - weights.clear() * Math.min(mine, 3);
            }
            return direct + weights.sabotage() * Math.max(0, against) * share * stakesScale(check);
        }

        private double stakesScale(CheckMemory check) {
            val stakes = Math.abs(PositionValue.stakes(position, table.effect(EffectKey.check(check.type(), SkillCheckResult.FAIL)),
                    table.effect(EffectKey.check(check.type(), SkillCheckResult.PASS)), values));
            return Math.clamp(1 + stakes / STAKES_UNIT, 1, STAKES_MOST);
        }

        // Each card by its face value: what its player chose to put in, before "Blind Devotion" or "Establish Network"
        // changed its strength.
        private static double against(CheckMemory check, List<SkillCard> cards) {
            return cards.stream().filter(check::against).mapToInt(SkillCard::value).sum();
        }

        private static double helping(CheckMemory check, List<SkillCard> cards) {
            return cards.stream().filter(check::helping).mapToInt(SkillCard::value).sum();
        }

        // what a Destiny card puts against a check of these colors, on average
        private static double destinyAgainst(List<SkillCardColor> colors) {
            return FIVE.stream().filter(color -> !colors.contains(color)).mapToDouble(DeckStats::mean).sum() / FIVE.size();
        }

        // A section that cost the humans well beyond the other one, by the table in the current position.
        private double choiceEvidence(SectionChoice choice) {
            val chosen = sectionEffect(choice, choice.section());
            val other = sectionEffect(choice, choice.section() == Section.TOP ? Section.BOTTOM : Section.TOP);
            val cost = PositionValue.stakes(position, other, chosen, values);
            return Suspicion.choiceEvidence(weights, cost, choice.crisis() != null && choice.crisis().skillCheck() != null);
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

        // He sent to the "Brig" a player the seat knows to be human: itself, as a human, or one it looked at.
        private double accusations(int player) {
            double sum = 0;
            for (val confinement : memory.confinements()) {
                if (confinement.location() != Location.BRIG || confinement.actors().isEmpty()
                        || confinement.actors().getFirst() != player || confinement.player() == player) {
                    continue;
                }
                val target = confinement.player();
                val human = target == seat
                        ? cards(player(seat)).stream().noneMatch(LoyaltyCard::isCylon)
                        : hiddenCards(player(target)) > 0 && humanLooks(target) >= hiddenCards(player(target));
                if (human) {
                    sum += decayed(confinement.turn(), weights.accusation());
                }
            }
            return sum;
        }

        // He helped the checks before the Sleeper Agent phase and holds back since.
        private double holdBack(int player) {
            val sleeper = memory.sleeperAgentTurn();
            if (sleeper == null) {
                return 0;
            }
            val before = memory.checks().stream().filter(check -> check.turn() < sleeper).toList();
            val after = memory.checks().stream().filter(check -> check.turn() >= sleeper && check.ended()).toList();
            if (before.size() < 2 || after.size() < 2) {
                return 0;
            }
            val helpedBefore = before.stream().mapToInt(check -> check.cardsIn(player)).average().orElse(0);
            val helpedAfter = after.stream().mapToInt(check -> check.cardsIn(player)).average().orElse(0);
            return helpedBefore >= 1 && helpedAfter < 0.4 * helpedBefore ? weights.holdBack() : 0;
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
                    val weight = card.type() == SkillCardType.INVESTIGATIVE_COMMITTEE ? 2 : 1;
                    sum += decayed(check.turn(), weight * weights.before());
                }
            }
            return sum;
        }

        // He drew a color the check counts in the round before it, and kept out of it while it failed with much at stake.
        private double withheld(int player) {
            double sum = 0;
            val round = game.players().size();
            for (val check : memory.checks()) {
                if (check.result() != SkillCheckResult.FAIL || check.cardsIn(player) > 0 || stakesScale(check) < WITHHELD_STAKES) {
                    continue;
                }
                val colors = check.counted();
                val drawn = memory.draws().stream()
                        .filter(draw -> draw.player() == player && colors.contains(draw.color())
                                && draw.turn() <= check.turn() && draw.turn() > check.turn() - round)
                        .mapToInt(BotMemory.Draw::count)
                        .sum();
                if (drawn >= 2) {
                    sum += decayed(check.turn(), weights.withheld());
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
