package xyz.zlatanov.frakkintoasters.projection;

import lombok.RequiredArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TitleFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.QuarantineChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.ally.AllyTargetEvent;
import xyz.zlatanov.frakkintoasters.event.ally.ReturnCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.character.EmotionallyFragileEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.FinishTrialEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlResultEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.GiveLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.ResolveFinalFiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.LeaveNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ShuffleCivilianShipIntoDeckEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.TraumaDisasterEvent;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.CylonOrigin;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.ExecutionMeans;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.PlayerStatisticsBuilder;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.Reveal;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.projection.GameReporter.playerOf;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CYLON_FLEET;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.board.Location.MEDICAL_CENTER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CONFLICTED_LOYALTIES;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.EMOTIONALLY_FRAGILE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.RELUCTANT;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.TERMINAL_ILLNESS;

/**
 * What each player did as the game went, for his seat and for whoever held it then.
 */
@RequiredArgsConstructor
final class PlayTally {

    private static final int RAIDERS_OF_A_FEAT = 5;

    private final ScopeTrail  scopes;
    private final SeatHolders holders;
    private final SiteTally   site;

    private final Map<Integer, PlayerStatistics> bySeat          = new HashMap<>();
    private final Map<Long, PlayerStatistics>    byHolder        = new HashMap<>();
    // who holds each seat now
    private final Map<Integer, Long>             seated          = new HashMap<>();
    private final Set<Played>                    played          = new HashSet<>();
    private int                                  entry;
    private Integer                              currentPlayer;
    private Fact                                 previous;
    // the Skill Cards each player put into the skill check that goes on
    private final Map<Integer, List<SkillCard>>  intoCheck       = new HashMap<>();
    // who holds each title, whoever borrows it
    private final Map<Title, Integer>            titled          = new EnumMap<>(Title.class);
    // the turn each Cylon became one on, 0 in the setup
    private final Map<Integer, Integer>          cylonSince      = new HashMap<>();
    // the pilot who just left his fighter, which goes next: back to the "Reserves", or it was shot down
    private Pilot                                ejected;
    // the setup deals the President's first card before anyone has the title
    private int                                  quorumCardsWaiting;
    private Set<Character>                       inSickbay       = Set.of();
    private boolean                              actionCostPaid;
    private ExecuteEvent                         execution;
    // whom it executes, read before it reveals him
    private boolean                              executesHiddenCylon;
    private boolean                              executesHuman;
    private final Map<Long, Set<Feat>>           feats           = new HashMap<>();
    // the players who were in the "Brig" or executed while they were hidden Cylons
    private final Set<Integer>                   caughtHidden    = new HashSet<>();
    // by the current scope: an attack destroys its raiders in one
    private int                                  raidersDestroyed;

    private record Played(int player, Long holder, Character character) {
    }

    private record Pilot(int ship, int player) {
    }

    PlayerStatistics ofSeat(int player) {
        return bySeat.getOrDefault(player, PlayerStatistics.NONE);
    }

    Map<Long, PlayerStatistics> byHolder() {
        return Map.copyOf(byHolder);
    }

    Map<Long, Set<Feat>> feats() {
        return Map.copyOf(feats);
    }

    // before anything of the entry
    void at(GameView game, int entry) {
        this.entry = entry;
        for (val player : game.allPlayers()) {
            val holder = holders.at(player.number(), entry);
            if (holder != null && !holder.equals(seated.put(player.number(), holder)) && player.character() != null) {
                plays(player.number(), holder, player.character());
            }
        }
    }

