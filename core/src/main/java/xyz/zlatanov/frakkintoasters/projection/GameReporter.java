package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TitleFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.GameStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment.MomentBuilder;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TitleChange;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TurnResources;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.projection.GameReporter.Count.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;

/**
 * It applies the facts one by one to a game of its own, as a restore does, so each fact is read with the game as it
 * stood then, and the scopes name what the facts don't (an execution, whom an "Executive Order" is for). Nothing it
 * reads is hidden once the game has ended.
 */
final class GameReporter {

    enum Count {
        GAINED, INTO_CHECKS, STRENGTH, PLAYED, DISCARDED, CRISES, ABILITIES, EXECUTIVE_ORDERS, TO_BRIG, TO_SICKBAY,
        TURNS_IN_SICKBAY
    }

    private final List<JournalEntry> journal;

    private int                                     turn;
    private Integer                                 currentPlayer;
    private final Map<Integer, Map<Count, Integer>> counts         = new HashMap<>();
    private final ChangedRolls                      changedRolls   = new ChangedRolls();
    private final Map<Integer, Integer>             revealedOnTurn = new HashMap<>();
    private final Map<Integer, List<Character>>     former         = new HashMap<>();
    private final List<Moment>                      story          = new ArrayList<>();
    private final List<TitleChange>                 titles         = new ArrayList<>();
    private final List<TurnResources>               resources      = new ArrayList<>();
    private final Map<SkillCheckResult, Integer>    skillChecks    = new EnumMap<>(SkillCheckResult.class);
    private final Map<ShipType, Integer>            shipsLost      = new EnumMap<>(ShipType.class);
    private int                                     crisisCards;
    private int                                     crisisCardsWithoutJumpIcon;
    private int                                     jumps;
    private int                                     jumpPreparationLost;
    private int                                     vipersDamaged;
    private int                                     locationsDamaged;
    private int                                     nukesUsed;
    // a Skill Card that just left a hand: the next fact says whether it was played into the check or discarded
    private PlayerFact.CardsLost                    leftHand;
    private Event                                   scopeEvent;
    // the character an execution's scope opened on: he has left the game when it closes
    private Character                               executed;
    private Set<Character>                          inSickbay      = Set.of();

    GameReporter(List<JournalEntry> journal) {
        this.journal = journal;
    }

    Optional<GameReport> report() {
        val started = journal.stream()
                .filter(FactRecorded.class::isInstance)
                .map(entry -> ((FactRecorded) entry).fact())
                .findFirst();
        if (started.isEmpty() || !(started.get() instanceof GameStarted(int playerCount, var objective))) {
            return Optional.empty();
        }
        val randomness = new Randomness();
        val game = Game.builder(playerCount)
                .objective(objective)
                .randomness(randomness)
                .die(new Die(randomness))
                .build();
        for (val entry : journal) {
            switch (entry) {
                case ScopeOpened opened -> open(game, opened.event());
                case FactRecorded(int ignored, GameStarted ignoredFact) -> {
                }
                case FactRecorded(int ignored, Fact fact) -> {
                    readBefore(game, fact);
                    FactApplier.apply(game, fact);
                    tally(game, fact);
                    tallySickbay(game);
                }
                case ScopeClosed closed -> close(closed.followup());
                default -> {
                }
            }
        }
        if (game.outcome().isEmpty()) {
            return Optional.empty();
        }
        changedRolls.finishRoll(game);
        resources.add(resourcesOf(game, game.turn().number(), true));
        val players = game.allPlayers().stream()
                .map(player -> {
                    val loyaltyCards = Stream.concat(player.loyaltyCards().revealedCards().stream(),
                            player.loyaltyCards().cards().stream()).toList();
                    return new PlayerReport(player.number(), player.character(),
                            List.copyOf(former.getOrDefault(player.number(), List.of())),
                            loyaltyCards,
                            Stream.concat(player.motiveCards().revealedCards().stream(), player.motiveCards().cards().stream()).toList(),
                            isCylonLeader(player) || loyaltyCards.stream().anyMatch(LoyaltyCard::isCylon),
                            revealedOnTurn.get(player.number()),
                            statisticsOf(player.number()),
                            player.eliminated());
                })
                .toList();
        return Optional.of(new GameReport(game.outcome().get(), game.winners(), game.turn().number(),
                game.distanceTraveled(), players,
                new GameStatistics(crisisCards, crisisCardsWithoutJumpIcon, Map.copyOf(skillChecks), jumps,
                        jumpPreparationLost, Map.copyOf(shipsLost), vipersDamaged, locationsDamaged, nukesUsed),
                List.copyOf(resources), List.copyOf(titles), List.copyOf(story)));
    }

