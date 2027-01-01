package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.*;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.OwnTurnStarted;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.TurnLimit;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.CardActivationAdded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.PrepareForJumpSkipped;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;

public class GameOps extends AbstractOps {

    private static final List<DeckId> STARTING_DECKS = List.of(CIVILIAN_SHIPS, GALACTICA_DAMAGE, PEGASUS_DAMAGE, BASESTAR_DAMAGE,
            DESTINATION, POLITICS, LEADERSHIP, TACTICS, PILOTING, ENGINEERING, TREACHERY, QUORUM, CRISIS, SUPER_CRISIS, MUTINY, MOTIVE);

    public GameOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public PlayerOps player(Character character) {
        for (val p : game.players()) {
            if (p.character() == character) {
                return player(p.number());
            }
        }
        throw new FrakCallTheAdmiralException();
    }

    public PlayerOps player(int playerNumber) {
        return new PlayerOps(game, recorder, playerNumber);
    }

    public ShipOps ship(int shipId) {
        return new ShipOps(game, recorder, shipId);
    }

    public GalacticaOps galactica() {
        return new GalacticaOps(game, recorder);
    }

    public PegasusOps pegasus() {
        return new PegasusOps(game, recorder);
    }

    public CylonFleetOps cylonFleet() {
        return new CylonFleetOps(game, recorder);
    }

    public SkillCheckOps skillCheck() {
        return new SkillCheckOps(game, recorder);
    }

    public LoyaltyDeckOps loyaltyDeck() {
        return new LoyaltyDeckOps(game, recorder);
    }

    public TitleOps titles() {
        return new TitleOps(game, recorder);
    }

    public MissionOps missions() {
        return new MissionOps(game, recorder);
    }

    public TraumaOps trauma() {
        return new TraumaOps(game, recorder);
    }

    public AllyOps allies() {
        return new AllyOps(game, recorder);
    }

    public CrossroadsOps crossroads() {
        return new CrossroadsOps(game, recorder);
    }

    public NewCapricaOps newCaprica() {
        return new NewCapricaOps(game, recorder);
    }

    public InterruptOps interrupts() {
        return new InterruptOps(game, recorder);
    }

    public SandboxOps sandbox() {
        return new SandboxOps(game, recorder);
    }

    public void actingPlayer(int playerNumber) {
        record(new ActingPlayerChanged(playerNumber == game.turn().currentPlayerNumber() ? null : playerNumber));
    }

    public void allowRemoteAction(int playerNumber, Location location) {
        record(new RemoteActionAllowed(playerNumber, location));
    }

    public void endRemoteAction() {
        if (game.players().stream().anyMatch(p -> game.turn().remoteActionLocation(p.number()).isPresent())) {
            record(new RemoteActionEnded());
        }
    }

    public void resetActingPlayer() {
        record(new ActingPlayerChanged(null));
    }

    /**
     * Destiny and loyalty decks are created later.
     */
    public void startGame() {
        record(new GameStarted(game.allPlayers().size(), game.objective(), game.options()));
        STARTING_DECKS.forEach(this::shuffle);
    }

    public void pickBan(int playerNumber, Character character) {
        record(new BanPicked(playerNumber, character));
    }

    public void banCharacter(int playerNumber, Character character) {
        record(new CharacterBanned(playerNumber, character));
    }

    public void dropBan(int playerNumber, Character character) {
        record(new BanDropped(playerNumber, character));
    }

    /**
     * The Earth objective's set up (rule A3.6.3): the Mission deck, shuffled. Demetrius is in play with the objective, and
     * the Rebel Basestar waits for "Cylon Civil War".
     */
    public void setUpEarth() {
        record(new DeckShuffled(MISSION, game.randomness().shuffled(List.of(MissionCard.values()))));
    }

    /**
     * The Ionian Nebula objective's set up (rule A3.6.2): the trauma pool, an unseen token from it on "Sickbay" and on
     * the "Brig", the Ally and Crossroads decks, and the alternate basestar damage tokens in place of the core four
     * (rule A3.1).
     */
    public void setUpIonianNebula() {
        val trauma = trauma();
        trauma.fillPool();
        trauma.placeOn(Location.SICKBAY);
        trauma.placeOn(Location.BRIG);
        allies().shuffleDeck();
        crossroads().shuffleDeck();
        record(new DeckShuffled(BASESTAR_DAMAGE, game.randomness().shuffled(List.of(BasestarDamage.values()))));
    }