    void open(GameView game, Event event) {
        actionCostPaid = false;
        raidersDestroyed = 0;
        switch (event) {
            case ExecuteEvent executed -> {
                val player = game.player(executed.playerNumber());
                // one left behind on New Caprica whom another execution overtook isn't executed again
                execution = executed.leftBehind() && !(player.isHuman() && game.onNewCaprica(player)) ? null : executed;
                executesHiddenCylon = execution != null && isHiddenCylon(player);
                executesHuman = execution != null && !executesHiddenCylon && player.isHuman()
                        && player.character().type() != CharacterType.CYLON_LEADER;
                if (execution != null && !executed.handDiscarded()
                        && scopes.queuedBy().filter(EmotionallyFragileEvent.class::isInstance).isPresent()) {
                    countAbility(executed.playerNumber(), EMOTIONALLY_FRAGILE);
                }
            }
            case NukeResultEvent nuke -> did(nuke.playerNumber(), Feat.LAUNCHED_A_NUKE);
            case LeaveNewCapricaEvent ignored when game.boards().newCaprica().lockedShips().isEmpty()
                    && game.boards().newCaprica().preparedShips().isEmpty() ->
                    scopes.nearest(OrderGalacticaToLeaveEvent.class)
                            .ifPresent(order -> did(order.playerNumber(), Feat.LEFT_NEW_CAPRICA_WITH_EVERY_SHIP));
            // the Cylons the Trial eliminated are revealed by now
            case FinishTrialEvent ignored -> game.players().stream()
                    .filter(PlayTally::isHiddenCylon)
                    .forEach(player -> did(player.number(), Feat.SURVIVED_THE_TRIAL_AS_A_HIDDEN_CYLON));
            case null, default -> {
            }
        }
    }

    // to call before the scope closes in the trail
    void close(GameView game, Followup followup) {
        val event = scopes.event();
        // a cost comes first, then the same event again, which takes the action
        if (event instanceof LocationEvent activated && !actionCostPaid) {
            count(activated.playerNumber(), play -> play.locationsActivated(Map.of(activated.location(), 1)));
        }
        // an execution that asks for "For Love" first comes again after the answer
        if (event instanceof ExecuteEvent && execution != null && !GameStory.asksForLove(execution, followup)) {
            val means = executionMeans(game, execution);
            count(execution.playerNumber(), play -> play.executions(Map.of(means, 1)));
            executed(execution.playerNumber(), means);
        }
        execution = null;
    }

    // What a fact changes is read from the game before it applies.
    void readBefore(GameView game, Fact fact) {
        switch (fact) {
            case PlayerFact.CharacterMoved(var character, var to) when to == BRIG || to == DETENTION -> {
                val player = playerOf(game, character);
                if (player != null && !game.imprisoned(game.player(player)) && !inSetup()) {
                    val byVote = GameStory.isSentByTheAdmiralsQuarters(game, player);
                    count(player, play -> byVote ? play.brigByVote(1) : play.brigOtherwise(1));
                }
            }
            // a Cylon is there for the "Resurrection Ship" (rule 9.8.3), which no "Sickbay" effect sends him to
            case PlayerFact.CharacterMoved(var character, var to) when to == MEDICAL_CENTER -> {
                val player = playerOf(game, character);
                if (player != null && game.player(player).isHuman() && !game.locate(character).equals(Optional.of(to)) && !inSetup()) {
                    count(player, play -> play.sentToSickbay(1));
                }
            }
            case PlayerFact.CardsGained(int player, var pile, var cards) when pile == PlayerPile.LOYALTY -> {
                if (cards.contains(MUTINEER)) {
                    count(player, play -> play.mutineer(1));
                }
                if (cards.stream().anyMatch(card -> ((LoyaltyCard) card).isCylon()) && !holdsCylonCard(game.player(player))) {
                    count(player, play -> play.becameCylon(Map.of(cylonOrigin(), 1)));
                    cylonSince.put(player, game.turn().number());
                }
            }
            case PlayerFact.LoyaltyCardRevealed(int player, var card) when card.isCylon() -> {
                val reveal = reveal(game, game.player(player));
                val turn = game.turn().number();
                count(player, play -> play.revealed(Map.of(reveal, 1)).revealTurns(turn).turnsHidden(turn - cylonSince.get(player)));
            }
            case ShipFact.PilotChanged(int ship, var pilot) when pilot == null -> ejected = new Pilot(ship,
                    playerOf(game, game.boards().galactica().shipInSpace(ship, HumanFighterView.class).pilot()));
            case ShipFact.ShipMoved(int ship, var from, var to, var ignoredArea) -> {
                tallyShip(from, to);
                if (ejected != null && ejected.ship() == ship && (to == ShipZone.DAMAGED || to == ShipZone.REMOVED)) {
                    count(ejected.player(), play -> play.shotDown(1));
                }
                ejected = null;
            }
            default -> {
            }
        }
    }

