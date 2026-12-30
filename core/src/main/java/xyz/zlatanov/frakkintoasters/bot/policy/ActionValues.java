package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.bot.eval.Dice;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.DrawQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.GrantedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.CharacterMovementEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AttorneyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.OrganizedLocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PlayQuorumCardWithoutTargetEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.*;
import xyz.zlatanov.frakkintoasters.event.action.title.CagPilotActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.PassCagTitleEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.PresidentTitleActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PresidentsOfficeEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PressRoomEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.QuorumChamberEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.TacticalPlotEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.*;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.BreedersCanyonEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.DetentionEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.OccupationAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ResistanceHqEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.DatastreamEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.RaiderBayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveToGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.LeaveBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ProtectTheFleetEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.LocationProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What the actions of the turn are worth to the humans, in resources at 8 (agents/bots.md, "Policies"): one small function
 * per action, read from the threats on the board ({@link Board}), the position value and the seat's suspicion. A
 * movement is worth the best action at its destination, less the Skill Card a move between ships costs. An action the
 * table doesn't know is worth {@link #UNKNOWN}, so the bot still acts.
 */
final class ActionValues {

    static final double         UNKNOWN          = 0.05;
    // the hit chances of the Attack Table (rule 11.6)
    private static final double RAIDER_HIT       = 6 / 8.0;
    private static final double HEAVY_RAIDER_HIT = 2 / 8.0;
    private static final double GALACTICA_BASESTAR_HIT = 4 / 8.0;
    private static final double VIPER_BASESTAR_HIT     = 1 / 8.0;
    private static final double RAPTOR_BASESTAR_HIT    = 2 / 8.0;
    private static final double CENTURION_HIT    = 2 / 8.0;
    // a hit on a basestar: it is destroyed at 3 damage, a critical hit counting 2
    private static final double BASESTAR_DAMAGE  = 0.4;
    // FTL Control's roll: 7 or more is safe, "Strategic Planning" adds 2 before it and "Calculations" 1 after
    private static final int    FTL_SAFE_ROLL    = 7;
    private static final int    PLANNING_LIFT     = 2;
    private static final int    CALCULATIONS_LIFT = 1;
    // the turns a jump track space takes, about one Crisis Card in two has the icon, and what a turn of crises costs
    private static final double TURNS_PER_SPACE  = 2;
    private static final double TURN_WORTH       = 0.35;
    // a jump sends the Cylon ships in space to the Cylon Fleet board, and the pursuit track brings them all back: it
    // buys time, it doesn't destroy them
    private static final double DEFERRED         = 0.4;
    // a draw of a card, a look, a launch
    private static final double DRAW             = 0.3;
    private static final double LOOK             = 0.2;
    private static final double LAUNCH           = 0.15;
    private static final double MOVE             = 0.2;
    private static final double EXTRA_ACTION     = 0.4;
    // a pilot in his fighter keeps it in space: his action every turn where the raiders come, and his Piloting cards'
    private static final double IN_FIGHTER       = 0.4;
    // A pilot launches in an assault raptor first, which raiders destroy only on a 7 or 8 and which hits a basestar
    // on a 7 or 8 too, then in a Mark II, leaving the Mark VIIs to the unmanned launches.
    private static final double PILOTED_RAPTOR   = 0.3;
    private static final double PILOTED_MARK_II  = 0.15;
    // An unmanned launch takes a Mark VII first, which raiders damage only on a 6 or more, then a Mark II, and an
    // assault raptor last: a tie-break, since the "Reserves" offer each type to each launch area.
    private static final double UNMANNED_MARK_VII = 0.02;
    private static final double UNMANNED_MARK_II  = 0.01;
    // a human at "Communications" or "Command" stands where an "Executive Order" sends him back to the civilian ships:
    // this share of what the action there does, counted on the move there
    private static final double STANDBY          = 0.3;
    // an "Executive Order" for a human at "Communications" or "Command" counts this much more per civilian ship in space
    private static final double ORDER_CIVILIANS  = 0.1;
    // and for one who flies, in a battle, once or twice this (Board.battle)
    private static final double ORDER_BATTLE     = 0.5;
    // what the target of an "Executive Order" does for the civilian ships counts this many times over
    private static final double ORDERED          = 2;
    // "Launch Scout" looks on a roll of 3 or more, and loses its raptor otherwise
    private static final double SCOUTS           = 6 / 8.0;
    private static final double MIRACLE          = 0.6;
    private static final double INFILTRATE       = 0.8;
    // A Personal Goal kept to the end costs its resource (rule 16.1), which ended more games at Kobol than the humans
    // won there, and its condition may not hold again: a human reveals it before almost any other action
    private static final double PERSONAL_GOAL    = 2.5;
    // Revealed short of 7 distance, the card goes into the Loyalty deck for a new one (rule 5.3.1.1), which may be a
    // Cylon card: a human keeps it until then while the 1 of its resource it costs at the end leaves more than 3
    private static final int    GOAL_KEPT_UNTIL_DISTANCE = 7;
    private static final int    GOAL_SAFE_RESOURCE       = 3;
    // The Admiral holds his nukes for the big battles: one costs this many times its worth at the start, and less and
    // less as the game nears its end or the Cylon ships around Galactica pass this many, until it is free: a nuke left
    // at the end was wasted
    private static final double NUKE_HELD        = 3;
    private static final double NUKE_RIPENS      = 1.3;
    // held closer while nobody seems to hold "Strategic Planning" for its roll, and freer when somebody does
    private static final double NUKE_UNPLANNED   = 1.2;
    private static final double NUKE_PLANNED     = 0.7;
    private static final int    NUKE_FEW_SHIPS   = 5;
    private static final double NUKE_MANY_SHIPS  = 10;
    // a trusted player who holds a card for the roll plays it this often
    private static final double OTHERS_LIFT      = 0.6;
    // a Quorum Card is worth a little in the hand too, and another one less the more the President holds
    private static final double KEEP_QUORUM      = 0.1;
    private static final double QUORUM_HELD      = 0.35;
    // a destination whose best action is worth less than this isn't worth moving for: the seat goes where another's
    // "Executive Order" would serve it, the President's and a pilot's own locations first
    static final double         LOW              = 0.35;
    private static final double ORDER_TITLE      = 0.3;
    private static final double ORDER_SPOT       = 0.25;
    private static final double ORDER_IDLE       = 0.1;
    // a resource low enough to spend a card on saving it, and one that Launch Scout's sort of play saves in any game
    private static final int    CRITICAL         = 3;
    private static final double FUEL_NEEDED      = 1.5;
    // the chance that a loss "Preventive Policy" softens comes this turn
    private static final double LOSS_THREATENED  = 0.5;
    // an action a human takes when nothing more urgent offers itself
    private static final double IDLE_ACTION      = 0.15;
    // "Negotiation" keeps the pursuit track where it is; its basestar comes to a clear or a crowded space
    private static final double PURSUIT_HELD     = 1.2;
    private static final double BASESTAR_PLACED  = 0.9;
    private static final double LAUNCH_PRESSED   = 0.1;
    private static final double LATER_LAUNCH     = 0.5;
    private static final int    NUKES_ENOUGH     = 2;
    private static final double ASSAULT_RAPTOR   = 0.5;
    private static final double TEST_LIMITS      = 0.8;
    private static final double TEST_DAMAGED     = 0.2;
    // a harm a hidden Cylon passes off as a mistake or a bad card: this much of it counts for him
    private static final double EXCUSED          = 0.5;
    // a neutral play that takes a hidden Cylon's action from the humans
    private static final double COVER            = 0.25;
    // a skill check costs everyone's cards: what its help is worth
    private static final double CHECK_CARDS      = 0.3;
    // a Mutiny Card for a Cylon costs him a card, for a human it may send him to the "Brig"
    private static final double MUTINY_ON_CYLON  = 0.5;
    private static final double MUTINY_ON_HUMAN  = 0.4;
    // the title "Administration" takes once the President holds a Mutiny Card, in the "Press Room" that gives it
    private static final double TITLE_PREPARED   = 0.5;
    private static final double EXECUTIVE_ORDER  = 2;
    private static final double TITLE_PASSED     = 0.2;
    // "Sickbay" and the "Brig" take a player's actions away
    private static final double SICKBAY          = -0.2;
    private static final double BRIG             = -1;
    // an answer by which the seat sends itself to the "Brig" (a Mutiny Card past the one it may keep): it never takes
    // one by its own action
    static final double         INTO_BRIG        = -10;
    // An attack on a centurion counts more the further it is along the boarding party's track, by its space; on the
    // last space it is a must, since its next step loses the game, and only a jump that wins the game comes first.
    private static final double[] CENTURION_URGENCY = {1, 1.5, 2.5};
    // "FTL Control" from the jump track's -3 space loses 3 population on a 6 or less: a human takes it only with this
    // many Cylon ships around Galactica (Board.cylonShipCount), FTL_RELIEF fewer for each of raiders next to the
    // civilian ships, a heavy raider about to board and Galactica badly damaged
    private static final int    FTL_EARLY_SHIPS  = 7;
    private static final int    FTL_RELIEF       = 2;
    private static final int    BADLY_DAMAGED    = 3;
    private static final double FTL_HELD         = -1;
    // A move between ships pays a card: made for an action really needed there, worth this much more than the card,
    // less the fuller the hand; with cards the hand limit takes anyway, for any action.
    private static final double PAID_MOVE        = 0.6;
    // "Critical Situation"'s extra action is played only where it matters: the card is kept for a critical turn
    private static final double CRITICAL_RESERVE = 0.6;
    // A human moves where nobody stands: what each other character at the destination takes off the move. Two at one
    // location act on the same threat, and one crisis hits both.
    private static final double CROWDED          = 0.3;
    // The abilities that need another character at his location ("Cult Leader", "Discharge of a Firearm"): he moves
    // to one for them.
    private static final List<CharacterAbility> TOGETHER = List.of(CharacterAbility.CULT_LEADER,
            CharacterAbility.DISCHARGE_OF_A_FIREARM);
    // "Captain's Cabin": the colors in the order they are named, and what a card there is worth to a player with an
    // empty hand, less with each card he holds
    private static final List<SkillCardColor> CABIN_ORDER = List.of(SkillCardColor.POLITICS, SkillCardColor.LEADERSHIP,
            SkillCardColor.TACTICS, SkillCardColor.ENGINEERING, SkillCardColor.PILOTING);
    private static final double CABIN_EMPTY      = 1.6;
    private static final double CABIN_PER_CARD   = 0.12;
    private static final double CABIN_LEAST      = 0.3;
    // Out of "Sickbay" before his turn a player draws his cards then and not 1 (rule 9.3), and leaves the trauma token
    // there to nobody.
    private static final double SICKBAY_CARDS    = 4;
    private static final double TRAUMA_TAKEN     = 0.5;
    // A Treachery card in a human's hand: it fills the hand and counts against nearly every check
    private static final double TREACHERY_HELD   = DRAW * 0.5;
    // the "Engine Room" takes two cards, and "Terminal Illness" for any location
    private static final int    ENGINE_ROOM_CARDS      = 2;
    private static final int    TERMINAL_ILLNESS_CARDS = 2;
    // the share of its jump space the "Engine Room" is worth in a calm game (engineRoomJump)
    private static final double CALM_ENGINE_ROOM = 0.5;
    // An attack on the occupation forces destroys one on a 5 or more (rule 8.4.2)
    private static final double FORCE_HIT        = 4 / 8.0;

