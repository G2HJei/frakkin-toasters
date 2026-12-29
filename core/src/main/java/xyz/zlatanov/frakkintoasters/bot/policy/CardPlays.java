package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.policy.TargetPolicy.Hit;
import xyz.zlatanov.frakkintoasters.bot.policy.TargetPolicy.Kind;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.CharacterMovementEvent;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AbusePowerEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AggressiveTacticsEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.BlindJumpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.BroadcastEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CagAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CoupEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CrypticMessageEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CultLeaderEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CylonDetectorEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DeclareMartialLawEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DontTrustAnyoneEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.GlimpseTheFaceOfGodEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.InfluentialEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.IntimateEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.QuarantineEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ResoluteEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SacrificeEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.StarPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.TreatmentEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.UnconventionalTacticsEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.VisionsEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.AssumeCommandEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ImpeachmentEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.MakeADealEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.NecessaryRiskEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.RuinedReputationEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ScavengingForPartsEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.UnauthorizedUsageEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignArbitratorEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignMissionSpecialistEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignVicePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AuthorizationOfBrutalForceEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.CivilianSelfDefenseEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EncourageMutinyEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PresidentialOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PresidentialPardonEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ProbationEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ReleaseCylonMugshotsEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ResourcesForGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.UnsavoryConnectionsEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What each Quorum Card, each Mutiny Card and each character's action does for the humans on the board as it stands
 * (agents/bots.md, "Card plays"), read from what its processor queues: an estimate for a heuristic, not a second copy of
 * the card text. A play that names a player is weighed by the chance he is a Cylon, each by what it does to him.
 */
final class CardPlays {

    // a card drawn, a look at a card, an action of an average location
    private static final double DRAW              = 0.3;
    private static final double LOOK              = 0.2;
    private static final double ACTION            = 0.4;
    // a title with a player the seat trusts rather than one it doesn't
    private static final double TITLE             = 1;
    // the same from a player it takes for a Cylon: he picks the destinations or holds the Quorum Cards
    private static final double TITLE_TAKEN       = 2;
    // "Accept Prophecy" in play: its President mostly keeps the title
    private static final double PROPHECY          = 0.3;
    // a Quorum Card's office for its holder: a small power of his own, once
    private static final double OFFICE            = 0.3;
    // a look at a Loyalty Card, as TargetPolicy weighs it, for a card of several drawn at random
    private static final double RANDOM_CARD       = 0.5;
    // a Treachery card in a human's hand, and one shuffled into the Destiny deck
    private static final double TREACHERY_HELD    = 0.15;
    private static final double TREACHERY_DESTINY = 0.4;
    // the best of 4 Quorum Cards, and of 4 Mutiny Cards, which a Cylon picks for its harm
    private static final double BEST_OF_4_QUORUM  = 0.9;
    private static final double BEST_OF_4_MUTINY  = 0.6;
    // the average distance of a Destination Card
    private static final double DISTANCE          = 1.7;
    // a jump sends the Cylon ships away for a while
    private static final double DEFERRED          = 0.4;
    // the resource the objective's own cards take most: morale at the Ionian Nebula and New Caprica, fuel at Earth
    private static final double OBJECTIVE_NEED    = 1.3;
    // what an answer the side never gives is worth
    private static final double NEVER             = -5;
    private static final double SUPER_CRISIS      = 1.2;
    private static final double MIRACLE           = 0.6;
    // the strength of an average Skill Card
    private static final double AVERAGE           = 2;
    private static final int    VIPERS            = 6;
    private static final int    LOCATIONS         = 3;
    // a Quorum Card's effect up to this much either way says nothing of a hidden Cylon who plays it
    private static final double NEUTRAL           = 0.35;
    private static final Set<QuorumCard> NEUTRAL_CARDS = EnumSet.of(QuorumCard.ACCEPT_PROPHECY,
            QuorumCard.ASSIGN_ARBITRATOR, QuorumCard.ASSIGN_CHIEF_OF_STAFF, QuorumCard.ASSIGN_MISSION_SPECIALIST,
            QuorumCard.ASSIGN_VICE_PRESIDENT, QuorumCard.CONSULT_THE_ORACLE, QuorumCard.PROBATION);
    // the evidence of a shot at a player the table trusts, in log-odds
    private static final double SHOT_EVIDENCE     = 2;

