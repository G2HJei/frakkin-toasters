package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.action.MovementAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.GrantedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.action.ViperActivationRoundEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.LeaveBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ProtectTheFleetEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The turn's movement and action (agents/bots.md, "Policies"): every listed answer scored by {@link ActionValues}, the
 * movement by the best action at its destination less the Skill Card a move between ships costs, so the move carries
 * the action it is for, and picked for the seat's side ({@link Scored#best}). The Cylon locations, the "Brig" and the
 * accusations are the policies before this one's.
 */
public final class TurnPolicy implements Policy {

    public static final String NAME = "turn";

    static final Set<Class<? extends Event>> TURN_ACTIONS = Set.of(ActionEvent.class, MoveEvent.class,
            MovementAbilityEvent.class, ActivateViperEvent.class, ActivateUnmannedViperEvent.class,
            GrantedViperActivationEvent.class, LaunchViperEvent.class, LeaveBrigEvent.class, ProtectTheFleetEvent.class);

    // A bot takes an action, an extra one too, rather than let it go: an action that spends no card counts this much
    // more than the pass. One that spends a card doesn't, so a card is kept rather than spent on little.
    private static final double ACT          = 0.25;
    // the action at the location the bot moved to this turn counts this much more, more again where the move cost a card:
    // it moved for it
    private static final double PLANNED      = 0.3;
    private static final double PLANNED_PAID = 0.6;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        if (situation.decide() != null) {
            return turnAction(situation.decide().action())
                    ? decide(situation, situation.decide().answers()) : Optional.empty();
        }
        return situation.choose() == null ? Optional.empty() : choose(situation);
    }

    private static Optional<Proposal> decide(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val values = new ActionValues(situation, outcomes);
        val scored = new ArrayList<Scored>();
        for (val event : candidates(answers)) {
            val value = values.of(event);
            if (!Double.isNaN(value)) {
                scored.add(Scored.submit(event, value + planned(situation, event)));
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(reason(best)));
    }

    // The action the bot moved for: the one at the location it moved to in this turn and stands at.
    private static double planned(Situation situation, Event event) {
        val moved = situation.memory().moved();
        if (moved == null || moved.turn() != situation.memory().turn()
                || situation.projection().turn().currentPlayer() != situation.seat()
                || situation.me().location() != moved.to()
                || !(event instanceof LocationEvent action) || action.location() != moved.to()) {
            return 0;
        }
        return moved.paid() ? PLANNED_PAID : PLANNED;
    }

    // An action that spends no card: a card's play, a move between ships, the "Engine Room" and a Personal Goal's
    // discards do.
    private static boolean free(Event event) {
        return switch (event) {
            case NoOpEvent ignored -> false;
            case SkillCardEvent ignored -> false;
            case QuorumCardEvent ignored -> false;
            case MutinyCardEvent ignored -> false;
            case EngineRoomEvent ignored -> false;
            case MoveEvent move -> move.discardCard() == null;
            case RevealPersonalGoalEvent goal -> goal.discards() == null || goal.discards().isEmpty();
            default -> true;
        };
    }

    private static Optional<Proposal> choose(Situation situation) {
        val options = situation.choose().options();
        // staying keeps the action where he stands for the Action step; where the choice offers the action itself (a
        // granted "movement or action"), staying lets it go
        val movement = options.stream().anyMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && (d.action() == MoveEvent.class || d.action() == MovementAbilityEvent.class))
                && options.stream().noneMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && d.action() == ActionEvent.class);
        for (val option : options) {
            if (!turnOption(option)) {
                return Optional.empty();
            }
        }
        // the pass lets an action go
        val letGo = options.stream().anyMatch(option -> option instanceof Followup.Single(NoOpEvent ignored))
                && options.stream().anyMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && d.action() == ActionEvent.class);
        val outcomes = new Outcomes(situation);
        val values = new ActionValues(situation, outcomes);
        val here = values.location(situation.me().location());
        val scored = new ArrayList<Scored>();
        for (int at = 0; at < options.size(); at++) {
            if (situation.dead(at)) {
                continue;
            }
            switch (options.get(at)) {
                case Followup.Single(NoOpEvent ignored) -> scored.add(Scored.option(at, movement ? here : 0));
                case Followup.Single(PlayerDecisionEvent<?> ignored) -> {
                    val answers = situation.optionAnswers(at);
                    if (answers.isEmpty()) {
                        continue;
                    }
                    for (val event : candidates(answers.get())) {
                        val value = values.of(event);
                        if (!Double.isNaN(value)) {
                            // a movement ability takes the place of the move: the action is then where he stands
                            scored.add(new Scored(at, event, (event instanceof MovementAbilityEvent ? value + here : value)
                                    + (letGo && free(event) ? ACT : 0) + planned(situation, event)));
                        }
                    }
                }
                case Followup.Single(Event event) -> scored.add(Scored.option(at, values.of(event)));
                case Followup.AllOf(List<Followup> each) -> scored.add(Scored.option(at, each.stream()
                        .mapToDouble(single -> single instanceof Followup.Single(Event event)
                                && !(event instanceof ViperActivationRoundEvent) ? values.of(event) : 0)
                        .sum()));
                default -> {
                }
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(reason(best)));
    }

    // An option of the turn: staying, a turn's decision, or grants.
    private static boolean turnOption(Followup option) {
        return switch (option) {
            case Followup.Single(NoOpEvent ignored) -> true;
            case Followup.Single(PlayerDecisionEvent<?> decision) -> turnAction(decision.action());
            case Followup.Single(GrantEvent ignored) -> true;
            case Followup.Single(Event event) -> turnAction(event.getClass());
            // grants, or a viper's activation with the round's next one
            case Followup.AllOf(List<Followup> each) -> !each.isEmpty() && (each.stream()
                    .allMatch(single -> single instanceof Followup.Single(GrantEvent ignored)) || each.stream()
                    .allMatch(single -> single instanceof Followup.Single(Event event)
                            && (event instanceof ViperActivationRoundEvent || turnAction(event.getClass()))));
            default -> false;
        };
    }

    // a turn's action, or one of its kinds (a location's action taken from afar is a "CommandEvent" decision)
    private static boolean turnAction(Class<?> action) {
        return TURN_ACTIONS.stream().anyMatch(type -> type.isAssignableFrom(action));
    }

    /**
     * The listed answers, and each shaped one: a Skill Card pick filled with its cheapest cards, any other the engine's
     * example, since a filled shape only fits the pick's bounds and not the card's rule ("Authorization of Brutal
     * Force" takes 3 raiders when there are).
     */
    static List<Event> candidates(LegalAnswers answers) {
        val events = new ArrayList<>(answers.events());
        for (val shape : answers.shapes()) {
            events.add(shape.pick() instanceof Pick.SkillCardPick
                    ? Answers.fillOrExample(answers, shape, Answers.cheapest(shape.pick(), shape.pick().min()))
                    : shape.example());
        }
        return events;
    }

    private static String reason(Scored best) {
        return best.then() == null ? "stays" : best.then().getClass().getSimpleName().replace("Event", "");
    }
}
