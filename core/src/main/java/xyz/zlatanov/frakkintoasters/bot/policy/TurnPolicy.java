package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.DrawQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedLocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ConsolidatePowerEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.DiscardHeldQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchReservesEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.NegotiationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PopularInfluenceEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.PresidentTitleActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PresidentsOfficeEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.QuorumChamberEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.TacticalPlotEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ResearchLabEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.DatastreamEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEvent;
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
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The turn's movement and action (agents/bots.md, "Policies"): every listed answer scored by {@link ActionValues}, the
 * movement by the best action at its destination less the Skill Card a move between ships costs, so the move is made for
 * the action, which the Action step then takes when it is one of the three highest. Where no action is worth moving for,
 * the seat goes where another's "Executive Order" would serve it. The Cylon locations, the "Brig" and the
 * accusations are the policies before this one's.
 */
public final class TurnPolicy implements Policy {

    public static final String NAME = "turn";

    static final Set<Class<? extends Event>> TURN_ACTIONS = Set.of(ActionEvent.class, MoveEvent.class,
            MovementAbilityEvent.class, ActivateViperEvent.class, ActivateUnmannedViperEvent.class,
            GrantedViperActivationEvent.class, LaunchViperEvent.class, LeaveBrigEvent.class, ProtectTheFleetEvent.class,
            // the second step of the "Quorum Chamber", and the next location of "Organized"
            DrawQuorumCardEvent.class, OrganizedLocationEvent.class);