    private final Situation    situation;
    private final Outcomes     outcomes;
    private final ActionValues actions;
    private final Board        board;

    CardPlays(Situation situation, Outcomes outcomes, ActionValues actions) {
        this.situation = situation;
        this.outcomes = outcomes;
        this.actions = actions;
        this.board = actions.board();
    }

    /**
     * What playing the Quorum Card does for the humans, by its effect alone.
     *
     * @param event the play that names its target, {@code null} for a card in the hand: its best target is unknown, and
     *              it is weighed as it helps on average
     */
    double quorum(QuorumCard card, QuorumCardEvent event) {
        return switch (card) {
            // the draw, and accusing him gets harder
            case ACCEPT_PROPHECY -> DRAW + LOOK * trust(president());
            case ASSIGN_ARBITRATOR -> office(event instanceof AssignArbitratorEvent assign
                    ? assign.holderPlayerNumber() : null);
            case ASSIGN_CHIEF_OF_STAFF -> office(event instanceof AssignChiefOfStaffEvent assign
                    ? assign.holderPlayerNumber() : null);
            case ASSIGN_MISSION_SPECIALIST -> office(event instanceof AssignMissionSpecialistEvent assign
                    ? assign.holderPlayerNumber() : null);
            case ASSIGN_VICE_PRESIDENT -> office(event instanceof AssignVicePresidentEvent assign
                    ? assign.holderPlayerNumber() : null);
            case AUTHORIZATION_OF_BRUTAL_FORCE -> brutalForce(event instanceof AuthorizationOfBrutalForceEvent force
                    ? force.shipIds() : null) + 2 / 8.0 * gain(Measure.POPULATION, -1);
            case CIVILIAN_SELF_DEFENSE -> selfDefense(event) - 2 / 8.0 * board.civilianLoss();
            case CONSULT_THE_ORACLE -> LOOK;
            case ENACT_PRODUCTION_QUOTAS -> gain(Map.of(Measure.FOOD, 1, Measure.MORALE, -1));
            case ESTABLISH_DOGSVILLE -> gain(Map.of(Measure.POPULATION, 1, Measure.MORALE, -1));
            case EULOGY -> gain(Measure.MORALE, 1);
            case FOOD_RATIONING -> 3 / 8.0 * gain(Measure.FOOD, 1);
            case INSPIRATIONAL_SPEECH -> 3 / 8.0 * gain(Measure.MORALE, 1);
            case ENCOURAGE_MUTINY -> (event instanceof EncourageMutinyEvent encourage
                    ? 6 / 8.0 * title(encourage.targetPlayerNumber(), admiral()) : 0) + 2 / 8.0 * gain(Measure.MORALE, -1);
            // the accusation past the seat's threshold is the accuse policy's
            case ARREST_ORDER -> Double.NaN;
            case EXECUTE_PRISONER -> event instanceof ExecutePrisonerEvent execute
                    ? execution(execute.targetPlayerNumber()) : 0;
            case PRESIDENTIAL_ORDER -> event instanceof PresidentialOrderEvent order ? title(order.targetPlayerNumber(),
                    holder(switch (order.title()) {
                        case PRESIDENT -> situation.projection().titles().president();
                        case ADMIRAL -> situation.projection().titles().admiral();
                        case CAG -> situation.projection().titles().cag();
                    })) : 0;
            case PRESIDENTIAL_PARDON -> event instanceof PresidentialPardonEvent pardon
                    ? freed(pardon.targetPlayerNumber()) : 0;
            // his cards into a check seen: worth it on a suspect
            case PROBATION -> !(event instanceof ProbationEvent probation) ? LOOK
                    : probation.holderPlayerNumber() == situation.seat() ? NEVER
                    : LOOK * 2 * outcomes.cylon(probation.holderPlayerNumber());
            case RELEASE_CYLON_MUGSHOTS -> (event instanceof ReleaseCylonMugshotsEvent mugshots
                    ? RANDOM_CARD * look(mugshots.targetPlayerNumber()) : LOOK) + 3 / 8.0 * gain(Measure.MORALE, -1);
            // the title given away for new cards: good only from a President who shouldn't hold it
            case RESIGNATION -> DRAW - TITLE * (trust(president()) > 0 ? 1 : 0);
            case RESOURCES_FOR_GALACTICA -> event instanceof ResourcesForGalacticaEvent repairs
                    ? (repairs.location() == null ? 0 : actions.repair(repairs.location())) + vipers(repairs.viperIds())
                    : 0;
            // two random cards for two Treachery cards and a resource
            case UNSAVORY_CONNECTIONS -> (event instanceof UnsavoryConnectionsEvent connections
                    ? gain(ActionValues.measure(connections.resource()), 1)
                    : Math.max(gain(Measure.FOOD, 1), gain(Measure.FUEL, 1)))
                    - Math.min(2, situation.me().skillCards().count()) * DRAW - 2 * TREACHERY_HELD;
        };
    }

