package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Deal;
import xyz.zlatanov.frakkintoasters.bot.eval.DeckStats;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectKey;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectTable;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.character.SkillSetOption;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisChooser;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What outcomes are worth to the seat, read once per answer: the humans' position value ({@link PositionValue}) after
 * an effect of the table, a player sent to the "Brig" or "Sickbay" or executed weighed by the chance he is a Cylon,
 * the cost of the cards spent, and what staying hidden is worth to a hidden Cylon.
 */
final class Outcomes {

    // what a Skill Card is worth, in resources at 8, before its strength
    private static final double CARD_WORTH    = 0.15;
    private static final double STRENGTH_UNIT = 6;
    // a Mutiny Card held: a human draws about one every three rounds, and the next sends him to the "Brig"
    private static final double MUTINY_CARD_HELD = 0.6;
    // the same where the next one sends him there: he plays it even at a small loss
    private static final double MUTINY_CARD_LAST = 0.9;
    // the share of his patience from which a hidden Cylon plays safe
    private static final double NEARLY_EXPOSED = 0.8;
    // what another's Mutiny Card costs the humans, of a human's: one holder in a few is a Cylon
    private static final double OTHERS_HELD      = 0.5;
    // the "Brig": his actions spent getting out, one card at most into each check
    static final double         SELF_TO_BRIG     = 3;
    // a player the seat takes for a Cylon is safest in the "Brig": it counts this much more than for anyone, and more
    // again for the Admiral, whose title passes on (rule 4.4.2.3)
    private static final double CONFINED         = 2.5;
    private static final double ADMIRAL_CONFINED = 3.5;
    // a player this little less suspect than the most suspect one is as suspect
    private static final double AS_SUSPECT       = 0.05;
    // a player's hand is guessed by what he drew in this many turns
    private static final int    DRAWS_RECALLED   = 8;
    // a Mutiny Card for one who holds none, a step to the "Brig": this share of it
    private static final double MUTINY_STEP      = 0.3;
    // a discard costs a full hand this share less of the cards the hand limit doesn't take
    private static final double FULL_HAND        = 0.5;
    // a resource below this makes "Major Victory" and "Preventive Policy" worth keeping
    private static final int    SCARCE           = 4;
    // how much less a card counts at the end of the game than at its start
    private static final double LATE_THRIFT   = 0.7;
    private static final int    REVEALED_DRAW = 2;
    // what a Cylon's cards are worth to him against a human's
    private static final double CYLON_CARDS   = 0.5;
    // what staying hidden is worth to a hidden Cylon, in resources at 8
    private static final double HIDDEN_WORTH  = 5;
    // stakes from which a check or a choice is worth being noticed for
    static final double         HIGH_STAKES   = 3;
    // Galactica is destroyed with 6 locations damaged
    private static final int    GALACTICA_DESTROYED = 6;
    // how much more a player counts as a target per title he holds and per Skill Card in his hand
    private static final double TITLE         = 0.75;
    private static final double HAND_CARD     = 0.05;
    // the rounds a distance unit takes, about a jump of 2 every 3 rounds; half as many with a resource at 2 or less
    private static final double ROUNDS_PER_DISTANCE = 1.5;
    private static final int    LOW_RESOURCE  = 2;
    private static final double LOW_FACTOR    = 0.5;
    // New Caprica's phase after its distance (rule 14): the rounds a step of the jump track takes to the return, and
    // those the evacuation takes after it; and how far toward the end the distance to the phase brings the game
    private static final double ROUNDS_PER_SPACE    = 0.7;
    private static final double EVACUATION_ROUNDS   = 2;
    private static final double NEW_CAPRICA_ROUNDS  = JumpPreparation.values().length * ROUNDS_PER_SPACE
            + EVACUATION_ROUNDS;
    private static final double PHASE_SHARE         = 0.7;
    private static final double RETURN_SHARE        = 0.2;

