package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TitleFact;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.GameStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TitleChange;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TurnResources;
import xyz.zlatanov.frakkintoasters.projection.GameTally.GameFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SeatFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SiteFigures;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

/**
 * It applies the facts one by one to a game of its own, as a restore does, so each fact is read with the game as it
 * stood then, and the scopes name what the facts don't (an execution, whom an "Executive Order" is for). Nothing it
 * reads is hidden once the game has ended. What the players did is counted beside it ({@link PlayTally}).
 */
final class GameReporter {

    // the games are told apart by how long they were, five turns at a time
    private static final int TURNS_TOGETHER = 5;

    private final List<JournalEntry> journal;

    private int                                     turn;
    private final ScopeTrail                        scopes         = new ScopeTrail();
    private final GameStory                         story          = new GameStory(scopes);
    private final SiteTally                         site           = new SiteTally();
    private final PlayTally                         play;
    private final ChangedRolls                      changedRolls;
    private final DiceTally                         dice           = new DiceTally();
    private final Map<Integer, Integer>             cylonSinceTurn = new HashMap<>();
    private final Map<Integer, List<Character>>     former         = new HashMap<>();
    private final List<TitleChange>                 titles         = new ArrayList<>();
    private final List<TurnResources>               resources      = new ArrayList<>();
    private final Map<SkillCheckResult, Integer>    skillChecks    = new EnumMap<>(SkillCheckResult.class);
    private final Map<ShipType, Integer>            shipsLost      = new EnumMap<>(ShipType.class);
    private int                                     crisisCards;
    private int                                     crisisCardsWithoutJumpIcon;
    private int                                     engineRoomActivations;
    private int                                     jumpIconsGiven;
    private int                                     jumps;
    private int                                     jumpPreparationLost;
    private int                                     vipersDamaged;
    private int                                     locationsDamaged;
    private int                                     nukesUsed;
    // as the first turn began
    private Integer                                 cylonsAtStart;
    private int                                     cylonCards;
    private final Set<Resource>                     ranOut         = EnumSet.noneOf(Resource.class);
    private boolean                                 comeback;
    // the resources lasted until the unrevealed Personal Goals took theirs
    private boolean                                 lastedToTheEndGame;

    GameReporter(List<JournalEntry> journal, SeatHolders holders) {
        this.journal = journal;
        play = new PlayTally(scopes, holders, site);
        changedRolls = new ChangedRolls(play::rollChanged);
    }

    Optional<GameTally> tally() {
        val started = journal.stream()
                .filter(FactRecorded.class::isInstance)
                .map(entry -> ((FactRecorded) entry).fact())
                .findFirst();
        if (started.isEmpty() || !(started.get() instanceof GameStarted(int playerCount, var objective, var options))) {
            return Optional.empty();
        }
        val randomness = new Randomness();
        val game = Game.builder(playerCount)
                .objective(objective)
                .options(options)
                .randomness(randomness)
                .die(new Die(randomness))
                .build();
        for (int i = 0; i < journal.size(); i++) {
            play.at(game, i);
            switch (journal.get(i)) {
                case ScopeOpened opened -> open(game, opened);
                case FactRecorded(int ignored, GameStarted ignoredFact) -> {
                }
                case FactRecorded(int ignored, Fact fact) -> {
                    readBefore(game, fact);
                    FactApplier.apply(game, fact);
                    tally(game, fact);
                    play.read(game, fact);
                    site.read(game, fact);
                    story.read(game, fact);
                }
                case ScopeClosed closed -> {
                    story.close(game, closed.followup());
                    play.close(game, closed.followup());
                    scopes.close();
                }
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
                    val loyaltyCards = loyaltyCardsOf(player).toList();
                    return new PlayerReport(player.number(), player.character(),
                            List.copyOf(former.getOrDefault(player.number(), List.of())),
                            loyaltyCards,
                            Stream.concat(player.motiveCards().revealedCards().stream(), player.motiveCards().cards().stream()).toList(),
                            isCylonLeader(player) || loyaltyCards.stream().anyMatch(LoyaltyCard::isCylon),
                            cylonSinceTurn.get(player.number()),
                            story.revealedOnTurn(player.number()),
                            play.ofSeat(player.number()),
                            player.eliminated());
                })
                .toList();
        val report = new GameReport(game.outcome().get(), game.winners(), game.turn().number(),
                game.distanceTraveled(), players,
                new GameStatistics(crisisCards, crisisCardsWithoutJumpIcon, engineRoomActivations, jumpIconsGiven,
                        Map.copyOf(skillChecks), jumps,
                        jumpPreparationLost, Map.copyOf(shipsLost), vipersDamaged, locationsDamaged, nukesUsed,
                        dice.statistics()),
                List.copyOf(resources), List.copyOf(titles), story.told());
        return Optional.of(tallyOf(game, report));
    }

