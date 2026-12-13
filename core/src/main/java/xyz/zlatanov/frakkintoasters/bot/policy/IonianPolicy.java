package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ally.EncounterAllyEvent;
import xyz.zlatanov.frakkintoasters.event.ally.PlaceTraumaOnAllyEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseCrossroadsResultEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseTrialEliminationEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.PlayCrossroadsTokenEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.CrossroadsSeat;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.DISTURBING_VISION;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.THE_OPERA_HOUSE;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

/**
 * The Ionian Nebula's decisions (rules 7.5, 8.3.6, 15), first policies that read the tokens the seat knows. The Trial
 * counts a human's antagonistic tokens against him and a Cylon's benevolent ones (rule 15.4.1), so each side sheds
 * those; an encounter with a benevolent token gives an ally's upper result, which helps the humans.
 */
public final class IonianPolicy implements Policy {

    public static final String NAME = "ionian";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide != null) {
            val events = decide.answers().events();
            if (decide.action() == EncounterAllyEvent.class) {
                return submit(events, EncounterAllyEvent.class, event -> encounter(situation, event),
                        "the ally its token helps");
            }
            if (decide.action() == PlaceTraumaOnAllyEvent.class) {
                return submit(events, PlaceTraumaOnAllyEvent.class, event -> event.token() == helping(situation) ? 1 : 0,
                        "the token that helps its side");
            }
            if (decide.action() == PlayCrossroadsTokenEvent.class) {
                return submit(events, PlayCrossroadsTokenEvent.class, event -> play(situation, event.token()),
                        "sheds a token the Trial counts against it");
            }
            if (decide.action() == DiscardTraumaEvent.class) {
                return submit(events, DiscardTraumaEvent.class,
                        event -> event.tokens().stream().filter(token -> token == counted(situation)).count(),
                        "sheds the tokens the Trial counts against it");
            }
            return Optional.empty();
        }
        val choose = situation.choose();
        if (choose == null) {
            return Optional.empty();
        }
        val discard = mayDiscard(situation);
        if (discard.isPresent()) {
            return discard;
        }
        val outcomes = new Outcomes(situation);
        return choose(situation, choice -> switch (choice) {
            case ChooseCrossroadsResultEvent result -> result.result() == result(situation) ? 1 : 0;
            // the President eliminates the tied human he most suspects, a Cylon the one most likely human
            case ChooseTrialEliminationEvent pick -> {
                val suspicion = outcomes.cylon(pick.eliminatedPlayerNumber());
                if (!situation.playing().cylon()) {
                    yield suspicion;
                }
                yield pick.eliminatedPlayerNumber() == situation.seat() ? -2 : -suspicion;
            }
            // "The Opera House"'s 3 more tokens go to the player the side would see eliminated
            case CrossroadsTargetEvent target when target.card() == THE_OPERA_HOUSE -> situation.playing().cylon()
                    ? -outcomes.cylon(target.targetPlayerNumber())
                    : outcomes.cylon(target.targetPlayerNumber());
            default -> Double.NaN;
        });
    }

    // A discard it may make or pass ("Perjury"'s upper result): made while it holds a token the Trial counts against it.
    private static Optional<Proposal> mayDiscard(Situation situation) {
        val options = situation.choose().options();
        for (int option = 0; option < options.size(); option++) {
            if (options.get(option) instanceof Followup.Single(PlayerDecisionEvent<?> decision)
                    && decision.action() == DiscardTraumaEvent.class && !situation.dead(option)) {
                val counted = counted(situation);
                val holds = situation.me().trauma().cards().stream().anyMatch(token -> token == counted);
                for (int pass = 0; pass < options.size() && !holds; pass++) {
                    if (options.get(pass) instanceof Followup.Single(NoOpEvent ignored)) {
                        return Optional.of(new Proposal(new BotMove.Choose(pass, null), "keeps its tokens"));
                    }
                }
                return Optional.of(new Proposal(new BotMove.Choose(option, null),
                        "sheds a token the Trial counts against it"));
            }
        }
        return Optional.empty();
    }

    private static TraumaToken counted(Situation situation) {
        return situation.playing().cylon() ? BENEVOLENT : ANTAGONISTIC;
    }

    private static TraumaToken helping(Situation situation) {
        return situation.playing().cylon() ? ANTAGONISTIC : BENEVOLENT;
    }

    // An ally with a token the seat placed: the kind that helps its side is sought, the other avoided.
    private static double encounter(Situation situation, EncounterAllyEvent event) {
        val ionian = situation.projection().ionianNebula();
        if (ionian == null) {
            return 0;
        }
        return ionian.allies().stream()
                .filter(ally -> ally.card() == event.card() && ally.token() != null)
                .mapToDouble(ally -> ally.token() == helping(situation) ? 1 : -1)
                .findFirst()
                .orElse(0);
    }

    // The token the Trial counts against it, unless the result it gives costs its side dearly.
    private static double play(Situation situation, TraumaToken token) {
        if (token == dear(situation, myCard(situation))) {
            return -1;
        }
        return token == counted(situation) ? 1 : 0;
    }

    // The result a seat without a token picks: the upper one for a human, the lower for a Cylon, unless it is dear.
    private static TraumaToken result(Situation situation) {
        val preferred = situation.playing().cylon() ? ANTAGONISTIC : BENEVOLENT;
        if (preferred != dear(situation, myCard(situation))) {
            return preferred;
        }
        return preferred == BENEVOLENT ? ANTAGONISTIC : BENEVOLENT;
    }

    /**
     * The result that costs the seat's side dearly, or null: "Disturbing Vision"'s lower one executes the Admiral, and
     * "The Opera House"'s upper one makes its holder draw 3 tokens of either kind where its lower one does nothing.
     */
    private static TraumaToken dear(Situation situation, CrossroadsCard card) {
        if (card == THE_OPERA_HOUSE) {
            return BENEVOLENT;
        }
        return card == DISTURBING_VISION && !situation.playing().cylon() ? ANTAGONISTIC : null;
    }

    private static CrossroadsCard myCard(Situation situation) {
        val ionian = situation.projection().ionianNebula();
        if (ionian == null || ionian.crossroads() == null) {
            return null;
        }
        return ionian.crossroads().seats().stream()
                .filter(seat -> seat.playerNumber() == situation.seat())
                .map(CrossroadsSeat::card)
                .findFirst()
                .orElse(null);
    }

    private static <T extends Event> Optional<Proposal> submit(List<Event> events, Class<T> type, ToDoubleFunction<T> score,
                                                                String reason) {
        T best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (val event : events) {
            if (type.isInstance(event) && score.applyAsDouble(type.cast(event)) > most) {
                best = type.cast(event);
                most = score.applyAsDouble(best);
            }
        }
        return best == null ? Optional.empty() : Optional.of(new Proposal(new BotMove.Submit(best), reason));
    }

    // The best option whose event the score knows; NaN marks an option it doesn't.
    private static Optional<Proposal> choose(Situation situation, ToDoubleFunction<Event> score) {
        val options = situation.choose().options();
        Integer best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (int option = 0; option < options.size(); option++) {
            if (options.get(option) instanceof Followup.Single(Event event) && !situation.dead(option)) {
                val value = score.applyAsDouble(event);
                if (!Double.isNaN(value) && value > most) {
                    best = option;
                    most = value;
                }
            }
        }
        return best == null ? Optional.empty()
                : Optional.of(new Proposal(new BotMove.Choose(best, null), "the Ionian Nebula's pick"));
    }
}