    private final Situation   situation;
    private final Position    position;
    private final EffectTable table = EffectTable.standard();
    private       Suspicion   suspicion;
    private       Optional<Deal> deal;

    Outcomes(Situation situation) {
        this.situation = situation;
        this.position = Position.of(situation.projection());
    }

    Suspicion suspicion() {
        if (suspicion == null) {
            suspicion = Suspicion.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning());
        }
        return suspicion;
    }

    /**
     * The chance that the player plays for the Cylons, as the seat knows it: its own side for itself.
     */
    double cylon(int player) {
        if (player == situation.seat()) {
            return situation.playing().cylon() ? 1 : 0;
        }
        return suspicion().of(player);
    }

    /**
     * Whether the player's word counts: a human goes by his own suspicion, a Cylon by what the table makes of it.
     */
    boolean believes(int player) {
        return (situation.playing().cylon() ? tableCylon(player) : cylon(player)) < situation.tuning().talk().trusted();
    }

    /**
     * Who passes the active check alone, empty where nobody whose word counts says so.
     */
    Optional<Deal> deal() {
        if (deal == null) {
            deal = Deal.of(situation.projection(), situation.memory(), situation.tuning().talk(), this::believes);
        }
        return deal;
    }

    /**
     * The odds of the active check, empty without one.
     */
    Optional<CheckOdds> odds() {
        return CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(), this::cylon,
                this::believes);
    }

    /**
     * The strength those of the players still to put cards into the active check who may be human are expected to add.
     */
    double help(IntPredicate who) {
        return CheckOdds.help(situation.projection(), situation.memory(), situation.seat(), situation.tuning(), this::cylon,
                this::believes, who);
    }

    /**
     * The humans' position value after the effect. A player sent to the "Brig" is as good for the humans when he is a
     * Cylon as it is bad when he is human; "Sickbay" and an execution only cost when he is human. The Mutiny Cards the
     * effect draws are the holder's: one more than he may keep sends him to the "Brig", and the seat's own trip there
     * costs it the actions it spends getting out besides. The cards he discards cost less the fuller his hand.
     *
     * @param hit the player the effect sends somewhere, {@code null} when it sends nobody
     */
    double value(Effect effect, Integer hit) {
        return value(effect, hit, hit);
    }

    /**
     * @param holder the player whose hand the effect's discards and Mutiny Cards are: the table doesn't say whose, and
     *               a crisis section's are mostly its chooser's
     */
    double value(Effect effect, Integer hit, Integer holder) {
        var weighed = effect;
        double own = 0;
        if (holder != null) {
            val cylon = cylon(holder);
            // a row adds up everyone's draws: the holder's is one card, the others' cost their holders
            val drawn = effect.get(Measure.MUTINY_CARDS);
            val his = Math.min(drawn, 1);
            if (his > 0 && overflows(holder, his)) {
                if (holder.equals(hit)) {
                    weighed = weighed.plus(Effect.of(Map.of(Measure.BRIG, 1)));
                } else {
                    own += (1 - 2 * cylon) * (gain(Measure.BRIG, 1) * confinement(holder)
                            - (holder == situation.seat() ? SELF_TO_BRIG : 0));
                }
            } else {
                own -= his * MUTINY_CARD_HELD * (1 - 2 * cylon);
            }
            own -= Math.max(0, drawn - his) * MUTINY_CARD_HELD * OTHERS_HELD;
            weighed = relieved(weighed, holder);
        }
        if (hit != null) {
            val cylon = cylon(hit);
            if (hit == situation.seat()) {
                own -= SELF_TO_BRIG * weighed.get(Measure.BRIG) * (1 - 2 * cylon);
            }
            weighed = weighed
                    .scaled(Measure.BRIG, (1 - 2 * cylon) * confinement(hit))
                    .scaled(Measure.SICKBAY, 1 - cylon)
                    .scaled(Measure.EXECUTED, 1 - cylon);
        }
        return PositionValue.value(position.plus(weighed), situation.tuning().value()) + own;
    }

    /**
     * Whether the seat, a human, takes the player for a Cylon ({@code BotTuning.distrust}), if not surely enough to
     * accuse him.
     */
    boolean distrusts(int player) {
        return situation.playing() == Side.HUMAN && player != situation.seat()
                && !situation.player(player).revealedCylon() && cylon(player) >= situation.tuning().distrust();
    }

    /**
     * The most suspect of the players: whom a human gives a Mutiny Card or sends to the "Brig" or "Sickbay" where he picks
     * somebody, whatever else it does. More than one where he hardly tells them apart, and all of them for a Cylon, who
     * goes by what it does.
     */
    Set<Integer> mostSuspect(Collection<Integer> players) {
        if (situation.playing() != Side.HUMAN) {
            return Set.copyOf(players);
        }
        val most = players.stream().mapToDouble(this::cylon).max().orElse(0);
        return players.stream().filter(player -> cylon(player) >= most - AS_SUSPECT).collect(Collectors.toSet());
    }

    /**
     * Whether the seat, a human, spares the player a Mutiny Card he picks the drawer of: another one who may draw it is
     * more suspect, or it is the seat itself.
     */
    boolean spares(int player) {
        val others = situation.projection().players().stream()
                .filter(other -> other.number() != situation.seat() && other.character() != null
                        && other.character().type() != CharacterType.CYLON_LEADER && !other.revealedCylon())
                .map(PlayerProjection::number)
                .toList();
        return situation.playing() == Side.HUMAN && !others.isEmpty() && !mostSuspect(others).contains(player);
    }

    /**
     * How many times over the "Brig" counts for the player.
     */
    double confinement(int player) {
        if (!distrusts(player)) {
            return 1;
        }
        val character = situation.player(player).character();
        return character != null && character == situation.projection().titles().admiral() ? ADMIRAL_CONFINED
                : CONFINED;
    }

    /**
     * Whether a Mutiny Card for the player is about the "Brig": it sends him there, or the seat distrusts him and wants
     * him nearer to it.
     */
    boolean mutinyCardConfines(int player) {
        return distrusts(player) || overflows(player, 1);
    }

    /**
     * What such a Mutiny Card is worth to the humans: the "Brig" where he holds the cards he may keep, good for a Cylon
     * and bad for a human, a step to it otherwise.
     */
    double mutinyCardOn(int player) {
        val confined = -gain(Measure.BRIG, 1) * confinement(player) * (2 * cylon(player) - 1)
                - (player == situation.seat() ? forSide(SELF_TO_BRIG) : 0);
        return overflows(player, 1) ? confined : MUTINY_STEP * confined;
    }

    // Whether drawing that many Mutiny Cards takes the player past the one he may keep, two for the Mutineer (rules
    // 5.2.3.2 and 5.2.3.3). A revealed Cylon draws none.
    private boolean overflows(int player, double drawn) {
        val projected = situation.player(player);
        return !projected.revealedCylon()
                && projected.mutinyCards().count() + drawn > (projected.mutineer() ? 2 : 1);
    }

    // The cards the effect discards from the hit player's hand: those the hand limit takes at his next discard anyway
    // cost nothing, and the rest less the fuller his hand.
    private Effect relieved(Effect effect, int hit) {
        val player = situation.player(hit);
        val lost = Math.min(-effect.get(Measure.SKILL_CARDS), player.skillCards().count());
        if (lost <= 0 || player.revealedCylon() || player.handLimit() <= 0) {
            return effect;
        }
        val free = Math.min(lost, Math.max(0, player.skillCards().count() + nextDraw(player) - player.handLimit()));
        val fullness = Math.clamp(player.skillCards().count() / (double) player.handLimit(), 0, 1);
        return effect.plus(Effect.of(Map.of(Measure.SKILL_CARDS, free + (lost - free) * FULL_HAND * fullness)));
    }

    double value() {
        return PositionValue.value(position, situation.tuning().value());
    }

    /**
     * How much better the humans stand after the change than now.
     */
    double gain(Measure measure, double delta) {
        return gain(Effect.of(Map.of(measure, delta)));
    }

    double gain(Effect effect) {
        return value(effect, null) - value();
    }

    /**
     * How much better the humans stand with New Caprica's phase changed so: a ship prepared or evacuated, a human off
     * the planet, an occupation force less. Nothing outside the phase.
     */
    double gain(Position.Occupation changed) {
        return gain(changed, Effect.NONE);
    }

    /**
     * The same with an effect besides: the resources of the ships the change destroys.
     */
    double gain(Position.Occupation changed, Effect effect) {
        if (position.occupation() == null) {
            return 0;
        }
        return PositionValue.value(position.with(changed).plus(effect), situation.tuning().value()) - value();
    }

    double check(SkillCheckType type, SkillCheckResult result, Integer hit) {
        val key = EffectKey.check(type, result);
        if (result == SkillCheckResult.PARTIAL_PASS && !table.has(key)) {
            return check(type, SkillCheckResult.FAIL, hit);
        }
        return value(table.effect(key), hit);
    }

    /**
     * The humans' value of each result, in the order pass, partial pass, fail.
     */
    double[] results(SkillCheckType type, Integer hit) {
        return new double[]{check(type, SkillCheckResult.PASS, hit), check(type, SkillCheckResult.PARTIAL_PASS, hit),
                check(type, SkillCheckResult.FAIL, hit)};
    }

    /**
     * The humans' value of each outcome of what rolls the die, from the lowest results up, as the effect table measured
     * it. Null where it measured no outcome of it or another number of them than the roll has, as a nuke on an area
     * without a basestar has.
     *
     * @param hit the player the roll sends somewhere, {@code null} when it sends nobody
     */
    double[] roll(RollSource source, int count, Integer hit) {
        if (source == null || table.has(EffectKey.roll(source, count))) {
            return null;
        }
        val values = new double[count];
        for (int outcome = 0; outcome < count; outcome++) {
            val key = EffectKey.roll(source, outcome);
            if (!table.has(key)) {
                return null;
            }
            values[outcome] = value(table.effect(key), hit);
        }
        return values;
    }

    static double expected(CheckOdds.Odds odds, double[] results) {
        return odds.pass() * results[0] + odds.partialPass() * results[1] + odds.fail() * results[2];
    }

    /**
     * A check not started yet, everyone putting in his share as the seat expects: what the humans expect of it.
     */
    double prospective(SkillCheckType type, Integer hit) {
        val odds = CheckOdds.prospective(type, situation.projection(), situation.tuning(), this::cylon).odds();
        return expected(odds, results(type, hit));
    }

    /**
     * What resolving the Crisis Card is worth to the humans: its check, or the section its chooser picks (the better
     * one from a human, the worse from a Cylon).
     */
    double crisis(CrisisCard card) {
        val hit = situation.projection().turn().currentPlayer();
        if (card.chooser() == null) {
            return prospective(card.skillCheck(), hit);
        }
        val top = section(card, Section.TOP);
        val bottom = section(card, Section.BOTTOM);
        val cylon = chooser(card.chooser()).map(this::cylon).orElse(0.0);
        return (1 - cylon) * Math.max(top, bottom) + cylon * Math.min(top, bottom);
    }

    double section(CrisisCard card, Section section) {
        val hit = situation.projection().turn().currentPlayer();
        if (section == Section.TOP && card.skillCheck() != null) {
            return prospective(card.skillCheck(), hit);
        }
        val holder = card.chooser() == null ? hit : chooser(card.chooser()).orElse(hit);
        return value(table.effect(EffectKey.crisis(card, section)), hit, holder);
    }

    double section(SuperCrisisCard card, Section section) {
        return value(table.effect(EffectKey.superCrisis(card, section)), situation.projection().turn().currentPlayer());
    }

    /**
     * What playing the Super Crisis Card now is expected to do to the humans: its check, or the section its title
     * holder picks.
     */
    double superCrisis(SuperCrisisCard card) {
        if (card.skillCheck() != null) {
            return prospective(card.skillCheck(), situation.projection().turn().currentPlayer());
        }
        val top = section(card, Section.TOP);
        val bottom = section(card, Section.BOTTOM);
        val cylon = chooser(card.chooser()).map(this::cylon).orElse(0.0);
        return (1 - cylon) * Math.max(top, bottom) + cylon * Math.min(top, bottom);
    }

    /**
     * What jumping to the destination does for the humans: its effect and its distance.
     */
    double destination(DestinationCard card) {
        val key = EffectKey.destination(card);
        return table.has(key) ? value(table.effect(key), null) - value() : 0;
    }

    /**
     * What a Super Crisis Card drawn blind costs the humans, on the average of the cards.
     */
    double superCrisisWorth() {
        val now = value();
        double loss = 0;
        for (val card : SuperCrisisCard.values()) {
            loss += now - superCrisis(card);
        }
        return loss / SuperCrisisCard.values().length;
    }

    /**
     * Whether the effect ends the game for the humans: a resource emptied or Galactica destroyed.
     */
    boolean loses(Effect effect) {
        val after = position.plus(effect);
        for (val resource : new Measure[]{Measure.FUEL, Measure.FOOD, Measure.MORALE, Measure.POPULATION}) {
            if (after.level(resource) <= 0) {
                return true;
            }
        }
        return after.level(Measure.GALACTICA_DAMAGE) >= GALACTICA_DESTROYED;
    }

    Position position() {
        return position;
    }

    int titles(int player) {
        val character = situation.player(player).character();
        if (character == null) {
            return 0;
        }
        val titles = situation.projection().titles();
        return (character == titles.president() ? 1 : 0) + (character == titles.admiral() ? 1 : 0)
                + (character == titles.cag() ? 1 : 0);
    }

    /**
     * How much a player counts as the target of an effect: more with each title and with a big hand.
     */
    double importance(int player) {
        return 1 + TITLE * titles(player) + HAND_CARD * situation.player(player).skillCards().count();
    }

    /**
     * The chance the others give the player of being a Cylon, as far as the seat can tell: its exposure for itself, and
     * for a hidden Cylon it knows of, what it gives the players it knows nothing of.
     */
    double tableCylon(int player) {
        if (player == situation.seat()) {
            return suspicion().exposure();
        }
        val known = suspicion().of(player);
        if (known < Suspicion.CERTAIN || situation.player(player).revealedCylon()) {
            return known;
        }
        return situation.projection().players().stream()
                .filter(other -> other.number() != situation.seat() && suspicion().of(other.number()) < Suspicion.CERTAIN)
                .mapToDouble(other -> suspicion().of(other.number()))
                .average()
                .orElse(known);
    }

    /**
     * Whether the seat knows the player to be a Cylon, whom a Cylon never sends to the "Brig" or accuses.
     */
    boolean knownCylon(int player) {
        return player != situation.seat() && suspicion().of(player) >= Suspicion.CERTAIN;
    }

    /**
     * The rounds the game is likely to last: the distance still to go at the fleet's pace, half as many when a resource
     * is low.
     */
    double roundsLeft() {
        val left = Math.max(0, PositionValue.goalDistance(position.objective()) - position.level(Measure.DISTANCE));
        var low = false;
        for (val resource : new Measure[]{Measure.FUEL, Measure.FOOD, Measure.MORALE, Measure.POPULATION}) {
            low |= position.level(resource) <= LOW_RESOURCE;
        }
        return (left * ROUNDS_PER_DISTANCE + phaseRounds()) * (low ? LOW_FACTOR : 1);
    }

    // New Caprica's phase still to play: the jump track to Galactica's return (rule 14.5), then the evacuation.
    private double phaseRounds() {
        if (position.objective() != ObjectiveCard.NEW_CAPRICA) {
            return 0;
        }
        val occupation = position.occupation();
        if (occupation == null) {
            return NEW_CAPRICA_ROUNDS;
        }
        return occupation.away() ? spacesToReturn() * ROUNDS_PER_SPACE + EVACUATION_ROUNDS : EVACUATION_ROUNDS;
    }

    // the steps of the jump track to "Auto Jump", which brings Galactica back
    private double spacesToReturn() {
        return JumpPreparation.values().length - position.level(Measure.JUMP);
    }

    private Optional<Integer> chooser(CrisisChooser chooser) {
        val game = situation.projection();
        val title = switch (chooser) {
            case CURRENT_PLAYER -> null;
            case PRESIDENT -> game.titles().president();
            case ADMIRAL -> game.titles().admiral();
            case CAG -> game.titles().cag();
        };
        if (chooser == CrisisChooser.CURRENT_PLAYER) {
            return Optional.of(game.turn().currentPlayer());
        }
        return game.players().stream()
                .filter(player -> player.character() != null && Objects.equals(player.character(), title))
                .map(PlayerProjection::number)
                .findFirst();
    }

    /**
     * Whether a hidden Cylon's patience is nearly at its end: the table suspects him almost as much as he lets it.
     */
    boolean nearlyExposed() {
        return suspicion().exposure() >= NEARLY_EXPOSED * situation.tuning().revealPatience();
    }

    /**
     * How far toward its end the game is, 0 to 1: by the rounds it is likely to last, which a low resource cuts short.
     */
    double lateness() {
        val whole = PositionValue.goalDistance(position.objective()) * ROUNDS_PER_DISTANCE
                + (position.objective() == ObjectiveCard.NEW_CAPRICA ? NEW_CAPRICA_ROUNDS : 0);
        return Math.clamp(1 - roundsLeft() / whole, 0, 1);
    }

    /**
     * The chance that another player the seat trusts plays the card, as often as given when he holds it. What he holds
     * is guessed by the size of his hand and the colors he drew lately.
     */
    double playedByTrusted(SkillCardType card, double often) {
        double nobody = 1;
        for (val player : situation.projection().players()) {
            if (player.number() != situation.seat() && !player.revealedCylon()) {
                val holds = 1 - Math.pow(1 - DeckStats.share(card), held(player, card.color()));
                nobody *= 1 - often * (1 - cylon(player.number())) * holds;
            }
        }
        return 1 - nobody;
    }

    private double held(PlayerProjection player, SkillCardColor color) {
        val since = situation.memory().turn() - DRAWS_RECALLED;
        int drawn = 0;
        int ofColor = 0;
        for (val draw : situation.memory().draws()) {
            if (draw.player() == player.number() && draw.turn() > since) {
                drawn += draw.count();
                ofColor += draw.color() == color ? draw.count() : 0;
            }
        }
        return drawn == 0 ? 0 : player.skillCards().count() * (double) ofColor / drawn;
    }

    /**
     * The side's score of a value for the humans: a Cylon plays for the humans' loss.
     */
    double forSide(double humans) {
        return situation.playing().cylon() ? -humans : humans;
    }

    /**
     * What spending these cards costs: their strength and worth by the thrift, more early in the game than late, and
     * nothing for the cards the hand limit takes anyway, his next draw's included: a full hand spends its weakest cards
     * for free, and a strong one for what it is worth above the weak one he keeps in its place.
     */
    double cost(List<SkillCard> cards) {
        return cost(cards, Integer.MAX_VALUE);
    }

    /**
     * What spending these cards costs one who keeps only that many of his hand: a Cylon who reveals discards down to 3.
     */
    double cost(List<SkillCard> cards, int kept) {
        return cost(cards, kept, SkillCard::value);
    }

    // By the strength each card counts at: one below 0 costs nothing.
    private double cost(List<SkillCard> cards, int kept, ToIntFunction<SkillCard> strength) {
        val me = situation.me();
        val free = Math.max(0, Math.max(me.skillCards().count() + nextDraw(me) - me.handLimit(),
                me.skillCards().count() - kept));
        val spent = cards.stream().map(strength::applyAsInt).collect(Collectors.toCollection(ArrayList::new));
        val held = (me.skillCards().cards() == null ? cards : me.skillCards().cards()).stream()
                .map(strength::applyAsInt).sorted(Comparator.reverseOrder()).toList();
        double cost = 0;
        int replaced = 0;
        for (int i = 0; i < held.size(); i++) {
            val gone = spent.remove(held.get(i));
            if (i < held.size() - free && gone) {
                cost += worth(held.get(i));
                replaced++;
            } else if (i >= held.size() - free && !gone && replaced > 0) {
                // he keeps this one now, which the limit would have taken
                cost -= worth(held.get(i));
                replaced--;
            }
        }
        val thrift = situation.tuning().thrift() * (1 - LATE_THRIFT * progress());
        return cost * thrift * (situation.playing().cylon() ? CYLON_CARDS : 1);
    }

    private static double worth(int strength) {
        return strength < 0 ? 0 : CARD_WORTH * (1 + strength / STRENGTH_UNIT);
    }

    /**
     * What discarding these cards by choice costs: their worth by the strength a discard counts them at, and a Mutiny
     * Card for a "Bait" or a "Dradis Contact" among them (rule 10.2.1).
     */
    double discardCost(List<SkillCard> cards) {
        return cost(cards, Integer.MAX_VALUE, this::discardStrength)
                + (cards.stream().anyMatch(Outcomes::drawsMutinyCard) ? mutinyCardDrawn() : 0);
    }

    /**
     * The strength a discard counts the card at (agents/bots.md, "CardsPolicy"): -1 for a human's Treachery of some
     * strength, which only counts against the checks, so that it goes before any other card; the cards whose ability
     * the board makes worth more than their strength say at that; any other at its own.
     */
    int discardStrength(SkillCard card) {
        if (situation.playing() == Side.HUMAN && card.type().color() == SkillCardColor.TREACHERY && card.value() > 0) {
            return -1;
        }
        return switch (card.type()) {
            case ESTABLISH_NETWORK -> 3;
            case QUICK_THINKING -> 1;
            case REPAIR -> damagedLocations();
            case JURY_RIGGED, SUPPORT_THE_PEOPLE -> card.value() + 1;
            case MAJOR_VICTORY -> card.value() + (position.level(Measure.MORALE) < SCARCE ? 2 : 0);
            case PREVENTIVE_POLICY -> card.value() + (Stream.of(Measure.FUEL, Measure.FOOD, Measure.MORALE,
                    Measure.POPULATION).anyMatch(resource -> position.level(resource) < SCARCE) ? 2 : 0);
            default -> card.value();
        };
    }

    // what "Repair" may repair: Galactica's damaged locations, and Pegasus' while she isn't destroyed
    private int damagedLocations() {
        val pegasus = situation.projection().pegasus();
        val pegasusDamage = pegasus == null || pegasus.destroyed() ? 0 : position.level(Measure.PEGASUS_DAMAGE);
        return (int) (position.level(Measure.GALACTICA_DAMAGE) + pegasusDamage);
    }

    static boolean drawsMutinyCard(SkillCard card) {
        return card != null && (card.type() == SkillCardType.BAIT || card.type() == SkillCardType.DRADIS_CONTACT);
    }

    /**
     * What a Mutiny Card drawn costs the seat: the "Brig" at once when he already holds the cards he may keep, one, two
     * for the Mutineer (rules 5.2.3.2 and 5.2.3.3), otherwise the chance the next one sends him there. A revealed Cylon
     * draws none.
     */
    double mutinyCardDrawn() {
        if (situation.me().revealedCylon()) {
            return 0;
        }
        return drawsIntoBrig() ? SELF_TO_BRIG : MUTINY_CARD_HELD;
    }

    /**
     * Whether a Mutiny Card the seat draws sends it to the "Brig": a bot never chooses that by its own action.
     */
    boolean drawsIntoBrig() {
        return overflows(situation.seat(), 1);
    }

    /**
     * Whether discarding these cards by choice sends the seat to the "Brig": a "Bait" or a "Dradis Contact" among them
     * draws the Mutiny Card.
     */
    boolean discardsIntoBrig(List<SkillCard> cards) {
        return cards.stream().anyMatch(Outcomes::drawsMutinyCard) && drawsIntoBrig();
    }

    /**
     * What playing a Mutiny Card the seat holds frees him from: the "Brig" its next draw may bring.
     */
    double mutinyCardPlayed() {
        return situation.me().revealedCylon() ? 0 : drawsIntoBrig() ? MUTINY_CARD_LAST : MUTINY_CARD_HELD;
    }

    /**
     * How full the seat's hand is, from 0 to 1 at its hand limit.
     */
    double fullness() {
        val me = situation.me();
        return me.handLimit() <= 0 ? 1 : Math.clamp(me.skillCards().count() / (double) me.handLimit(), 0, 1);
    }

    // the Skill Cards the player draws at his next Receive Skills step: 1 in "Sickbay" and on the "Resurrection Ship"
    // (rules 9.3, 9.5), 2 for a revealed Cylon
    private static int nextDraw(PlayerProjection player) {
        if (player.character() == null) {
            return 0;
        }
        if (player.location() == Location.SICKBAY || player.location() == Location.RESURRECTION_SHIP) {
            return 1;
        }
        return player.revealedCylon() ? REVEALED_DRAW
                : player.character().skillSet().stream().mapToInt(SkillSetOption::count).sum();
    }

    // how far the fleet is toward its final jump, 0 to 1; at New Caprica the distance brings it to the phase, the
    // jump track to the return, and the evacuation the rest
    double progress() {
        val distance = Math.clamp(position.level(Measure.DISTANCE) / PositionValue.goalDistance(position.objective()), 0, 1);
        if (position.objective() != ObjectiveCard.NEW_CAPRICA) {
            return distance;
        }
        val occupation = position.occupation();
        if (occupation == null) {
            return PHASE_SHARE * distance;
        }
        if (!occupation.away()) {
            return PHASE_SHARE + RETURN_SHARE + (1 - PHASE_SHARE - RETURN_SHARE) / 2;
        }
        return PHASE_SHARE + RETURN_SHARE * (1 - spacesToReturn() / JumpPreparation.values().length);
    }

    /**
     * What evidence costs a hidden Cylon: the exposure it adds, valued by his stealth; less where the stakes are high
     * (a decisive check is worth being noticed), more as the end nears.
     *
     * @param evidence what the others read into it, in log-odds
     */
    double exposureCost(double evidence, double stakes) {
        return exposureCost(evidence, stakes, Double.POSITIVE_INFINITY);
    }

    /**
     * What evidence costs a hidden Cylon to whom staying hidden is worth no more than that: one who reveals before
     * anyone acts on it loses only what staying hidden would still have brought him.
     */
    double exposureCost(double evidence, double stakes, double hidden) {
        val now = Math.clamp(suspicion().exposure(), 1e-3, 1 - 1e-3);
        val after = 1 / (1 + Math.exp(-(Math.log(now / (1 - now)) + evidence)));
        val worth = Math.min(HIDDEN_WORTH * (1 + 0.5 * progress()), hidden);
        val weight = situation.tuning().stealth() * worth
                / (1 + Math.max(0, Math.abs(stakes) - HIGH_STAKES) / HIGH_STAKES);
        return weight * (after - now);
    }
}
