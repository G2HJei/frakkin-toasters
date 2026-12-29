package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.pass.AutoPass;
import xyz.zlatanov.frakkintoasters.engine.pass.CardsAhead;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.EventSources;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.DetermineSkillCheckResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ShuffleAndDivideCardsEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TotalSkillCheckStrengthEventProcessor;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.*;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.OccupationForces;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;
import xyz.zlatanov.frakkintoasters.state.view.BattlestarBoardView;
import xyz.zlatanov.frakkintoasters.state.view.BoardView;
import xyz.zlatanov.frakkintoasters.state.view.DeckView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;
import xyz.zlatanov.frakkintoasters.state.view.SkillCheckView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;

/**
 * Builds a {@link GameProjection}. What lies open on the table is public. The rest:
 * <ul>
 *     <li>Skill Cards: the holder sees them, the others how many he holds. A face down card doesn't show its color</li>
 *     <li>Loyalty, Mutiny, Super Crisis and Motive Cards: the holder sees them, the others the count and the revealed
 *     ones. The Mutineer card is faceup once someone holds it ("immediately reveal this card")</li>
 *     <li>the President's Quorum Cards: the President sees them, the others the count</li>
 *     <li>the Loyalty Cards a player looked at, and the cargo of the civilian ships he looked at: only he</li>
 *     <li>trauma tokens: the holder sees his, the others how many he holds. The pool shows its size, and the token on
 *     a location nobody sees (rule 3.2.7)</li>
 *     <li>decks: the counts, and the top card of a discard pile that lies faceup. The cards under it show to no one,
 *     not even once the game has ended or in a sandbox</li>
 *     <li>the cards played before a skill check: the count per player, until they are revealed. The pile the cards are
 *     played into: the count</li>
 *     <li>the cards in an open interrupt window: the player who played them. The others count them in his hand</li>
 *     <li>the pending input: the player who answers it, with its legal answers. The others learn who is asked and
 *     which abilities and Quorum Cards in play a choice offers him, and while it is secret only what about. Of a set of
 *     decisions each player it asks sees his own, and what several pick at once in the open shows to everyone</li>
 *     <li>what a player may do at any pause ({@code AnytimeEvent}s): only he</li>
 *     <li>the cards a player may choose ahead for a skill check, and the ones he chose: only he</li>
 *     <li>everything, once the game has ended, and to the user of a sandbox, who sees the draw piles in order too</li>
 * </ul>
 */
final class GameProjector {

    // The discard piles that lie face down, or that no card is ever discarded to.
    private static final Set<DeckId> FACEDOWN_DISCARDS = EnumSet.of(CIVILIAN_SHIPS, GALACTICA_DAMAGE, PEGASUS_DAMAGE,
            BASESTAR_DAMAGE, DESTINATION, DESTINY, LOYALTY, LOYALTY_NOT_CYLON, MOTIVE);

    private final GameView               game;
    private final Optional<PendingInput> pendingInput;
    private final Optional<ScopeOpened>  asking;
    private final Viewer                 viewer;
    private final boolean                ended;
    private final IntFunction<Optional<CardsAhead>> cardsAhead;

    GameProjector(GameView game, Optional<PendingInput> pendingInput, Optional<ScopeOpened> asking, Viewer viewer,
                  IntFunction<Optional<CardsAhead>> cardsAhead) {
        this.game = game;
        this.pendingInput = pendingInput;
        this.asking = asking;
        this.viewer = viewer;
        this.ended = game.outcome().isPresent();
        this.cardsAhead = cardsAhead;
    }

    GameProjection project() {
        return project(input(), picks(), anytime(), cardsAhead());
    }

    GameProjection projectWithoutOffers() {
        return project(null, null, List.of(), null);
    }