    /**
     * What the Quorum Card in the President's hand does for the humans once it is played, by its best target where it
     * names one, nothing where it has none.
     */
    double held(QuorumCard card) {
        return switch (card) {
            case ARREST_ORDER -> others().filter(player -> player.location() != Location.BRIG)
                    .mapToDouble(player -> sent(player.number(), Kind.BRIG)).max().orElse(0);
            case EXECUTE_PRISONER -> prisoners().filter(player -> outcomes.knownCylon(player.number()))
                    .mapToDouble(player -> sent(player.number(), Kind.EXECUTED)).max().orElse(0);
            case PRESIDENTIAL_PARDON -> prisoners().mapToDouble(player -> freed(player.number())).max().orElse(0);
            case RESOURCES_FOR_GALACTICA -> actions.bestRepair() + Math.min(2, damagedVipers())
                    * situation.tuning().value().viper();
            default -> quorum(card, null);
        };
    }

    private Stream<PlayerProjection> others() {
        return situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null
                        && !player.revealedCylon());
    }

    private Stream<PlayerProjection> prisoners() {
        return others().filter(player -> player.location() == Location.BRIG);
    }

    /**
     * Whether playing the Quorum Card says nothing of whose side its player is on: a card that draws, looks or gives an
     * office does whatever the board, any other where its effect is small.
     */
    boolean neutral(QuorumCardEvent event) {
        val card = ActionValues.quorumCard(event);
        return card.isPresent() && (tellsNothing(event)
                || Math.abs(quorum(card.get(), event)) <= NEUTRAL);
    }

    /**
     * Whether the Quorum Card tells nothing of its player whatever the board.
     */
    boolean tellsNothing(QuorumCardEvent event) {
        return ActionValues.quorumCard(event).filter(NEUTRAL_CARDS::contains).isPresent();
    }

    /**
     * What playing the Mutiny Card does for the humans, by its effect alone.
     *
     * @param event the play that names its target, {@code null} for a card to keep or to give
     */
    double mutiny(MutinyCard card, MutinyCardEvent event) {
        val galactica = situation.projection().galactica();
        return switch (card) {
            case ARMED_RESISTANCE -> sent(admiral(), Kind.SICKBAY) + LOOK;
            case ASSUME_COMMAND -> title(situation.seat(), admiral())
                    - (event instanceof AssumeCommandEvent assume ? outcomes.cost(assume.discards()) : 5 * DRAW);
            case IMPEACHMENT -> title(situation.seat(), president())
                    - (event instanceof ImpeachmentEvent impeach ? outcomes.cost(impeach.discards()) : 5 * DRAW);
            case BAIT_AND_SWITCH -> 2 * DRAW - 2 * TREACHERY_DESTINY;
            case BETRAYAL_OF_TRUST -> LOOK - 2 * TREACHERY_HELD;
            // his three cards change hands
            case BLACKMAIL -> president() == null || president() == situation.seat() ? 0
                    : 3 * DRAW * (trust(situation.seat()) - trust(president())) / 2 - LOOK;
            // the vipers in space give up what they hold off
            case CLIPPED_WINGS -> situation.tuning().value().viper() * damagedVipers()
                    - Arrays.stream(Location.values()).filter(area -> board.fighters(area) > 0)
                    .mapToDouble(area -> Math.max(0, board.departure(area))).sum() - 2 * TREACHERY_HELD;
            case CONTROVERSIAL_SPEECH -> 3 / 8.0 * gain(Measure.MORALE, 1)
                    - 5 / 8.0 * TREACHERY_HELD * situation.projection().players().size();
            case FEED_THE_PEOPLE -> gain(Map.of(Measure.FOOD, 1, Measure.JUMP, -2));
            // the prisoner's release, and a Mutiny Card for a player of the seat's choice
            case MAKE_A_DEAL -> !(event instanceof MakeADealEvent deal) ? 0
                    : outcomes.spares(deal.drawerPlayerNumber()) ? Double.NaN
                    : freed(deal.targetPlayerNumber()) + mutinyCard(deal.drawerPlayerNumber());
            case NECESSARY_RISK -> gain(Measure.FOOD, 1) + gain(Map.of(Measure.BASESTARS, 1, Measure.RAIDERS, 3))
                    - (event instanceof NecessaryRiskEvent risk
                    ? board.civilianThreat() * Math.min(3, board.count(risk.area(), ShipType.CIVILIAN)) : 0);
            case PANIC -> actions.command(1) - board.civilianThreat() * Math.min(1,
                    board.raiderReach(Location.GALACTICA_SPACE_1));
            case PEACEFUL_RESISTANCE -> sent(situation.seat(), Kind.SICKBAY) + 4 / 8.0 * sent(admiral(), Kind.BRIG);
            case RUINED_REPUTATION -> !(event instanceof RuinedReputationEvent ruined) ? 0
                    : outcomes.spares(ruined.targetPlayerNumber()) ? Double.NaN
                    : 2 * DRAW * trust(ruined.targetPlayerNumber()) + 4 / 8.0 * sent(ruined.targetPlayerNumber(), Kind.BRIG);
            case SCAVENGING_FOR_PARTS -> gain(Measure.GALACTICA_DAMAGE, 1)
                    + (event instanceof ScavengingForPartsEvent parts ? evacuated(parts.civilianShipId()) : 0);
            case SELFISH_ACT -> 2 * DRAW * trust(situation.seat());
            // the centurion destroyed on a 7 or more with 2 added
            case SEND_A_MESSAGE -> gain(Measure.GALACTICA_DAMAGE, 1) + 4 / 8.0 * galactica.boardingParty().stream()
                    .mapToDouble(centurion -> actions.centurionGone(centurion.id())).max().orElse(0);
            case SET_THE_AGENDA -> LOOK * trust(president());
            case THE_STRONG_SURVIVE -> outcomes.gain(Board.CIVILIAN_LOST) + gain(Measure.JUMP, 1);
            // a nuke launched now, and every other one gone with it
            case UNAUTHORIZED_USAGE -> (event instanceof UnauthorizedUsageEvent usage ? actions.nuke(usage.area()) : 0)
                    - Math.max(0, situation.projection().nukes() - 1) * situation.tuning().value().nuke();
            case VIOLENT_PROTEST -> 2 * DRAW * trust(situation.seat()) + sent(president(), Kind.SICKBAY);
            case WEAPONS_ARMED -> DRAW + gain(Measure.RAIDERS, 2 * outcomes.position().level(Measure.BASESTARS));
        };
    }

    /**
     * What a character's action or movement ability does for the humans, without what its once-per-game use costs
     * ({@link Miracles}).
     */
    double character(CharacterActionEvent event) {
        val human = !situation.playing().cylon();
        return switch (event) {
            case AbusePowerEvent ignored -> human ? BEST_OF_4_MUTINY : -BEST_OF_4_MUTINY;
            case BlindJumpEvent ignored -> gain(Measure.DISTANCE, DISTANCE) + DEFERRED * board.cleared()
                    + 2 * outcomes.gain(Board.CIVILIAN_LOST);
            case BroadcastEvent broadcast -> gain(ActionValues.measure(broadcast.resource()), 2);
            case CagAbilityEvent ignored -> actions.command(VIPERS);
            case CoupEvent ignored -> title(situation.seat(), admiral())
                    + (situation.me().location() == Location.BRIG ? freed(situation.seat()) : 0);
            case CrypticMessageEvent swap -> DRAW / 2 * trust(swap.targetPlayerNumber()) * (cards(situation.seat())
                    - cards(swap.targetPlayerNumber())) + DRAW / 2 * trust(situation.seat())
                    * (cards(swap.targetPlayerNumber()) - cards(situation.seat()));
            // a token of his to a player he trusts, or one taken from a suspect
            case CultLeaderEvent cult -> MIRACLE / 2 * (cult.give() ? 1 : -1)
                    * (trust(cult.targetPlayerNumber()) - trust(situation.seat()))
                    + (cult.give() && situation.player(cult.targetPlayerNumber()).miracleTokens() == 0 ? DRAW : 0)
                    * trust(cult.targetPlayerNumber());
            case CylonDetectorEvent detector -> look(detector.targetPlayerNumber());
            case VisionsEvent visions -> look(visions.targetPlayerNumber());
            case DeclareMartialLawEvent ignored -> title(admiral(), president());
            case DischargeOfAFirearmEvent shot -> shot(shot.targetPlayerNumber());
            case DontTrustAnyoneEvent ignored -> human ? 0 : -SUPER_CRISIS;
            case InfluentialEvent ignored -> LOOK * trust(president());
            case OrganizedEvent ignored -> actions.locations(LOCATIONS);
            case PrimacyEvent primacy -> (primacy.removedBasestarId() == null ? gain(Measure.BASESTARS, 1)
                    : board.ship(primacy.removedBasestarId()).map(board::kill).orElse(0.0))
                    + (primacy.placeRaidersAndCivilianShip()
                    ? gain(Measure.RAIDERS, 3) - board.civilianThreat() : 0);
            // a damaged civilian ship's place taken by a better one
            case QuarantineEvent ignored -> Math.min(1, board.civilians().size()) * LOOK;
            case ResoluteEvent resolute -> actions.location(resolute.location());
            case SacrificeEvent sacrifice -> sacrifice.shipIds().stream().map(board::ship).flatMap(Optional::stream)
                    .mapToDouble(ship -> ship.type() == ShipType.CIVILIAN ? -board.civilianLoss() : board.kill(ship)).sum()
                    + sent(situation.seat(), Kind.SICKBAY);
            case SkilledPoliticianEvent ignored -> human ? BEST_OF_4_QUORUM : 0;
            // weak cards for new ones of a color he picks
            case StarPlayerEvent star -> star.discards().stream()
                    .mapToDouble(card -> worth(star.color(), AVERAGE) - worth(card.type().color(), card.value())).sum();
            case TreatmentEvent treatment -> DRAW * trust(treatment.targetPlayerNumber());
            case UnconventionalTacticsEvent tactics -> gain(Map.of(Measure.POPULATION, -1,
                    ActionValues.measure(tactics.resource()), 1));
            default -> DRAW;
        };
    }

    /**
     * The same for an ability used instead of moving.
     */
    double movement(CharacterMovementEvent event) {
        return switch (event) {
            // two actions where he stands, for the move
            case AggressiveTacticsEvent ignored -> forMySide(2 * ACTION);
            case GlimpseTheFaceOfGodEvent ignored -> forMySide(LOOK);
            // a random card of the player's for one of the deck she names
            case IntimateEvent intimate -> forMySide(DRAW) + trust(intimate.targetPlayerNumber())
                    * (worth(intimate.deck(), AVERAGE) - DRAW);
            default -> forMySide(DRAW);
        };
    }

    // An execution, only of a player the seat knows to be a Cylon: of those it finds 85% suspect or more, 1 in 5 is one:
    // the evidence is weak, and many Cylons that exposed have revealed.
    private double execution(int target) {
        return outcomes.knownCylon(target) ? sent(target, Kind.EXECUTED) : NEVER;
    }

    // "Discharge of a Firearm": a human shoots a player he knows to be a Cylon.
    private double shot(int target) {
        if (situation.playing() == Side.HUMAN) {
            return execution(target);
        }
        return outcomes.knownCylon(target) ? -NEVER : 0;
    }

    /**
     * What a hidden Cylon's shot at a human brings his side, for the evidence it leaves: less the more the table suspects
     * the target too.
     */
    double hiddenShot(DischargeOfAFirearmEvent event) {
        val target = event.targetPlayerNumber();
        if (situation.playing() != Side.HIDDEN_CYLON || outcomes.knownCylon(target)) {
            return 0;
        }
        val harm = -sent(target, Kind.EXECUTED);
        return harm - outcomes.exposureCost(SHOT_EVIDENCE * (1 - outcomes.tableCylon(target)), harm);
    }

    // The President's two Politics draws, and the office for its holder.
    private double office(Integer holder) {
        return 2 * DRAW + (holder == null ? OFFICE : OFFICE * trust(holder) * outcomes.importance(holder));
    }

    // 3 raiders, a heavy raider or a centurion
    private double brutalForce(List<Integer> ids) {
        if (ids == null) {
            return kills(ShipType.RAIDER, null, 3);
        }
        return ids.stream().mapToDouble(id -> board.ship(id).filter(ship -> ship.type() != ShipType.CIVILIAN)
                .map(board::kill).orElseGet(() -> actions.centurionGone(id))).sum();
    }

    private double selfDefense(QuorumCardEvent event) {
        if (!(event instanceof CivilianSelfDefenseEvent defense)) {
            return 0;
        }
        return board.ship(defense.civilianShipId())
                .map(ship -> kills(defense.target(), ship.location(), defense.target() == ShipType.RAIDER ? 3 : 1))
                .orElse(0.0);
    }

    // the most dangerous ships of the type, in the area or anywhere
    private double kills(ShipType type, Location area, int most) {
        return situation.projection().galactica().ships().stream()
                .filter(ship -> ship.type() == type && ship.location() != null && ship.location().isSpaceLocation()
                        && (area == null || ship.location() == area))
                .map(board::kill)
                .sorted(Comparator.reverseOrder())
                .limit(most)
                .mapToDouble(Double::doubleValue)
                .sum();
    }

    private double vipers(List<Integer> ids) {
        return ids == null ? 0 : ids.size() * situation.tuning().value().viper();
    }

    private long damagedVipers() {
        val damaged = situation.projection().galactica().damagedVipers();
        return damaged == null ? 0 : damaged.stream().map(ShipProjection::type).filter(Objects::nonNull).count();
    }

    // The title from its holder to the player, by how much more the seat trusts him with it.
    private double title(Integer to, Integer from) {
        if (to == null || Objects.equals(to, from)) {
            return -LOOK;
        }
        return (from != null && outcomes.distrusts(from) ? TITLE_TAKEN : TITLE)
                * (trust(to) - (from == null ? 0 : trust(from)));
    }

    /**
     * What taking the title from a President the seat takes for a Cylon is worth, as "Administration" passes it on: to
     * the Vice President, or the player it trusts most, itself above all. 0 from any other President.
     */
    double presidentReplaced() {
        val president = president();
        if (president == null || !outcomes.distrusts(president)) {
            return 0;
        }
        int next = situation.seat();
        for (val card : situation.projection().quorumCardsInPlay()) {
            if (card.card() == QuorumCard.ASSIGN_VICE_PRESIDENT && card.holderPlayerNumber() != null
                    && !card.holderPlayerNumber().equals(president)) {
                next = card.holderPlayerNumber();
            }
        }
        val worth = Math.max(0, title(next, president));
        return situation.projection().quorumCardsInPlay().stream()
                .anyMatch(card -> card.card() == QuorumCard.ACCEPT_PROPHECY) ? PROPHECY * worth : worth;
    }

    /**
     * Whether the President holds a Mutiny Card, which "Administration" takes his title for.
     */
    boolean presidentMutinous() {
        val president = president();
        return president != null && situation.player(president).mutinyCards().count() > 0;
    }

    boolean president(int player) {
        return Objects.equals(president(), player);
    }

    // a Mutiny Card for the player: bad for one the seat trusts
    private double mutinyCard(int player) {
        return outcomes.mutinyCardConfines(player) ? outcomes.mutinyCardOn(player) : -MIRACLE / 2 * trust(player);
    }

    // "Scavenging for Parts" takes a civilian ship out of space: a human names the one in most danger.
    private double evacuated(Integer shipId) {
        if (shipId == null) {
            return 0;
        }
        return situation.playing() == Side.HUMAN && !board.mostEndangered(shipId) ? Double.NaN
                : board.ship(shipId).map(board::escort).orElse(0.0);
    }

    private double sent(Integer player, Kind kind) {
        return player == null ? 0 : TargetPolicy.humans(situation, outcomes, List.of(Hit.of(player, kind)), outcomes::cylon);
    }

    // A prisoner out: as good as the "Brig" is bad for him, more for the seat itself.
    private double freed(int player) {
        return -sent(player, Kind.BRIG) + (player == situation.seat() ? 1 : 0);
    }

    private double look(int player) {
        return TargetPolicy.information(situation, outcomes, List.of(Hit.of(player, Kind.LOOK)));
    }

    /**
     * How far the seat trusts the player for the humans: 1 for a human, -1 for a Cylon.
     */
    private double trust(Integer player) {
        return player == null ? 0 : 1 - 2 * outcomes.cylon(player);
    }

    private double forMySide(double worth) {
        return situation.playing().cylon() ? -worth : worth;
    }

    private int cards(int player) {
        return situation.player(player).skillCards().count();
    }

    private double gain(Measure measure, double delta) {
        return outcomes.gain(measure, delta) * need(measure);
    }

    private double gain(Map<Measure, Integer> deltas) {
        double total = 0;
        for (val delta : deltas.entrySet()) {
            total += gain(delta.getKey(), delta.getValue());
        }
        return total;
    }

    // the resource the objective's cards take most is worth more to save
    private double need(Measure measure) {
        val objective = situation.projection().objective();
        return measure == Measure.MORALE && (objective == ObjectiveCard.IONIAN_NEBULA || objective == ObjectiveCard.NEW_CAPRICA)
                || measure == Measure.FUEL && objective == ObjectiveCard.EARTH ? OBJECTIVE_NEED : 1;
    }

    Integer president() {
        return holder(situation.projection().titles().president());
    }

    private Integer admiral() {
        return holder(situation.projection().titles().admiral());
    }

    private Integer holder(Character character) {
        return character == null ? null : situation.projection().players().stream()
                .filter(player -> player.character() == character)
                .map(PlayerProjection::number)
                .findFirst()
                .orElse(null);
    }

    // a Skill Card's worth in hand, an unseen one of a color at the decks' average
    private static double worth(SkillCardColor color, double strength) {
        return DRAW * (0.5 + CardWorth.need(color)) * (1 + strength / 6);
    }
}