    /**
     * The New Caprica objective's set up (rule A3.6.1): the 30 New Caprica Crisis Cards shuffled and set aside, until the
     * phase's setup makes them the Crisis deck. The 4 occupation forces need no fact: the objective implies them.
     */
    public void setUpNewCaprica() {
        record(new DeckShuffled(NEW_CAPRICA_CRISIS, game.randomness().shuffled(List.copyOf(CrisisCard.NEW_CAPRICA))));
    }

    // "Hybrid Tank": the order is the first on top.
    /**
     * A look at the top cards empties the draw pile as a draw does, and an emptied one takes its discard pile in (the
     * BoardGameGeek FAQ): the cards then go back on top as they lay.
     *
     * @return the cards, fewer when both piles hold fewer
     */
    public <T> List<T> lookAtTop(DeckId id, int count) {
        Deck<T> deck = game.decks().deck(id);
        if (deck.size() > count || deck.discardSize() == 0) {
            return deck.top(Math.min(count, deck.size()));
        }
        List<T> cards = draw(id, Math.min(count, deck.size() + deck.discardSize()));
        record(new DeckFact.CardsAddedOnTop(id, cards));
        return cards;
    }

    public void reorderTopCrisisCards(List<CrisisCard> order) {
        if (!order.isEmpty()) {
            record(new DeckFact.CardsDrawn(DeckId.CRISIS, List.copyOf(game.decks().deck(DeckId.CRISIS).cards().subList(0, order.size()))));
            record(new DeckFact.CardsAddedOnTop(DeckId.CRISIS, order));
        }
    }

    public void placeRebelBasestar(Allegiance allegiance) {
        record(new BoardFact.RebelBasestarPlaced(allegiance));
    }

    public void shuffleDeck(DeckId id) {
        shuffle(id);
    }

    public void changeStep(GameStep step) {
        record(new StepChanged(step));
    }

    public void startTurn() {
        record(new TurnStarted(game.turn().number() + 1));
        record(new OwnTurnStarted(game.turn().currentPlayerNumber()));
    }

    /**
     * Ends the turn before its steps do, e.g. when the current player was executed (rule 7.1).
     */
    public void endTurnEarly() {
        record(new TurnEndedEarly());
    }

    public void changeCurrentPlayer(int playerNumber) {
        record(new CurrentPlayerChanged(playerNumber));
    }

    /**
     * The card comes into the turn: the Crisis step's, the one Laura Roslin keeps ("Religious Visions"), Kara Thrace's
     * new one ("Secret Destiny") or the one chosen at "Caprica". An activated "Engine Room" gives it its "prepare for
     * jump" icon: "treat the next Crisis Card drawn this turn as if it had a 'prepare for jump' icon".
     */
    public void playCrisisCard(CrisisCard card) {
        record(new CrisisCardPlayed(card));
        if (game.turn().engineRoomActivated()) {
            record(new JumpIconGiven(card));
        }
    }

    /**
     * Takes a Crisis Card that was just revealed out of the turn and discards it, e.g. for "Secret Destiny". Its icons no
     * longer count.
     */
    public void discardRevealedCrisisCard(CrisisCard card) {
        record(new CrisisCardsCleared(List.of(card)));
        discardToCrisisDeck(List.of(card));
    }

    public void discardCrisisCards() {
        discardCrisisCards(game.turn().crisisCards());
    }

    public void discardCrisisCards(List<CrisisCard> cards) {
        if (cards.isEmpty()) {
            return;
        }
        record(new CrisisCardsCleared(cards));
        // "Keep this card in play": the cards kept stay out of the discard pile.
        val discarded = cards.stream()
                .filter(card -> card.skillCheck() == null || !game.crisisCardsInPlay().contains(card.skillCheck()))
                .toList();
        discardToCrisisDeck(discarded);
    }

    // Once the New Caprica deck has replaced the Crisis deck, a card of the old one that leaves the turn leaves the game,
    // as its deck did (rule 14.2 step 6).
    private void discardToCrisisDeck(List<CrisisCard> cards) {
        val replaced = game.boards().newCaprica().inPlay();
        val discarded = cards.stream().filter(card -> !replaced || CrisisCard.NEW_CAPRICA.contains(card)).toList();
        val removed = cards.stream().filter(card -> replaced && !CrisisCard.NEW_CAPRICA.contains(card)).toList();
        if (!discarded.isEmpty()) {
            record(new CardsDiscarded(CRISIS, discarded));
        }
        if (!removed.isEmpty()) {
            record(new DeckFact.CardsRemovedFromGame(CRISIS, removed));
        }
    }

    public void keepCrisisCardInPlay(SkillCheckType type) {
        record(new CrisisCardKeptInPlay(type));
    }

