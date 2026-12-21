package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CylonDetectorEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.VisionsEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignArbitratorEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignMissionSpecialistEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignVicePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.ChooseExtraLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.GiveLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.PassMutineerCardEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.SendHumanOnNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;

/**
 * The choice of the player an effect lands on (agents/bots.md, "Policies"): the "Brig", "Sickbay",
 * an execution or a burden for the most suspect, a title or a token for the most trusted, a look at the card that
 * matters most. A human weighs each player by the chance he is a Cylon; a revealed Cylon hits the human who counts
 * most; a hidden Cylon too, as far as the table would have chosen alike, since a choice against its suspicion shows. A
 * Cylon never hits a Cylon he knows of.
 */
public final class TargetPolicy implements Policy {

    public static final String NAME = "target";

    // what a Mutiny Card, the Mutineer card or one more Loyalty Card costs its holder's side
    private static final double BURDEN  = 0.5;
    // what a title or a miracle token is worth to its holder's side
    private static final double TITLE   = 1;
    private static final double MIRACLE = 0.5;
    // what a look at a Loyalty Card is worth: a little for anyone, more the more suspect he is
    private static final double LOOK      = 1;
    private static final double LOOK_BASE = 0.25;
    // what hitting a Cylon he knows of costs a Cylon: more than any target is worth
    private static final double PARTNER = 100;

    @Override
    public String name() {
        return NAME;
    }

    enum Kind {
        BRIG,
        SICKBAY,
        EXECUTED,
        BURDEN,
        BOON,
        LOOK
    }

    /**
     * @param weight what it is worth, at a weight of 1 for the position value's own ("Brig", "Sickbay", execution)
     */
    record Hit(int player, Kind kind, double weight) {