    private GameProjection project(InputProjection input, PicksAtOnce picks, List<AnytimeAnswers> anytime,
                                   CardsAheadAnswers cardsAhead) {
        return new GameProjection(
                viewer,
                game.objective(),
                game.options().withoutStartingCylon(),
                game.playerBans(),
                turn(),
                game.allPlayers().stream().map(this::player).toList(),
                new Titles(game.president(), game.admiral(), game.cag()),
                galactica(),
                pegasus(),
                cylonFleet(),
                rebelBasestar(),
                game.objective() == ObjectiveCard.EARTH ? locations(game.boards().demetrius(), null) : null,
                missions(),
                ionianNebula(),
                newCaprica(),
                new CylonSupply(game.cylonShips().ships().stream().map(ship -> ship(ship, null, false)).toList(),
                        game.cylonShips().availableCenturions()),
                decks(),
                presidentHand(),
                game.quorumCardsInPlay(), // face up in front of their holders
                skillCheck(),
                game.nukes(),
                game.crisisCardsInPlay(),
                game.destinations(),
                game.distanceTraveled(),
                game.removedComponents().items().stream()
                        .filter(Character.class::isInstance)
                        .map(Character.class::cast)
                        .toList(),
                game.removedComponents().items().stream()
                        .filter(Ship.class::isInstance)
                        .map(ship -> ship((Ship) ship, null, true))
                        .toList(),
                game.removedComponents().items().stream()
                        .filter(GalacticaDamage.class::isInstance)
                        .map(GalacticaDamage.class::cast)
                        .toList(),
                input,
                picks,
                anytime,
                cardsAhead,
                game.outcome().map(winner -> new Outcome(winner, game.winners())).orElse(null));
    }

    private boolean seesEverything() {
        return ended || viewer.seesEverything();
    }

    private boolean sees(int owner) {
        return seesEverything() || viewer.is(owner);
    }

    private TurnProjection turn() {
        val turn = game.turn();
        val dieRoll = turn.dieRoll();
        return new TurnProjection(
                turn.number(),
                turn.step(),
                turn.currentPlayerNumber(),
                turn.actingPlayerNumber(),
                turn.crisisCards(),
                turn.endedEarly(),
                turn.returnsToCrisisStep(),
                dieRoll == null ? null : new DieRollProjection(dieRoll.value(), dieRoll.cards(), dieRoll.modifier(),
                        dieRoll.value() == null ? null : dieRoll.result(), dieRoll.abilities(), dieRoll.fixed(),
                        dieRoll.kind(), dieRoll.source(), dieRoll.steps(), dieRoll.outcome(),
                        PlayInterruptCardEventProcessor.calculationsChangesOutcome(dieRoll)),
                turn.interruptWindow().orElse(null),
                turn.windowCards().stream().filter(card -> sees(card.playerNumber())).toList(),
                turn.windowAbilities().stream().filter(used -> sees(used.playerNumber())).toList(),
                turn.resolvedInterruptCards(),
                turn.raidersToMiss(),
                // they wait while the Crossroads phase interrupts the turn
                game.turnInterrupted() ? Map.of() : lossReductions(turn.lossReductions()),
                turn.allyEncounter().orElse(null));
    }

    private static Map<Resource, Integer> lossReductions(Set<Resource> resources) {
        val reductions = new EnumMap<Resource, Integer>(Resource.class);
        // each "Preventative Policy" makes the loss 1 smaller (AbstractOps.loseResource)
        resources.forEach(resource -> reductions.put(resource, 1));
        return reductions;
    }

    private PlayerProjection player(PlayerView player) {
        val number = player.number();
        val character = player.character();
        val owner = sees(number);
        return new PlayerProjection(
                number,
                character,
                character == null ? null : game.locate(character).orElse(null),
                skillHand(number, player.skillCards()),
                loyaltyCards(player, owner),
                hidden(player.motiveCards(), owner),
                hidden(player.mutinyCards(), owner),
                hidden(player.superCrisisCards(), owner),
                hidden(player.quorumCards(), owner),
                new HiddenCards<>(player.trauma().size(), List.of(), owner ? player.trauma() : null),
                player.miracleTokens(),
                player.isInfiltrating(),
                character == null ? null : player.isHuman(),
                character != null && player.isRevealedCylon(),
                player.eliminated(),
                player.eliminatedCharacter(),
                player.isMutineer(),
                player.turns(),
                player.handLimit(),
                owner ? player.seenLoyaltyCards() : null,
                owner ? List.copyOf(player.revealedCivilianShipIds()) : null);
    }