    void read(GameView game, Fact fact) {
        val before = previous;
        previous = fact;
        switch (fact) {
            case GameFact.CurrentPlayerChanged(int player) -> currentPlayer = player;
            case GameFact.CrisisCardPlayed ignored when currentPlayer != null -> count(currentPlayer, play -> play.crisisCards(1));
            case GameFact.TurnStarted ignored -> tallyTitles(game);
            case GameFact.DieRolled(int face) when game.turn().dieRoll() != null ->
                    count(game.turn().dieRoll().roller(), play -> play.dieRolls(Map.of(face, 1)));
            case GameFact.ActionCostPaid(var player) when player != null -> {
                actionCostPaid = true;
                costs(game.player(player));
            }
            case GameFact.SkillCardPlayed(int player, var card) -> {
                playForText(player, card);
                if (card.type() == SkillCardType.EXECUTIVE_ORDER && scopes.event() instanceof ExecutiveOrderEvent order) {
                    count(order.targetPlayerNumber(), play -> play.executiveOrders(1));
                }
            }
            case InterruptFact.InterruptCardResolved(var card) -> playForText(card.playerNumber(), card.card());
            case SkillCheckFact.SkillCheckStarted ignored -> intoCheck.clear();
            // by now a card that another one of its kind kept out of the check is back in its player's hand
            case SkillCheckFact.CardsDivided ignored -> game.allPlayers().forEach(player ->
                    tallyBeforeCheck(player.number(), game.activeSkillCheck().playedBeforeSkillCheck(player.number())));
            case SkillCheckFact.CardsPlaced(var ignored, var cards, var onTop)
                    when leftHand(before) instanceof PlayerFact.CardsLost(int player, var pile, var lost) && lost.equals(cards) -> {
                count(player, play -> play.cardsIntoChecks(colors(cards)));
                intoCheck.computeIfAbsent(player, absent -> new ArrayList<>()).addAll(cards);
            }
            case SkillCheckFact.TotalStrengthDetermined ignored -> tallyStrength(game);
            case SkillCheckFact.ResultDetermined(var result) when result == SkillCheckResult.PASS ->
                    tallyLocationCheck(game.activeSkillCheck().type());
            case PlayerFact.CardsGained(int player, var pile, var cards) -> tallyGained(player, pile, cards, before);
            case PlayerFact.CardsLost(int player, var pile, var ignored) -> {
                if (pile == PlayerPile.MUTINY && scopes.event() instanceof MutinyCardEvent) {
                    count(player, play -> play.mutinyCardsPlayed(1));
                } else if (pile == PlayerPile.QUORUM && scopes.event() instanceof QuorumCardEvent) {
                    count(player, play -> play.quorumCardsPlayed(1));
                }
            }
            // a pile per color follows, and only the first one right after the hand's loss. A card played for its text
            // leaves the hand with a fact of its own in between.
            case DeckFact.CardsDiscarded ignored when leftHand(before) instanceof PlayerFact.CardsLost(int player, var pile, var cards) ->
                    count(player, play -> play.skillCardsDiscarded(cards.size()));
            case PlayerFact.CharacterSelected(int player, var character) -> {
                count(player, play -> play.characters(Map.of(character, 1)), false);
                val holder = holders.at(player, entry);
                if (holder != null) {
                    plays(player, holder, character);
                }
                if (ofSeat(player).startingTypes().isEmpty()) {
                    count(player, play -> play.startingTypes(Map.of(character.type(), 1)));
                }
            }
            case PlayerFact.AbilityUsed(int player, var ability) -> countAbility(player, ability);
            case PlayerFact.OwnTurnStarted(int player) -> {
                val character = game.player(player).character();
                if (inSickbay.contains(character)) {
                    count(player, play -> play.turnsStartedInSickbay(1));
                } else if (game.boards().galactica().charactersIn(BRIG).contains(character)) {
                    count(player, play -> play.turnsStartedInBrig(1));
                }
            }
            case PlayerFact.LoyaltyCardRevealed(int player, var ignored) when scopes.event() instanceof RevealPersonalGoalEvent ->
                    count(player, play -> play.personalGoalsRevealed(1));
            case PlayerFact.MotiveCardRevealed(int player, var ignored) when scopes.event() instanceof RevealMotiveCardEvent ->
                    count(player, play -> play.motiveCardsRevealed(1));
            case PlayerFact.Eliminated(int player) -> count(player, play -> play.eliminated(1));
            case TitleFact.PresidentAssigned(var character) -> {
                title(game, Title.PRESIDENT, character, before);
                if (quorumCardsWaiting > 0 && titled.get(Title.PRESIDENT) != null) {
                    drawQuorumCards(titled.get(Title.PRESIDENT), quorumCardsWaiting);
                    quorumCardsWaiting = 0;
                }
            }
            case TitleFact.AdmiralAssigned(var character) -> title(game, Title.ADMIRAL, character, before);
            case TitleFact.CagAssigned(var character) -> title(game, Title.CAG, character, before);
            case TitleFact.PresidentQuorumCardGained ignored -> {
                if (game.president() == null) {
                    quorumCardsWaiting++;
                } else {
                    drawQuorumCards(playerOf(game, game.president()), 1);
                }
            }
            case TitleFact.PresidentQuorumCardsLost ignored when scopes.event() instanceof QuorumCardEvent card ->
                    count(card.playerNumber(), play -> play.quorumCardsPlayed(1));
            case BoardFact.ResourceDecreased(var resource, int amount)
                    when resource == Resource.POPULATION && scopes.event() instanceof FTLControlResultEvent ->
                    scopes.nearest(FTLControlEvent.class).ifPresent(jump ->
                            count(jump.playerNumber(), play -> play.populationLostToJumps(amount)));
            case AllyFact.AllyEncountered(int player, var ignored, var token, var ignoredPlacer) -> count(player,
                    play -> play.alliesMet(1).allyTokens(token == null ? Map.of() : Map.of(token, 1)));
            case TraumaFact.TokenDrawn(int player, var token, var ignored) -> count(player, play -> play.traumaDrawn(Map.of(token, 1)));
            default -> {
            }
        }
        tallySickbay(game);
        if (fact instanceof PlayerFact) {
            game.players().stream()
                    .filter(player -> player.character() != null && isHiddenCylon(player) && game.imprisoned(player))
                    .forEach(player -> caughtHidden.add(player.number()));
        }
    }