    private void open(GameView game, Event event) {
        scopeEvent = event;
        switch (event) {
            case ExecuteEvent(int player, var ignored, var ignoredHand) -> executed = game.player(player).character();
            case ResolveSuperCrisisCardEvent(int player, var card) ->
                    tell(by(game, MomentKind.SUPER_CRISIS, player).superCrisis(card));
            case null, default -> {
            }
        }
    }

    private void close(Followup followup) {
        // an execution that asks for "For Love" first comes again after the answer
        if (scopeEvent instanceof ExecuteEvent(int player, boolean withoutMoraleLoss, var ignored) && executed != null
                && !queues(followup, new ExecuteEvent(player, withoutMoraleLoss, true))) {
            tell(Moment.builder().kind(MomentKind.EXECUTED).playerNumber(player).character(executed));
        }
        scopeEvent = null;
        executed = null;
    }

    private static boolean queues(Followup followup, Event event) {
        return followup instanceof Followup.AllOf(var followups) && followups.contains(Followup.single(event));
    }

    // What a fact changes is read from the game before it applies.
    private void readBefore(GameView game, Fact fact) {
        changedRolls.read(game, fact);
        switch (fact) {
            case PlayerFact.CharacterMoved(var character, var to) when to == BRIG && playerOf(game, character) != null -> {
                int player = playerOf(game, character);
                count(player, TO_BRIG, 1);
                if (isSentByTheAdmiralsQuarters(game, player)) {
                    tell(by(game, MomentKind.BRIGGED, player));
                }
            }
            case BoardFact.JumpPreparationDecreased ignored
                    when game.boards().galactica().jumpPreparation() != JumpPreparation.START -> jumpPreparationLost++;
            default -> {
            }
        }
    }

    private static boolean isSentByTheAdmiralsQuarters(GameView game, int player) {
        val skillCheck = game.activeSkillCheck();
        return skillCheck != null && skillCheck.type() == SkillCheckType.ADMIRALS_QUARTERS
                && skillCheck.result() == SkillCheckResult.PASS
                && Objects.equals(skillCheck.targetPlayerNumber(), player);
    }

    private void tally(GameView game, Fact fact) {
        val cameFromHand = leftHand;
        leftHand = null;
        switch (fact) {
            case GameFact.TurnStarted(int number) -> {
                turn = number;
                resources.add(resourcesOf(game, number, false));
            }
            case GameFact.CurrentPlayerChanged(int player) -> currentPlayer = player;
            case GameFact.CrisisCardPlayed(var card) -> {
                crisisCards++;
                if (!card.prepareForJump()) {
                    crisisCardsWithoutJumpIcon++;
                }
                if (currentPlayer != null) {
                    count(currentPlayer, CRISES, 1);
                }
            }
            case GameFact.CrisisCardKeptInPlay(var type) when type == SkillCheckType.LEGENDARY_DISCOVERY ->
                    tell(Moment.builder().kind(MomentKind.LEGENDARY_DISCOVERY).distance(game.distanceTraveled()));
            case GameFact.DestinationReached(var card) -> {
                jumps++;
                tell(Moment.builder().kind(MomentKind.JUMPED).destination(card).distance(game.distanceTraveled()));
            }
            case MissionFact.Resolved(var outcome) -> mission(game, game.missions().active(), outcome);
            case GameFact.SkillCardPlayed(int player, var card) -> {
                count(player, PLAYED, 1);
                if (card.type() == SkillCardType.EXECUTIVE_ORDER && scopeEvent instanceof ExecutiveOrderEvent order) {
                    count(order.targetPlayerNumber(), EXECUTIVE_ORDERS, 1);
                }
            }
            case GameFact.NukeDiscarded ignored -> nukesUsed++;
            case GameFact.GameEnded(var winner, var ignored) ->
                    tell(Moment.builder().kind(MomentKind.GAME_ENDED).winner(winner));
            case SkillCheckFact.ResultDetermined(var result) -> skillChecks.merge(result, 1, Integer::sum);
            case SkillCheckFact.CardsPlaced(var ignored, var cards, var onTop) -> {
                if (cameFromHand != null && cameFromHand.cards().equals(cards)) {
                    count(cameFromHand.playerNumber(), INTO_CHECKS, cards.size());
                    count(cameFromHand.playerNumber(), STRENGTH, cards.stream().mapToInt(SkillCard::value).sum());
                }
            }
            case PlayerFact.CardsGained(int player, var pile, var cards) when pile == PlayerPile.SKILL ->
                    count(player, GAINED, cards.size());
            case PlayerFact.CardsLost lost when lost.pile() == PlayerPile.SKILL -> leftHand = lost;
            // a pile per color follows, and only the first one right after the hand's loss. A card played for its text
            // leaves the hand with a fact of its own in between.
            case DeckFact.CardsDiscarded ignored when cameFromHand != null ->
                    count(cameFromHand.playerNumber(), DISCARDED, cameFromHand.cards().size());
            case PlayerFact.AbilityUsed(int player, var ignored) -> count(player, ABILITIES, 1);
            case PlayerFact.OwnTurnStarted(int player) when inSickbay.contains(game.player(player).character()) ->
                    count(player, TURNS_IN_SICKBAY, 1);
            case PlayerFact.LoyaltyCardRevealed(int player, LoyaltyCard card) when card.isCylon()
                    && !revealedOnTurn.containsKey(player) -> {
                revealedOnTurn.put(player, turn);
                tell(by(game, MomentKind.CYLON_REVEALED, player));
            }
            case PlayerFact.CharacterRemoved(int player, var character) -> {
                former.computeIfAbsent(player, ignored -> new ArrayList<>()).add(character);
                if (scopeEvent instanceof EliminatePlayerEvent) {
                    tell(Moment.builder().kind(MomentKind.ELIMINATED).playerNumber(player).character(character));
                }
            }
            case TitleFact.PresidentAssigned(var character) -> title(game, Title.PRESIDENT, character);
            case TitleFact.AdmiralAssigned(var character) -> title(game, Title.ADMIRAL, character);
            case TitleFact.CagAssigned(var character) -> title(game, Title.CAG, character);
            case BoardFact.PegasusDestroyed ignored -> tell(Moment.builder().kind(MomentKind.PEGASUS_DESTROYED));
            case BoardFact.LocationDamaged ignored -> locationsDamaged++;
            case ShipFact.ShipMoved(int shipId, var from, var to, var ignored) -> {
                if (to == ShipZone.REMOVED) {
                    removedShip(game, shipId).ifPresent(type -> shipsLost.merge(type, 1, Integer::sum));
                } else if (to == ShipZone.DAMAGED) {
                    vipersDamaged++;
                }
            }
            default -> {
            }
        }
    }