    // A card played into an open window left the hand, but the others mustn't see that it did.
    private SkillHand skillHand(int owner, DeckView<SkillCard> hand) {
        if (sees(owner)) {
            return skillHand(hand.cards(), true);
        }
        val inWindow = game.turn().windowCards().stream().filter(card -> card.playerNumber() == owner).count();
        return new SkillHand(hand.size() + (int) inWindow, null);
    }

    private static SkillHand skillHand(List<SkillCard> cards, boolean faceUp) {
        return new SkillHand(cards.size(), faceUp ? List.copyOf(cards) : null);
    }

    // "You Are the Mutineer": "Immediately reveal this card", and whoever passes it on gives it faceup.
    private HiddenCards<LoyaltyCard> loyaltyCards(PlayerView player, boolean owner) {
        val cards = player.loyaltyCards();
        if (owner) {
            return new HiddenCards<>(cards.size(), cards.revealedCards(), cards.cards());
        }
        val revealed = new ArrayList<>(cards.revealedCards());
        val facedown = cards.cards().stream().filter(card -> card != MUTINEER).count();
        if (cards.cards().contains(MUTINEER)) {
            revealed.add(MUTINEER);
        }
        return new HiddenCards<>((int) facedown, revealed, null);
    }

    private static <T> HiddenCards<T> hidden(DeckView<T> cards, boolean owner) {
        return new HiddenCards<>(cards.size(), cards.revealedCards(), owner ? cards.cards() : null);
    }

    private HiddenCards<QuorumCard> presidentHand() {
        val hand = game.presidentHand();
        val president = game.president() == null ? null : playerOf(game.president());
        val sees = seesEverything() || (president != null && viewer.is(president));
        return new HiddenCards<>(hand.size(), List.of(), sees ? hand.cards() : null);
    }

    private GalacticaProjection galactica() {
        val board = game.boards().galactica();
        return new GalacticaProjection(
                board.fuel(),
                board.food(),
                board.morale(),
                board.population(),
                board.jumpPreparation(),
                game.colonialOneDestroyed(),
                locations(board, board),
                ships(board.shipsInSpace()),
                board.reserves().stream().map(ship -> ship(ship, null, false)).toList(),
                board.damagedShips().stream().map(ship -> ship(ship, null, false)).toList(),
                board.boardingPartyTrack().entrySet().stream()
                        .map(e -> new CenturionProjection(e.getKey().id(), e.getValue()))
                        .toList());
    }

    private PegasusProjection pegasus() {
        val board = game.boards().pegasus();
        return new PegasusProjection(game.turn().engineRoomActivated(), board.destroyed(), locations(board, board));
    }

    private IonianNebulaProjection ionianNebula() {
        if (game.objective() != ObjectiveCard.IONIAN_NEBULA) {
            return null;
        }
        val trauma = game.trauma();
        return new IonianNebulaProjection(trauma.poolSize(),
                trauma.onLocations().entrySet().stream()
                        .map(on -> new LocationTrauma(on.getKey(), seesEverything() ? on.getValue() : null))
                        .toList(),
                game.allies().inPlay().stream()
                        .map(ally -> new AllyProjection(ally.card(), ally.location(), ally.token() != null,
                                ally.placedBy() != null && sees(ally.placedBy()) || seesEverything() ? ally.token() : null,
                                ally.placedBy()))
                        .toList(),
                game.removedComponents().items().stream()
                        .filter(AllyCard.class::isInstance)
                        .map(AllyCard.class::cast)
                        .toList(),
                crossroads());
    }

    private CrossroadsProjection crossroads() {
        val crossroads = game.crossroads();
        if (crossroads == null) {
            return null;
        }
        val seats = new ArrayList<CrossroadsSeat>();
        for (val player : game.allPlayers()) {
            val number = player.number();
            val card = crossroads.cards().get(number);
            val visible = crossroads.revealed().contains(number) || sees(number) || seesEverything();
            seats.add(new CrossroadsSeat(number, card != null, visible ? card : null,
                    crossroads.tokens().containsKey(number), visible ? crossroads.tokens().get(number) : null,
                    crossroads.revealed().contains(number), crossroads.results().get(number),
                    crossroads.shown().getOrDefault(number, List.of()),
                    crossroads.trialDiscarded().getOrDefault(number, List.of())));
        }
        return new CrossroadsProjection(crossroads.step(), crossroads.humanLeaders(), crossroads.cylonLeaders(), seats);
    }