    void destroyed(ShipType ship) {
        if (ship == ShipType.RAIDER || ship == ShipType.HEAVY_RAIDER || ship == ShipType.BASESTAR) {
            scopes.attacker().ifPresent(player -> count(player, play -> play.cylonShipsDestroyed(Map.of(ship, 1))));
            if (ship == ShipType.RAIDER && ++raidersDestroyed == RAIDERS_OF_A_FEAT) {
                scopes.attacker().ifPresent(player -> did(player, Feat.DESTROYED_FIVE_RAIDERS_IN_ONE_ATTACK));
            }
        } else {
            scopes.nearest(NukeResultEvent.class).ifPresent(nuke -> did(nuke.playerNumber(), Feat.NUKED_HUMAN_SHIPS));
        }
    }

    /**
     * @param cylons who was one at the end, the Cylon Leaders aside
     */
    void end(List<Integer> cylons) {
        val president = titled.get(Title.PRESIDENT);
        if (president != null) {
            did(president, Feat.PRESIDENT_AT_THE_END);
        }
        if (cylons.size() > 1 && caughtHidden.containsAll(cylons)) {
            bySeat.keySet().forEach(player -> did(player, Feat.CAUGHT_EVERY_CYLON_HIDDEN));
        }
    }

    void rollChanged(int player) {
        count(player, play -> play.rollsChanged(1));
    }