    private final Situation situation;
    private final Outcomes  outcomes;
    private final Board     board;
    private final CardPlays plays;
    private final Missions  missions;
    private final Flights   flights;
    private       SkillCardColor cabinColor;

    ActionValues(Situation situation, Outcomes outcomes) {
        this.situation = situation;
        this.outcomes = outcomes;
        this.board = Board.of(situation.projection(), situation.tuning().value());
        this.plays = new CardPlays(situation, outcomes, this);
        this.missions = new Missions(situation, outcomes);
        this.flights = new Flights(board, situation.projection().galactica().ships());
    }

    Board board() {
        return board;
    }

    CardPlays plays() {
        return plays;
    }

    /**
     * What the answer is worth to the seat besides, whatever its side: the Mutiny Card it gets rid of, the once-per-game
     * use it spends, what it does for a Cylon Leader's Motive Cards, and for a hidden Cylon the harm it can pass off as a bad card or a mistake.
     */
    double own(Event event) {
        return switch (event) {
            case MutinyCardEvent card -> outcomes.mutinyCardPlayed() + excused(card);
            case DischargeOfAFirearmEvent shot -> plays.hiddenShot(shot) - Miracles.keep(outcomes, shot);
            case CharacterActionEvent action -> Motives.serves(situation, outcomes, action) - Miracles.keep(outcomes, action);
            case CharacterMovementEvent ability -> Motives.serves(situation, outcomes, ability) - Miracles.keep(outcomes, ability);
            case NegotiationEvent card -> excused(card);
            // a hidden President plays what tells nothing of him, and a hidden Cylon buries what helps the humans
            case QuorumCardEvent card -> situation.playing() == Side.HIDDEN_CYLON && plays.tellsNothing(card) ? COVER : 0;
            case LaunchScoutEvent ignored -> situation.playing() == Side.HIDDEN_CYLON ? COVER : 0;
            case null, default -> 0;
        };
    }

    // what Scored takes off a hidden Cylon's visible harm, given back, and a share of the harm for his side
    private double excused(Event event) {
        val harm = situation.playing() == Side.HIDDEN_CYLON ? Math.max(0, -of(event)) : 0;
        return harm * (Scored.VISIBLE_HARM + EXCUSED);
    }

    /**
     * What the answer is worth to the humans, {@code NaN} for one this table doesn't weigh (the reveal is the reveal
     * policy's) or the seat never takes (a Cylon's Personal Goal).
     */
    double of(Event event) {
        if (movesBack(event)) {
            return Double.NaN;
        }
        return switch (event) {
            case NoOpEvent ignored -> 0;
            case MoveEvent move -> lands(move.destination()) && !board.mayLand(situation.me().character()) ? Double.NaN
                    : intoBrig(move.discardCard()) ? INTO_BRIG
                    : location(move.destination()) - paidMove(move.discardCard()) + fighterMove(move.destination())
                    - crowded(move.destination()) + offNewCaprica(move.destination());
            case MoveFromDetentionEvent move -> location(move.destination());
            case MoveToGalacticaEvent move -> location(move.destination()) + offNewCaprica(move.destination());
            // the Admiral's order to leave is NewCapricaPolicy's: it ends the game
            case OrderGalacticaToLeaveEvent ignored -> Double.NaN;
            case AttackOccupationForcesEvent ignored -> attack(situation.me().location());
            case PrepareCivilianShipEvent ignored -> prepare();
            case EvacuateCivilianShipEvent evacuate -> evacuate(evacuate.area());
            case LeaveBrigEvent leave -> leave.destination() == null ? 0 : location(leave.destination());
            case MoveFromBrigEvent leave -> leave.destination() == null ? 0 : location(leave.destination());
            case ActivateViperEvent viper -> activation(viper.activation());
            case ActivateUnmannedViperEvent viper -> activation(viper.activation());
            case ProtectTheFleetEvent viper -> activation(viper.activation());
            case GrantedViperActivationEvent viper -> activation(viper.activation());
            case LaunchViperEvent launch -> launch.pilot() == null
                    ? LAUNCH + flights.launch(launch.location(), false) + unmanned(launch.shipType()) : pilotLaunch(launch);
            case GrantEvent grant -> grant(grant.grant());
            case SkillCardEvent card -> skillCard(card) - cost(card.card());
            case QuorumCardEvent card -> quorum(card);
            case MutinyCardEvent card -> mutiny(card).map(played -> plays.mutiny(played, card)).orElse(UNKNOWN);
            case LaunchNukeEvent nuke -> nuke(nuke.area());
            case CagPilotActionEvent cag -> cagPilotAction(activation(cag.activation()));
            case PassCagTitleEvent cag -> activation(cag.activation()) - TITLE_PASSED;
            case PresidentTitleActionEvent ignored -> quorumDraw();
            case DrawQuorumCardEvent ignored -> quorumDraw();
            case OrganizedLocationEvent organized -> undamaged(organized.location(), situation.me());
            case RevealPersonalGoalEvent goal -> personalGoal(goal);
            case HumanFleetInfiltrateEvent ignored -> INFILTRATE;
            case AttorneyEvent attorney -> attorney(attorney);
            case CharacterActionEvent action -> plays.character(action);
            case CharacterMovementEvent ability -> plays.movement(ability);
            default -> locationAction(event);
        };
    }

    private double locationAction(Event event) {
        return switch (event) {
            case WeaponsControlEvent weapons -> board.ship(weapons.cylonShipId())
                    .map(ship -> hit((ShipType) null, ship) * board.kill(ship)).orElse(0.0);
            case CommandEvent ignored -> guarding(Location.COMMAND, command());
            case CommunicationsEvent comms -> guarding(Location.COMMUNICATIONS, communications(comms));
            case ResearchLabEvent lab -> draw(lab.skillCardColor());
            case ArmoryEvent armory -> armory(armory.centurionId());
            // an accusation is the accuse policy's, past the seat's threshold
            case AdmiralsQuartersEvent ignored -> Double.NaN;
            case AirlockEvent ignored -> Double.NaN;
            // the check out costs nothing when it fails, so a human tries it rather than let the action go
            case BrigEvent ignored -> Math.max(situation.playing().cylon() ? Double.NEGATIVE_INFINITY : UNKNOWN,
                    check(SkillCheckType.BRIG, situation.seat()));
            case FTLControlEvent ignored -> ftl();
            case HangarDeckEvent ignored -> board.otherPilotInSpace(situation.me().character()) ? Double.NaN
                    : hangarDeck();
            case PressRoomEvent press -> pressRoom(press.targetPlayer());
            case PresidentsOfficeEvent ignored -> presidentsOffice();
            case QuorumChamberEvent ignored -> quorumChamber();
            case AdministrationEvent ignored -> administration();
            case EngineRoomEvent room -> engineRoom(List.of(room.discardCard1(), room.discardCard2()));
            case MainBatteriesEvent batteries -> mainBatteries(batteries.spaceLocation());
            case PegasusCicEvent cic -> board.ship(cic.basestarId())
                    .map(ship -> GALACTICA_BASESTAR_HIT * BASESTAR_DAMAGE * board.kill(ship)).orElse(0.0);
            case BridgeEvent ignored -> missions.held() ? Double.NaN : missions.bridge();
            case TacticalPlotEvent ignored -> missions.tacticalPlot();
            case CaptainsCabinEvent cabin -> cabin.color() == cabinColor() ? captainsCabin(cabin.color()) : Double.NaN;
            case HybridTankEvent tank -> LOOK - rebelCost(tank.superCrisisCard() == null);
            case DatastreamEvent stream -> 3 * DRAW - rebelCost(stream.superCrisisCard() == null);
            case RaiderBayEvent bay -> 2 * LAUNCH + 4 * RAIDER_HIT * 0.3 - rebelCost(bay.superCrisisCard() == null);
            case ResistanceHqEvent hq -> check(SkillCheckType.RESISTANCE_HQ, hq.targetPlayer());
            // as the "Brig"'s: the check out costs nothing when it fails
            case DetentionEvent ignored -> Math.max(situation.playing().cylon() ? Double.NEGATIVE_INFINITY : UNKNOWN,
                    check(SkillCheckType.DETENTION, situation.seat()));
            case OccupationAuthorityEvent ignored -> DRAW + LOOK;
            case BreedersCanyonEvent ignored -> breedersCanyon();
            case ShipyardEvent shipyard -> shipyard.launchArea() == null ? prepare()
                    : evacuate(shipyard.launchArea()) + Math.max(0, offNewCaprica(Location.COMMAND));
            default -> {
                val harm = RevealedCylonPolicy.harm(situation, outcomes, event);
                yield Double.isNaN(harm) ? (event instanceof RevealCylonEvent ? Double.NaN : UNKNOWN) : -harm;
            }
        };
    }