    // A bot takes an action, an extra one too, rather than let it go: an action that spends no card counts this much
    // more than the pass. One that spends a card doesn't, so a card is kept rather than spent on little.
    private static final double ACT          = 0.25;
    // A viper's activation is taken rather than let go when it does anything: a move toward its target alone is worth
    // little of what it will do there
    private static final double ON_ITS_WAY   = 0.01;
    // a Piloting card that attacks counts this much more than the fighter's plain attack it replaces
    private static final double PILOTING_FIRST = 0.05;
    // a hidden Cylon's neutral actions: the draws, the looks and the cards whose good for the humans isn't sure (a
    // Quorum Card by the board, CardPlays.neutral)
    private static final List<Class<? extends Event>> NEUTRAL_ACTIONS = List.of(ResearchLabEvent.class,
            PresidentsOfficeEvent.class, QuorumChamberEvent.class, TacticalPlotEvent.class, CaptainsCabinEvent.class,
            HybridTankEvent.class, DatastreamEvent.class, PresidentTitleActionEvent.class, DrawQuorumCardEvent.class, MutinyCardEvent.class,
            LaunchScoutEvent.class, ConsolidatePowerEvent.class, PopularInfluenceEvent.class);
    private static final Set<Location> NEUTRAL_LOCATIONS = Set.of(Location.RESEARCH_LAB, Location.PRESIDENTS_OFFICE,
            Location.QUORUM_CHAMBER, Location.TACTICAL_PLOT, Location.CAPTAINS_CABIN, Location.HYBRID_TANK,
            Location.DATASTREAM);

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        if (situation.decide() != null) {
            return turnAction(situation.decide().action())
                    ? decide(situation, situation.decide().answers()) : List.of();
        }
        return situation.choose() == null ? List.of() : choose(situation);
    }

    private static List<Proposal> decide(Situation situation, LegalAnswers answers) {
        val outcomes = new Outcomes(situation);
        val values = new ActionValues(situation, outcomes);
        val scored = new ArrayList<Scored>();
        for (val event : candidates(answers, outcomes::discardStrength)) {
            val value = values.of(event);
            if (!Double.isNaN(value)) {
                scored.add(new Scored(-1, event, value + word(situation, values, event, value), values.own(event),
                        event instanceof NoOpEvent, planned(situation, values, event), free(outcomes, event)));
            }
        }
        return tricks(situation, outcomes) ? Scored.unseen(situation, scored, TurnPolicy::reason)
                : Scored.proposals(situation, neutralFirst(situation, values, preferred(values, scored, List.of()),
                List.of(), false), TurnPolicy::reason);
    }

    // Asked for with a promise, the order is the human's to keep it with, as long as that does the humans any good.
    private static double word(Situation situation, ActionValues values, Event event, double value) {
        return value > 0 && promised(situation, values, event) ? situation.tuning().talk().orders().word() : 0;
    }

    private static boolean promised(Situation situation, ActionValues values, Event event) {
        val order = situation.memory().order();
        return order != null && order.target() == situation.seat() && order.promise() != null && !order.kept()
                && situation.playing() == Side.HUMAN && OrderUse.keeps(order.promise(), event, situation, values);
    }

    /**
     * Whether the seat is a hidden Cylon with the order he asked for right before the turn he reveals in: he uses it
     * against the humans.
     */
    static boolean tricks(Situation situation, Outcomes outcomes) {
        val order = situation.memory().order();
        return order != null && order.target() == situation.seat() && situation.memory().request(situation.seat()) != null
                && OrderTalk.trick(situation, outcomes);
    }

    /**
     * The most harm to the humans an action asked now does.
     */
    static double harm(Situation situation, Outcomes outcomes) {
        val values = new ActionValues(situation, outcomes);
        final Stream<LegalAnswers> answers = situation.decide() != null ? Stream.of(situation.decide().answers())
                : IntStream.range(0, situation.choose() == null ? 0 : situation.choose().options().size())
                .mapToObj(situation::optionAnswers).flatMap(Optional::stream);
        return answers.flatMap(each -> candidates(each, outcomes::discardStrength).stream())
                .mapToDouble(event -> -values.of(event)).filter(harm -> !Double.isNaN(harm)).max().orElse(0);
    }

    /**
     * An escort where one is listed rather than a launch, and a pilot's Piloting card that attacks with his own fighter
     * ("Maximum Firepower", "Full Throttle") rather than the fighter's plain attack: the best such card takes the
     * attack's place, worth at least what the attack was.
     */
    private static List<Scored> preferred(ActionValues values, List<Scored> scored, List<Followup> options) {
        var kept = scored;
        if (kept.stream().anyMatch(score -> !Double.isNaN(score.value()) && escorts(eventOf(score, options)))) {
            kept = kept.stream().filter(score -> !launches(eventOf(score, options))).toList();
        }
        val attacks = kept.stream().filter(score -> values.ownAttack(eventOf(score, options))).toList();
        val attack = attacks.stream().mapToDouble(Scored::value).filter(value -> !Double.isNaN(value)).max();
        val card = kept.stream()
                .filter(score -> !Double.isNaN(score.value()) && values.pilotsAttack(eventOf(score, options)))
                .max(Comparator.comparingDouble(Scored::value));
        if (attack.isEmpty() || card.isEmpty()) {
            return kept;
        }
        val instead = new ArrayList<Scored>();
        for (val score : kept) {
            if (score == card.get()) {
                instead.add(score.worth(Math.max(score.value(), attack.getAsDouble() + PILOTING_FIRST), score.own()));
            } else if (!attacks.contains(score)) {
                instead.add(score);
            }
        }
        return instead;
    }

    // the event a score answers with: its own, or the option's where the option is one
    private static Event eventOf(Scored score, List<Followup> options) {
        if (score.then() != null) {
            return score.then();
        }
        if (score.option() >= 0 && score.option() < options.size()
                && options.get(score.option()) instanceof Followup.Single(Event event)
                && !(event instanceof PlayerDecisionEvent<?>)) {
            return event;
        }
        return null;
    }

    private static boolean escorts(Event event) {
        val activation = ActionValues.activationOf(event);
        return activation != null && activation.escortCivilianShipId() != null;
    }

    // an unmanned viper's launch: a pilot's own launch puts no extra viper in space
    private static boolean launches(Event event) {
        val activation = ActionValues.activationOf(event);
        return activation != null && activation.launchLocation() != null || event instanceof LaunchReservesEvent
                || event instanceof LaunchViperEvent launch && launch.pilot() == null;
    }

    // The action the bot moved for: the one of the location it moved to in this turn and stands at, or its repair with a
    // "Repair" in hand where it is damaged; none where it went without an action worth it there (ActionValues.LOW).
    // Also what he promised for an "Executive Order", and the roll he asked "Strategic Planning" for and gets it.
    private static boolean planned(Situation situation, ActionValues values, Event event) {
        if (promised(situation, values, event) || Boolean.TRUE.equals(values.offered(SkillCardType.STRATEGIC_PLANNING))
                && values.lift(event) >= situation.tuning().talk().orders().lift()) {
            return true;
        }
        val here = situation.me().location();
        if (here == null || !movedTo(situation, here) || values.location(here) < ActionValues.LOW) {
            return false;
        }
        return event instanceof LocationEvent action && action.location() == here
                || event instanceof RepairEvent repair && (repair.viperIds() == null || repair.viperIds().isEmpty());
    }

    /**
     * Whether the seat moved to the location in its turn now and stands there.
     */
    static boolean movedTo(Situation situation, Location location) {
        val moved = situation.memory().moved();
        return moved != null && moved.turn() == situation.memory().turn() && moved.to() == location
                && situation.projection().turn().currentPlayer() == situation.seat()
                && situation.me().location() == location;
    }

    // An action that spends no card: a card's play, a move between ships, the "Engine Room" and a Personal Goal's
    // discards do.
    private static boolean spendsNoCard(Event event) {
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

    // neither a card nor a once-per-game use
    private static boolean free(Outcomes outcomes, Event event) {
        return spendsNoCard(event) && Miracles.keep(outcomes, event) == 0;
    }

    private static List<Proposal> choose(Situation situation) {
        val options = situation.choose().options();
        // staying keeps the action where he stands for the Action step; where the choice offers the action itself (a
        // granted "movement or action"), staying lets it go
        val movement = options.stream().anyMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && (d.action() == MoveEvent.class || d.action() == MovementAbilityEvent.class))
                && options.stream().noneMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && d.action() == ActionEvent.class);
        for (val option : options) {
            if (!turnOption(option)) {
                return List.of();
            }
        }
        // the pass lets an action go
        val letGo = options.stream().anyMatch(option -> option instanceof Followup.Single(NoOpEvent ignored))
                && options.stream().anyMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && d.action() == ActionEvent.class);
        val activation = !letGo && !movement
                && options.stream().anyMatch(option -> option instanceof Followup.Single(NoOpEvent ignored))
                && options.stream().anyMatch(option -> option instanceof Followup.Single(PlayerDecisionEvent<?> d)
                && (d.action() == ActivateViperEvent.class || d.action() == ActivateUnmannedViperEvent.class));
        val outcomes = new Outcomes(situation);
        val values = new ActionValues(situation, outcomes);
        val here = values.location(situation.me().location());
        val leaves = ActionValues.sickbay(situation.me().location()) && !situation.me().revealedCylon()
                && situation.projection().turn().currentPlayer() != situation.seat()
                && (movement || options.stream().anyMatch(TurnPolicy::moves));
        val tricks = tricks(situation, outcomes);
        val twice = !leaves && options.stream().anyMatch(TurnPolicy::twoActions) && (values.actsHere() || tricks);
        val scored = new ArrayList<Scored>();
        for (int at = 0; at < options.size(); at++) {
            // two actions are always better than a move and one, but for him who has none where he stands
            if (situation.dead(at) || twice && !twoActions(options.get(at))) {
                continue;
            }
            // ordered out of "Sickbay" he moves, whatever he could do there: he draws his cards at his turn
            if (leaves && (twoActions(options.get(at))
                    || movement && options.get(at) instanceof Followup.Single(NoOpEvent ignored))) {
                continue;
            }
            switch (options.get(at)) {
                case Followup.Single(NoOpEvent ignored) -> scored.add(movement ? Scored.option(at, here) : Scored.pass(at));
                // the Quorum Card "Popular Influence" left him goes unplayed
                case Followup.Single(DiscardHeldQuorumCardEvent ignored) -> scored.add(Scored.pass(at));
                case Followup.Single(PlayerDecisionEvent<?> ignored) -> {
                    val answers = situation.optionAnswers(at);
                    if (answers.isEmpty()) {
                        continue;
                    }
                    for (val event : candidates(answers.get(), outcomes::discardStrength)) {
                        val value = values.of(event);
                        if (!Double.isNaN(value)) {
                            // a movement ability takes the place of the move: the action is then where he stands
                            scored.add(new Scored(at, event, (event instanceof MovementAbilityEvent ? value + here : value)
                                    + word(situation, values, event, value) + (letGo && spendsNoCard(event) ? ACT : 0),
                                    values.own(event), false, planned(situation, values, event),
                                    (letGo || activation && value > ON_ITS_WAY) && free(outcomes, event)));
                        }
                    }
                }
                case Followup.Single(Event event) -> scored.add(Scored.option(at, values.of(event)).own(values.own(event)));
                case Followup.AllOf(List<Followup> each) -> scored.add(Scored.option(at, each.stream()
                        .mapToDouble(single -> single instanceof Followup.Single(Event event)
                                && !(event instanceof ViperActivationRoundEvent) ? values.of(event) : 0)
                        .sum()));
                default -> {
                }
            }
        }
        if (tricks) {
            return Scored.unseen(situation, scored, TurnPolicy::reason);
        }
        val answers = movement ? unplanned(situation, values, scored) : scored;
        return Scored.proposals(situation, neutralFirst(situation, values, preferred(values, answers, options), options,
                movement), TurnPolicy::reason);
    }

    // the two actions of an "Executive Order"
    private static boolean twoActions(Followup option) {
        return option instanceof Followup.AllOf(List<Followup> each) && each.size() == 2 && each.stream()
                .allMatch(single -> single instanceof Followup.Single(GrantEvent grant)
                        && grant.grant() == GrantEvent.Grant.ACTION);
    }

    // the movement and the action of an "Executive Order"
    private static boolean moves(Followup option) {
        return option instanceof Followup.AllOf(List<Followup> each) && each.stream()
                .anyMatch(single -> single instanceof Followup.Single(GrantEvent grant)
                        && grant.grant() == GrantEvent.Grant.MOVE);
    }

    /**
     * The movement where no action is worth moving or staying for: every place by what another's "Executive Order" would
     * have the seat do there, less what the move itself costs.
     */
    private static List<Scored> unplanned(Situation situation, ActionValues values, List<Scored> scored) {
        val playing = situation.playing();
        if (playing == Side.REVEALED_CYLON
                || scored.stream().anyMatch(score -> score.value() >= ActionValues.LOW)) {
            return scored;
        }
        return scored.stream().map(score -> switch (score.then()) {
            case MoveEvent move when move.destination() != null -> score.worth(score.value()
                    - values.location(move.destination()) + values.orderSpot(move.destination()), score.own());
            case null -> score.worth(values.orderSpot(situation.me().location()), score.own());
            default -> score;
        }).toList();
    }

    /**
     * A hidden Cylon's answers: the neutral ones where any is listed, an action that draws him cards or does the humans
     * no sure good, and the move to one, that harm the humans in no way they see. His cover, without the help.
     */
    private static List<Scored> neutralFirst(Situation situation, ActionValues values, List<Scored> scored,
                                             List<Followup> options, boolean movement) {
        if (situation.playing() != Side.HIDDEN_CYLON) {
            return scored;
        }
        val neutral = scored.stream()
                .filter(score -> score.value() >= 0 && neutral(situation, values, score, options, movement)
                        || excusable(score))
                .toList();
        return neutral.isEmpty() ? scored : neutral;
    }

    // the harm he can pass off as a bad card or a mistake (ActionValues.own)
    private static boolean excusable(Scored score) {
        return score.then() instanceof MutinyCardEvent || score.then() instanceof NegotiationEvent && score.value() < 0;
    }

    private static boolean neutral(Situation situation, ActionValues values, Scored score, List<Followup> options,
                                   boolean movement) {
        if (score.then() != null) {
            return neutral(values, score.then());
        }
        if (score.option() < 0 || score.option() >= options.size()) {
            return false;
        }
        return switch (options.get(score.option())) {
            // staying keeps the neutral action where he stands
            case Followup.Single(NoOpEvent ignored) -> movement && situation.me().location() != null
                    && NEUTRAL_LOCATIONS.contains(situation.me().location());
            case Followup.Single(Event event) -> neutral(values, event);
            default -> false;
        };
    }

    static boolean neutral(ActionValues values, Event event) {
        if (event instanceof QuorumCardEvent card) {
            return values.plays().neutral(card);
        }
        if (event instanceof MoveEvent move) {
            return move.destination() != null && NEUTRAL_LOCATIONS.contains(move.destination());
        }
        return NEUTRAL_ACTIONS.stream().anyMatch(type -> type.isInstance(event));
    }

    // An option of the turn: staying, a turn's decision, or grants.
    private static boolean turnOption(Followup option) {
        return switch (option) {
            case Followup.Single(NoOpEvent ignored) -> true;
            case Followup.Single(PlayerDecisionEvent<?> decision) -> turnAction(decision.action());
            case Followup.Single(GrantEvent ignored) -> true;
            case Followup.Single(DiscardHeldQuorumCardEvent ignored) -> true;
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
        return candidates(answers, SkillCard::value);
    }

    // the turn's picks are the cards it pays: the cheapest by the strength a discard counts them at
    static List<Event> candidates(LegalAnswers answers, ToIntFunction<SkillCard> strength) {
        val events = new ArrayList<>(answers.events());
        for (val shape : answers.shapes()) {
            events.add(shape.pick() instanceof Pick.SkillCardPick
                    ? Answers.fillOrExample(answers, shape, Answers.cheapest(shape.pick(), shape.pick().min(), strength))
                    : shape.example());
        }
        return events;
    }

    private static String reason(Scored best) {
        return best.then() == null ? "stays" : best.then().getClass().getSimpleName().replace("Event", "");
    }
}
