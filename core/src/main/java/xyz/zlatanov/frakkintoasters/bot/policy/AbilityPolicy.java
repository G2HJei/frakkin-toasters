package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PopularInfluenceChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.BlindDevotionEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerIntoCheckEvent;
import xyz.zlatanov.frakkintoasters.event.character.HumanDelusionEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEvent;
import xyz.zlatanov.frakkintoasters.event.character.ModificationsEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.NecessaryStepsEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReluctantDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.LetCrisisCardStandEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.DogfightEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ExploitAWeaknessEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ForceTheirHandEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CylonActivation;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The character abilities with a choice and their once-per-game uses (agents/bots.md, "Policies"). An optional
 * ability helps its owner's side, so it is used when it does something: a crisis swapped for the average one when it
 * is worse ("Secret Destiny", "Choose a Different Path"), the other section ("Moral Compass") or a pass ("Mysterious
 * Intuition") when it is better, a card taken out of a check or put into it by what its color does there, a Mutiny
 * Card to the player who should have it. A once-per-game ability costs its use: kept before the Sleeper Agent phase for
 * a resource or a decisive check, since the bot may still become a Cylon, and used as soon as it fits after it. Each
 * answer is picked for the seat's side ({@link Scored#best}).
 */
public final class AbilityPolicy implements Policy {

    public static final String NAME = "ability";

    // the plain alternatives the abilities are offered beside: what happens without them
    private static final Set<Class<? extends Event>> BASELINES = Set.of(NoOpEvent.class, ResolveCrisisCardEvent.class, LetCrisisCardStandEvent.class,
            ResolveCrisisSectionEvent.class, ChooseCrisisSectionEvent.class, ForcedDiscardEvent.class,
            ActivateRaidersEvent.class, ActivateHeavyRaidersAndCenturionsEvent.class, ActivateCylonBasestarsEvent.class,
            LaunchRaidersEvent.class, ReluctantDiscardEvent.class);
    // choices among events that aren't abilities but come with them
    private static final Set<Class<? extends Event>> OTHERS = Set.of(ResolveSkillCheckAbilityEvent.class,
            SendToSickbayEvent.class, PopularInfluenceChoiceEvent.class, LoseResourceEvent.class,
            FastLearnerIntoCheckEvent.class);
    private static final Set<Class<? extends Event>> DECISIONS = Set.of(ExploitAWeaknessEvent.class,
            DogfightEvent.class, QuickThinkingEvent.class, ForceTheirHandEvent.class, MakePresidentEvent.class);

    // an ability the table doesn't weigh: a little for a daily one, more for a once-per-game one
    private static final double DAILY         = 0.3;
    private static final double ONCE_PER_GAME = 0.6;
    // what a once-per-game use costs, before the Sleeper Agent phase and after it
    private static final double KEEP_EARLY    = 1.2;
    private static final double KEEP_LATE     = 0.2;
    // a fresh Crisis Card's value for the humans, on average
    private static final double AVERAGE_CRISIS = -0.8;
    // what a strength point in a check is worth, of the check's stakes
    private static final double PER_STRENGTH  = 0.15;
    // what a strength point is worth beyond the result it brings: the margin against what may still change it
    private static final double MARGIN        = 0.02;
    // a Mutiny Card in a human's hand, and in a Cylon's
    private static final double MUTINY_HUMAN  = 0.4;
    private static final double MUTINY_CYLON  = 0.2;
    // "Fast Learner"'s three cards, by their need
    private static final double FAST_LEARNER  = 0.5;
    private static final double BLIND         = 0.4;
    private static final double SICKBAY       = 0.3;
    private static final double PRESIDENT     = 0.5;
    // a card drawn, and how much a dear card given away counts
    private static final double CARD          = 0.3;
    private static final double CHEAP         = 0.1;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            return DECISIONS.contains(decide.action()) ? decide(situation, decide.answers()) : Optional.empty();
        }
        val choose = situation.choose();
        if (choose == null) {
            return Optional.empty();
        }
        // each live option with its events: the option's own, or the answers of the decision it asks
        val answered = new ArrayList<Scored>();
        val all = new ArrayList<Event>();
        boolean ability = false;
        for (int at = 0; at < choose.options().size(); at++) {
            if (situation.dead(at)) {
                continue;
            }
            switch (choose.options().get(at)) {
                case Followup.Single(PlayerDecisionEvent<?> decision) when isAbility(decision.action()) -> {
                    val answers = situation.optionAnswers(at);
                    if (answers.isEmpty()) {
                        return Optional.empty();
                    }
                    for (val event : TurnPolicy.candidates(answers.get())) {
                        answered.add(new Scored(at, event, 0));
                    }
                    ability = true;
                }
                case Followup.Single(PlayerDecisionEvent<?> ignored) -> {
                    return Optional.empty();
                }
                case Followup.Single(Event event) -> {
                    val isAbility = isAbility(event.getClass());
                    if (!isAbility && !BASELINES.contains(event.getClass())) {
                        return Optional.empty();
                    }
                    ability |= isAbility;
                    answered.add(Scored.option(at, 0));
                    all.add(event);
                }
                default -> {
                    return Optional.empty();
                }
            }
        }
        if (!ability) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        for (val answer : answered) {
            val event = answer.then() != null ? answer.then()
                    : ((Followup.Single) choose.options().get(answer.option())).event();
            val value = value(situation, outcomes, event, all);
            if (Double.isNaN(value)) {
                return Optional.empty();
            }
            scored.add(new Scored(answer.option(), answer.then(), value));
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(best.then() != null
                ? best.then().getClass().getSimpleName().replace("Event", "")
                : ((Followup.Single) choose.options().get(best.option())).event().getClass().getSimpleName()
                        .replace("Event", "")));
    }

    // an ability's event, or one of the choices that come with the abilities
    private static boolean isAbility(Class<?> type) {
        return ActionValues.byName(CharacterAbility.class, type).isPresent() || OTHERS.contains(type);
    }

    private static Optional<Proposal> decide(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        for (val event : TurnPolicy.candidates(answers)) {
            val value = value(situation, outcomes, event, List.of());
            if (!Double.isNaN(value)) {
                scored.add(Scored.submit(event, value));
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(
                best.then().getClass().getSimpleName().replace("Event", "")));
    }

    /**
     * What the answer does for the humans, its once-per-game use counted against its owner's side.
     *
     * @param all the choice's other answers, the baseline among them
     */
    private static double value(Situation situation, Outcomes outcomes, Event event, List<Event> all) {
        val effect = effect(situation, outcomes, event, all);
        val ability = ActionValues.byName(CharacterAbility.class, event);
        if (Double.isNaN(effect) || ability.isEmpty() || !ability.get().isMiracle()) {
            return effect;
        }
        val keep = keep(situation);
        return situation.playing() == Side.REVEALED_CYLON ? effect + keep : effect - keep;
    }

    /**
     * What a once-per-game use costs its owner: much before the Sleeper Agent phase, since he may still become a Cylon,
     * little after it.
     */
    static double keep(Situation situation) {
        return situation.memory().sleeperAgentPhase() ? KEEP_LATE : KEEP_EARLY;
    }

    private static double effect(Situation situation, Outcomes outcomes, Event event, List<Event> all) {
        return switch (event) {
            case NoOpEvent ignored -> 0;
            case ResolveCrisisCardEvent ignored -> 0;
            case LetCrisisCardStandEvent ignored -> 0;
            case ResolveCrisisSectionEvent ignored -> 0;
            case ChooseCrisisSectionEvent ignored -> 0;
            case ForcedDiscardEvent ignored -> 0;
            case ReluctantDiscardEvent ignored -> 0;
            // the order the abilities resolve in seldom matters: the noise picks
            case ResolveSkillCheckAbilityEvent ignored -> 0;
            case ActivateRaidersEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.RAIDER);
            case ActivateHeavyRaidersAndCenturionsEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.HEAVY_RAIDER);
            case ActivateCylonBasestarsEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.BASESTAR);
            case LaunchRaidersEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, null);
            case ModificationsEvent modifications -> -RevealedCylonPolicy.fleet(outcomes, ships(modifications.activation()));
            case SecretDestinyEvent destiny -> AVERAGE_CRISIS - outcomes.crisis(destiny.card());
            case ChooseADifferentPathEvent path -> AVERAGE_CRISIS - outcomes.crisis(path.card());
            case MoralCompassEvent compass -> outcomes.section(compass.card(), compass.section()) - all.stream()
                    .filter(ResolveCrisisSectionEvent.class::isInstance)
                    .map(ResolveCrisisSectionEvent.class::cast)
                    .findFirst()
                    .map(chosen -> outcomes.section(chosen.card(), chosen.section()))
                    .orElse(0.0);
            case MysteriousIntuitionEvent intuition -> intuition(situation, outcomes, intuition.pass());
            case FastLearnerEvent learner -> FAST_LEARNER * (CardsPolicy.drawWorth(situation, learner.color(), 0)
                    + CardsPolicy.drawWorth(situation, learner.color(), 1) + CardsPolicy.drawWorth(situation, learner.color(), 2));
            // the color counts 0 in the check: good for the humans on a color that counts against it
            case BlindDevotionEvent devotion -> counted(situation).contains(devotion.color()) ? -BLIND : BLIND;
            case FriendsInLowPlacesEvent friends -> -friends.adjustment() * PER_STRENGTH * trust(outcomes, checked(situation));
            case NecessaryStepsEvent steps -> -CardValues.mutinyHarm(steps.given()) * (0.5 + outcomes.cylon(steps.drawerPlayerNumber()));
            case DogfightEvent dogfight -> dogfight.removedCard() == null ? 0
                    : -strength(situation, outcomes, dogfight.removedCard()) - situation.tuning().value().viper();
            case QuickThinkingEvent thinking -> thinking.cardToRemove() == null ? 0
                    : -strength(situation, outcomes, thinking.cardToRemove());
            // "Quick Fix" discards a card of the check: worth what the card did against it
            case QuickFixEvent fix -> -strength(situation, outcomes, fix.card());
            case ForceTheirHandEvent force -> force.skillCard() == null ? -mutiny(outcomes, force.playerNumber())
                    : strength(situation, outcomes, force.skillCard());
            case ExploitAWeaknessEvent exploit -> -mutiny(outcomes, exploit.targetHumanPlayer());
            case SendToSickbayEvent sickbay -> SICKBAY * (outcomes.cylon(sickbay.targetPlayerNumber())
                    - (1 - outcomes.cylon(sickbay.targetPlayerNumber())) * outcomes.importance(sickbay.targetPlayerNumber()));
            case PopularInfluenceChoiceEvent influence -> CardValues.quorum(influence.given());
            // "Politically Adroit": a card to another player, two drawn for it
            case PoliticallyAdroitEvent adroit -> 2 * CARD - outcomes.cylon(adroit.targetPlayerNumber()) * 2 * CARD
                    - CHEAP * CardWorth.human(adroit.card());
            case HumanDelusionEvent delusion -> delusion.cards() == null ? 0 : delusion.cards().stream()
                    .mapToDouble(card -> strength(situation, outcomes, card)).sum();
            case FastLearnerIntoCheckEvent learner -> learner.cards() == null ? 0 : learner.cards().stream()
                    .mapToDouble(card -> strength(situation, outcomes, card)).sum();
            case LoseResourceEvent lose -> outcomes.gain(ActionValues.measure(lose.resource()), -lose.amount());
            // against the President there is, whom a pass keeps
            case MakePresidentEvent president -> PRESIDENT * (trust(situation, outcomes, president.character())
                    - trust(situation, outcomes, situation.projection().titles().president()));
            default -> ActionValues.byName(CharacterAbility.class, event)
                    .map(ability -> ability.isMiracle() ? ONCE_PER_GAME : DAILY)
                    .orElse(Double.NaN);
        };
    }

    // "Mysterious Intuition": the coming check passes or fails outright
    private static double intuition(Situation situation, Outcomes outcomes, boolean pass) {
        val type = coming(situation);
        if (type == null) {
            return Double.NaN;
        }
        val hit = checked(situation);
        return outcomes.check(type, pass ? SkillCheckResult.PASS : SkillCheckResult.FAIL, hit)
                - outcomes.prospective(type, hit);
    }

    // the check being made, or the one the Crisis Card in play is about to ask
    private static SkillCheckType coming(Situation situation) {
        val check = situation.projection().skillCheck();
        if (check != null) {
            return check.type();
        }
        val cards = situation.projection().turn().crisisCards();
        return cards == null || cards.isEmpty() ? null : cards.getLast().skillCheck();
    }

    private static Integer checked(Situation situation) {
        val check = situation.projection().skillCheck();
        if (check != null && check.targetPlayer() != null) {
            return check.targetPlayer();
        }
        return situation.projection().turn().currentPlayer();
    }

    // the colors that count in the check being made: its own and those the cards before it or an ability add
    private static List<?> counted(Situation situation) {
        val check = situation.projection().skillCheck();
        return check == null || check.colors() == null ? List.of() : CheckOdds.counted(check);
    }

    // What the card does for the humans in the check being made: in it, what the result loses without it, and out of it,
    // what the result gains with it, each by the check's odds (exact once the cards are divided), its strength as it
    // counts there (the pile it lies on, "Scientific Research"'s Engineering, "Establish Network"), and a little for
    // the margin. Before the check, its strength by the check's stakes.
    private static double strength(Situation situation, Outcomes outcomes, SkillCard card) {
        val type = coming(situation);
        if (type == null) {
            return 0;
        }
        val hit = checked(situation);
        val active = situation.projection().skillCheck();
        if (active == null) {
            val stakes = outcomes.check(type, SkillCheckResult.PASS, hit) - outcomes.check(type, SkillCheckResult.FAIL, hit);
            val sign = type.skillCheckColors().contains(card.type().color()) ? 1 : -1;
            return sign * card.value() * PER_STRENGTH * stakes;
        }
        val odds = CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(),
                outcomes::cylon).orElseThrow();
        val results = outcomes.results(type, hit);
        val contribution = CheckOdds.strengthIn(active, card);
        val inCheck = active.matchingPile().contains(card) || active.nonMatchingPile().contains(card);
        val with = Outcomes.expected(odds.odds(List.of(), inCheck ? 0 : contribution), results);
        val without = Outcomes.expected(odds.odds(List.of(), inCheck ? -contribution : 0), results);
        return with - without + MARGIN * contribution;
    }

    // a Mutiny Card to the player: a human's trouble, a Cylon's tool
    private static double mutiny(Outcomes outcomes, int player) {
        val cylon = outcomes.cylon(player);
        return (1 - cylon) * MUTINY_HUMAN - cylon * MUTINY_CYLON;
    }

    private static double trust(Situation situation, Outcomes outcomes, Character character) {
        return trust(outcomes, situation.projection().players().stream()
                .filter(player -> player.character() != null && player.character() == character)
                .map(GameProjection.PlayerProjection::number)
                .findFirst()
                .orElse(null));
    }

    private static double trust(Outcomes outcomes, Integer player) {
        return player == null ? 0 : 1 - 2 * outcomes.cylon(player);
    }

    private static ShipType ships(CylonActivation activation) {
        return switch (activation) {
            case ACTIVATE_RAIDERS -> ShipType.RAIDER;
            case LAUNCH_RAIDERS -> null;
            case ACTIVATE_HEAVY_RAIDERS -> ShipType.HEAVY_RAIDER;
            case ACTIVATE_BASESTARS -> ShipType.BASESTAR;
        };
    }
}