        static Hit of(int player, Kind kind) {
            return new Hit(player, kind, 1);
        }
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val events = events(situation);
        if (events == null) {
            return Optional.empty();
        }
        val hits = new ArrayList<List<Hit>>();
        var targeted = false;
        for (val event : events) {
            val of = hits(situation, event);
            if (of == null) {
                return Optional.empty();
            }
            hits.add(of);
            targeted |= !(event instanceof NoOpEvent);
        }
        if (!targeted) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        val scores = scores(situation, outcomes, hits);
        Integer best = null;
        for (int answer = 0; answer < scores.length; answer++) {
            if (!Double.isNaN(scores[answer]) && (best == null || scores[answer] > scores[best])) {
                best = answer;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        val reason = reason(situation, outcomes, hits.get(best));
        val move = situation.decide() != null
                ? new BotMove.Submit(events.get(best))
                : new BotMove.Choose(best, null);
        return Optional.of(new Proposal(move, reason));
    }

    // The answers of a decision or the options of a choice, each a single event; null where it is something else.
    private static List<Event> events(Situation situation) {
        if (situation.decide() != null) {
            val answers = situation.decide().answers();
            return answers.shapes().isEmpty() && answers.events().size() > 1 ? answers.events() : null;
        }
        if (situation.choose() == null || situation.choose().options().size() < 2) {
            return null;
        }
        val events = new ArrayList<Event>();
        for (val option : situation.choose().options()) {
            if (!(option instanceof Followup.Single(Event event))) {
                return null;
            }
            events.add(event);
        }
        return events;
    }

    /**
     * Who the answer hits and how, empty for one that hits nobody.
     *
     * @return {@code null} for an answer that isn't the choice of a target
     */
    static List<Hit> hits(Situation situation, Event event) {
        return switch (event) {
            case NoOpEvent ignored -> List.of();
            case ChooseCharacterForBrigEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.BRIG));
            case ArrestOrderEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.BRIG));
            case AdmiralsQuartersEvent e -> List.of(Hit.of(e.targetPlayer(), Kind.BRIG));
            case CylonPowerSendToBrigEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.BRIG));
            case CylonPowerSendToSickbayEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.SICKBAY));
            // a New Caprica Crisis Card's send: "Detention" as the "Brig", the "Medical Center" as "Sickbay" (rule 9.8)
            case SendHumanOnNewCapricaEvent e -> List.of(Hit.of(e.targetPlayerNumber(),
                    e.location() == Location.MEDICAL_CENTER ? Kind.SICKBAY : Kind.BRIG));
            case ExecutePrisonerEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.EXECUTED));
            case AirlockEvent e -> List.of(Hit.of(e.targetPlayer(), Kind.EXECUTED));
            // the Mutineer card: a Mutiny Card, and the titles given away
            case PassMutineerCardEvent e -> List.of(new Hit(e.recipientPlayerNumber(), Kind.BURDEN, 2 * BURDEN));
            // a Loyalty Card more may make a Cylon of him: wasted on one already
            case ChooseExtraLoyaltyCardEvent e -> List.of(new Hit(e.targetPlayerNumber(), Kind.BURDEN, BURDEN));
            case GiveLoyaltyCardsEvent e -> List.of(new Hit(e.recipientPlayerNumber(), Kind.BURDEN, BURDEN));
            case AssignVicePresidentEvent e -> List.of(new Hit(e.holderPlayerNumber(), Kind.BOON, TITLE));
            case AssignArbitratorEvent e -> List.of(new Hit(e.holderPlayerNumber(), Kind.BOON, TITLE));
            case AssignChiefOfStaffEvent e -> List.of(new Hit(e.holderPlayerNumber(), Kind.BOON, TITLE));
            case AssignMissionSpecialistEvent e -> List.of(new Hit(e.holderPlayerNumber(), Kind.BOON, TITLE));
            case LookAtLoyaltyCardEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.LOOK));
            case CylonDetectorEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.LOOK));
            case VisionsEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.LOOK));
            case ChooseCrisisTargetEvent e -> crisisTarget(situation, e);
            default -> null;
        };
    }

    private static List<Hit> crisisTarget(Situation situation, ChooseCrisisTargetEvent event) {
        val target = event.targetPlayerNumber();
        return switch (event.card()) {
            case AN_AMBITIOUS_OPERATION -> List.of(new Hit(target, Kind.BOON, MIRACLE));
            case SECRET_MEETINGS -> List.of(new Hit(target, Kind.BURDEN, BURDEN));
            case INTERROGATION -> List.of(Hit.of(target, Kind.SICKBAY), Hit.of(target, Kind.LOOK));
            // "or the current player is executed"
            case THE_CIRCLE -> target == null
                    ? List.of(Hit.of(situation.projection().turn().currentPlayer(), Kind.EXECUTED))
                    : presidency(situation, target);
            // "or you are sent to the Brig"
            case REQUESTED_RESIGNATION -> target == null
                    ? List.of(Hit.of(event.playerNumber(), Kind.BRIG))
                    : presidency(situation, target);
            default -> null;
        };
    }

    // The President's title moves to the target.
    private static List<Hit> presidency(Situation situation, int target) {
        val president = situation.projection().titles().president();
        val hits = new ArrayList<>(List.of(new Hit(target, Kind.BOON, TITLE)));
        situation.projection().players().stream()
                .filter(player -> player.character() != null && player.character() == president)
                .map(PlayerProjection::number)
                .filter(number -> number != target)
                .findFirst()
                .ifPresent(number -> hits.add(new Hit(number, Kind.BOON, -TITLE)));
        return hits;
    }

    // Each answer's score for the seat's side, NaN for an option that would leave it without an answer.
    private static double[] scores(Situation situation, Outcomes outcomes, List<List<Hit>> hits) {
        val scores = new double[hits.size()];
        val playing = situation.playing();
        val table = new double[hits.size()];
        double bestForTheTable = Double.NEGATIVE_INFINITY;
        for (int answer = 0; answer < hits.size(); answer++) {
            if (situation.choose() != null && situation.dead(answer)) {
                scores[answer] = Double.NaN;
                continue;
            }
            val of = hits.get(answer);
            val humans = humans(situation, outcomes, of, outcomes::cylon);
            val info = information(situation, outcomes, of);
            scores[answer] = switch (playing) {
                case HUMAN -> humans + info;
                default -> -humans + info - partners(outcomes, of);
            };
            // the seat's own trip to the "Brig" costs it the actions it spends getting out, whatever its side
            if (of.stream().anyMatch(hit -> hit.kind() == Kind.BRIG && hit.player() == situation.seat())) {
                scores[answer] -= Outcomes.SELF_TO_BRIG;
            }
            if (playing == Side.HIDDEN_CYLON) {
                table[answer] = humans(situation, outcomes, of, outcomes::tableCylon) + info;
                bestForTheTable = Math.max(bestForTheTable, table[answer]);
            }
        }
        for (int answer = 0; answer < hits.size(); answer++) {
            if (Double.isNaN(scores[answer])) {
                continue;
            }
            if (playing == Side.HIDDEN_CYLON) {
                // what a human would have chosen in his place shows the choice for what it is
                val gap = bestForTheTable - table[answer];
                val evidence = Suspicion.choiceEvidence(situation.tuning().suspicion(), gap, false);
                scores[answer] -= outcomes.exposureCost(evidence, gap);
            }
            scores[answer] += outcomes.noise();
        }
        return scores;
    }

    /**
     * What the hits are worth to the humans, each weighed by the chance its player is a Cylon: the "Brig", an execution
     * or a burden is as good on a Cylon as it is bad on a human, "Sickbay" only costs, a boon is the reverse.
     */
    static double humans(Situation situation, Outcomes outcomes, List<Hit> hits, IntToDoubleFunction cylon) {
        val weights = situation.tuning().value();
        double value = 0;
        for (val hit : hits) {
            val chance = cylon.applyAsDouble(hit.player());
            val importance = outcomes.importance(hit.player());
            value += hit.weight() * importance * switch (hit.kind()) {
                case BRIG -> weights.brig() * (2 * chance - 1);
                case EXECUTED -> weights.executed() * (2 * chance - 1);
                case SICKBAY -> -weights.sickbay() * (1 - chance);
                case BURDEN -> 2 * chance - 1;
                case BOON -> 1 - 2 * chance;
                case LOOK -> 0;
            };
        }
        return value;
    }

    // What the looks tell the seat: nothing of a player it knows, the most of a suspect with a title.
    private static double information(Situation situation, Outcomes outcomes, List<Hit> hits) {
        double value = 0;
        for (val hit : hits) {
            if (hit.kind() != Kind.LOOK || known(situation, hit.player())) {
                continue;
            }
            value += LOOK * outcomes.importance(hit.player()) * (LOOK_BASE + outcomes.cylon(hit.player()));
        }
        return value;
    }

    private static boolean known(Situation situation, int player) {
        val projected = situation.player(player);
        return player == situation.seat() || projected.revealedCylon()
                || (projected.character() != null && projected.character().type() == CharacterType.CYLON_LEADER)
                || situation.memory().seenLoyaltyCards().containsKey(player);
    }

    // A Cylon never sends a Cylon he knows of to the "Brig", "Sickbay" or his death, nor burdens him.
    private static double partners(Outcomes outcomes, List<Hit> hits) {
        double cost = 0;
        for (val hit : hits) {
            if (hit.kind() != Kind.LOOK && hit.kind() != Kind.BOON && outcomes.knownCylon(hit.player())) {
                cost += PARTNER;
            }
        }
        return cost;
    }

    private static String reason(Situation situation, Outcomes outcomes, List<Hit> hits) {
        if (hits.isEmpty()) {
            return "nobody";
        }
        val hit = hits.getFirst();
        return String.format(Locale.ROOT, "%s %d, %.0f%% a Cylon", hit.kind().name().toLowerCase(Locale.ROOT),
                hit.player(), 100 * outcomes.cylon(hit.player()));
    }
}
