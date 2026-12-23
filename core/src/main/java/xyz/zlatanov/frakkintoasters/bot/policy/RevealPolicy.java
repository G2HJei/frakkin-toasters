package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectKey;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectTable;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDecreaseJumpTrackEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerPlaceCenturionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerReduceMoraleEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseBattlestarDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.DeckProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Cylon reveal (agents/bots.md, "Policies"): a hidden Cylon stays hidden, where his sabotage does the most, and
 * reveals at his Action step only once the humans have found him out (he is exposed, a human saw his card, an
 * accusation sent him to the "Brig", or he can't leave it otherwise) or where his power hurts the humans badly: it wins
 * the game, sends a second human to the "Brig", takes a resource that is already low. He then takes his power when it
 * hurts the humans, and an execution shows his weakest card, since the others go on to a human.
 */
public final class RevealPolicy implements Policy {

    public static final String NAME = "reveal";

    // the harm a round brings: a revealed Cylon's at "Caprica" or the "Cylon Fleet", a hidden one's sabotage
    private static final double REVEALED_RATE = 0.5;
    private static final double HIDDEN_RATE   = 1;
    // A power worth revealing for, in resources at 8: morale from 2 to 1, Galactica's locations damaged twice with one
    // damaged already, a second titled human to the "Brig". Anything less he gives up for his sabotage.
    static final double         SIGNIFICANT   = 4;
    // a human sent to the "Brig" or "Sickbay" counts this much more for each other human there: fewer hands for the
    // checks and fewer actions
    private static final double CONFINED      = 0.5;
    // he means to reveal soon from this share of his patience, or of a power worth revealing for
    private static final double SOON          = 0.8;
    // how much longer each title he can misuse keeps him hidden
    private static final double TITLE_HOLD    = 0.5;
    // the chance to leave the "Brig" by its check below which he reveals to leave it
    private static final double NO_WAY_OUT    = 0.25;
    // revealing right before a Cylon he knows of, who follows him: two powers in a row
    private static final double PARTNER_NEXT  = 1;
    // what the Treachery cards drawn with his power are worth
    private static final double TREACHERY     = 0.5;
    // the jump track's position from which one step back delays a jump
    private static final int    JUMP_NEAR     = 3;
    private static final double JUMP_DELAY    = 1.5;
    // the Galactica damage tokens: 6 locations, the others resources; he resolves 2 of up to 5 drawn
    private static final int    LOCATION_TOKENS = 6;
    private static final int    RESOLVED      = 2;
    // the events of an accusation that sent him to the "Brig"
    private static final List<Class<? extends Event>> ACCUSATIONS = List.of(AdmiralsQuartersEvent.class,
            ArrestOrderEvent.class, ChooseCharacterForBrigEvent.class);

    @Override
    public String name() {
        return NAME;
    }

    /**
     * @param card the card to reveal, {@code null} to stay hidden
     */
    record Verdict(LoyaltyCard card, String reason) {

        boolean reveals() {
            return card != null;
        }
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val events = singleEvents(situation);
        if (!events.isEmpty() && events.stream().allMatch(event -> event instanceof ChooseGalacticaDamageTokensEvent
                || event instanceof ChooseBattlestarDamageTokensEvent)) {
            return damageTokens(situation, events);
        }
        if (!events.isEmpty() && events.stream().allMatch(RevealCylonOnExecutionEvent.class::isInstance)) {
            return execution(situation, events);
        }
        val power = powerOption(events);
        if (power != null) {
            return Optional.of(new Proposal(new BotMove.Choose(power, null), "the power"));
        }
        if (situation.playing() != Side.HIDDEN_CYLON) {
            return Optional.empty();
        }
        val reveals = reveals(situation);
        if (reveals.events().isEmpty()) {
            return Optional.empty();
        }
        val verdict = verdict(situation, new Outcomes(situation), reveals.cards());
        if (verdict.reveals()) {
            val event = new RevealCylonEvent(situation.seat(), verdict.card());
            val move = reveals.option() == null
                    ? new BotMove.Submit(event)
                    : new BotMove.Choose(reveals.option(), event);
            return Optional.of(new Proposal(move, verdict.reason()));
        }
        return hold(situation, verdict.reason());
    }

    // The events of a choice's options, each a single one; empty for anything else.
    private static List<Event> singleEvents(Situation situation) {
        if (situation.choose() == null) {
            return List.of();
        }
        val events = new ArrayList<Event>();
        for (val option : situation.choose().options()) {
            if (!(option instanceof Followup.Single(Event event))) {
                return List.of();
            }
            events.add(event);
        }
        return events;
    }

    // The "may" of a power that hurts the humans whatever the state: he takes it.
    private static Integer powerOption(List<Event> events) {
        if (events.size() != 2 || events.stream().noneMatch(NoOpEvent.class::isInstance)) {
            return null;
        }
        for (int option = 0; option < events.size(); option++) {
            val event = events.get(option);
            if (event instanceof CylonPowerReduceMoraleEvent || event instanceof CylonPowerDamageGalacticaEvent
                    || event instanceof CylonPowerDecreaseJumpTrackEvent || event instanceof CylonPowerPlaceCenturionEvent) {
                return option;
            }
        }
        return null;
    }

    private record Reveals(Integer option, List<Event> events) {

        List<LoyaltyCard> cards() {
            return events.stream().map(event -> ((RevealCylonEvent) event).card()).toList();
        }
    }

    // The reveals listed now: in the Action step's decision, or in the decision of the option that asks it.
    private static Reveals reveals(Situation situation) {
        if (situation.decide() != null) {
            return new Reveals(null, reveals(situation.decide().answers()));
        }
        if (situation.choose() != null) {
            for (int option = 0; option < situation.choose().options().size(); option++) {
                val answers = situation.optionAnswers(option);
                if (answers.isPresent() && !reveals(answers.get()).isEmpty()) {
                    return new Reveals(option, reveals(answers.get()));
                }
            }
        }
        return new Reveals(null, List.of());
    }

    private static List<Event> reveals(LegalAnswers answers) {
        return answers.events().stream().filter(RevealCylonEvent.class::isInstance).toList();
    }

    /**
     * Whether the hidden Cylon reveals now, and with which card.
     *
     * @param cards the "You Are a Cylon" cards he may reveal
     */
    static Verdict verdict(Situation situation, Outcomes outcomes, List<LoyaltyCard> cards) {
        val weighing = weigh(situation, outcomes, cards);
        if (weighing.card() == null) {
            return new Verdict(null, "nothing to reveal");
        }
        if (weighing.atOnce() != null) {
            return new Verdict(weighing.card(), weighing.atOnce());
        }
        val power = weighing.power();
        return power + outcomes.noise() >= SIGNIFICANT
                ? new Verdict(weighing.card(), String.format(Locale.ROOT, "the power costs the humans %.1f", power))
                : new Verdict(null, String.format(Locale.ROOT, "a power of %.1f", power));
    }

    /**
     * What staying hidden is worth to the hidden Cylon beyond revealing at his next Action step: nothing where he would
     * reveal then anyway, all of it where he has nothing to reveal.
     *
     * @param cards the "You Are a Cylon" cards he may reveal
     */
    static double stayingHidden(Situation situation, Outcomes outcomes, List<LoyaltyCard> cards) {
        val weighing = weigh(situation, outcomes, cards);
        if (weighing.card() == null) {
            return Double.POSITIVE_INFINITY;
        }
        return weighing.atOnce() != null || weighing.power() >= SIGNIFICANT ? 0
                : Math.max(0, weighing.hidden() - weighing.revealed());
    }

    /**
     * Whether the hidden Cylon means to reveal soon: the table nearly has him, or his power nearly pays for it.
     */
    static boolean revealsSoon(Situation situation, Outcomes outcomes) {
        val cards = situation.me().loyaltyCards().cards();
        if (cards == null) {
            return false;
        }
        val weighing = weigh(situation, outcomes, cards.stream().filter(LoyaltyCard::isCylon).toList());
        return weighing.card() != null && (weighing.atOnce() != null || weighing.power() >= SOON * SIGNIFICANT
                || outcomes.suspicion().exposure() >= SOON * situation.tuning().revealPatience());
    }

    /**
     * The reveal weighed: the card he would reveal and what its power costs the humans, the reason he reveals at once,
     * and what revealing does against staying hidden for the rest of the game.
     */
    private record Weighing(LoyaltyCard card, String atOnce, double power, double revealed, double hidden) {
    }

    private static Weighing weigh(Situation situation, Outcomes outcomes, List<LoyaltyCard> cards) {
        val inBrig = situation.me().location() == Location.BRIG;
        LoyaltyCard best = null;
        double power = Double.NEGATIVE_INFINITY;
        for (val card : cards) {
            val harm = inBrig ? 0 : power(situation, outcomes, card);
            if (best == null || harm > power) {
                best = card;
                power = harm;
            }
        }
        if (best == null) {
            return new Weighing(null, null, 0, 0, 0);
        }
        if (!inBrig && wins(situation, outcomes, best)) {
            return new Weighing(best, "it wins now", power, 0, 0);
        }
        if (inBrig) {
            val leave = leaveTheBrig(situation, outcomes);
            if (leave != null) {
                return new Weighing(best, leave, power, 0, 0);
            }
        }
        val exposure = outcomes.suspicion().exposure();
        if (exposure >= situation.tuning().revealPatience()) {
            return new Weighing(best, String.format(Locale.ROOT, "exposed, %.0f%%", 100 * exposure), power, 0, 0);
        }
        if (seen(situation, outcomes)) {
            return new Weighing(best, "his card was seen", power, 0, 0);
        }
        val titles = outcomes.titles(situation.seat());
        val rounds = outcomes.roundsLeft();
        val superCrisis = superCrisisLeft(situation) ? outcomes.superCrisisWorth() : 0;
        val revealed = power + superCrisis + REVEALED_RATE * rounds + (partnerNext(situation, outcomes) ? PARTNER_NEXT : 0);
        val hidden = HIDDEN_RATE * rounds * (1 + TITLE_HOLD * titles) * (1 - exposure);
        return new Weighing(best, null, power, revealed, hidden);
    }

    /**
     * What the card's power costs the humans now.
     */
    static double power(Situation situation, Outcomes outcomes, LoyaltyCard card) {
        val now = outcomes.value();
        return switch (card) {
            case CYLON_DAMAGE_GALACTICA -> {
                val damage = galacticaDamage(situation, outcomes);
                yield damage == null ? 0 : now - outcomes.value(damage, null);
            }
            case CYLON_DECREASE_JUMP_TRACK -> (now - outcomes.value(effect(card), null))
                    * (outcomes.position().level(Measure.JUMP) >= JUMP_NEAR ? JUMP_DELAY : 1);
            case CYLON_DRAW_TREACHERY_CARDS -> TREACHERY;
            case CYLON_SEND_TO_BRIG, CYLON_SEND_TO_SICKBAY -> target(situation, outcomes, card);
            default -> now - outcomes.value(effect(card), null);
        };
    }

    private static Effect effect(LoyaltyCard card) {
        return EffectTable.standard().effect(EffectKey.reveal(card));
    }

    // The "Brig" or "Sickbay" for the human who counts most, more with other humans there already.
    private static double target(Situation situation, Outcomes outcomes, LoyaltyCard card) {
        val kind = card == LoyaltyCard.CYLON_SEND_TO_BRIG ? TargetPolicy.Kind.BRIG : TargetPolicy.Kind.SICKBAY;
        val place = card == LoyaltyCard.CYLON_SEND_TO_BRIG ? Location.BRIG : Location.SICKBAY;
        val confined = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && !player.revealedCylon()
                        && player.location() == place && !outcomes.knownCylon(player.number()))
                .mapToDouble(player -> 1 - outcomes.cylon(player.number()))
                .sum();
        double harm = 0;
        for (val player : situation.projection().players()) {
            if (player.number() == situation.seat() || player.revealedCylon() || player.location() == null
                    || player.location().area() != LocationsArea.GALACTICA || player.location() == Location.BRIG
                    || player.location() == Location.SICKBAY || outcomes.knownCylon(player.number())) {
                continue;
            }
            val hits = List.of(TargetPolicy.Hit.of(player.number(), kind));
            harm = Math.max(harm, -TargetPolicy.humans(situation, outcomes, hits, outcomes::cylon));
        }
        return harm * (1 + CONFINED * confined);
    }

    // Whether the power ends the game: morale to 0, Galactica destroyed.
    private static boolean wins(Situation situation, Outcomes outcomes, LoyaltyCard card) {
        return switch (card) {
            case CYLON_REDUCE_MORALE -> outcomes.loses(effect(card));
            case CYLON_DAMAGE_GALACTICA -> {
                val damage = galacticaDamage(situation, outcomes);
                yield damage != null && outcomes.loses(damage);
            }
            default -> false;
        };
    }

    /**
     * The worst 2 of the Galactica damage tokens he would draw, all the locations left and the resource tokens the
     * pile holds besides; {@code null} without tokens.
     */
    private static Effect galacticaDamage(Situation situation, Outcomes outcomes) {
        val size = situation.projection().decks().stream()
                .filter(deck -> deck.deck() == DeckId.GALACTICA_DAMAGE)
                .mapToInt(DeckProjection::size)
                .findFirst()
                .orElse(0);
        if (size == 0) {
            return null;
        }
        val damaged = (int) outcomes.position().level(Measure.GALACTICA_DAMAGE);
        val locations = Math.max(0, LOCATION_TOKENS - damaged);
        val resources = Math.max(0, size - locations);
        Effect worst = null;
        double lowest = Double.POSITIVE_INFINITY;
        for (int location = 0; location <= Math.min(RESOLVED, locations); location++) {
            val resource = Math.min(RESOLVED - location, resources);
            val deltas = new EnumMap<Measure, Integer>(Measure.class);
            deltas.put(Measure.GALACTICA_DAMAGE, location);
            if (resource >= 1) {
                deltas.put(Measure.FUEL, -1);
            }
            if (resource >= 2) {
                deltas.put(Measure.FOOD, -1);
            }
            val effect = Effect.of(deltas);
            val value = outcomes.value(effect, null);
            if (value < lowest) {
                lowest = value;
                worst = effect;
            }
        }
        return worst;
    }

    // In the "Brig" he reveals to leave it where an accusation sent him, where its check is beyond him, or once he
    // spent a turn there.
    private static String leaveTheBrig(Situation situation, Outcomes outcomes) {
        val seat = situation.seat();
        val confinement = situation.memory().confinements().reversed().stream()
                .filter(each -> each.player() == seat && each.location() == Location.BRIG)
                .findFirst();
        if (confinement.isPresent()) {
            val accused = confinement.get().causes().stream().anyMatch(ACCUSATIONS::contains)
                    && confinement.get().actors().stream().anyMatch(actor -> actor != seat);
            if (accused) {
                return "accused into the Brig";
            }
            val turns = situation.projection().turn().number() - confinement.get().turn();
            if (turns >= situation.projection().players().size()) {
                return "a turn in the Brig";
            }
        }
        val odds = CheckOdds.prospective(SkillCheckType.BRIG, situation.projection(), situation.tuning(),
                outcomes::cylon).odds();
        val chance = odds.pass() * (1 - outcomes.suspicion().exposure());
        return chance < NO_WAY_OUT ? String.format(Locale.ROOT, "no way out of the Brig, %.0f%%", 100 * chance) : null;
    }

    // A player who isn't his partner saw his "You Are a Cylon" card.
    private static boolean seen(Situation situation, Outcomes outcomes) {
        return situation.memory().looksAtMe().stream()
                .anyMatch(look -> look.card().isCylon() && !outcomes.knownCylon(look.looker()));
    }

    private static boolean superCrisisLeft(Situation situation) {
        return situation.projection().decks().stream()
                .filter(deck -> deck.deck() == DeckId.SUPER_CRISIS)
                .anyMatch(deck -> deck.size() > 0 || deck.discarded());
    }

    // The next player is a hidden Cylon he knows of, who can reveal right after him.
    private static boolean partnerNext(Situation situation, Outcomes outcomes) {
        val next = situation.seat() % situation.projection().players().size() + 1;
        return outcomes.knownCylon(next) && !situation.player(next).revealedCylon();
    }

    // Staying hidden: the turn's answer, a neutral action where one is listed (TurnPolicy.neutralFirst); where the turn
    // has none, the first listed answer but the reveal, acting before staying. A random answer let half his actions go
    // where the choice was to act or stay.
    private static Optional<Proposal> hold(Situation situation, String reason) {
        val turn = new TurnPolicy().propose(situation);
        if (turn.isPresent() && !revealing(situation, turn.get().move())) {
            return Optional.of(new Proposal(turn.get().move(), "hidden: " + reason));
        }
        if (situation.decide() != null) {
            val event = Answers.first(withoutReveals(situation.decide().answers()));
            return event == null ? Optional.empty()
                    : Optional.of(new Proposal(new BotMove.Submit(event), "hidden: " + reason));
        }
        val options = situation.choose().options();
        // an option whose only answer is the reveal is no way to stay hidden
        val picked = Answers.stableOrder(options).stream()
                .filter(each -> !situation.dead(each))
                .filter(each -> situation.optionAnswers(each).map(answers -> !withoutReveals(answers).isEmpty()).orElse(true))
                .min(Comparator.comparing(each -> options.get(each) instanceof Followup.Single(NoOpEvent ignored)));
        if (picked.isEmpty()) {
            return Optional.empty();
        }
        val then = situation.optionAnswers(picked.get())
                .map(answers -> Answers.first(withoutReveals(answers)))
                .orElse(null);
        return Optional.of(new Proposal(new BotMove.Choose(picked.get(), then), "hidden: " + reason));
    }

    private static boolean revealing(Situation situation, BotMove move) {
        return switch (move) {
            case BotMove.Submit(var event) -> event instanceof RevealCylonEvent;
            case BotMove.Choose(int option, var then) -> then instanceof RevealCylonEvent
                    || situation.choose().options().get(option) instanceof Followup.Single(RevealCylonEvent ignored)
                    || then == null && situation.optionAnswers(option).map(answers -> withoutReveals(answers).isEmpty())
                    .orElse(false);
            default -> false;
        };
    }

    private static LegalAnswers withoutReveals(LegalAnswers answers) {
        return new LegalAnswers(
                answers.events().stream().filter(event -> !(event instanceof RevealCylonEvent)).toList(),
                answers.shapes().stream().filter(shape -> !(shape.example() instanceof RevealCylonEvent)).toList());
    }

    // The execution shows the card whose power he lost least, a choice among his "You Are a Cylon" cards: the others go
    // on to a human, who becomes a Cylon and can use them.
    private static Optional<Proposal> execution(Situation situation, List<Event> events) {
        val outcomes = new Outcomes(situation);
        Integer weakest = null;
        double least = Double.POSITIVE_INFINITY;
        for (int option = 0; option < events.size(); option++) {
            if (situation.dead(option)) {
                continue;
            }
            val power = power(situation, outcomes, ((RevealCylonOnExecutionEvent) events.get(option)).card());
            if (power < least) {
                least = power;
                weakest = option;
            }
        }
        return weakest == null ? Optional.empty()
                : Optional.of(new Proposal(new BotMove.Choose(weakest, null), "the weakest power"));
    }

    // "Damage Galactica": the 2 tokens that hurt the humans most, Pegasus' too.
    private static Optional<Proposal> damageTokens(Situation situation, List<Event> events) {
        val outcomes = new Outcomes(situation);
        Integer worst = null;
        double lowest = Double.POSITIVE_INFINITY;
        for (int option = 0; option < events.size(); option++) {
            if (situation.dead(option)) {
                continue;
            }
            val deltas = new EnumMap<Measure, Integer>(Measure.class);
            for (val token : galacticaResolved(events.get(option))) {
                val measure = switch (token) {
                    case FUEL -> Measure.FUEL;
                    case FOOD -> Measure.FOOD;
                    default -> Measure.GALACTICA_DAMAGE;
                };
                deltas.merge(measure, measure == Measure.GALACTICA_DAMAGE ? 1 : -1, Integer::sum);
            }
            if (events.get(option) instanceof ChooseBattlestarDamageTokensEvent battlestar
                    && !battlestar.pegasusResolved().isEmpty()) {
                deltas.merge(Measure.PEGASUS_DAMAGE, battlestar.pegasusResolved().size(), Integer::sum);
            }
            val value = outcomes.value(Effect.of(deltas), null);
            if (value < lowest) {
                lowest = value;
                worst = option;
            }
        }
        return worst == null ? Optional.empty()
                : Optional.of(new Proposal(new BotMove.Choose(worst, null), "the worst tokens"));
    }

    private static List<GalacticaDamage> galacticaResolved(Event event) {
        return switch (event) {
            case ChooseGalacticaDamageTokensEvent galactica -> galactica.resolved();
            case ChooseBattlestarDamageTokensEvent battlestar -> battlestar.galacticaResolved();
            default -> List.of();
        };
    }
}