    private MissionsProjection missions() {
        if (game.objective() != ObjectiveCard.EARTH) {
            return null;
        }
        val missions = game.missions();
        return new MissionsProjection(missions.active(), missions.activeFaceDown(), missions.outcome(), missions.reached(),
                game.decks().<MissionCard>deck(DeckId.MISSION).discardedCards());
    }

    private NewCapricaProjection newCaprica() {
        if (game.objective() != ObjectiveCard.NEW_CAPRICA) {
            return null;
        }
        val board = game.boards().newCaprica();
        val occupationForces = board.inPlay()
                ? NewCapricaBoardView.OCCUPATION_TRACK.stream()
                .map(location -> new OccupationForces(location, board.occupationForces(location)))
                .toList()
                : List.<OccupationForces>of();
        return new NewCapricaProjection(board.step(), locations(board, null), occupationForces,
                board.occupationForcesInSupply(), stack(board.lockedShips()), stack(board.preparedShips()));
    }

    // The stacks lie face down (choices.md).
    private CivilianShipStack stack(List<CivilianShip> ships) {
        return new CivilianShipStack(ships.size(),
                ships.stream()
                        .filter(ship -> knowsCargo(ship.id()))
                        .sorted(Ship.BY_ID)
                        .map(ship -> ship(ship, null, false))
                        .toList(),
                seesEverything() ? ships.stream().map(ship -> ship(ship, null, false)).toList() : null);
    }

    private RebelBasestarProjection rebelBasestar() {
        val board = game.boards().rebelBasestar();
        return board.inPlay() ? new RebelBasestarProjection(board.allegiance(), locations(board, null)) : null;
    }

    private CylonFleetProjection cylonFleet() {
        val board = game.boards().cylonFleet();
        return new CylonFleetProjection(board.pursuitTrack(), locations(board, null), ships(board.shipsInSpace()));
    }

    // The locations on the table: the Cylon Locations overlay shows the "Resurrection Ship" or "Hub Destroyed".
    private List<LocationProjection> locations(BoardView board, BattlestarBoardView damage) {
        val characters = new EnumMap<Location, List<Character>>(Location.class);
        board.characters().forEach((character, location) ->
                characters.computeIfAbsent(location, ignored -> new ArrayList<>()).add(character));
        return EnumSet.copyOf(board.locations()).stream()
                .filter(game::inPlay)
                .map(location -> new LocationProjection(location,
                        damage != null && damage.isDamaged(location),
                        characters.getOrDefault(location, List.of())))
                .toList();
    }

    private List<ShipProjection> ships(Map<Ship, Location> ships) {
        return ships.entrySet().stream().map(e -> ship(e.getKey(), e.getValue(), false)).toList();
    }

    // The cargo of a civilian ship shows to the players who looked at it, and to everyone once it is destroyed.
    private ShipProjection ship(Ship ship, Location location, boolean destroyed) {
        val pilot = ship instanceof HumanFighterView fighter ? fighter.pilot() : null;
        val damage = ship instanceof BasestarView basestar ? basestar.damage() : List.<BasestarDamage>of();
        Cargo cargo = null;
        if (ship instanceof CivilianShip civilian && (destroyed || knowsCargo(civilian.id()))) {
            cargo = new Cargo(civilian.fuelCost(), civilian.moraleCost(), civilian.populationCost());
        }
        return new ShipProjection(ship.id(), ShipType.of(ship.getClass()), location, pilot, damage, cargo);
    }

    private boolean knowsCargo(int shipId) {
        return seesEverything()
                || viewer instanceof Viewer.PlayerViewer(int number)
                && game.player(number).revealedCivilianShipIds().contains(shipId);
    }