    /**
     * What the best action at the location is worth to the seat, were it there: what a move there is for.
     */
    double location(Location location) {
        if (location != null && damaged(location)) {
            return repairPlanned(location);
        }
        return Math.max(location(location, situation.me()), selfDestruction(location))
                + standby(location, situation.me()) + inFighter(location);
    }

    /**
     * Where the seat stands or goes without an action worth it there: by what another's "Executive Order" would have it
     * do, as president or pilot at its own location, else draw cards, fly the vipers or fight the boarding party.
     */
    double orderSpot(Location location) {
        if (location == null || damaged(location)) {
            return 0;
        }
        val me = situation.me().character();
        return switch (location) {
            case QUORUM_CHAMBER -> me != null && me == situation.projection().titles().president() ? ORDER_TITLE : 0;
            case HANGAR_DECK -> launches(me) ? ORDER_TITLE : 0;
            case RESEARCH_LAB, PRESIDENTS_OFFICE -> ORDER_SPOT;
            case COMMAND, COMMUNICATIONS -> board.civilians().isEmpty() ? ORDER_IDLE : ORDER_SPOT;
            case ARMORY -> situation.projection().galactica().boardingParty().isEmpty() ? 0 : ORDER_SPOT;
            default -> location.isSpaceLocation() ? inFighter(location) : 0;
        };
    }

    /**
     * Whether the pilot has a fighter to launch in, in the "Reserves" or unmanned in space, and nobody else flies yet.
     */
    boolean launches(Character pilot) {
        val galactica = situation.projection().galactica();
        return pilot != null && pilot.canPilot() && !board.otherPilotInSpace(pilot) && (!board.unmanned().isEmpty()
                || galactica.reserves().stream().anyMatch(ship -> Board.FIGHTERS.contains(ship.type())));
    }

    // Whether the seat may play the card for its "Action:" at all: "Specialized" forbids an Engineering Card's, "Reluctant"
    // costs another card, and a scout risks a raptor of the "Reserves" (rule 13.5).
    private boolean playable(SkillCardType type) {
        val me = situation.me();
        val abilities = me.character() == null ? List.<CharacterAbility>of() : CharacterAbility.of(me.character());
        if (type.color() == SkillCardColor.ENGINEERING && abilities.contains(CharacterAbility.SPECIALIZED)
                || abilities.contains(CharacterAbility.RELUCTANT) && me.skillCards().count() < 2) {
            return false;
        }
        return type != SkillCardType.LAUNCH_SCOUT && type != SkillCardType.SCOUTING_FOR_FUEL
                || situation.projection().galactica().reserves().stream().anyMatch(ship -> ship.type() == ShipType.RAPTOR);
    }

    // A human with "Repair" in hand goes to a damaged location to repair it, for the card.
    private double repairPlanned(Location location) {
        if (situation.playing() != Side.HUMAN || !playable(SkillCardType.REPAIR)) {
            return 0;
        }
        val hand = situation.me().skillCards().cards();
        return hand == null ? 0 : hand.stream()
                .filter(card -> card.type() == SkillCardType.REPAIR)
                .mapToDouble(card -> Math.max(0, repair(location) - cost(card)))
                .max().orElse(0);
    }

    /**
     * What the location repaired is worth: more the more locations of its ship are damaged, nothing undamaged.
     */
    double repair(Location location) {
        if (location == null || !damaged(location)) {
            return 0;
        }
        return outcomes.gain(LocationsArea.PEGASUS.locations().contains(location) ? Measure.PEGASUS_DAMAGE
                : Measure.GALACTICA_DAMAGE, -1);
    }

    /**
     * The best repair on either ship, 0 with nothing damaged.
     */
    double bestRepair() {
        return Stream.of(Location.values()).mapToDouble(this::repair).max().orElse(0);
    }

    /**
     * The best actions of that many different locations, wherever the seat is.
     */
    double locations(int most) {
        return Stream.of(Location.values())
                .filter(location -> !location.isSpaceLocation() && location.area() != LocationsArea.CYLON_LOCATIONS)
                .map(location -> location(location, situation.me()))
                .sorted(Comparator.reverseOrder())
                .limit(most)
                .mapToDouble(Double::doubleValue)
                .sum();
    }

    // A Quorum Card drawn, less with a hand to play from already.
    private double quorumDraw() {
        return DRAW / (1 + QUORUM_HELD * situation.projection().presidentHand().count());
    }

    // "Quorum Chamber": a card drawn, then the best one held played or another drawn.
    private double quorumChamber() {
        val held = situation.projection().presidentHand().cards();
        val best = held == null ? 0 : held.stream().mapToDouble(card -> outcomes.forSide(plays.held(card))).max().orElse(0);
        return quorumDraw() + LOOK + Math.max(quorumDraw(), Math.max(0, best) / 2);
    }

    // A pilot who stays in space keeps his fighter there.
    private double inFighter(Location location) {
        return location != null && location.isSpaceLocation() && board.piloted(situation.me().character()).isPresent()
                ? IN_FIGHTER : 0;
    }

    // A fighter moved straight back to the space area the seat moved it out of in this turn (BotMemory.leftThisTurn):
    // nothing changed there since, so the second move undoes the first.
    private boolean movesBack(Event event) {
        val memory = situation.memory();
        val piloted = board.piloted(situation.me().character());
        return switch (event) {
            case MoveEvent move -> piloted.isPresent() && move.destination() != null
                    && memory.leftThisTurn(piloted.get().id(), move.destination());
            case FullThrottleEvent full -> piloted.isPresent() && full.destination() != null
                    && memory.leftThisTurn(piloted.get().id(), full.destination());
            default -> {
                val activation = activationOf(event);
                yield activation != null && activation.moveLocation() != null && activation.humanFighterId() != null
                        && memory.leftThisTurn(activation.humanFighterId(), activation.moveLocation());
            }
        };
    }

    /**
     * The viper activation an answer makes, {@code null} for none: its own, the CAG's, or the first of "Combat
     * Veteran".
     */
    static ViperActivation activationOf(Event event) {
        return switch (event) {
            case ActivateViperEvent viper -> viper.activation();
            case ActivateUnmannedViperEvent viper -> viper.activation();
            case ProtectTheFleetEvent viper -> viper.activation();
            case GrantedViperActivationEvent viper -> viper.activation();
            case CagPilotActionEvent cag -> cag.activation();
            case PassCagTitleEvent cag -> cag.activation();
            case CombatVeteranEvent veteran -> veteran.first();
            case null, default -> null;
        };
    }

    // A move aboard: for a pilot in space, a landing, which he makes from an assault raptor only with Galactica's space
    // clear (Board.mayLand); otherwise the move is no answer for him.
    private static boolean lands(Location destination) {
        return destination != null && !destination.isSpaceLocation();
    }

    // A pilot's move takes his fighter out of its area: to another area, or to the "Reserves" when he lands aboard.
    private double fighterMove(Location destination) {
        if (destination == null) {
            return 0;
        }
        return board.piloted(situation.me().character())
                .map(fighter -> destination.isSpaceLocation() ? flights.move(fighter.id(), destination)
                        : flights.land(fighter.id()))
                .orElse(0.0);
    }

    // A pilot's own launch. One pilot in space is enough: with another one there the bot stays aboard, and declines
    // the launch where he may (a forced one is the default policy's). Otherwise he launches where his fighter has
    // work, next to a heavy raider in the launch area, which boards Galactica when it next activates, and else closer
    // to the civilian ships, which the raiders come for.
    private double pilotLaunch(LaunchViperEvent launch) {
        if (board.otherPilotInSpace(launch.pilot())) {
            return Double.NaN;
        }
        val area = launch.location();
        val heavyRaider = cylonShips().filter(ship -> ship.location() == area && ship.type() == ShipType.HEAVY_RAIDER)
                .mapToDouble(ship -> hit(launch.shipType(), ship) * board.kill(ship)).max().orElse(0);
        return LAUNCH + flights.launch(area, true) + piloted(launch) + heavyRaider + board.nearCivilians(area)
                + actionIn(launch.shipType(), area, null);
    }

    // the fighter a pilot launches in
    private static double piloted(LaunchViperEvent launch) {
        if (launch.shipType() == null) {
            return 0;
        }
        return switch (launch.shipType()) {
            case ASSAULT_RAPTOR -> PILOTED_RAPTOR;
            case VIPER -> PILOTED_MARK_II;
            default -> 0;
        };
    }

    // the fighter an unmanned launch takes
    private static double unmanned(ShipType type) {
        if (type == null) {
            return 0;
        }
        return switch (type) {
            case VIPER_MARK_VII -> UNMANNED_MARK_VII;
            case VIPER -> UNMANNED_MARK_II;
            default -> 0;
        };
    }

    // "Self Destruction" holds in "Sickbay" and the "Brig": its human reveals it there rather than move out first.
    private double selfDestruction(Location location) {
        val cards = situation.me().loyaltyCards().cards();
        return (location == Location.SICKBAY || location == Location.BRIG) && !situation.playing().cylon()
                && cards != null && cards.contains(LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION)
                ? PERSONAL_GOAL : Double.NEGATIVE_INFINITY;
    }

    // A human at "Communications" or "Command" with civilian ships in space is where another's "Executive Order" sends
    // him back to them.
    private double standby(Location location, PlayerProjection me) {
        if ((location != Location.COMMUNICATIONS && location != Location.COMMAND) || me.revealedCylon()
                || board.civilians().isEmpty() || damaged(location)) {
            return 0;
        }
        return STANDBY * Math.max(0, location(location, me));
    }

    // as the player would act there: a pilot launches, the President draws Quorum Cards
    double location(Location location, PlayerProjection me) {
        if (location == null) {
            return 0;
        }
        if (location.isSpaceLocation()) {
            return spaceArea(location, me);
        }
        return damaged(location) || barred(location, me) ? 0 : undamaged(location, me);
    }