    /**
     * "After the Activate Cylon Ships step, return to the Resolve Crisis step."
     */
    public void returnToCrisisStep(boolean returns) {
        record(new ReturnToCrisisStepChanged(returns));
    }

    public void discardPlayedMutinyCard(MutinyCard card) {
        record(new CardsDiscarded(MUTINY, List.of(card)));
    }

    public void removeMutinyCardFromGame(MutinyCard card) {
        record(new DeckFact.CardsRemovedFromGame(MUTINY, List.of(card)));
    }

    public void discardSuperCrisisCard(SuperCrisisCard card) {
        record(new CardsDiscarded(SUPER_CRISIS, List.of(card)));
    }

    public void discardNuke() {
        record(new NukeDiscarded());
    }

    public void gainNuke() {
        record(new NukeGained());
    }

    /**
     * "Negotiation": no Cylon ship launches or activates for the rest of the turn.
     */
    public void holdCylonShips() {
        record(new CylonShipsHeld());
    }

    public void skipCrisisDraw() {
        record(new CrisisDrawSkipped());
    }

    public void skipPrepareForJump() {
        record(new PrepareForJumpSkipped());
    }

    /**
     * The turn of a revealed Cylon activates the icon of the Crisis Card it just drew, which no Cylon's turn does
     * otherwise.
     */
    public void addCardActivation() {
        record(new CardActivationAdded());
    }

    public void useTurnLimit(int playerNumber, TurnLimit limit) {
        record(new TurnLimitUsed(playerNumber, limit));
    }

    /**
     * Notes where the current player is at the start of his turn, for an ability that compares it later, e.g. "Stim
     * Junkie".
     */
    public void noteStartLocation(Location location) {
        record(new StartLocationNoted(location));
    }

    public void sendToBrigAtEndOfTurn(int playerNumber) {
        record(new SentToBrigAtEndOfTurn(playerNumber));
    }

    public void oweDiscard(int playerNumber, int count) {
        record(new DiscardOwed(playerNumber, count));
    }

    public void pickDiscard(int playerNumber, List<SkillCard> cards) {
        record(new DiscardPicked(playerNumber, cards));
    }

    /**
     * The discards owed and picked are asked for or made now, so they are forgotten.
     */
    public void settleDiscards() {
        record(new DiscardsSettled());
    }

    public void oweDraw(int playerNumber, OwedDraw draw) {
        record(new DrawOwed(playerNumber, draw));
    }

    public void pickDraw(int playerNumber, List<SkillCardColor> colors) {
        record(new DrawPicked(playerNumber, colors));
    }

    /**
     * The player gets the cards he picked now, or picks again.
     */
    public void resolveDraw(int playerNumber) {
        record(new DrawResolved(playerNumber));
    }

    public void settleDraws() {
        record(new DrawsSettled());
    }

    public void payActionCost(int playerNumber) {
        record(new ActionCostPaid(playerNumber));
    }

    public void actionCostSettled() {
        record(new ActionCostPaid(null));
    }

    public void moraleLostToExecution() {
        record(new MoraleLostToExecution());
    }

    /**
     * "Preventative Policy": the next loss of the resource this turn is 1 smaller.
     */
    public void reduceNextLoss(Resource resource) {
        record(new LossReductionAdded(resource));
    }

    public int chooseFirstPlayer() {
        // The current player token is a random player (rule A3.7.1). Whoever starts as a Cylon goes first, so he chooses
        // his character before the others can leave him only a Cylon Leader.
        int first = game.options().startAsCylon() ? 1 : game.randomness().nextInt(1, game.allPlayers().size() + 1);
        changeCurrentPlayer(first);
        return first;
    }

    public void endGame(Team winner, List<Integer> winners) {
        record(new GameEnded(winner, winners));
    }

    public void startDieRoll(RollFor rollFor, Integer roller) {
        record(new DieRollStarted(rollFor, roller));
    }

    public void changeDieRoller(int playerNumber) {
        record(new DieRollerChanged(playerNumber));
    }

    /**
     * Only {@code RollDieEventProcessor} calls it, so no roll skips the interrupt windows around it.
     */
    public int rollDie() {
        int value = game.die().roll();
        record(new DieRolled(value));
        return value;
    }

    public void playOnDieRoll(SkillCardType card, int modifier) {
        record(new DieRollCardPlayed(card, modifier));
    }

    public void useAbilityOnDieRoll(CharacterAbility ability) {
        record(new DieRollAbilityUsed(ability));
    }

    /**
     * An ability sets the face instead of the die ("Hotshot"), and a fixed one is the result as it is ("Longshot").
     */
    public void replaceDieRoll(int value, boolean fixed) {
        record(new DieRollReplaced(value, fixed));
    }
}