    private List<DeckProjection> decks() {
        val result = new ArrayList<DeckProjection>();
        for (val id : DeckId.values()) {
            if (id == MISSION && game.objective() != ObjectiveCard.EARTH) {
                continue; // only Earth has a Mission deck (rule A3.6.3)
            }
            if ((id == ALLY || id == CROSSROADS) && game.objective() != ObjectiveCard.IONIAN_NEBULA) {
                continue;
            }
            if (id == NEW_CAPRICA_CRISIS && game.objective() != ObjectiveCard.NEW_CAPRICA) {
                continue; // set aside under New Caprica alone, empty once its phase made it the Crisis deck (rule A3.6.1)
            }
            DeckView<Object> deck = game.decks().deck(id);
            val faceUp = seesEverything() || !FACEDOWN_DISCARDS.contains(id);
            result.add(new DeckProjection(id, deck.size(), deck.discardSize() > 0,
                    seesEverything() ? Integer.valueOf(deck.discardSize()) : null,
                    faceUp ? deck.lastDiscarded() : null,
                    viewer.seesEverything() ? deck.cards() : null));
        }
        return result;
    }

    private SkillCheckProjection skillCheck() {
        val check = game.activeSkillCheck();
        if (check == null) {
            return null;
        }
        val playedBefore = new ArrayList<PlayedBefore>();
        for (val player : game.players()) {
            val cards = check.playedBeforeSkillCheck(player.number());
            if (!cards.isEmpty()) {
                playedBefore.add(new PlayedBefore(player.number(),
                        skillHand(cards, check.playedBeforeRevealed() || sees(player.number()))));
            }
        }
        val shownCards = new ArrayList<ShownCards>();
        for (val player : game.players()) {
            val cards = check.shownCards(player.number());
            if (!cards.isEmpty()) {
                shownCards.add(new ShownCards(player.number(), cards));
            }
        }
        val strength = strength(check);
        // what the cards played before the check do shows once they are revealed
        val beforeKnown = check.playedBeforeRevealed() || seesEverything();
        return new SkillCheckProjection(
                check.type(),
                check.type().skillCheckColors(),
                check.targetPlayerNumber(),
                DetermineSkillCheckResultEventProcessor.difficulty(game, beforeKnown),
                DetermineSkillCheckResultEventProcessor.partialPass(game, beforeKnown),
                DetermineSkillCheckResultEventProcessor.failPreventedFrom(game, beforeKnown),
                DetermineSkillCheckResultEventProcessor.moraleLostAtOrBelow(game),
                beforeKnown ? DetermineSkillCheckResultEventProcessor.miracleFrom(game) : null,
                playedBefore,
                check.playedBeforeRevealed(),
                check.investigated(),
                shownCards,
                skillHand(faceDown(check), seesEverything()),
                check.matchingPile().cards(),
                check.nonMatchingPile().cards(),
                check.resolvedAbilities(),
                check.emergencyDeclared(),
                check.politicsCountPositive(),
                check.zeroStrengthColor(),
                effects(check, beforeKnown),
                strength,
                standing(check, strength, beforeKnown),
                check.totalStrength(),
                check.result(),
                check.passResultReplaced(),
                check.failResultPrevented());
    }

    // the cards put in face up lie in the pile of cards too, but show in shownCards
    private static List<SkillCard> faceDown(SkillCheckView check) {
        val cards = new ArrayList<>(check.cards().cards());
        check.shownCards().forEach(cards::remove);
        return cards;
    }

    // The divided cards lie face up, so everyone may see what they add up to before the total does it, and so do the
    // cards put in face up before the shuffle.
    private Integer strength(SkillCheckView check) {
        if (check.totalStrength() != null) {
            return check.totalStrength();
        }
        if (check.cardsDivided()) {
            return TotalSkillCheckStrengthEventProcessor.strength(game);
        }
        return check.shownCards().isEmpty() ? null : TotalSkillCheckStrengthEventProcessor.shownStrength(game);
    }