    private void countAbility(int player, CharacterAbility ability) {
        count(player, play -> play.abilitiesUsed(Map.of(ability, 1)));
    }

    // the abilities that make him pay for his action (`ActionCosts`), which no fact names
    private void costs(PlayerView player) {
        val costly = scopes.event() instanceof LocationEvent activated
                ? activated.location() == CYLON_FLEET ? List.of(TERMINAL_ILLNESS, CONFLICTED_LOYALTIES) : List.of(TERMINAL_ILLNESS)
                : List.of(RELUCTANT);
        costly.stream()
                .filter(player::hasAbility)
                .forEach(ability -> countAbility(player.number(), ability));
    }

    private static Fact leftHand(Fact fact) {
        return fact instanceof PlayerFact.CardsLost lost && lost.pile() == PlayerPile.SKILL ? fact : null;
    }

    private void playForText(int player, SkillCard card) {
        count(player, play -> play.skillCardsPlayed(Map.of(card.type(), 1)));
    }

    private void tallyBeforeCheck(int player, List<SkillCard> cards) {
        if (!cards.isEmpty()) {
            cards.forEach(card -> playForText(player, card));
            count(player, play -> play.cardsBeforeChecks(colors(cards)));
        }
    }

    // A card comes from its deck, or it is given by another player, or it comes back from an interrupt window or a check.
    private void tallyGained(int player, PlayerPile pile, List<?> cards, Fact before) {
        switch (pile) {
            case SKILL -> {
                if (before instanceof DeckFact && !(before instanceof DeckFact.CardsDiscarded)) {
                    count(player, play -> play.skillCardsDrawn(colors(cards)));
                }
            }
            case MUTINY -> count(player, play -> play.mutinyCardsDrawn(cards.size()));
            case QUORUM -> drawQuorumCards(player, cards.size());
            case LOYALTY, SUPER_CRISIS, MOTIVE -> {
            }
        }
    }

    private void drawQuorumCards(Integer player, int cards) {
        if (player != null) {
            count(player, play -> play.quorumCardsDrawn(cards));
        }
    }

    // Each player's cards as they count in the total: of the ones he put in, those the abilities left on the piles. The
    // ones left then are the Destiny deck's.
    private void tallyStrength(GameView game) {
        val skillCheck = game.activeSkillCheck();
        val counted = new ArrayList<>(skillCheck.dividedCards());
        intoCheck.forEach((player, cards) -> cards.stream().filter(counted::remove).forEach(card -> {
            val strength = skillCheck.strength(card);
            count(player, play -> helps(game, card) ? play.strengthForChecks(strength) : play.strengthAgainstChecks(strength));
        }));
        counted.forEach(card -> site.destiny(helps(game, card), skillCheck.strength(card)));
    }

    private static boolean helps(GameView game, SkillCard card) {
        return game.activeSkillCheck().pileOf(card, game.oneStrengthCountsPositive()) == SkillCheckPile.MATCHING;
    }

    private void tallyLocationCheck(SkillCheckType type) {
        val location = switch (type) {
            case ADMIRALS_QUARTERS -> Location.ADMIRALS_QUARTERS;
            case AIRLOCK -> Location.AIRLOCK;
            case BRIG -> BRIG;
            case RESISTANCE_HQ -> Location.RESISTANCE_HQ;
            case DETENTION -> DETENTION;
            default -> null;
        };
        if (location != null) {
            scopes.nearest(LocationEvent.class).ifPresent(activated ->
                    count(activated.playerNumber(), play -> play.locationChecksPassed(Map.of(location, 1))));
        }
    }

