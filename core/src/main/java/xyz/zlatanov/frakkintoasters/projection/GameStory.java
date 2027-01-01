package xyz.zlatanov.frakkintoasters.projection;

import lombok.RequiredArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.BlindJumpEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.FinishTrialEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.WinChecks;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlResultEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.LeaveNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Cause;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment.MomentBuilder;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import static xyz.zlatanov.frakkintoasters.projection.GameReporter.playerOf;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.BLIND_JUMP;

/**
 * The turning points of a game, in the order they happened.
 */
@RequiredArgsConstructor
final class GameStory {

    // a turn that costs the fleet less isn't a bad one
    private static final int LEAST_LOSS_OF_A_WORST_TURN = 3;

    private final ScopeTrail scopes;

    private final List<Moment>                         moments        = new ArrayList<>();
    private final Map<Integer, Integer>                revealedOnTurn = new HashMap<>();
    private final Map<Integer, TurnLosses>             lostOnTurn     = new TreeMap<>();
    // what took the last of a resource
    private final Map<Resource, List<Cause>>           emptiedBy      = new EnumMap<>(Resource.class);
    private int                                        turn;
    // the character an execution's scope opened on: he has left the game when it closes
    private Character                                  executed;
    private EarlyJump                                  earlyJump;
    // where the last nuke and the boarding of Galactica stand among the moments: what came of them is added to theirs
    private Integer                                    nuke;
    private Integer                                    boarding;
    // the Admiral who ordered Galactica to leave New Caprica, and the leaving until its scope closes
    private Integer                                    orderedToLeave;
    private Leaving                                    leaving;
    // the resources at 0 as the Cylons won, before the unrevealed Personal Goals took theirs, which lost nothing any more
    private List<Resource>                             depletedBefore;

    /**
     * A jump before the track's end, until its Destination Card is told.
     *
     * @param blindJumper whose "Blind Jump" it is, null from "FTL Control"
     * @param losses      what the fleet lost for it, the jump's own steps aside
     */
    private record EarlyJump(Integer blindJumper, Map<Resource, Integer> losses) {
    }

    /**
     * Galactica leaving New Caprica, until its scope closes.
     *
     * @param ships  the civilian ships of the Locked and Prepared stacks, which it destroys
     * @param losses what those ships cost the fleet
     */
    private record Leaving(int ships, Map<Resource, Integer> losses) {
    }

    private record TurnLosses(Map<Resource, Integer> losses, Set<Cause> causes) {

        TurnLosses() {
            this(new EnumMap<>(Resource.class), new LinkedHashSet<>());
        }