    private GameTally tallyOf(GameView game, GameReport report) {
        val humansWon = report.winner() == Team.HUMANS;
        val loneCylon = cylonCards == 2 && game.decks().loyalty().cards().stream().filter(LoyaltyCard::isCylon).count() == 1;
        val lostOnGoals = !humansWon && lastedToTheEndGame
                && Arrays.stream(Resource.values()).anyMatch(resource -> game.boards().galactica().level(resource) <= 0);
        val cylons = Map.of(cylonsAtStart == null ? 0 : cylonsAtStart, 1);
        val players = Map.of(report.players().size(), 1);
        val end = report.story().stream().filter(moment -> moment.kind() == MomentKind.GAME_ENDED).findFirst().orElseThrow();
        val figures = GameFigures.builder()
                .games(1)
                .humanWins(humansWon ? 1 : 0)
                .distance(report.distance())
                .lengths(Map.of(Math.ceilDiv(Math.max(1, report.turns()), TURNS_TOGETHER) * TURNS_TOGETHER, 1))
                .playerCounts(players)
                .humanWinsByPlayerCount(humansWon ? players : Map.of())
                .humansLostBy(humansWon || end.ending() == null ? Map.of() : Map.of(end.ending(), 1))
                .ranOut(end.depleted().stream().collect(toMap(identity(), ignored -> 1)))
                .skillChecks(report.statistics().skillChecks())
                .cylonsAtStart(cylons)
                .humanWinsByCylonsAtStart(humansWon ? cylons : Map.of())
                .loneCylonGames(loneCylon ? 1 : 0)
                .loneCylonWins(loneCylon && !humansWon ? 1 : 0)
                .comebacks(humansWon && comeback ? 1 : 0)
                .lostOnGoals(lostOnGoals ? 1 : 0)
                .build();
        val eliminated = new EnumMap<Side, Integer>(Side.class);
        val seats = new HashMap<Integer, SeatFigures>();
        val cylonPlayers = new ArrayList<Integer>();
        for (val player : report.players()) {
            val side = isCylonLeader(game.player(player.number())) ? Side.CYLON_LEADER : player.cylon() ? Side.CYLON : Side.HUMAN;
            if (player.eliminated()) {
                eliminated.merge(side, 1, Integer::sum);
            }
            if (side == Side.CYLON) {
                cylonPlayers.add(player.number());
            }
            val won = report.winners().contains(player.number());
            seats.put(player.number(), SeatFigures.builder()
                    .won(won ? Map.of(side, 1) : Map.of())
                    .lost(won ? Map.of() : Map.of(side, 1))
                    .wonUnrevealed(won && side == Side.CYLON && player.revealedOnTurn() == null ? 1 : 0)
                    .loneCylonWins(won && side == Side.CYLON && loneCylon ? 1 : 0)
                    .wonWith(won && player.character() != null ? Map.of(player.character(), 1) : Map.of())
                    .comebacks(won && side == Side.HUMAN ? figures.comebacks() : 0)
                    .lostOnGoals(!won && side == Side.HUMAN ? figures.lostOnGoals() : 0)
                    .eliminated(player.eliminated() ? Map.of(side, 1) : Map.of())
                    .build());
        }
        play.end(cylonPlayers);
        return new GameTally(report, figures, siteFigures(report.statistics(), eliminated), Map.copyOf(seats), play.byHolder(),
                play.feats());
    }

    private SiteFigures siteFigures(GameStatistics statistics, Map<Side, Integer> eliminated) {
        return Totals.sum(site.figures(), SiteFigures.builder()
                .shipsLost(statistics.shipsLost())
                .vipersDamaged(statistics.vipersDamaged())
                .locationsDamaged(statistics.locationsDamaged())
                .jumpPreparationLost(statistics.jumpPreparationLost())
                .nukesUsed(statistics.nukesUsed())
                .eliminated(eliminated)
                .build());
    }

    private void open(GameView game, ScopeOpened scope) {
        scopes.open(scope);
        story.open(game, scope.event());
        play.open(game, scope.event());
        dice.open(game, scope.event());
        if (scope.event() instanceof NukeResultEvent) {
            nukesUsed++;
        } else if (scope.event() instanceof EndGameEvent) {
            lastedToTheEndGame = Arrays.stream(Resource.values())
                    .allMatch(resource -> game.boards().galactica().level(resource) > 0);
        }
    }

    // What a fact changes is read from the game before it applies.
    private void readBefore(GameView game, Fact fact) {
        changedRolls.read(game, fact);
        dice.read(fact);
        story.readBefore(game, fact);
        play.readBefore(game, fact);
        switch (fact) {
            case ShipFact.ShipMoved(int shipId, var from, var to, var ignored) when isDestroyedInSpace(from, to) -> {
                val ship = ShipType.of(game.boards().galactica().shipInSpace(shipId, Ship.class).getClass());
                story.destroyed(game, ship);
                play.destroyed(ship);
            }
            case BoardFact.JumpPreparationDecreased ignored
                    when game.boards().galactica().jumpPreparation() != JumpPreparation.START -> jumpPreparationLost++;
            default -> {
            }
        }
    }