    private void tallyShip(ShipZone from, ShipZone to) {
        val event = scopes.event();
        if (from == ShipZone.BOARDING_PARTY && to == ShipZone.CENTURION_SUPPLY) {
            scopes.attacker().ifPresent(player -> count(player, play -> play.centurionsDestroyed(1)));
        } else if (from == ShipZone.GALACTICA_SPACE && to == ShipZone.CIVILIAN_DECK
                // the same move, which escorts nobody
                && !(event instanceof ShuffleCivilianShipIntoDeckEvent) && !(event instanceof ReturnCivilianShipEvent)
                && !(event instanceof QuarantineChoiceEvent)) {
            scopes.nearest(PlayerEvent.class)
                    .ifPresent(escort -> count(escort.playerNumber(), play -> play.civilianShipsEscorted(1)));
        } else if (to == ShipZone.REMOVED) {
            // only its lost raptor is destroyed so
            scopes.nearest(LaunchScoutResultEvent.class)
                    .ifPresent(scout -> count(scout.playerNumber(), play -> play.raptorsLostScouting(1)));
        }
    }

    // However he gets there: "Bomb on Colonial 1" moves whoever is on the ship without a fact of his own. A character who
    // starts there because his own location is gone (rule 7.4) wasn't sent.
    private void tallySickbay(GameView game) {
        val now = game.boards().galactica().charactersIn(SICKBAY);
        if (!inSetup()) {
            now.stream()
                    .filter(character -> !inSickbay.contains(character))
                    .map(character -> playerOf(game, character))
                    .filter(Objects::nonNull)
                    .forEach(player -> count(player, play -> play.sentToSickbay(1)));
        }
        inSickbay = Set.copyOf(now);
    }

    private boolean inSetup() {
        return scopes.event() instanceof SelectCharacterEvent || scopes.event() instanceof PlaceInSetupLocationEvent;
    }

    private void title(GameView game, Title title, Character character, Fact before) {
        if (before instanceof GameFact.TitleBorrowed) {
            return; // for a turn: it is still the other player's
        }
        val from = titled.get(title);
        val to = character == null ? null : playerOf(game, character);
        titled.put(title, to);
        if (Objects.equals(from, to)) {
            return;
        }
        if (to != null && to.equals(titled.get(Title.ADMIRAL)) && to.equals(titled.get(Title.PRESIDENT))) {
            did(to, Feat.WAS_ADMIRAL_AND_PRESIDENT);
        }
        if (from != null) {
            count(from, play -> play.titlesLost(Map.of(title, 1)));
        }
        if (to != null) {
            count(to, play -> play.titlesGained(Map.of(title, 1)));
        }
    }

    private void tallyTitles(GameView game) {
        titled.forEach((title, player) -> {
            if (player != null) {
                val hidden = isHiddenCylon(game.player(player)) ? Map.of(title, 1) : Map.<Title, Integer>of();
                count(player, play -> play.turnsWithTitle(Map.of(title, 1)).turnsWithTitleHidden(hidden));
            }
        });
    }

    private CylonOrigin cylonOrigin() {
        return switch (scopes.event()) {
            case CreateLoyaltyDeckEvent ignored -> CylonOrigin.SETUP;
            case GiveLoyaltyCardsEvent ignored -> CylonOrigin.GIVEN;
            case null, default -> {
                if (scopes.comesFrom(SleeperAgentPhaseEvent.class)) {
                    yield CylonOrigin.SLEEPER_AGENT_PHASE;
                }
                // the card the Mutineer draws in place of that one
                yield scopes.comesFrom(CreateLoyaltyDeckEvent.class) ? CylonOrigin.SETUP : CylonOrigin.DEALT_LATER;
            }
        };
    }

    private Reveal reveal(GameView game, PlayerView player) {
        return switch (scopes.event()) {
            case RevealCylonOnExecutionEvent ignored -> Reveal.BY_EXECUTION;
            case EliminatePlayerEvent ignored -> Reveal.BY_TRIAL;
            case null, default -> game.imprisoned(player) ? Reveal.IN_BRIG : Reveal.OUTSIDE_BRIG;
        };
    }