    // However he gets there: "Bomb on Colonial 1" moves whoever is on the ship without a fact of his own. A character who
    // starts there because his own location is gone (rule 7.4) wasn't sent.
    private void tallySickbay(GameView game) {
        val now = game.boards().galactica().charactersIn(SICKBAY);
        if (!(scopeEvent instanceof SelectCharacterEvent) && !(scopeEvent instanceof PlaceInSetupLocationEvent)) {
            now.stream()
                    .filter(character -> !inSickbay.contains(character))
                    .map(character -> playerOf(game, character))
                    .filter(Objects::nonNull)
                    .forEach(player -> count(player, TO_SICKBAY, 1));
        }
        inSickbay = Set.copyOf(now);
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

    private void title(GameView game, Title title, Character character) {
        titles.add(new TitleChange(turn, title, character == null ? null : playerOf(game, character), character));
    }

    private static MomentBuilder by(GameView game, MomentKind kind, int player) {
        return Moment.builder().kind(kind).playerNumber(player).character(game.player(player).character());
    }

    private void tell(MomentBuilder moment) {
        story.add(moment.turn(turn).build());
    }

    private void count(int player, Count count, int amount) {
        counts.computeIfAbsent(player, ignored -> new EnumMap<>(Count.class)).merge(count, amount, Integer::sum);
    }

    private PlayerStatistics statisticsOf(int player) {
        val of = counts.getOrDefault(player, Map.of());
        return new PlayerStatistics(of.getOrDefault(GAINED, 0), of.getOrDefault(INTO_CHECKS, 0),
                of.getOrDefault(STRENGTH, 0), of.getOrDefault(PLAYED, 0), of.getOrDefault(DISCARDED, 0),
                of.getOrDefault(CRISES, 0), of.getOrDefault(ABILITIES, 0), of.getOrDefault(EXECUTIVE_ORDERS, 0),
                changedRolls.by(player), of.getOrDefault(TO_BRIG, 0), of.getOrDefault(TO_SICKBAY, 0),
                of.getOrDefault(TURNS_IN_SICKBAY, 0));
    }

    // also one the Trial eliminated, who has no character left
    private boolean isCylonLeader(PlayerView player) {
        return Stream.concat(Stream.ofNullable(player.character()), former.getOrDefault(player.number(), List.of()).stream())
                .anyMatch(character -> character.type() == CharacterType.CYLON_LEADER);
    }

    private static Integer playerOf(GameView game, Character character) {
        return game.players().stream()
                .filter(player -> player.character() == character)
                .map(player -> player.number())
                .findFirst()
                .orElse(null);
    }

    private static Optional<ShipType> removedShip(GameView game, int shipId) {
        return game.removedComponents().items().stream()
                .filter(Ship.class::isInstance)
                .map(Ship.class::cast)
                .filter(ship -> ship.id() == shipId)
                .findFirst()
                .map(ship -> ShipType.of(ship.getClass()));
    }

    private static TurnResources resourcesOf(GameView game, int turn, boolean end) {
        val galactica = game.boards().galactica();
        return new TurnResources(turn, end, galactica.fuel(), galactica.food(), galactica.morale(), galactica.population(),
                game.distanceTraveled());
    }
}