    // A Cylon ship goes back to the supply, also the heavy raider whose centurion boards Galactica and the basestar
    // "Primacy" takes off the board, which nobody destroyed.
    private boolean isDestroyedInSpace(ShipZone from, ShipZone to) {
        return from == ShipZone.GALACTICA_SPACE && (to == ShipZone.REMOVED || to == ShipZone.CYLON_SUPPLY)
                && !(scopes.event() instanceof ActivateHeavyRaidersAndCenturionsEvent)
                && !(scopes.event() instanceof PrimacyEvent);
    }

    private void tally(GameView game, Fact fact) {
        switch (fact) {
            case GameFact.TurnStarted(int number) -> {
                turn = number;
                resources.add(resourcesOf(game, number, false));
                if (cylonsAtStart == null) {
                    cylonsAtStart = Math.toIntExact(game.allPlayers().stream()
                            .filter(player -> loyaltyCardsOf(player).anyMatch(LoyaltyCard::isCylon)).count());
                    cylonCards = Math.toIntExact(Stream.concat(game.decks().loyalty().cards().stream(),
                            game.allPlayers().stream().flatMap(GameReporter::loyaltyCardsOf)).filter(LoyaltyCard::isCylon).count());
                }
            }
            case BoardFact.ResourceDecreased(var resource, var ignored) when game.boards().galactica().level(resource) <= 0 ->
                    ranOut.add(resource);
            case BoardFact.ResourceIncreased(var resource, var ignored) -> comeback |= ranOut.contains(resource);
            case GameFact.CrisisCardPlayed(var card) -> {
                crisisCards++;
                if (!card.prepareForJump()) {
                    crisisCardsWithoutJumpIcon++;
                }
            }
            case BoardFact.EngineRoomActivated ignored -> engineRoomActivations++;
            case GameFact.JumpIconGiven(var card) when !card.prepareForJump() -> jumpIconsGiven++;
            case GameFact.DestinationReached ignored -> jumps++;
            case SkillCheckFact.ResultDetermined(var result) -> skillChecks.merge(result, 1, Integer::sum);
            case PlayerFact.CharacterRemoved(int player, var character) ->
                    former.computeIfAbsent(player, ignored -> new ArrayList<>()).add(character);
            case TitleFact.PresidentAssigned(var character) -> title(game, Title.PRESIDENT, character);
            case TitleFact.AdmiralAssigned(var character) -> title(game, Title.ADMIRAL, character);
            case TitleFact.CagAssigned(var character) -> title(game, Title.CAG, character);
            case BoardFact.LocationDamaged ignored -> locationsDamaged++;
            case ShipFact.ShipMoved(int shipId, var from, var to, var ignored) -> {
                if (to == ShipZone.REMOVED) {
                    lostShip(game, shipId).ifPresent(type -> {
                        shipsLost.merge(type, 1, Integer::sum);
                        site.lost(game, type);
                    });
                } else if (to == ShipZone.DAMAGED) {
                    vipersDamaged++;
                }
            }
            default -> {
            }
        }
        if (fact instanceof PlayerFact) {
            game.allPlayers().forEach(this::tallyAllegiance);
        }
    }

    // He may lose his last Cylon Loyalty Card again, by an execution or to another player.
    private void tallyAllegiance(PlayerView player) {
        if (loyaltyCardsOf(player).anyMatch(LoyaltyCard::isCylon)) {
            cylonSinceTurn.putIfAbsent(player.number(), turn);
        } else {
            cylonSinceTurn.remove(player.number());
        }
    }

    private void title(GameView game, Title title, Character character) {
        titles.add(new TitleChange(turn, title, character == null ? null : playerOf(game, character), character));
    }

    // also one the Trial eliminated, who has no character left
    private boolean isCylonLeader(PlayerView player) {
        return Stream.concat(Stream.ofNullable(player.character()), former.getOrDefault(player.number(), List.of()).stream())
                .anyMatch(character -> character.type() == CharacterType.CYLON_LEADER);
    }

    // the revealed ones first
    private static Stream<LoyaltyCard> loyaltyCardsOf(PlayerView player) {
        return Stream.concat(player.loyaltyCards().revealedCards().stream(), player.loyaltyCards().cards().stream());
    }

    static Integer playerOf(GameView game, Character character) {
        return game.players().stream()
                .filter(player -> player.character() == character)
                .map(player -> player.number())
                .findFirst()
                .orElse(null);
    }

    // The Cylon ships a passed mission removes are no loss.
    private static Optional<ShipType> lostShip(GameView game, int shipId) {
        return game.removedComponents().items().stream()
                .filter(Ship.class::isInstance)
                .map(Ship.class::cast)
                .filter(ship -> ship.id() == shipId && !(ship instanceof CylonShip))
                .findFirst()
                .map(ship -> ShipType.of(ship.getClass()));
    }

    private static TurnResources resourcesOf(GameView game, int turn, boolean end) {
        val galactica = game.boards().galactica();
        return new TurnResources(turn, end, galactica.fuel(), galactica.food(), galactica.morale(), galactica.population(),
                game.distanceTraveled());
    }
}