    private ExecutionMeans executionMeans(GameView game, ExecuteEvent executed) {
        if (executed.leftBehind()) {
            return ExecutionMeans.LEFT_BEHIND;
        }
        return switch (scopes.queuedBy(ExecuteEvent.class).orElse(null)) {
            case DischargeOfAFirearmEvent ignored -> ExecutionMeans.DISCHARGE_OF_A_FIREARM;
            case IntolerantEvent ignored -> ExecutionMeans.INTOLERANT;
            case EmotionallyFragileEvent ignored -> ExecutionMeans.EMOTIONALLY_FRAGILE;
            case ExecutePrisonerEvent ignored -> ExecutionMeans.EXECUTE_PRISONER;
            case AllyTargetEvent ignored -> ExecutionMeans.ALLY;
            case ResolveFinalFiveCardEvent ignored -> ExecutionMeans.FINAL_FIVE;
            case TraumaDisasterEvent ignored -> ExecutionMeans.TRAUMA;
            case null, default -> scopes.comesFrom(CrossroadsPhaseEvent.class)
                    ? ExecutionMeans.CROSSROADS
                    : switch (scopes.cause(game).orElse(null)) {
                case Location location when location == Location.AIRLOCK -> ExecutionMeans.AIRLOCK;
                case Location location when location == Location.RESISTANCE_HQ -> ExecutionMeans.RESISTANCE_HQ;
                case CrisisCard ignored -> ExecutionMeans.CRISIS;
                case SuperCrisisCard ignored -> ExecutionMeans.CRISIS;
                case null, default -> ExecutionMeans.OTHER;
            };
        };
    }

    private void executed(int player, ExecutionMeans means) {
        if (executesHiddenCylon) {
            caughtHidden.add(player);
        }
        if (executesHuman) {
            did(player, Feat.EXECUTED_AS_A_HUMAN);
        }
        if (means == ExecutionMeans.AIRLOCK && (executesHiddenCylon || executesHuman)) {
            scopes.nearest(LocationEvent.class).ifPresent(airlock ->
                    did(airlock.playerNumber(), executesHuman ? Feat.AIRLOCKED_A_HUMAN : Feat.AIRLOCKED_A_HIDDEN_CYLON));
        }
        if (means == ExecutionMeans.FINAL_FIVE) {
            scopes.nearest(ResolveFinalFiveCardEvent.class)
                    .filter(card -> card.card() == LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED && card.lookerPlayerNumber() == player)
                    .ifPresent(ignored -> did(player, Feat.EXECUTED_BY_A_FINAL_FIVE_CARD_HE_LOOKED_AT));
        }
    }

    static boolean isHiddenCylon(PlayerView player) {
        return holdsCylonCard(player) && !player.isRevealedCylon();
    }

    private static boolean holdsCylonCard(PlayerView player) {
        return Stream.concat(player.loyaltyCards().cards().stream(), player.loyaltyCards().revealedCards().stream())
                .anyMatch(LoyaltyCard::isCylon);
    }

    private static Map<SkillCardColor, Integer> colors(List<?> cards) {
        return cards.stream().map(card -> ((SkillCard) card).type().color()).collect(Collectors.toMap(color -> color, color -> 1, Integer::sum));
    }

    // A holder who takes over a seat plays its character too, and one who comes back to it plays it once.
    private void plays(int player, Long holder, Character character) {
        if (played.add(new Played(player, holder, character))) {
            byHolder.merge(holder, one(play -> play.characters(Map.of(character, 1))), Totals::sum);
        }
    }

    private void did(int player, Feat feat) {
        val holder = holders.at(player, entry);
        if (holder != null) {
            feats.computeIfAbsent(holder, ignored -> EnumSet.noneOf(Feat.class)).add(feat);
        }
    }

    private void count(int player, UnaryOperator<PlayerStatisticsBuilder> counted) {
        count(player, counted, true);
    }

    private void count(int player, UnaryOperator<PlayerStatisticsBuilder> counted, boolean forHolder) {
        val statistics = one(counted);
        bySeat.merge(player, statistics, Totals::sum);
        val holder = holders.at(player, entry);
        if (forHolder && holder != null) {
            byHolder.merge(holder, statistics, Totals::sum);
        }
    }

    private static PlayerStatistics one(UnaryOperator<PlayerStatisticsBuilder> counted) {
        return counted.apply(PlayerStatistics.builder()).build();
    }
}