        int total() {
            return losses.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    Integer revealedOnTurn(int player) {
        return revealedOnTurn.get(player);
    }

    List<Moment> told() {
        val told = new ArrayList<>(moments);
        lostOnTurn.entrySet().stream()
                .filter(lost -> lost.getValue().total() >= LEAST_LOSS_OF_A_WORST_TURN)
                // the first of the worst ones
                .reduce((worst, lost) -> lost.getValue().total() > worst.getValue().total() ? lost : worst)
                .ifPresent(worst -> told.add(endOf(worst.getKey(), told), Moment.builder()
                        .turn(worst.getKey())
                        .kind(MomentKind.WORST_TURN)
                        .losses(worst.getValue().losses())
                        .causes(List.copyOf(worst.getValue().causes()))
                        .build()));
        return List.copyOf(told);
    }

    // after the turn's last moment, but for the game's end
    private static int endOf(int turn, List<Moment> moments) {
        for (int i = 0; i < moments.size(); i++) {
            if (moments.get(i).turn() > turn || moments.get(i).kind() == MomentKind.GAME_ENDED) {
                return i;
            }
        }
        return moments.size();
    }

    void open(GameView game, Event event) {
        switch (event) {
            case ExecuteEvent(int player, var ignored, var ignoredHand, var ignoredCylon, var ignoredLeftBehind) -> executed = game.player(player).character();
            case ResolveSuperCrisisCardEvent(int player, var card) ->
                    tell(by(game, MomentKind.SUPER_CRISIS, player).superCrisis(card));
            case FTLControlResultEvent ignored -> earlyJump = new EarlyJump(null, new EnumMap<>(Resource.class));
            case BlindJumpEvent(int player) -> earlyJump = new EarlyJump(player, new EnumMap<>(Resource.class));
            case NukeResultEvent(int player, var ignored) -> {
                nuke = moments.size();
                tell(by(game, MomentKind.NUKE_LAUNCHED, player));
            }
            case OrderGalacticaToLeaveEvent(int player) -> orderedToLeave = player;
            case LeaveNewCapricaEvent ignored -> leaving = new Leaving(
                    game.boards().newCaprica().lockedShips().size() + game.boards().newCaprica().preparedShips().size(),
                    new EnumMap<>(Resource.class));
            case CylonsWinEvent ignored -> depletedBefore = depleted(game);
            case SleeperAgentPhaseEvent ignored ->
                    tell(Moment.builder().kind(MomentKind.SLEEPER_AGENT_PHASE).distance(game.distanceTraveled()));
            case null, default -> {
            }
        }
    }

    // to call before the scope closes in the trail
    void close(GameView game, Followup followup) {
        // an execution that asks for "For Love" first comes again after the answer
        if (scopes.event() instanceof ExecuteEvent(int player, boolean withoutMoraleLoss, var ignored, boolean cylonToo, boolean leftBehind)
                && executed != null
                && !asksForLove(new ExecuteEvent(player, withoutMoraleLoss, false, cylonToo, leftBehind), followup)) {
            tell(Moment.builder().kind(MomentKind.EXECUTED).playerNumber(player).character(executed).causes(cause(game)));
        }
        executed = null;
        if (scopes.event() instanceof LeaveNewCapricaEvent && leaving != null) {
            val left = orderedToLeave != null ? by(game, MomentKind.LEFT_NEW_CAPRICA, orderedToLeave) : Moment.builder().kind(MomentKind.LEFT_NEW_CAPRICA);
            tell(left.destroyed(leaving.ships() > 0 ? Map.of(ShipType.CIVILIAN, leaving.ships()) : Map.of()).losses(leaving.losses()));
            leaving = null;
        }
    }

    static boolean asksForLove(ExecuteEvent execution, Followup followup) {
        return queues(followup, new ExecuteEvent(execution.playerNumber(), execution.withoutMoraleLoss(), true,
                execution.cylonToo(), execution.leftBehind()));
    }

    static boolean queues(Followup followup, Event event) {
        return followup instanceof Followup.AllOf(var followups) && followups.contains(Followup.single(event));
    }

    void readBefore(GameView game, Fact fact) {
        if (fact instanceof BoardFact.ResourceDecreased(var resource, int amount)) {
            val left = game.boards().galactica().level(resource);
            if (left > 0 && left <= amount) {
                emptiedBy.put(resource, cause(game));
            }
        }
        if (fact instanceof PlayerFact.CharacterMoved(var character, var to) && (to == BRIG || to == DETENTION)) {
            val player = playerOf(game, character);
            if (player != null && isSentByTheAdmiralsQuarters(game, player)) {
                tell(by(game, to == BRIG ? MomentKind.BRIGGED : MomentKind.DETAINED, player));
            }
        }
    }

    static boolean isSentByTheAdmiralsQuarters(GameView game, int player) {
        val skillCheck = game.activeSkillCheck();
        return skillCheck != null && skillCheck.type() == SkillCheckType.ADMIRALS_QUARTERS
                && skillCheck.result() == SkillCheckResult.PASS
                && Objects.equals(skillCheck.targetPlayerNumber(), player);
    }

    void read(GameView game, Fact fact) {
        switch (fact) {
            case GameFact.TurnStarted(int number) -> turn = number;
            case GameFact.CrisisCardKeptInPlay(var type) when type == SkillCheckType.LEGENDARY_DISCOVERY ->
                    tell(Moment.builder().kind(MomentKind.LEGENDARY_DISCOVERY).distance(game.distanceTraveled()));
            case GameFact.DestinationReached(var card) -> {
                tell(jump(game).destination(card).distance(game.distanceTraveled()));
                earlyJump = null;
            }
            case MissionFact.Resolved(var outcome) -> mission(game, game.missions().active(), outcome);
            case GameFact.GameEnded(var winner, var ignored) -> end(game, winner);
            case BoardFact.ResourceDecreased(var resource, int amount) -> lose(game, resource, amount);
            case PlayerFact.LoyaltyCardRevealed(int player, var card) -> reveal(game, player, card);
            case PlayerFact.MotiveCardRevealed(int player, var card) when scopes.event() instanceof RevealMotiveCardEvent ->
                    tell(by(game, MomentKind.MOTIVE_CARD_REVEALED, player).motiveCard(card));
            case PlayerFact.AbilityUsed(int player, var ability) when ability.isMiracle() && ability != BLIND_JUMP ->
                    tell(by(game, MomentKind.MIRACLE_USED, player).ability(ability)
                            .causes(scopes.card(game).map(Cause::of).stream().toList()));
            case PlayerFact.CharacterRemoved(int player, var character) when scopes.event() instanceof EliminatePlayerEvent ->
                    tell(Moment.builder().kind(MomentKind.ELIMINATED).playerNumber(player).character(character));
            case BoardFact.PegasusDestroyed ignored ->
                    tell(Moment.builder().kind(MomentKind.PEGASUS_DESTROYED).causes(cause(game)));
            case BoardFact.BoardingPartyAdvanced ignored -> board(game);
            case ShipFact.ShipMoved(int ignored, var ignoredFrom, var to, var ignoredArea) when to == ShipZone.BOARDING_PARTY ->
                    board(game);
            case ShipFact.BasestarDamageAttached ignored when scopes.comesFrom(NukeResultEvent.class) ->
                    moments.set(nuke, moments.get(nuke).toBuilder().basestarDamaged(true).build());
            default -> {
            }
        }
    }

    // A ship destroyed in space: of the human ones only the nuke's tell, of the Cylons' the basestars too.
    void destroyed(GameView game, ShipType ship) {
        if (scopes.comesFrom(NukeResultEvent.class)) {
            val launched = moments.get(nuke);
            val ships = new EnumMap<ShipType, Integer>(ShipType.class);
            ships.putAll(launched.destroyed());
            ships.merge(ship, 1, Integer::sum);
            moments.set(nuke, launched.toBuilder().destroyed(ships).build());
        } else if (ship == ShipType.BASESTAR) {
            tell(scopes.attacker()
                    .map(player -> by(game, MomentKind.BASESTAR_DESTROYED, player))
                    .orElse(Moment.builder().kind(MomentKind.BASESTAR_DESTROYED))
                    .causes(cause(game)));
        }
    }

    private MomentBuilder jump(GameView game) {
        if (earlyJump == null) {
            return Moment.builder().kind(MomentKind.JUMPED);
        }
        val jump = earlyJump.blindJumper() == null
                ? Moment.builder().kind(MomentKind.JUMPED)
                : by(game, MomentKind.JUMPED, earlyJump.blindJumper()).ability(BLIND_JUMP);
        return jump.early(true).losses(earlyJump.losses());
    }

    private void lose(GameView game, Resource resource, int amount) {
        if (scopes.event() instanceof EndGameEvent || scopes.event() instanceof CylonsWinEvent) {
            return; // the unrevealed Personal Goals' price, which no turn cost
        }
        val lost = lostOnTurn.computeIfAbsent(turn, ignored -> new TurnLosses());
        lost.losses().merge(resource, amount, Integer::sum);
        lost.causes().addAll(cause(game));
        if (earlyJump != null && !scopes.comesFrom(JumpingTheFleetEvent.class)) {
            earlyJump.losses().merge(resource, amount, Integer::sum);
        }
        if (leaving != null && scopes.event() instanceof LeaveNewCapricaEvent) {
            leaving.losses().merge(resource, amount, Integer::sum);
        }
    }

    private void reveal(GameView game, int player, LoyaltyCard card) {
        if (card.isCylon() && !revealedOnTurn.containsKey(player)) {
            revealedOnTurn.put(player, turn);
            tell(by(game, MomentKind.CYLON_REVEALED, player).loyaltyCard(card));
        } else if (scopes.event() instanceof RevealPersonalGoalEvent) { // an execution reveals them too
            tell(by(game, MomentKind.PERSONAL_GOAL_REVEALED, player).loyaltyCard(card));
        }
    }

    // The first landing, and the furthest any centurion gets in the whole game.
    private void board(GameView game) {
        val track = game.boards().galactica().boardingPartyTrack().values();
        if (track.isEmpty()) {
            return;
        }
        val furthest = Collections.max(track);
        if (boarding == null) {
            boarding = moments.size();
            tell(Moment.builder().kind(MomentKind.GALACTICA_BOARDED).furthest(furthest).causes(cause(game)));
        } else if (furthest.compareTo(moments.get(boarding).furthest()) > 0) {
            moments.set(boarding, moments.get(boarding).toBuilder().furthest(furthest).build());
        }
    }

    // "Cylon Civil War" tells who it puts the Rebel Basestar with, passed or failed; of the others only a pass counts.
    private void mission(GameView game, MissionCard mission, MissionOutcome outcome) {
        val passed = outcome == MissionOutcome.PASSED;
        if (mission == MissionCard.CYLON_CIVIL_WAR) {
            tell(Moment.builder().kind(MomentKind.CYLON_CIVIL_WAR).mission(mission)
                    .allegiance(passed ? Allegiance.HUMAN : Allegiance.CYLON));
        } else if (passed) {
            tell(Moment.builder().kind(MomentKind.MISSION_COMPLETED).mission(mission)
                    .distance(mission.distance() > 0 ? game.distanceTraveled() : null));
        }
    }

    private void end(GameView game, Team winner) {
        val ending = winner == Team.HUMANS ? Ending.OBJECTIVE_REACHED : lostTo(game);
        tell(Moment.builder().kind(MomentKind.GAME_ENDED).winner(winner).ending(ending)
                .objective(winner == Team.HUMANS ? game.objective() : null)
                .depleted(ending == Ending.RESOURCES_DEPLETED ? depleted(game) : null)
                .causes(causesOf(game, ending)));
    }

    // The resources are checked at the end of the turn (rule 16.1), which no longer tells what took them.
    private List<Cause> causesOf(GameView game, Ending ending) {
        return switch (ending) {
            case RESOURCES_DEPLETED -> depleted(game).stream()
                    .flatMap(resource -> emptiedBy.getOrDefault(resource, List.of()).stream()).distinct().toList();
            case GALACTICA_DESTROYED, GALACTICA_BOARDED, NO_CHARACTER_LEFT -> cause(game);
            case OBJECTIVE_REACHED, NO_HUMAN_LEFT, CYLON_HANDICAP -> List.of();
            case null -> List.of();
        };
    }

    // null for a game the sandbox ended
    private Ending lostTo(GameView game) {
        if (WinChecks.isBoarded(game)) {
            return Ending.GALACTICA_BOARDED;
        }
        if (WinChecks.isGalacticaDestroyed(game)) {
            return Ending.GALACTICA_DESTROYED;
        }
        val queuedBy = scopes.queuedBy().orElse(null);
        if (queuedBy instanceof FinishTrialEvent) {
            return Ending.NO_HUMAN_LEFT;
        }
        if (queuedBy instanceof ExecuteEvent) {
            return Ending.NO_CHARACTER_LEFT;
        }
        if (!depleted(game).isEmpty()) {
            return Ending.RESOURCES_DEPLETED;
        }
        return scopes.event() instanceof EndGameEvent && WinChecks.humansFallShort(game) ? Ending.CYLON_HANDICAP : null;
    }

    private List<Resource> depleted(GameView game) {
        return depletedBefore != null ? depletedBefore : Arrays.stream(Resource.values())
                .filter(resource -> game.boards().galactica().level(resource) <= 0).toList();
    }

    private List<Cause> cause(GameView game) {
        return scopes.cause(game).map(Cause::of).stream().toList();
    }

    private static MomentBuilder by(GameView game, MomentKind kind, int player) {
        return Moment.builder().kind(kind).playerNumber(player).character(game.player(player).character());
    }

    private void tell(MomentBuilder moment) {
        moments.add(moment.turn(turn).build());
    }
}
