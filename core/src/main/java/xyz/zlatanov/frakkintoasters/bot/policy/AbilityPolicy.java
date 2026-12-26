package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PopularInfluenceChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AbusePowerChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.TreatmentGiveEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SetTheAgendaChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.BlindDevotionEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.CommandAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.character.NoOneGetsLeftBehindEvent;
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
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.DogfightEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ExploitAWeaknessEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ForceTheirHandEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CylonActivation;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The character abilities with a choice and their once-per-game uses (agents/bots.md, "Policies"). An optional
 * ability helps its owner's side, so it is used when it does something: a crisis swapped for the average one when it
 * is worse ("Secret Destiny", "Choose a Different Path"), the other section ("Moral Compass") or a pass ("Mysterious
 * Intuition") when it is better, a card taken out of a check or put into it by what its color does there, a Mutiny
 * Card to the player who should have it. A once-per-game ability costs its use: kept before the Sleeper Agent phase for
 * a resource or a decisive check, since the bot may still become a Cylon, and used as soon as it fits after it. Each
 * answer is scored for the seat's side ({@link Scored#proposals}).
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
            FastLearnerIntoCheckEvent.class, SkilledPoliticianChoiceEvent.class, AbusePowerChoiceEvent.class,
            TreatmentGiveEvent.class);
    private static final Set<Class<? extends Event>> DECISIONS = Set.of(ExploitAWeaknessEvent.class,
            DogfightEvent.class, QuickThinkingEvent.class, ForceTheirHandEvent.class, SetTheAgendaChoiceEvent.class);

    // an ability the table doesn't weigh: a little for a daily one, more for a once-per-game one
    private static final double DAILY         = 0.3;
    private static final double ONCE_PER_GAME = 0.9;
    // "Choose a Different Path": the cards the current player discards
    private static final int    DIFFERENT_PATH = 5;
    // "Command Authority": a check's card taken into the hand, and "Manipulative"'s title for a turn
    private static final double TAKEN         = 0.2;
    private static final double TITLE_TURN    = 0.5;
    // "Popular Influence": a card in the President's hand against one played now
    private static final double GIVEN         = 0.6;
    // the stakes at which a card of a check counts as much as BLIND says
    private static final double STAKES        = 3;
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
    // a card drawn, and how much a dear card given away counts
    private static final double CARD          = 0.3;
    private static final double CHEAP         = 0.1;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            return DECISIONS.contains(decide.action()) ? decide(situation, decide.answers()) : List.of();
        }
        val choose = situation.choose();
        if (choose == null) {
            return List.of();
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
                        return List.of();
                    }
                    for (val event : TurnPolicy.candidates(answers.get())) {
                        answered.add(new Scored(at, event, 0));
                    }
                    ability = true;
                }
                case Followup.Single(PlayerDecisionEvent<?> ignored) -> {
                    return List.of();
                }
                case Followup.Single(Event event) -> {
                    val isAbility = isAbility(event.getClass());
                    if (!isAbility && !BASELINES.contains(event.getClass())) {
                        return List.of();
                    }
                    ability |= isAbility;
                    answered.add(Scored.option(at, 0));
                    all.add(event);
                }
                default -> {
                    return List.of();
                }
            }
        }
        if (!ability) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        for (val answer : answered) {
            val event = answer.then() != null ? answer.then()
                    : ((Followup.Single) choose.options().get(answer.option())).event();
            val value = value(situation, outcomes, event, all);
            if (Double.isNaN(value)) {
                return List.of();
            }
            scored.add(new Scored(answer.option(), answer.then(), value, -Miracles.keep(outcomes, event),
                    event instanceof NoOpEvent, false, Miracles.free(event)));
        }
        return Scored.proposals(situation, scored, best -> (best.then() != null ? best.then()
                : ((Followup.Single) choose.options().get(best.option())).event()).getClass().getSimpleName()
                .replace("Event", ""));
    }

    // an ability's event, or one of the choices that come with the abilities
    private static boolean isAbility(Class<?> type) {
        return ActionValues.byName(CharacterAbility.class, type).isPresent() || OTHERS.contains(type);
    }

    private static List<Proposal> decide(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val scored = new ArrayList<Scored>();
        for (val event : TurnPolicy.candidates(answers)) {
            val value = value(situation, outcomes, event, List.of());
            if (!Double.isNaN(value)) {
                scored.add(Scored.submit(event, value).own(-Miracles.keep(outcomes, event)));
            }
        }
        return Scored.proposals(situation, scored, best -> best.then().getClass().getSimpleName().replace("Event", ""));
    }

    /**
     * What the answer does for the humans, without what its once-per-game use costs ({@link Miracles}).
     *
     * @param all the choice's other answers, the baseline among them
     */
    private static double value(Situation situation, Outcomes outcomes, Event event, List<Event> all) {
        return switch (event) {
            case NoOpEvent ignored -> 0;
            case ResolveCrisisCardEvent ignored -> 0;
            case LetCrisisCardStandEvent ignored -> 0;
            case ResolveCrisisSectionEvent ignored -> 0;
            case ChooseCrisisSectionEvent choice -> outcomes.section(choice.card(), choice.section()) - outcomes.value();
            case ForcedDiscardEvent ignored -> 0;
            case ReluctantDiscardEvent ignored -> 0;
            // asked only where the order may matter, which nothing weighs: the noise picks
            case ResolveSkillCheckAbilityEvent ignored -> 0;
            case ActivateRaidersEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.RAIDER);
            case ActivateHeavyRaidersAndCenturionsEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.HEAVY_RAIDER);
            case ActivateCylonBasestarsEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, ShipType.BASESTAR);
            case LaunchRaidersEvent ignored -> -RevealedCylonPolicy.fleet(outcomes, null);
            case ModificationsEvent modifications -> -RevealedCylonPolicy.fleet(outcomes, ships(modifications.activation()));
            case SecretDestinyEvent destiny -> AVERAGE_CRISIS - (outcomes.crisis(destiny.card()) - outcomes.value());
            case ChooseADifferentPathEvent ignored -> outcomes.value(Effect.of(Map.of(Measure.SKILL_CARDS, -DIFFERENT_PATH)),
                    situation.projection().turn().currentPlayer()) - outcomes.value();
            case CommandAuthorityEvent ignored -> taken(situation);
            // the title from a holder the seat doesn't trust above all
            case ManipulativeEvent ignored -> TITLE_TURN * (1 + (situation.projection().players().stream()
                    .filter(player -> player.number() != situation.seat() && outcomes.titles(player.number()) > 0)
                    .mapToDouble(player -> outcomes.cylon(player.number())).max().orElse(0)));
            case NoOneGetsLeftBehindEvent ignored -> outcomes.gain(Measure.FUEL, -1) + outcomes.gain(Measure.POPULATION, 2);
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
            case BlindDevotionEvent devotion -> (counted(situation).contains(devotion.color()) ? -BLIND : BLIND)
                    * Math.min(2, Math.abs(stakes(situation, outcomes)) / STAKES) * (0.5 + CardWorth.need(devotion.color()));
            case FriendsInLowPlacesEvent friends -> -friends.adjustment() * PER_STRENGTH * trust(outcomes, checked(situation));
            case NecessaryStepsEvent steps -> new ActionValues(situation, outcomes).plays().mutiny(steps.given(), null)
                    * (0.5 + outcomes.cylon(steps.drawerPlayerNumber()));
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
            case PopularInfluenceChoiceEvent influence -> popularInfluence(situation, outcomes, influence);
            case SkilledPoliticianChoiceEvent politician -> new ActionValues(situation, outcomes).plays().held(politician.chosen());
            case AbusePowerChoiceEvent abuse -> new ActionValues(situation, outcomes).plays().mutiny(abuse.chosen(), null);
            // his weakest cards, the more so the less he trusts the player he treated
            case TreatmentGiveEvent treatment -> -CHEAP * (2 - trust(outcomes, treatment.targetPlayerNumber()))
                    * treatment.cards().stream().mapToDouble(CardWorth::human).sum();
            case SetTheAgendaChoiceEvent agenda -> setTheAgenda(situation, outcomes, agenda);
            // "Politically Adroit": a card to another player, two drawn for it
            case PoliticallyAdroitEvent adroit -> 2 * CARD - outcomes.cylon(adroit.targetPlayerNumber()) * 2 * CARD
                    - CHEAP * CardWorth.human(adroit.card());
            case HumanDelusionEvent delusion -> delusion.cards() == null ? 0 : delusion.cards().stream()
                    .mapToDouble(card -> strength(situation, outcomes, card)).sum();
            case FastLearnerIntoCheckEvent learner -> learner.cards() == null ? 0 : learner.cards().stream()
                    .mapToDouble(card -> strength(situation, outcomes, card)).sum();
            case LoseResourceEvent lose -> outcomes.gain(ActionValues.measure(lose.resource()), -lose.amount());
            default -> ActionValues.byName(CharacterAbility.class, event)
                    .map(ability -> ability.isMiracle() ? ONCE_PER_GAME : DAILY)
                    .orElse(Double.NaN);
        };
    }

    // "Popular Influence": the better card he plays himself, the other goes to the President, whom he trusts or not. A
    // Cylon keeps the better one from play and gives the worse.
    private static double popularInfluence(Situation situation, Outcomes outcomes, PopularInfluenceChoiceEvent influence) {
        val plays = new ActionValues(situation, outcomes).plays();
        val given = GIVEN * Math.max(0, plays.held(influence.given())) * (1 + trust(outcomes, president(situation))) / 2;
        return situation.playing().cylon() ? given : Math.max(0, plays.held(influence.other())) + given;
    }

    // "Set the Agenda" buries cards of the President's hand: the ones that would do the humans the least
    // good there, which matters less the less he trusts the President.
    private static double setTheAgenda(Situation situation, Outcomes outcomes, SetTheAgendaChoiceEvent agenda) {
        val plays = new ActionValues(situation, outcomes).plays();
        return -agenda.cards().stream().mapToDouble(plays::held).sum() * (1 + trust(outcomes, president(situation))) / 2;
    }

    private static Integer president(Situation situation) {
        return situation.projection().players().stream()
                .filter(player -> player.character() != null
                        && player.character() == situation.projection().titles().president())
                .map(GameProjection.PlayerProjection::number)
                .findFirst()
                .orElse(null);
    }

    // "Command Authority": the check's cards his hand has room for.
    private static double taken(Situation situation) {
        val check = situation.projection().skillCheck();
        if (check == null) {
            return 0;
        }
        val cards = check.matchingPile().size() + check.nonMatchingPile().size();
        val room = Math.max(0, situation.me().handLimit() - situation.me().skillCards().count());
        return TAKEN * Math.min(cards, room);
    }

    // what the check being made is about for the humans: its pass against its fail
    private static double stakes(Situation situation, Outcomes outcomes) {
        val type = coming(situation);
        val hit = checked(situation);
        return type == null ? 0 : outcomes.check(type, SkillCheckResult.PASS, hit)
                - outcomes.check(type, SkillCheckResult.FAIL, hit);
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

    // a Mutiny Card to the player: a human's trouble, a Cylon's tool, but for one who holds the cards he may keep the
    // "Brig", and for one the seat takes for a Cylon a step to it
    private static double mutiny(Outcomes outcomes, int player) {
        if (outcomes.mutinyCardConfines(player)) {
            return -outcomes.mutinyCardOn(player);
        }
        val cylon = outcomes.cylon(player);
        return (1 - cylon) * MUTINY_HUMAN - cylon * MUTINY_CYLON;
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