    /**
     * What his sheet keeps him from activating: "Bent on Revenge" the jump, "Convicted Criminal" a location another
     * character is in, and "Terminal Illness" takes two cards for it.
     */
    boolean barred(Location location, PlayerProjection player) {
        if (player.character() == null) {
            return false;
        }
        val abilities = CharacterAbility.of(player.character());
        return abilities.contains(CharacterAbility.BENT_ON_REVENGE)
                && (location == Location.FTL_CONTROL || location == Location.ENGINE_ROOM)
                || abilities.contains(CharacterAbility.CONVICTED_CRIMINAL)
                && location != Location.BRIG && location != Location.DETENTION
                && situation.projection().players().stream()
                .anyMatch(other -> other.number() != player.number() && other.location() == location)
                || abilities.contains(CharacterAbility.TERMINAL_ILLNESS)
                && player.skillCards().count() < TERMINAL_ILLNESS_CARDS;
    }

    // the location's action, whatever its damage: "Unorthodox Plan" takes a damaged location's too
    private double undamaged(Location location, PlayerProjection me) {
        val president = me.character() != null && me.character() == situation.projection().titles().president();
        return switch (location) {
            case FTL_CONTROL -> ftl();
            case WEAPONS_CONTROL -> cylonShips().mapToDouble(ship -> hit((ShipType) null, ship) * board.kill(ship)).max().orElse(0);
            case COMMUNICATIONS -> communications();
            case RESEARCH_LAB -> Math.max(draw(SkillCardColor.ENGINEERING), draw(SkillCardColor.TACTICS));
            case ARMORY -> situation.projection().galactica().boardingParty().stream()
                    .mapToDouble(centurion -> armory(centurion.id())).max().orElse(0);
            case COMMAND -> command();
            case ADMIRALS_QUARTERS, AIRLOCK -> 0;
            case HANGAR_DECK -> launches(me.character()) ? hangarDeck() : 0;
            case SICKBAY -> SICKBAY;
            case BRIG -> BRIG;
            case PRESS_ROOM -> others().mapToDouble(this::pressRoom).filter(worth -> !Double.isNaN(worth)).max().orElse(0);
            case PRESIDENTS_OFFICE -> presidentsOffice();
            case QUORUM_CHAMBER -> president ? quorumChamber() : 0;
            case ADMINISTRATION -> administration();
            case ENGINE_ROOM -> engineRoomActivated() || me.skillCards().count() < ENGINE_ROOM_CARDS ? 0
                    : engineRoomJump() - ENGINE_ROOM_CARDS * cheapestCard();
            case MAIN_BATTERIES -> board.areas().stream().mapToDouble(this::mainBatteries).max().orElse(0);
            case PEGASUS_CIC -> cylonShips().filter(ship -> ship.type() == ShipType.BASESTAR)
                    .mapToDouble(ship -> GALACTICA_BASESTAR_HIT * BASESTAR_DAMAGE * board.kill(ship)).max().orElse(0);
            case BRIDGE -> missions.bridge();
            case TACTICAL_PLOT -> missions.tacticalPlot();
            case CAPTAINS_CABIN -> cabinColor() == null ? 0 : captainsCabin(cabinColor());
            case HYBRID_TANK, DATASTREAM, RAIDER_BAY -> 0;
            case MEDICAL_CENTER -> 0;
            case RESISTANCE_HQ -> humanAction(me) ? resistanceHq()
                    : -RevealedCylonPolicy.location(situation, outcomes, location);
            case DETENTION -> humanAction(me) ? Math.max(UNKNOWN, check(SkillCheckType.DETENTION, me.number())) : 0;
            case OCCUPATION_AUTHORITY -> Math.max(attack(location), humanAction(me) ? (president ? DRAW + LOOK : 0)
                    : -RevealedCylonPolicy.location(situation, outcomes, location));
            case BREEDERS_CANYON -> Math.max(attack(location), humanAction(me) ? breedersCanyon()
                    : -RevealedCylonPolicy.location(situation, outcomes, location));
            case SHIPYARD -> Math.max(attack(location), humanAction(me) ? shipyard()
                    : -RevealedCylonPolicy.location(situation, outcomes, location));
            case HUMAN_FLEET -> me.character() != null && me.character().type() == CharacterType.CYLON_LEADER
                    ? INFILTRATE : -RevealedCylonPolicy.location(situation, outcomes, location);
            default -> -RevealedCylonPolicy.location(situation, outcomes, location);
        };
    }

    // The best a pilot's fighter does with an action in the area, from which it may go on toward its target; `fighter`
    // null for one he is about to launch.
    private double actionIn(ShipType type, Location area, ShipProjection fighter) {
        val attack = cylonShips().filter(ship -> ship.location() == area)
                .mapToDouble(ship -> hit(type, ship) * board.kill(ship)).max().orElse(0);
        val escort = board.civilians().stream().filter(civilian -> civilian.location() == area)
                .mapToDouble(this::pilotsEscort).max().orElse(0);
        val here = pilotIn(area, fighter);
        val onward = Board.nextTo(area).stream().filter(to -> fighter == null || to != fighter.location())
                .mapToDouble(to -> pilotIn(to, fighter) - here).max().orElse(0);
        return Math.max(Math.max(attack, escort), onward);
    }

    private double pilotIn(Location area, ShipProjection fighter) {
        return fighter == null ? flights.launch(area, true) : flights.move(fighter.id(), area);
    }

    private double pilotsEscort(ShipProjection civilian) {
        return board.escort(civilian) * (board.mostEndangered(civilian.id()) ? Flights.PILOT : 1);
    }

    // A pilot's fighter in the area: its best attack there, by its type, or its escort of a civilian ship there.
    private double spaceArea(Location area, PlayerProjection me) {
        val own = board.piloted(me.character());
        if (own.isPresent()) {
            return actionIn(own.get().type(), area, own.get());
        }
        val type = board.piloted(me.character()).map(ShipProjection::type).orElse(ShipType.VIPER);
        val attack = cylonShips().filter(ship -> ship.location() == area)
                .mapToDouble(ship -> hit(type, ship) * board.kill(ship)).max().orElse(0);
        val escort = board.civilians().stream().filter(civilian -> civilian.location() == area)
                .mapToDouble(board::escort).max().orElse(0);
        return Math.max(attack, escort);
    }

    /**
     * What one activation of a viper does: an attack by its hit chance, a launch or a move toward the danger, an
     * escort of a civilian ship the raiders threaten.
     */
    double activation(ViperActivation activation) {
        if (activation == null) {
            return 0;
        }
        if (activation.attackCylonShipId() != null) {
            val fighter = activation.humanFighterId() == null ? null : board.ship(activation.humanFighterId()).orElse(null);
            return board.ship(activation.attackCylonShipId())
                    .map(ship -> threatens(ship) ? guarding(hit(fighter, ship) * board.kill(ship))
                            : hit(fighter, ship) * board.kill(ship)).orElse(0.0);
        }
        if (activation.launchLocation() != null) {
            return unmannedLaunch(activation.launchLocation(), activation.launchShipType());
        }
        if (activation.moveLocation() != null) {
            return activation.humanFighterId() == null ? 0
                    : flights.move(activation.humanFighterId(), activation.moveLocation());
        }
        if (activation.escortCivilianShipId() != null) {
            val piloted = activation.humanFighterId() != null
                    && board.ship(activation.humanFighterId()).filter(fighter -> fighter.pilot() != null).isPresent();
            return board.ship(activation.escortCivilianShipId())
                    .map(civilian -> piloted ? pilotsEscort(civilian) : board.escort(civilian))
                    .map(this::guarding).orElse(0.0);
        }
        return 0;
    }

    // a raider with a civilian ship in its area
    private boolean threatens(ShipProjection ship) {
        return ship.type() == ShipType.RAIDER && board.count(ship.location(), ShipType.CIVILIAN) > 0;
    }

    // An unmanned viper launched where it has work in space (Board.vipersNeeded); with none it stays in the "Reserves".
    private double unmannedLaunch(Location area, ShipType type) {
        return (board.vipersNeeded() ? LAUNCH + flights.launch(area, false) : -LAUNCH) + unmanned(type);
    }

    // The CAG's action while piloting, an unmanned viper's activation and then another action: the other action is
    // the one he gives up, so it adds nothing to an activation that isn't worth doing.
    private static double cagPilotAction(double activation) {
        return activation > 0 ? activation + EXTRA_ACTION : activation;
    }

    // The best activation of a fighter in space: an attack in its area, an escort of a civilian ship there, or a move
    // to an area next to it.
    private double bestActivation(ShipProjection fighter) {
        val area = fighter.location();
        val attack = cylonShips().filter(cylon -> cylon.location() == area)
                .mapToDouble(cylon -> hit(fighter, cylon) * board.kill(cylon)).max().orElse(0);
        val escort = board.civilians().stream().filter(civilian -> civilian.location() == area)
                .mapToDouble(board::escort).max().orElse(0);
        val move = Board.nextTo(area).stream()
                .mapToDouble(to -> flights.move(fighter.id(), to)).max().orElse(0);
        return Math.max(Math.max(attack, escort), move);
    }

    // "Hangar Deck": the pilot launches where his viper does the most with the action that follows and the ones after it,
    // and he keeps his fighter in space.
    private double hangarDeck() {
        return LAUNCH + EXTRA_ACTION + IN_FIGHTER + Board.LAUNCH_AREAS.stream()
                .mapToDouble(area -> flights.launch(area, true) + actionIn(ShipType.VIPER, area, null)).max().orElse(0);
    }

    private static double hit(ShipProjection fighter, ShipProjection target) {
        return hit(fighter == null ? null : fighter.type(), target);
    }

    // by a fighter of the type, or by Galactica without one
    static double hit(ShipType fighter, ShipProjection target) {
        return switch (target.type()) {
            case RAIDER -> RAIDER_HIT;
            case HEAVY_RAIDER -> HEAVY_RAIDER_HIT;
            case BASESTAR -> BASESTAR_DAMAGE * (fighter == null ? GALACTICA_BASESTAR_HIT
                    : fighter == ShipType.ASSAULT_RAPTOR ? RAPTOR_BASESTAR_HIT : VIPER_BASESTAR_HIT);
            default -> 0;
        };
    }

