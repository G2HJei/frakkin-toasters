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
                scored.add(Scored.submit(event, value));
            }
        }
        return Scored.best(situation, outcomes, scored).map(best -> best.proposal(reason(best)));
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
                            scored.add(new Scored(at, event, event instanceof MovementAbilityEvent ? value + here : value));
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
