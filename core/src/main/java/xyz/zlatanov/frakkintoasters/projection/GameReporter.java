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
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TitleFact;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.GameStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TitleChange;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TurnResources;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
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
        GAINED, INTO_CHECKS, STRENGTH_FOR_CHECKS, STRENGTH_AGAINST_CHECKS, PLAYED, DISCARDED, CRISES, ABILITIES,
        EXECUTIVE_ORDERS, RAIDERS, HEAVY_RAIDERS, BASESTARS, TURNS_IN_BRIG, TO_SICKBAY, TURNS_IN_SICKBAY
    }

    private final List<JournalEntry> journal;

    private int                                     turn;
    private Integer                                 currentPlayer;
    private final Map<Integer, Map<Count, Integer>> counts         = new HashMap<>();
    private final ScopeTrail                        scopes         = new ScopeTrail();
    private final GameStory                         story          = new GameStory(scopes);
    private final ChangedRolls                      changedRolls   = new ChangedRolls();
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
    // a Skill Card that just left a hand: the next fact says whether it was played into the check or discarded
    private PlayerFact.CardsLost                    leftHand;
    // the Skill Cards each player put into the skill check that goes on
    private final Map<Integer, List<SkillCard>>     intoCheck      = new HashMap<>();
    private Set<Character>                          inSickbay      = Set.of();

    GameReporter(List<JournalEntry> journal) {
        this.journal = journal;
    }

    Optional<GameReport> report() {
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
        for (val entry : journal) {
            switch (entry) {
                case ScopeOpened opened -> open(game, opened);
                case FactRecorded(int ignored, GameStarted ignoredFact) -> {
                }
                case FactRecorded(int ignored, Fact fact) -> {
                    readBefore(game, fact);
                    FactApplier.apply(game, fact);
                    tally(game, fact);
                    tallySickbay(game);
                    story.read(game, fact);
                }
                case ScopeClosed closed -> {
                    story.close(game, closed.followup());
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
                            statisticsOf(player.number()),
                            player.eliminated());
                })
                .toList();
        return Optional.of(new GameReport(game.outcome().get(), game.winners(), game.turn().number(),
                game.distanceTraveled(), players,
                new GameStatistics(crisisCards, crisisCardsWithoutJumpIcon, engineRoomActivations, jumpIconsGiven,
                        Map.copyOf(skillChecks), jumps,
                        jumpPreparationLost, Map.copyOf(shipsLost), vipersDamaged, locationsDamaged, nukesUsed,
                        dice.statistics()),
                List.copyOf(resources), List.copyOf(titles), story.told()));
    }

    private void open(GameView game, ScopeOpened scope) {
        scopes.open(scope);
        story.open(game, scope.event());
        dice.open(game, scope.event());
        if (scope.event() instanceof NukeResultEvent) {
            nukesUsed++;
        }
    }

    // What a fact changes is read from the game before it applies.
    private void readBefore(GameView game, Fact fact) {
        changedRolls.read(game, fact);
        dice.read(fact);
        story.readBefore(game, fact);
        switch (fact) {
            case ShipFact.ShipMoved(int shipId, var from, var to, var ignored) when isDestroyedInSpace(from, to) -> {
                val ship = ShipType.of(game.boards().galactica().shipInSpace(shipId, Ship.class).getClass());
                story.destroyed(game, ship);
                scopes.attacker().ifPresent(player -> countDestroyed(player, ship));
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

    private void countDestroyed(int player, ShipType ship) {
        switch (ship) {
            case RAIDER -> count(player, RAIDERS, 1);
            case HEAVY_RAIDER -> count(player, HEAVY_RAIDERS, 1);
            case BASESTAR -> count(player, BASESTARS, 1);
            case ASSAULT_RAPTOR, RAPTOR, VIPER, VIPER_MARK_VII, CIVILIAN -> {
            }
        }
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
            case BoardFact.EngineRoomActivated ignored -> engineRoomActivations++;
            case GameFact.JumpIconGiven(var card) when !card.prepareForJump() -> jumpIconsGiven++;
            case GameFact.DestinationReached ignored -> jumps++;
            case GameFact.SkillCardPlayed(int player, var card) -> {
                count(player, PLAYED, 1);
                if (card.type() == SkillCardType.EXECUTIVE_ORDER && scopes.event() instanceof ExecutiveOrderEvent order) {
                    count(order.targetPlayerNumber(), EXECUTIVE_ORDERS, 1);
                }
            }
            case SkillCheckFact.SkillCheckStarted ignored -> intoCheck.clear();
            case SkillCheckFact.TotalStrengthDetermined ignored -> tallyStrength(game);
            case SkillCheckFact.ResultDetermined(var result) -> skillChecks.merge(result, 1, Integer::sum);
            case SkillCheckFact.CardsPlaced(var ignored, var cards, var onTop) -> {
                if (cameFromHand != null && cameFromHand.cards().equals(cards)) {
                    count(cameFromHand.playerNumber(), INTO_CHECKS, cards.size());
                    intoCheck.computeIfAbsent(cameFromHand.playerNumber(), player -> new ArrayList<>()).addAll(cards);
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
            case PlayerFact.OwnTurnStarted(int player) -> {
                val character = game.player(player).character();
                if (inSickbay.contains(character)) {
                    count(player, TURNS_IN_SICKBAY, 1);
                } else if (game.boards().galactica().charactersIn(BRIG).contains(character)) {
                    count(player, TURNS_IN_BRIG, 1);
                }
            }
            case PlayerFact.CharacterRemoved(int player, var character) ->
                    former.computeIfAbsent(player, ignored -> new ArrayList<>()).add(character);
            case TitleFact.PresidentAssigned(var character) -> title(game, Title.PRESIDENT, character);
            case TitleFact.AdmiralAssigned(var character) -> title(game, Title.ADMIRAL, character);
            case TitleFact.CagAssigned(var character) -> title(game, Title.CAG, character);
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

    // Each player's cards as they count in the total: of the ones he put in, those the abilities left on the piles.
    private void tallyStrength(GameView game) {
        val skillCheck = game.activeSkillCheck();
        val counted = new ArrayList<>(skillCheck.dividedCards());
        intoCheck.forEach((player, cards) -> cards.stream().filter(counted::remove).forEach(card -> {
            val helps = skillCheck.pileOf(card, game.oneStrengthCountsPositive()) == SkillCheckPile.MATCHING;
            count(player, helps ? STRENGTH_FOR_CHECKS : STRENGTH_AGAINST_CHECKS, skillCheck.strength(card));
        }));
    }

    // However he gets there: "Bomb on Colonial 1" moves whoever is on the ship without a fact of his own. A character who
    // starts there because his own location is gone (rule 7.4) wasn't sent.
    private void tallySickbay(GameView game) {
        val now = game.boards().galactica().charactersIn(SICKBAY);
        if (!(scopes.event() instanceof SelectCharacterEvent) && !(scopes.event() instanceof PlaceInSetupLocationEvent)) {
            now.stream()
                    .filter(character -> !inSickbay.contains(character))
                    .map(character -> playerOf(game, character))
                    .filter(Objects::nonNull)
                    .forEach(player -> count(player, TO_SICKBAY, 1));
        }
        inSickbay = Set.copyOf(now);
    }

    private void title(GameView game, Title title, Character character) {
        titles.add(new TitleChange(turn, title, character == null ? null : playerOf(game, character), character));
    }

    private void count(int player, Count count, int amount) {
        counts.computeIfAbsent(player, ignored -> new EnumMap<>(Count.class)).merge(count, amount, Integer::sum);
    }

    private PlayerStatistics statisticsOf(int player) {
        val of = counts.getOrDefault(player, Map.of());
        return new PlayerStatistics(of.getOrDefault(GAINED, 0), of.getOrDefault(INTO_CHECKS, 0),
                of.getOrDefault(STRENGTH_FOR_CHECKS, 0), of.getOrDefault(STRENGTH_AGAINST_CHECKS, 0),
                of.getOrDefault(PLAYED, 0), of.getOrDefault(DISCARDED, 0), of.getOrDefault(CRISES, 0),
                of.getOrDefault(ABILITIES, 0), of.getOrDefault(EXECUTIVE_ORDERS, 0), changedRolls.by(player),
                of.getOrDefault(RAIDERS, 0), of.getOrDefault(HEAVY_RAIDERS, 0), of.getOrDefault(BASESTARS, 0),
                of.getOrDefault(TURNS_IN_BRIG, 0), of.getOrDefault(TO_SICKBAY, 0), of.getOrDefault(TURNS_IN_SICKBAY, 0));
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
