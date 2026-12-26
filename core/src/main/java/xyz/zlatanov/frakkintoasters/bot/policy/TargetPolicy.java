package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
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
import xyz.zlatanov.frakkintoasters.event.ally.AllyTargetEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntToDoubleFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;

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
    // a player a human doesn't suspect enough stays out of the "Brig" where nobody has to go
    private static final double UNSURE  = 0.5;
    // what a human keeps for the most suspect player
    private static final Set<Kind> TROUBLE  = EnumSet.of(Kind.BRIG, Kind.SICKBAY, Kind.MUTINY);
    // what the table holds against whoever does it to a player it trusts
    private static final Set<Kind> ACCUSING = EnumSet.of(Kind.BRIG, Kind.SICKBAY);

    @Override
    public String name() {
        return NAME;
    }

    enum Kind {
        BRIG,
        SICKBAY,
        EXECUTED,
        BURDEN,
        MUTINY,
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

    // an answer of the decision, or an option with the answer of the decision it asks at once
    private record Answer(Integer option, Event then, Event event) {

        BotMove move() {
            return option == null ? new BotMove.Submit(event) : new BotMove.Choose(option, then);
        }
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val answers = answers(situation);
        if (answers.size() < 2) {
            return List.of();
        }
        val hits = new ArrayList<List<Hit>>();
        var may = false;
        for (val answer : answers) {
            val of = hits(situation, answer.event());
            if (of == null) {
                return List.of();
            }
            hits.add(of);
            may |= answer.event() instanceof NoOpEvent;
        }
        if (answers.stream().allMatch(answer -> answer.event() instanceof NoOpEvent)) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        val scores = scores(situation, outcomes, hits, may);
        val weighed = new ArrayList<Weighed>();
        for (int at = 0; at < scores.length; at++) {
            val pass = answers.get(at).event() instanceof NoOpEvent;
            weighed.add(new Weighed(answers.get(at).move(), scores[at], reason(situation, outcomes, hits.get(at)),
                    pass && situation.playing() != Side.HIDDEN_CYLON, false));
        }
        return Score.unpassed(Score.of(situation, weighed), moves(answers, NoOpEvent.class::isInstance),
                moves(answers, Miracles::free));
    }

    private static Set<BotMove> moves(List<Answer> answers, Predicate<Event> each) {
        return answers.stream().filter(answer -> each.test(answer.event())).map(Answer::move).collect(Collectors.toSet());
    }

    // The answers of a decision or of a choice, each naming one player at most; empty where one is something else.
    private static List<Answer> answers(Situation situation) {
        if (situation.decide() != null) {
            val answers = situation.decide().answers();
            return answers.shapes().isEmpty()
                    ? answers.events().stream().map(event -> new Answer(null, null, event)).toList() : List.of();
        }
        if (situation.choose() == null) {
            return List.of();
        }
        val answers = new ArrayList<Answer>();
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.dead(option)) {
                continue;
            }
            val at = option;
            switch (situation.choose().options().get(option)) {
                case Followup.Single(PlayerDecisionEvent<?> ignored) -> {
                    val asked = situation.optionAnswers(option);
                    if (asked.isEmpty() || !asked.get().shapes().isEmpty()) {
                        return List.of();
                    }
                    asked.get().events().forEach(event -> answers.add(new Answer(at, event, event)));
                }
                case Followup.Single(Event event) -> answers.add(new Answer(at, null, event));
                default -> {
                    return List.of();
                }
            }
        }
        return answers;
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
            case SendToSickbayEvent e -> List.of(Hit.of(e.targetPlayerNumber(), Kind.SICKBAY));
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
            // out of the "Brig" or "Detention", the seat itself above all
            case MoveFromBrigEvent e -> List.of(new Hit(e.targetPlayerNumber(), Kind.BRIG,
                    e.targetPlayerNumber() == situation.seat() ? -2 : -1));
            case MakePresidentEvent e -> title(situation, e.character(), situation.projection().titles().president());
            case MakeAdmiralEvent e -> title(situation, e.character(), situation.projection().titles().admiral());
            case AllyTargetEvent e -> switch (e.card()) {
                case HELENA_CAIN -> List.of(Hit.of(e.targetPlayerNumber(), Kind.EXECUTED));
                case SAUL_TIGH -> List.of(Hit.of(e.targetPlayerNumber(), Kind.BRIG));
                case GAIUS_BALTAR -> List.of(Hit.of(e.targetPlayerNumber(), Kind.LOOK));
                default -> null;
            };
            default -> null;
        };
    }

    private static List<Hit> crisisTarget(Situation situation, ChooseCrisisTargetEvent event) {
        val target = event.targetPlayerNumber();
        return switch (event.card()) {
            case AN_AMBITIOUS_OPERATION -> List.of(new Hit(target, Kind.BOON, MIRACLE));
            case SECRET_MEETINGS -> List.of(Hit.of(target, Kind.MUTINY));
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
        return title(situation, situation.player(target).character(), situation.projection().titles().president());
    }

    // A title from its holder to a player, more to the seat itself: a Cylon wants it, and a human trusts nobody more.
    private static List<Hit> title(Situation situation, Character to, Character from) {
        val hits = new ArrayList<Hit>();
        for (val player : situation.projection().players()) {
            if (player.character() == null || to == from) {
                continue;
            }
            if (player.character() == to) {
                hits.add(new Hit(player.number(), Kind.BOON, player.number() == situation.seat() ? 2 * TITLE : TITLE));
            } else if (player.character() == from) {
                hits.add(new Hit(player.number(), Kind.BOON, -TITLE));
            }
        }
        return hits;
    }

    // The player the hits do one of these to, null for nobody.
    private static Integer target(List<Hit> hits, Set<Kind> kinds) {
        return hits.stream().filter(hit -> hit.weight() > 0 && kinds.contains(hit.kind())).map(Hit::player)
                .findFirst().orElse(null);
    }

    /**
     * Each answer's score for the seat's side. A human's Mutiny Card, "Brig" or "Sickbay" goes to the most suspect player
     * he may pick, and what it is worth only decides between players as suspect, or against picking nobody.
     *
     * @param may whether it may hit nobody: a human then sends only a player he takes for a Cylon, executes only one he
     *            would accuse, and a Cylon always takes the human
     */
    private static double[] scores(Situation situation, Outcomes outcomes, List<List<Hit>> hits, boolean may) {
        val scores = new double[hits.size()];
        val playing = situation.playing();
        val table = new double[hits.size()];
        double bestForTheTable = Double.NEGATIVE_INFINITY;
        val suspects = outcomes.mostSuspect(hits.stream().map(of -> target(of, TROUBLE)).filter(Objects::nonNull).toList());
        for (int answer = 0; answer < hits.size(); answer++) {
            val of = hits.get(answer);
            val troubled = target(of, TROUBLE);
            if (troubled != null && !suspects.contains(troubled)) {
                scores[answer] = Double.NEGATIVE_INFINITY;
                continue;
            }
            val humans = humans(situation, outcomes, of, outcomes::cylon);
            val info = information(situation, outcomes, of);
            scores[answer] = switch (playing) {
                case HUMAN -> humans + info;
                default -> -humans + info - partners(outcomes, of);
            };
            if (may && playing == Side.HUMAN && of.stream().anyMatch(hit -> hit.weight() > 0
                    && (hit.kind() == Kind.BRIG || hit.kind() == Kind.EXECUTED)
                    && !(hit.kind() == Kind.BRIG ? outcomes.distrusts(hit.player())
                    : outcomes.cylon(hit.player()) >= situation.tuning().accuse()))) {
                scores[answer] = Math.min(scores[answer], -UNSURE);
            }
            // the seat's own trip to the "Brig" costs it the actions it spends getting out, whatever its side
            if (of.stream().anyMatch(hit -> hit.kind() == Kind.BRIG && hit.weight() > 0
                    && hit.player() == situation.seat())) {
                scores[answer] -= Outcomes.SELF_TO_BRIG;
            }
            if (playing == Side.HIDDEN_CYLON) {
                table[answer] = humans(situation, outcomes, of, outcomes::tableCylon) + info;
                bestForTheTable = Math.max(bestForTheTable, table[answer]);
            }
        }
        for (int answer = 0; answer < hits.size() && playing == Side.HIDDEN_CYLON; answer++) {
            // what a human would have chosen in his place shows the choice for what it is, where he has to choose
            val gap = may ? 0 : bestForTheTable - table[answer];
            val evidence = Suspicion.choiceEvidence(Suspicion.CHOICE_JUDGED, gap, false)
                    + accusation(situation, outcomes, hits, answer, may);
            scores[answer] -= outcomes.exposureCost(evidence, gap);
        }
        return scores;
    }

    // What the table reads into whom a hidden Cylon sends to the "Brig" or "Sickbay".
    private static double accusation(Situation situation, Outcomes outcomes, List<List<Hit>> hits, int answer, boolean may) {
        val accused = target(hits.get(answer), ACCUSING);
        if (accused == null || accused == situation.seat()) {
            return 0;
        }
        val others = may ? null : hits.stream().map(of -> target(of, ACCUSING))
                .filter(player -> player != null && player != situation.seat() && !player.equals(accused))
                .mapToDouble(outcomes::tableCylon).max().orElse(0);
        return Suspicion.accusationEvidence(situation.tuning().suspicion().accusation(), outcomes.tableCylon(accused),
                others);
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
                case BRIG -> weights.brig() * (2 * chance - 1) * outcomes.confinement(hit.player());
                case EXECUTED -> weights.executed() * (2 * chance - 1);
                case SICKBAY -> -weights.sickbay() * (1 - chance);
                case BURDEN -> 2 * chance - 1;
                case MUTINY -> outcomes.mutinyCardConfines(hit.player()) ? outcomes.mutinyCardOn(hit.player())
                        : BURDEN * (2 * chance - 1);
                case BOON -> 1 - 2 * chance;
                case LOOK -> 0;
            };
        }
        return value;
    }

    // What the looks tell the seat: nothing of a player it knows, the most of a suspect with a title.
    static double information(Situation situation, Outcomes outcomes, List<Hit> hits) {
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
            if (hit.kind() != Kind.LOOK && hit.kind() != Kind.BOON && hit.weight() > 0 && outcomes.knownCylon(hit.player())) {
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