    private List<SkillCheckEffect> effects(SkillCheckView check, boolean beforeKnown) {
        val effects = new ArrayList<SkillCheckEffect>();
        if (beforeKnown) {
            if (check.countsPositive(SkillCardColor.ENGINEERING)) {
                effects.add(SkillCheckEffect.ENGINEERING_COUNTS_POSITIVE);
            }
            if (check.countsPositive(SkillCardColor.TREACHERY)) {
                effects.add(SkillCheckEffect.TREACHERY_COUNTS_POSITIVE);
            }
            if (ShuffleAndDivideCardsEventProcessor.reckless(game)) {
                effects.add(SkillCheckEffect.RECKLESS);
            }
            if (ShuffleAndDivideCardsEventProcessor.abilitiesNotResolved(game)) {
                effects.add(SkillCheckEffect.NO_SKILL_CHECK_ABILITIES);
            }
        }
        if (game.oneStrengthCountsPositive()) {
            effects.add(SkillCheckEffect.ONE_STRENGTH_COUNTS_POSITIVE);
        }
        if (check.zeroStrengthAddsOne()) {
            effects.add(SkillCheckEffect.ZERO_STRENGTH_ADDS_ONE);
        }
        if (check.engineeringDoubled()) {
            effects.add(SkillCheckEffect.ENGINEERING_DOUBLED);
        }
        return effects;
    }

    private SkillCheckResult standing(SkillCheckView check, Integer strength, boolean beforeKnown) {
        if (check.result() != null) {
            return check.result();
        }
        return strength == null ? null : DetermineSkillCheckResultEventProcessor.result(game, strength, beforeKnown);
    }

    private InputProjection input() {
        if (ended) {
            return null;
        }
        return pendingInput.map(input -> {
            val asked = asked(input);
            if (asked.isEmpty()) {
                if (input.secret() && !seesEverything()) {
                    // the event that queued it asks every player it asks, so it names none of them
                    return new Waiting(topic());
                }
                // a sandbox's observer waits for whom its user answers
                val waiting = viewer.seesEverything() ? answeredInSandbox(input) : input;
                Class<? extends Event> action = switch (waiting) {
                    case AwaitingDecision(var decision) -> eventClass(decision.action());
                    case AwaitingDecisions(var decisions) -> eventClass(decisions.getFirst().action());
                    case AwaitingChoice ignored -> null;
                };
                val offers = waiting instanceof AwaitingChoice choice ? publicOffers(choice.options()) : List.<PublicOffer>of();
                return new WaitingFor(waiting.players(), action, offers, topic());
            }
            return switch (asked.get()) {
                case AwaitingDecision(var decision) -> {
                    val searched = LegalAnswers.search(game, decision);
                    val offer = searched.complete()
                            .flatMap(answers -> AutoPass.offer(game, decision, answers, askingEvent()));
                    yield new Decide(decision.playerNumber(), eventClass(decision.action()), decision.eventConstraints(),
                            searched.answers(), topic(), passToggles(offer),
                            offer.filter(PassOffer.AnswerPass.class::isInstance)
                                    .map(pass -> ((PassOffer.AnswerPass) pass).answer())
                                    .orElse(null));
                }
                case AwaitingChoice(int player, var options) -> choose(player, List.copyOf(options));
                case AwaitingDecisions set -> throw new IllegalStateException("A player answers one decision of " + set);
            };
        }).orElse(null);
    }

    // Null but at a set of open decisions, which are picks of Skill Cards.
    private PicksAtOnce picks() {
        if (ended || !(pendingInput.orElse(null) instanceof AwaitingDecisions set) || set.secret()) {
            return null;
        }
        val draws = game.turn().pickedDraws();
        val discards = game.turn().pickedDiscards();
        val waitedFor = set.players();
        return new PicksAtOnce(eventClass(set.decisions().getFirst().action()),
                playersFrom(game, game.turn().currentPlayerNumber()).stream()
                        .map(PlayerView::number)
                        .filter(player -> waitedFor.contains(player) || draws.containsKey(player) || discards.containsKey(player))
                        .map(player -> new PlayerPick(player, !waitedFor.contains(player), draws.get(player), discards.get(player)))
                        .toList());
    }

    // What the viewer answers now. A sandbox answers for whoever is asked, a set's players in its order.
    private Optional<PendingInput> asked(PendingInput input) {
        return switch (viewer) {
            case Viewer.Sandbox ignored -> Optional.of(answeredInSandbox(input));
            case Viewer.PlayerViewer(int player) -> input.asks(player);
            case Viewer.Observer ignored -> Optional.empty();
            case Viewer.SandboxObserver ignored -> Optional.empty();
        };
    }