    private static boolean isCylon(ShipType type) {
        return type == ShipType.RAIDER || type == ShipType.HEAVY_RAIDER || type == ShipType.BASESTAR;
    }

    Stream<ShipProjection> cylonShips() {
        return situation.projection().galactica().ships().stream()
                .filter(ship -> ship.location() != null && ship.location().isSpaceLocation() && isCylon(ship.type()));
    }

    // "Main Batteries" (Pegasus) hits only raiders: a roll of 4 to 6 destroys 2 of the area's, 7 or 8 four, while 2 or 3
    // damages a fighter there and 1 destroys a civilian ship there. The raiders count more as the battle goes badly.
    private double mainBatteries(Location area) {
        val raiders = cylonShips().filter(ship -> ship.location() == area && ship.type() == ShipType.RAIDER)
                .map(board::kill).sorted(Comparator.reverseOrder()).toList();
        val two = raiders.stream().limit(2).mapToDouble(Double::doubleValue).sum();
        val four = raiders.stream().limit(4).mapToDouble(Double::doubleValue).sum();
        val fighter = board.fighters(area) > 0 ? situation.tuning().value().viper() : 0;
        val civilian = board.count(area, ShipType.CIVILIAN) > 0 ? board.civilianLoss() : 0;
        return board.pressure() * (3 / 8.0 * two + 2 / 8.0 * four) - 2 / 8.0 * fighter - 1 / 8.0 * civilian;
    }

    // "Command": up to 2 unmanned vipers, each its best activation.
    private double command() {
        return command(2);
    }

    /**
     * The best activations of that many unmanned vipers.
     */
    double command(int most) {
        val values = new ArrayList<Double>();
        board.unmanned().forEach(ship -> values.add(bestActivation(ship)));
        val reserves = !board.vipersNeeded() ? 0 : situation.projection().galactica().reserves().stream()
                .filter(ship -> ship.type() == ShipType.VIPER || ship.type() == ShipType.VIPER_MARK_VII).count();
        val launch = LAUNCH + Math.max(0, Board.LAUNCH_AREAS.stream().mapToDouble(area -> flights.launch(area, false))
                .max().orElse(0));
        for (int i = 0; i < Math.min(most, reserves); i++) {
            // the ones after the first two find less left to do
            values.add(launch * Math.pow(LATER_LAUNCH, Math.max(0, i - 1)));
        }
        return values.stream().sorted(Comparator.reverseOrder()).limit(most).mapToDouble(Double::doubleValue).sum();
    }

    // "Communications": the two civilian ships the raiders threaten most, each moved where they threaten it least.
    private double communications() {
        return board.civilians().stream().map(board::bestCivilianMove).sorted(Comparator.reverseOrder()).limit(2)
                .mapToDouble(Double::doubleValue).sum();
    }

    // the two it looks at; "Efficient" looks at all of them
    private double communications(CommunicationsEvent event) {
        if (event.civilianShipId1() == null && event.civilianShipId2() == null) {
            return communications();
        }
        return Stream.of(event.civilianShipId1(), event.civilianShipId2()).filter(Objects::nonNull)
                .map(board::ship).flatMap(Optional::stream).mapToDouble(board::bestCivilianMove).sum();
    }

    private double draw(SkillCardColor color) {
        return DRAW * (0.5 + CardWorth.need(color));
    }

    // "Armory": the centurion destroyed on a 7 or 8, by its space along the track.
    private double armory(int id) {
        return situation.projection().galactica().boardingParty().stream()
                .filter(centurion -> centurion.id() == id)
                .mapToDouble(centurion -> {
                    val space = centurion.position().ordinal();
                    return space < CENTURION_URGENCY.length ? CENTURION_HIT * centurion(id) * CENTURION_URGENCY[space]
                            : CENTURION_HIT * situation.tuning().value().cliff();
                })
                .findFirst()
                .orElse(0);
    }

    // A "Human Action" of New Caprica's board is a human player's, an Infiltrating Cylon Leader's too (rule 9.8.1).
    private static boolean humanAction(PlayerProjection me) {
        return Position.human(me);
    }

    private static boolean onNewCaprica(Location location) {
        return location != null && LocationsArea.NEW_CAPRICA.locations().contains(location);
    }

    // "Resistance HQ": the check on the other character on New Caprica it pays most to execute (rule 14.4.6).
    private double resistanceHq() {
        return situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && onNewCaprica(player.location()))
                .mapToDouble(player -> check(SkillCheckType.RESISTANCE_HQ, player.number()))
                .max().orElse(0);
    }

    // "Breeder's Canyon", while Galactica is away: the highest resource for a step of the jump track toward the return.
    private double breedersCanyon() {
        if (!galacticaAway()) {
            return 0;
        }
        val position = outcomes.position();
        var highest = Measure.FUEL;
        for (val resource : new Measure[]{Measure.FOOD, Measure.MORALE, Measure.POPULATION}) {
            if (position.level(resource) > position.level(highest)) {
                highest = resource;
            }
        }
        return outcomes.gain(Effect.of(Map.of(highest, -1, Measure.JUMP, 1)));
    }

    /**
     * Whether Galactica is away from New Caprica, and what is in space out of reach (rule 14.4).
     */
    boolean galacticaAway() {
        val occupation = outcomes.position().occupation();
        return occupation != null && occupation.away();
    }

    // "Shipyard": an evacuation once Galactica is in orbit, else a ship prepared.
    private double shipyard() {
        val occupation = outcomes.position().occupation();
        if (occupation == null) {
            return 0;
        }
        val evacuation = occupation.away() || occupation.prepared() == 0 ? Double.NEGATIVE_INFINITY
                : Board.LAUNCH_AREAS.stream().mapToDouble(this::evacuate).max().orElse(Double.NEGATIVE_INFINITY);
        return Math.max(prepare(), evacuation);
    }

    // The top Locked ship to the Prepared stack (rule 14.3.1), whose ships stay behind less often.
    private double prepare() {
        val occupation = outcomes.position().occupation();
        if (occupation == null || occupation.locked() == 0) {
            return 0;
        }
        return outcomes.gain(occupation.withShips(occupation.locked() - 1, occupation.prepared() + 1));
    }

    // The top Prepared ship into the launch area (rule 14.3.2): off the planet, in the raiders' reach there.
    private double evacuate(Location area) {
        val occupation = outcomes.position().occupation();
        if (occupation == null || occupation.prepared() == 0) {
            return 0;
        }
        return outcomes.gain(occupation.withShips(occupation.locked(), occupation.prepared() - 1))
                + outcomes.gain(Measure.CIVILIAN_SHIPS, 1) - board.civilianThreat() * board.raiderReach(area);
    }

    // A human's move off New Caprica once Galactica is in orbit saves him from being left behind (rule 14.6); a move
    // back there costs it.
    private double offNewCaprica(Location destination) {
        val me = situation.me();
        val occupation = outcomes.position().occupation();
        if (occupation == null || occupation.away() || !humanAction(me) || destination == null
                || onNewCaprica(destination) == onNewCaprica(me.location())) {
            return 0;
        }
        val humans = occupation.humans() + (onNewCaprica(destination) ? 1 : -1);
        return outcomes.gain(occupation.withHumans(Math.max(0, humans)));
    }

    // An attack on the occupation force at the location, the seat's if it is human (rules 8.4.2, 14.4.6): one fewer on
    // the track toward the "Shipyard".
    private double attack(Location location) {
        return humanAction(situation.me()) ? FORCE_HIT * forceGone(location) : 0;
    }

    /**
     * What an occupation force destroyed at the location is worth to the humans, 0 where none stands.
     */
    double forceGone(Location location) {
        val occupation = outcomes.position().occupation();
        if (occupation == null) {
            return 0;
        }
        val fewer = fewer(occupation, location);
        return fewer == null ? 0 : outcomes.gain(fewer);
    }

    /**
     * What so many occupation forces destroyed are worth, those furthest toward the "Shipyard" first.
     */
    double forcesGone(int count) {
        var occupation = outcomes.position().occupation();
        if (occupation == null) {
            return 0;
        }
        for (int destroyed = 0; destroyed < count; destroyed++) {
            for (val location : List.of(Location.SHIPYARD, Location.BREEDERS_CANYON, Location.OCCUPATION_AUTHORITY)) {
                val fewer = fewer(occupation, location);
                if (fewer != null) {
                    occupation = fewer;
                    break;
                }
            }
        }
        return outcomes.gain(occupation);
    }

    private static Position.Occupation fewer(Position.Occupation occupation, Location location) {
        return switch (location) {
            case OCCUPATION_AUTHORITY -> occupation.authority() == 0 ? null
                    : occupation.withForces(occupation.authority() - 1, occupation.canyon(), occupation.shipyard());
            case BREEDERS_CANYON -> occupation.canyon() == 0 ? null
                    : occupation.withForces(occupation.authority(), occupation.canyon() - 1, occupation.shipyard());
            case SHIPYARD -> occupation.shipyard() == 0 ? null
                    : occupation.withForces(occupation.authority(), occupation.canyon(), occupation.shipyard() - 1);
            case null, default -> null;
        };
    }

    // "Administration" draws the seat a Mutiny Card, for the title of a President who holds one: a human takes it from
    // one he takes for a Cylon.
    private double administration() {
        return outcomes.drawsIntoBrig() ? INTO_BRIG : UNKNOWN - outcomes.mutinyCardDrawn()
                + (plays.presidentMutinous() ? plays.presidentReplaced() : 0);
    }

    // "Engine Room": the jump track a space on, for two cards. Activated already this turn, it adds nothing: the next
    // Crisis Card takes one activation.
    private double engineRoom(List<SkillCard> cards) {
        if (engineRoomActivated()) {
            return Double.NaN;
        }
        return outcomes.discardsIntoBrig(cards) ? INTO_BRIG : engineRoomJump() - outcomes.discardCost(cards);
    }

    private boolean engineRoomActivated() {
        val pegasus = situation.projection().pegasus();
        return pegasus != null && pegasus.engineRoomActivated();
    }

    // The space the "Engine Room" moves the jump track, less in a calm game, where the two cards are worth keeping for
    // the checks: no Cylon ship around Galactica, no Cylon the seat knows of or suspects, before the Sleeper Agent phase.
    private double engineRoomJump() {
        val jump = outcomes.gain(Measure.JUMP, 1);
        return calm() ? CALM_ENGINE_ROOM * jump : jump;
    }

    private boolean calm() {
        return board.cylonShipCount() == 0 && !situation.memory().sleeperAgentPhase()
                && situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat())
                .noneMatch(player -> player.revealedCylon() || outcomes.suspicion().suspects(player.number()));
    }

    boolean intoBrig(SkillCard card) {
        return card != null && outcomes.discardsIntoBrig(List.of(card));
    }

    // The card a move between ships discards, and the margin the action there has to beat it by: none for a card the
    // hand limit takes anyway, otherwise less the fuller the hand.
    private double paidMove(SkillCard card) {
        if (card == null) {
            return 0;
        }
        val cost = discard(card);
        return cost <= 0 ? cost : cost + PAID_MOVE * (1 - outcomes.fullness());
    }

    // "Attorney" (once a game): a player out of the "Brig" to a location, the seat itself above all, or a player it
    // trusts; a suspect stays in. Another player's cards go to Romo, and stay with the humans.
    private double attorney(AttorneyEvent event) {
        val target = event.targetPlayerNumber();
        val out = outcomes.value(Effect.of(Map.of(Measure.BRIG, -1)), target) - outcomes.value();
        val there = event.destination() == null ? 0 : location(event.destination(), situation.player(target));
        return out + STANDBY * Math.max(0, there);
    }

    /**
     * What destroying the centurion gains the humans, more the further it is along the track; 0 for any other ship.
     */
    double centurionGone(int id) {
        return situation.projection().galactica().boardingParty().stream()
                .filter(centurion -> centurion.id() == id)
                .mapToDouble(centurion -> centurion.position().ordinal() < CENTURION_URGENCY.length
                        ? centurion(id) * CENTURION_URGENCY[centurion.position().ordinal()]
                        : situation.tuning().value().cliff())
                .findFirst()
                .orElse(0);
    }

    // What destroying the centurion gains the humans: the steps it has come off the track.
    private double centurion(int id) {
        return situation.projection().galactica().boardingParty().stream()
                .filter(centurion -> centurion.id() == id)
                .mapToDouble(centurion -> outcomes.gain(Measure.CENTURIONS, -(centurion.position().ordinal() + 1)))
                .findFirst()
                .orElse(0);
    }

    // A location's check on a player: what the humans expect of it, less the cards it costs.
    private double check(SkillCheckType type, int target) {
        return outcomes.prospective(type, target) - outcomes.value() - CHECK_CARDS;
    }

    // "FTL Control": the jump now saves the turns the track would take and clears the Cylon ships, for the population
    // the roll may cost, a gamble weighed by the seat's risk appetite; the final jump wins, unless its roll may take the
    // last population first (rule 16.1: the resources count after the jump).
    private double ftl() {
        val track = situation.projection().galactica().jumpPreparation();
        if (track != JumpPreparation.MINUS_3 && track != JumpPreparation.MINUS_1) {
            return 0;
        }
        val position = outcomes.position();
        val lost = Math.max(0, track.lostPopulation() - lossReduction(Resource.POPULATION));
        if (position.level(Measure.DISTANCE) >= PositionValue.goalDistance(position.objective())) {
            val win = situation.tuning().value().cliff();
            return position.level(Measure.POPULATION) > lost ? win : (1 - 2 * ftlLossChance()) * win;
        }
        if (track == JumpPreparation.MINUS_3 && !pressedToJump()) {
            return FTL_HELD;
        }
        val spacesLeft = JumpPreparation.values().length - track.ordinal();
        val saved = spacesLeft * TURNS_PER_SPACE * TURN_WORTH;
        val loss = ftlLossChance() * -outcomes.gain(Measure.POPULATION, -lost);
        return saved + DEFERRED * board.cleared() - loss / situation.tuning().riskAppetite();
    }

    // Whether the Cylon ships around Galactica press for the jump from the -3 space: fewer of them do when they are
    // about to destroy civilian ships or board Galactica, or with Galactica badly damaged.
    private boolean pressedToJump() {
        var ships = FTL_EARLY_SHIPS;
        if (board.raidersReachCivilians()) {
            ships -= FTL_RELIEF;
        }
        if (board.heavyRaiderBoarding()) {
            ships -= FTL_RELIEF;
        }
        if (outcomes.position().level(Measure.GALACTICA_DAMAGE) >= BADLY_DAMAGED) {
            ships -= FTL_RELIEF;
        }
        return board.cylonShipCount() >= ships;
    }

    // the seat's own "Strategic Planning" and "Calculations" lift the roll
    private double ftlLossChance() {
        val hand = situation.me().skillCards().cards();
        val planned = hand.stream().anyMatch(card -> card.type() == SkillCardType.STRATEGIC_PLANNING)
                || Boolean.TRUE.equals(offered(SkillCardType.STRATEGIC_PLANNING));
        val calculated = hand.stream().anyMatch(card -> card.type() == SkillCardType.CALCULATIONS);
        val modifier = (planned ? PLANNING_LIFT : 0) + (calculated ? CALCULATIONS_LIFT : 0);
        return Math.clamp(FTL_SAFE_ROLL - 1 - modifier, 0, Dice.FACES) / (double) Dice.FACES;
    }

    // "Press Room": a Mutiny Card for another player, who keeps one of his. Nobody goes to the "Brig" by it, but it
    // brings one the seat takes for a Cylon a card from it, and as President opens him to "Administration".
    private double pressRoom(int target) {
        if (outcomes.spares(target)) {
            return Double.NaN;
        }
        val cylon = outcomes.cylon(target);
        if (outcomes.distrusts(target)) {
            return situation.player(target).mutinyCards().count() > 0 ? 0 : outcomes.mutinyCardOn(target)
                    + (plays.president(target) ? TITLE_PREPARED * plays.presidentReplaced() : 0);
        }
        return cylon * MUTINY_ON_CYLON - (1 - cylon) * MUTINY_ON_HUMAN;
    }

    // "Captain's Cabin": a card of the color to everyone, more the fewer he holds, the revealed Cylons' against the
    // humans.
    private double captainsCabin(SkillCardColor color) {
        val human = color == SkillCardColor.TREACHERY ? -TREACHERY_HELD : draw(color);
        double value = 0;
        for (val player : situation.projection().players()) {
            val cylon = player.revealedCylon() ? 1 : outcomes.cylon(player.number());
            val needed = Math.max(CABIN_LEAST, CABIN_EMPTY - CABIN_PER_CARD * player.skillCards().count());
            value += needed * ((1 - cylon) * human - cylon * DRAW * (1 - CardWorth.need(color)));
        }
        return value;
    }

    /**
     * The color the seat names at "Captain's Cabin", {@code null} with no card left of any it would name. Treachery is
     * for a Cylon who has revealed or means to.
     */
    SkillCardColor cabinColor() {
        if (cabinColor == null) {
            val side = situation.playing();
            val treachery = side.cylon()
                    && (side != Side.HIDDEN_CYLON || RevealPolicy.revealsSoon(situation, outcomes));
            cabinColor = Stream.concat(treachery ? Stream.of(SkillCardColor.TREACHERY) : Stream.empty(), CABIN_ORDER.stream())
                    .filter(this::cardsLeft).findFirst().orElse(null);
        }
        return cabinColor;
    }

    // "President's Office": 2 Politics Skill Cards for anyone there, not only the President; those left if fewer (rule
    // 8.2.2.5). The discard pile's size isn't open (FAQ): one with a card counts as enough to reshuffle.
    private double presidentsOffice() {
        val id = DeckId.of(SkillCardColor.POLITICS);
        val left = situation.projection().decks().stream()
                .filter(deck -> deck.deck() == id)
                .mapToInt(deck -> deck.discarded() ? Math.max(2, deck.size()) : deck.size())
                .sum();
        return Math.min(2, left) * draw(SkillCardColor.POLITICS);
    }

    // as "Captain's Cabin" asks: a card of the color left in its deck or its discard pile
    private boolean cardsLeft(SkillCardColor color) {
        val id = DeckId.of(color);
        return situation.projection().decks().stream()
                .anyMatch(deck -> deck.deck() == id && (deck.size() > 0 || deck.discarded()));
    }

    // A human moves where no other character stands, but for an ability that needs one there, and to the "Armory" with
    // a centurion two spaces or less from the end of its track.
    private double crowded(Location destination) {
        if (destination == null || destination.isSpaceLocation() || situation.playing().cylon()) {
            return 0;
        }
        val me = situation.me();
        if (me.character() != null && CharacterAbility.of(me.character()).stream().anyMatch(TOGETHER::contains)) {
            return 0;
        }
        if (destination == Location.ARMORY && situation.projection().galactica().boardingParty().stream()
                .anyMatch(centurion -> centurion.position().ordinal() >= BoardingParty.POSITION_2.ordinal())) {
            return 0;
        }
        val others = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null
                        && player.location() == destination)
                .count();
        return CROWDED * others;
    }

    private double rebelCost(boolean miracle) {
        return miracle ? MIRACLE : 0;
    }

    private double grant(GrantEvent.Grant grant) {
        val here = location(situation.me().location());
        return switch (grant) {
            case ACTION -> Math.max(here, UNKNOWN);
            case MOVE -> MOVE;
            case MOVE_OR_ACTION -> Math.max(here, MOVE);
        };
    }

    private double skillCard(SkillCardEvent event) {
        return switch (event) {
            case ExecutiveOrderEvent order -> order.targetPlayerNumber() == null ? 0 : executiveOrder(order.targetPlayerNumber());
            case LaunchScoutEvent ignored -> SCOUTS * JumpPolicy.scouting(situation, outcomes)
                    - (1 - SCOUTS) * situation.tuning().value().raptor() + forHumans(IDLE_ACTION);
            case ScoutForFuelEvent ignored -> 5 / 8.0 * outcomes.gain(Measure.FUEL, 1) * (fuelNeeded() ? FUEL_NEEDED : 1)
                    - 3 / 8.0 * situation.tuning().value().raptor();
            case RepairEvent repair -> repair.viperIds() == null || repair.viperIds().isEmpty()
                    ? repair(situation.me().location())
                    : repair.viperIds().size() * situation.tuning().value().viper();
            case BuildNukeEvent ignored -> situation.projection().nukes() >= NUKES_ENOUGH ? Double.NaN
                    : situation.tuning().value().nuke() * 0.7;
            case MaximumFirepowerEvent ignored -> maximumFirepower();
            case FullThrottleEvent full -> fullThrottle(full.destination());
            // up to 3 activations, the later ones on what is left
            case CombatVeteranEvent veteran -> 2.5 * activation(veteran.first());
            case LaunchReservesEvent launch -> launch.shipTypes().stream()
                    .mapToDouble(type -> unmannedLaunch(launch.area(), type)).sum()
                    + LAUNCH_PRESSED * board.cylonShipCount();
            case ConsolidatePowerEvent ignored -> 2 * DRAW;
            case PopularInfluenceEvent ignored -> 2 * DRAW;
            case NegotiationEvent ignored -> negotiation();
            case StateOfEmergencyEvent ignored -> EXTRA_ACTION * situation.projection().players().size() * 0.5
                    + outcomes.gain(Measure.FOOD, -1);
            case TestTheLimitsEvent ignored -> outcomes.gain(Measure.JUMP, 1)
                    + 5 / 8.0 * outcomes.gain(Measure.GALACTICA_DAMAGE, 1) + forHumans(TEST_LIMITS - TEST_DAMAGED
                    * (outcomes.position().level(Measure.GALACTICA_DAMAGE) + outcomes.position().level(Measure.PEGASUS_DAMAGE)));
            case UnorthodoxPlanEvent plan -> undamaged(plan.location(), situation.me());
            case RaptorSpecialistEvent raptor -> raptorSpecialist(raptor.choice());
            case CriticalSituationEvent ignored -> location(situation.me().location()) - CRITICAL_RESERVE;
            case PreventivePolicyEvent policy -> preventivePolicy(policy.resource());
            default -> UNKNOWN;
        };
    }

    private double forHumans(double worth) {
        return situation.playing() == Side.HUMAN ? worth : 0;
    }

    private boolean fuelNeeded() {
        return situation.projection().objective() == ObjectiveCard.EARTH
                || outcomes.position().level(Measure.FUEL) <= CRITICAL;
    }

    // "Negotiation" puts a basestar in front of Galactica and stops every Cylon ship for the turn: with none around, the
    // pursuit track stands still too, which is what a human plays it for. Among other Cylon ships the basestar only
    // adds to them, unless the jump that clears them is near.
    private double negotiation() {
        if (board.cylonShipCount() == 0) {
            return DRAW + PURSUIT_HELD - BASESTAR_PLACED / 2;
        }
        return board.jumpNear() ? 0 : -BASESTAR_PLACED;
    }

    // "Raptor Specialist": a raptor back when none is left, else an assault raptor for one. Not a Cylon's play.
    private double raptorSpecialist(RaptorSpecialistEvent.Choice choice) {
        if (situation.playing().cylon()) {
            return Double.NaN;
        }
        val none = outcomes.position().level(Measure.RAPTORS) <= 0;
        return (choice == RaptorSpecialistEvent.Choice.RETURN_RAPTOR) == none ? ASSAULT_RAPTOR : Double.NaN;
    }

    // "Preventive Policy" is a human's card for the checks but where a loss would hurt most: a resource nearly out, the
    // fuel of a jump the next Crisis Card may bring, or the population with raiders at a civilian ship no fighter
    // guards or when the seat is about to jump from the -1 space. It lasts for the turn.
    private double preventivePolicy(Resource resource) {
        if (resource == null || situation.playing() != Side.HUMAN) {
            return Double.NaN;
        }
        val critical = outcomes.position().level(measure(resource)) <= CRITICAL
                || resource == Resource.FUEL && board.jumpNear()
                || resource == Resource.POPULATION && board.civiliansUnguarded();
        val lossChance = Math.max(critical ? LOSS_THREATENED : 0,
                resource == Resource.POPULATION && jumpsNext() ? ftlLossChance() : 0);
        return lossChance == 0 || lossReduction(resource) > 0 ? Double.NaN
                : lossChance * outcomes.gain(measure(resource), 1);
    }

    // whether the seat stands at "FTL Control" for the jump from the -1 space
    private boolean jumpsNext() {
        return situation.projection().galactica().jumpPreparation() == JumpPreparation.MINUS_1
                && situation.me().location() == Location.FTL_CONTROL && location(Location.FTL_CONTROL) > 0;
    }

    private int lossReduction(Resource resource) {
        return situation.projection().turn().lossReductions().getOrDefault(resource, 0);
    }

    // "Maximum Firepower": up to 4 attacks of the seat's fighter in its area, for 2 ships to hit at least.
    private double maximumFirepower() {
        return board.piloted(situation.me().character())
                .map(fighter -> {
                    val attacks = cylonShips().filter(ship -> ship.location() == fighter.location())
                            .map(ship -> hit(fighter, ship) * board.kill(ship)).sorted(Comparator.reverseOrder()).toList();
                    if (attacks.size() < 2) {
                        return forHumans(1) > 0 ? Double.NaN : 0;
                    }
                    return attacks.stream().limit(4).mapToDouble(Double::doubleValue).sum()
                            + Math.max(0, 4 - attacks.size()) * attacks.getLast() / 2;
                })
                .orElse(0.0);
    }

    /**
     * "Executive Order": two actions for a trusted player where he stands, as he would take them, a gift to a Cylon. At
     * "Communications" or "Command" they move or escort the civilian ships, more of them the more there are in space. With a
     * battle in space, or civilian ships in danger there, it goes to one who flies. It takes one in "Sickbay" out of it.
     */
    double executiveOrder(int target) {
        val player = situation.player(target);
        return (1 - 2 * outcomes.cylon(target)) * ordered(player) + requested(player);
    }

    /**
     * What an order for the player is worth to the humans where he is one, as everyone sees the table.
     */
    double ordered(PlayerProjection player) {
        var there = Math.max(location(player.location(), player), DRAW);
        if ((player.location() == Location.COMMUNICATIONS || player.location() == Location.COMMAND)
                && !damaged(player.location())) {
            there *= 1 + ORDER_CIVILIANS * board.civilians().size();
        }
        if (flies(player)) {
            there += ORDER_BATTLE * board.battle();
        }
        return (onceATurn(player.location()) ? there + DRAW : EXECUTIVE_ORDER * there)
                + (sickbay(player.location()) ? rescued(player.location()) : 0);
    }

    /**
     * Whether a second action at the location adds nothing to the first in the same turn: the fleet has jumped, or the
     * next Crisis Card takes the one activation.
     */
    static boolean onceATurn(Location location) {
        return location == Location.FTL_CONTROL || location == Location.ENGINE_ROOM;
    }

    // Who asked for it knows a good use of it that the seat can't see, his cards above all: it adds to the seat's own
    // estimate for a player it trusts, and never replaces it. Who plays next could use it against the humans and reveal
    // before anyone acts on it, so his request takes more trust.
    private double requested(PlayerProjection player) {
        val request = situation.memory().request(player.number());
        if (request == null || situation.playing() != Side.HUMAN
                || request.promise() != null && !OrderUse.possible(request.promise(), player, situation, this)) {
            return 0;
        }
        val orders = situation.tuning().talk().orders();
        val weight = OrderTalk.next(situation) == player.number() ? 2 * orders.next() : 2;
        return asked(player) * Math.max(0, 1 - weight * outcomes.cylon(player.number()));
    }

    /**
     * What it adds to an order for the player that he asks for it, where he is trusted.
     */
    double asked(PlayerProjection player) {
        val orders = situation.tuning().talk().orders();
        return orders.asked() + Math.max(0, orders.counts() - ordered(player));
    }

    /**
     * What a Skill Card of the seat is worth as an action where it stands, 0 for one it wouldn't take an order for.
     */
    double action(SkillCard card) {
        if (!playable(card.type())) {
            return 0;
        }
        val seat = situation.seat();
        val worth = switch (card.type()) {
            case REPAIR -> repair(situation.me().location());
            case MAXIMUM_FIREPOWER -> maximumFirepower();
            case LAUNCH_SCOUT -> skillCard(new LaunchScoutEvent(seat, card));
            case SCOUTING_FOR_FUEL -> skillCard(new ScoutForFuelEvent(seat, card));
            case BUILD_NUKE -> skillCard(new BuildNukeEvent(seat, card));
            default -> 0;
        };
        return Double.isNaN(worth) || worth <= 0 ? 0 : worth - cost(card);
    }

    /**
     * What "Strategic Planning" on the answer's roll would add for the humans, 0 for one that rolls no die.
     */
    double lift(Event event) {
        val lift = PLANNING_LIFT / (double) Dice.FACES;
        return switch (event) {
            case LaunchNukeEvent nuke -> nuked(nuke.area(), PLANNING_LIFT, 0) - nuked(nuke.area(), 0, 0);
            case FTLControlEvent ignored -> {
                val track = situation.projection().galactica().jumpPreparation();
                val lost = Math.max(0, track.lostPopulation() - lossReduction(Resource.POPULATION));
                yield lost == 0 ? 0 : lift * -outcomes.gain(Measure.POPULATION, -lost);
            }
            case WeaponsControlEvent weapons -> lift * hits(weapons.cylonShipId());
            case PegasusCicEvent cic -> lift * hits(cic.basestarId());
            case ArmoryEvent armory -> lift * armory(armory.centurionId()) / CENTURION_HIT;
            case LaunchScoutEvent ignored -> lift * (JumpPolicy.scouting(situation, outcomes)
                    + situation.tuning().value().raptor());
            case ScoutForFuelEvent ignored -> lift * (outcomes.gain(Measure.FUEL, 1) + situation.tuning().value().raptor());
            case null -> 0;
            default -> {
                val activation = activationOf(event);
                yield activation == null || activation.attackCylonShipId() == null ? 0
                        : lift * hits(activation.attackCylonShipId());
            }
        };
    }

    // what a hit on the ship is worth
    private double hits(Integer ship) {
        return ship == null ? 0 : board.ship(ship)
                .map(target -> board.kill(target) * (target.type() == ShipType.BASESTAR ? BASESTAR_DAMAGE : 1)).orElse(0.0);
    }

    /**
     * Where a player draws 1 card at his turn (rules 9.3 and 9.8.3).
     */
    static boolean sickbay(Location location) {
        return location == Location.SICKBAY || location == Location.MEDICAL_CENTER;
    }

    double rescued(Location from) {
        val nebula = situation.projection().ionianNebula();
        val trauma = nebula != null && nebula.locationTrauma() != null && nebula.locationTrauma().stream()
                .anyMatch(token -> token.location() == from);
        return SICKBAY_CARDS * DRAW + (trauma ? TRAUMA_TAKEN : 0);
    }

    // a human who does something for the ships in space where he stands: in his fighter, a pilot in the "Hangar Deck",
    // or anyone at "Command" or "Communications"
    private boolean flies(PlayerProjection player) {
        if (player.location() == null || damaged(player.location())) {
            return false;
        }
        return switch (player.location()) {
            case COMMAND, COMMUNICATIONS -> true;
            case HANGAR_DECK -> launches(player.character());
            default -> board.piloted(player.character()).isPresent();
        };
    }

    /**
     * Whether the seat acts in another player's turn, on his "Executive Order".
     */
    boolean ordered() {
        return situation.playing() == Side.HUMAN
                && situation.projection().turn().currentPlayer() != situation.seat();
    }

    // what guards the civilian ships counts more for the target of an "Executive Order", who is there for them
    private double guarding(double worth) {
        return worth > 0 && ordered() ? ORDERED * worth : worth;
    }

    /**
     * What the location's worth counts as the seat decides: more for guarding the civilian ships on an order.
     */
    double guarding(Location location, double worth) {
        return location == Location.COMMUNICATIONS || location == Location.COMMAND && !board.civilians().isEmpty()
                ? guarding(worth) : worth;
    }

    /**
     * Whether an action where the seat stands is worth something, or a card in its hand is one.
     */
    boolean actsHere() {
        val hand = situation.me().skillCards().cards();
        return location(situation.me().location(), situation.me()) > 0
                || hand != null && hand.stream().anyMatch(card -> card.type().isAction());
    }

    // "Full Throttle": the seat's fighter moves to the area, however far, then attacks the best target there.
    private double fullThrottle(Location destination) {
        return board.piloted(situation.me().character())
                .map(fighter -> fighterMove(destination) + attackIn(fighter, destination == null ? fighter.location() : destination))
                .orElse(0.0);
    }

    /**
     * Whether the Piloting card makes an attack of the seat's own fighter: "Maximum Firepower" always, "Full Throttle"
     * where a Cylon ship waits at its destination.
     */
    boolean pilotsAttack(Event event) {
        return board.piloted(situation.me().character())
                .map(fighter -> switch (event) {
                    case MaximumFirepowerEvent ignored -> true;
                    case FullThrottleEvent full -> attackIn(fighter,
                            full.destination() == null ? fighter.location() : full.destination()) > 0;
                    case null, default -> false;
                })
                .orElse(false);
    }

    /**
     * Whether the answer is a plain attack of the fighter the seat pilots, its activation as his action.
     */
    boolean ownAttack(Event event) {
        return event instanceof ActivateViperEvent viper && viper.activation() != null
                && viper.activation().attackCylonShipId() != null
                && board.piloted(situation.me().character())
                .filter(fighter -> Objects.equals(fighter.id(), viper.activation().humanFighterId())).isPresent();
    }

    // the fighter's best attack on a Cylon ship of the area
    private double attackIn(ShipProjection fighter, Location area) {
        return cylonShips().filter(ship -> ship.location() == area)
                .mapToDouble(ship -> hit(fighter, ship) * board.kill(ship)).max().orElse(0);
    }

    private double quorum(QuorumCardEvent event) {
        return switch (event) {
            case ArrestOrderEvent ignored -> Double.NaN;
            case PlayQuorumCardWithoutTargetEvent ignored -> Double.NEGATIVE_INFINITY;
            default -> quorumCard(event).map(card -> plays.quorum(card, event) - KEEP_QUORUM).orElse(UNKNOWN);
        };
    }

    /**
     * The Quorum Card an event plays: its record is named after the card ("MakeADealEvent", MAKE_A_DEAL).
     */
    static Optional<QuorumCard> quorumCard(Event event) {
        return byName(QuorumCard.class, event);
    }

    static Optional<MutinyCard> mutiny(Event event) {
        return byName(MutinyCard.class, event);
    }

    static <E extends Enum<E>> Optional<E> byName(Class<E> type, Event event) {
        return byName(type, event.getClass());
    }

    static <E extends Enum<E>> Optional<E> byName(Class<E> type, Class<?> eventType) {
        val name = eventType.getSimpleName().replaceAll("Event$", "")
                .replaceAll("(?<=[A-Za-z])(?=[A-Z])", "_").toUpperCase(Locale.ROOT);
        for (val constant : type.getEnumConstants()) {
            if (constant.name().equals(name)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }

    // The nuke in the area: what its roll is expected to destroy, more where "Strategic Planning" or "Calculations" may
    // lift it, less the nuke, which is dear early and nearly free late or in a big battle.
    double nuke(Location area) {
        val planned = lifted(SkillCardType.STRATEGIC_PLANNING);
        val calculated = lifted(SkillCardType.CALCULATIONS);
        val alone = nuked(area, 0, calculated);
        return alone + planned * Math.max(0, nuked(area, PLANNING_LIFT, calculated) - alone) - nukeHeld(planned);
    }

    private double nuked(Location area, int modifier, double calculated) {
        double worth = 0;
        for (int face = 1; face <= Dice.FACES; face++) {
            val rolled = board.nuked(area, face + modifier);
            worth += rolled + calculated * Math.max(0, board.nuked(area, face + modifier + CALCULATIONS_LIFT) - rolled);
        }
        return worth / Dice.FACES;
    }

    private double nukeHeld(double planned) {
        val ripe = Math.clamp(NUKE_RIPENS * outcomes.lateness()
                + Math.max(0, board.cylonShipCount() - NUKE_FEW_SHIPS) / NUKE_MANY_SHIPS, 0, 1);
        return situation.tuning().value().nuke() * NUKE_HELD * (1 - ripe)
                * (NUKE_UNPLANNED - (NUKE_UNPLANNED - NUKE_PLANNED) * planned);
    }

    // the chance that somebody lifts the roll with the card: the seat from its own hand, or a player it trusts
    private double lifted(SkillCardType card) {
        if (situation.me().skillCards().cards().stream().anyMatch(held -> held.type() == card)) {
            return 1;
        }
        val offered = offered(card);
        return offered == null ? outcomes.playedByTrusted(card, OTHERS_LIFT) : offered ? 1 : 0;
    }

    /**
     * Whether a player the seat trusts said that he plays the card on its roll; {@code null} where it didn't ask.
     */
    Boolean offered(SkillCardType card) {
        val ask = situation.memory().rollAsk();
        return card != SkillCardType.STRATEGIC_PLANNING || ask == null || ask.rolled() || ask.player() != situation.seat()
                ? null : ask.offered().stream().anyMatch(outcomes::believes);
    }

    // A hidden Cylon keeps his: at the end it costs the humans.
    private double personalGoal(RevealPersonalGoalEvent goal) {
        if (situation.playing().cylon()) {
            return Double.NaN;
        }
        val resource = goal.card().personalGoalResource();
        val position = outcomes.position();
        if (resource != null && position.level(Measure.DISTANCE) < GOAL_KEPT_UNTIL_DISTANCE
                && position.level(measure(resource)) > GOAL_SAFE_RESOURCE) {
            return Double.NaN;
        }
        val worth = resource == null ? PERSONAL_GOAL : Math.max(PERSONAL_GOAL, outcomes.gain(measure(resource), 1));
        val discards = goal.discards() == null ? List.<SkillCard>of() : goal.discards();
        return outcomes.discardsIntoBrig(discards) ? INTO_BRIG : worth - outcomes.discardCost(discards);
    }

    static Measure measure(Resource resource) {
        return switch (resource) {
            case FUEL -> Measure.FUEL;
            case FOOD -> Measure.FOOD;
            case MORALE -> Measure.MORALE;
            case POPULATION -> Measure.POPULATION;
        };
    }

    private double cost(SkillCard card) {
        return card == null ? 0 : outcomes.cost(List.of(card));
    }

    // a card paid for something, a chosen discard (a "Bait" draws a Mutiny Card)
    private double discard(SkillCard card) {
        return card == null ? 0 : outcomes.discardCost(List.of(card));
    }

    private double cheapestCard() {
        val hand = situation.me().skillCards().cards();
        if (hand == null || hand.isEmpty()) {
            return 0;
        }
        return hand.stream().mapToDouble(this::discard).min().orElse(0);
    }

    private Stream<Integer> others() {
        return situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null
                        && !player.revealedCylon())
                .map(player -> player.number());
    }

    boolean damaged(Location location) {
        val game = situation.projection();
        val lists = new ArrayList<List<LocationProjection>>();
        lists.add(game.galactica().locations());
        if (game.pegasus() != null) {
            lists.add(game.pegasus().locations());
        }
        return lists.stream().flatMap(List::stream)
                .anyMatch(projection -> projection.location() == location && projection.damaged());
    }

}