    private static PendingInput answeredInSandbox(PendingInput input) {
        return input instanceof AwaitingDecisions set ? set.first() : input;
    }

    private static List<PublicOffer> publicOffers(Set<Followup> options) {
        val used = options.stream().map(GameProjector::publicUse).toList();
        return used.stream()
                .flatMap(Optional::stream)
                .distinct()
                .map(event -> new PublicOffer(event, used.stream().anyMatch(use -> !use.equals(Optional.of(event)))))
                .toList();
    }

    // The event with which an option uses a character ability or a Quorum Card held in play.
    private static Optional<Class<? extends Event>> publicUse(Followup option) {
        if (!(option instanceof Followup.Single(Event event))) {
            return Optional.empty();
        }
        Class<?> used = event instanceof PlayerDecisionEvent<?> decision ? decision.action() : event.getClass();
        return EventSources.usedWith(used)
                .filter(source -> source instanceof CharacterAbility || source instanceof QuorumCard)
                .map(source -> eventClass(used));
    }

    private Choose choose(int player, List<Followup> options) {
        val answers = new ArrayList<OptionAnswers>();
        val searched = new HashMap<PlayerDecisionEvent<?>, LegalAnswers.Searched>();
        for (int option = 0; option < options.size(); option++) {
            val decision = LegalAnswers.decisionOf(options.get(option));
            if (decision != null && decision.playerNumber() == player) {
                answers.add(new OptionAnswers(option,
                        searched.computeIfAbsent(decision, asked -> LegalAnswers.search(game, asked)).answers()));
            }
        }
        val offer = AutoPass.offer(game, player, options,
                decision -> searched.computeIfAbsent(decision, asked -> LegalAnswers.search(game, asked)).complete(),
                askingEvent());
        val passOption = offer.filter(PassOffer.OptionPass.class::isInstance)
                .map(pass -> options.indexOf(((PassOffer.OptionPass) pass).option()))
                .filter(index -> index >= 0)
                .orElse(null);
        return new Choose(player, options, answers, topic(), passToggles(offer), passOption);
    }

    // the event the input is for, as the engine's auto-pass reads it
    private Event askingEvent() {
        return asking.map(ScopeOpened::event).orElse(null);
    }

    private static List<List<String>> passToggles(Optional<PassOffer> offer) {
        return offer.map(pass -> pass.offers().stream().map(PassOffer.Offer::toggles).toList()).orElse(List.of());
    }

    // Only to the player who may act: they tell what he holds.
    private List<AnytimeAnswers> anytime() {
        if (ended) {
            return List.of();
        }
        return game.players().stream()
                .filter(player -> viewer.is(player.number()) || viewer instanceof Viewer.Sandbox)
                .map(player -> new AnytimeAnswers(player.number(), LegalAnswers.anytime(game, player.number())))
                .filter(answers -> !answers.answers().isEmpty())
                .toList();
    }

    // Only to the player himself, who waits for the players before him: a sandbox's user answers each decision as it comes.
    private CardsAheadAnswers cardsAhead() {
        if (ended || !(viewer instanceof Viewer.PlayerViewer(int seat))) {
            return null;
        }
        return cardsAhead.apply(seat)
                .map(ahead -> new CardsAheadAnswers(seat, LegalAnswers.search(game, ahead.decision()).answers(),
                        ahead.cards()))
                .orElse(null);
    }

    // The event that queued the input, as the log shows its scope: a secret one only to its actor, its fields only when
    // they are public.
    private Topic topic() {
        return asking
                .filter(scope -> !Disclosure.isSecret(scope.event()) || seesEverything() || viewer.is(scope.actor()))
                .map(scope -> new Topic(eventClass(scope.event().getClass()),
                        seesEverything() || Disclosure.isPublic(scope.event()) ? scope.event() : null))
                .orElse(null);
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends Event> eventClass(Class<?> action) {
        return (Class<? extends Event>) action;
    }

    private Integer playerOf(Character character) {
        return game.players().stream()
                .filter(player -> player.character() == character)
                .map(PlayerView::number)
                .findFirst()
                .orElse(null);
    }

}
