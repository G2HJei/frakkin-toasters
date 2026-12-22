package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.*;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedToBottom;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsRemovedFromGame;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.CylonOverlayFlipped;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.DestinationReached;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CharacterMoved;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.board.GalacticaBoard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.*;

import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FOOD;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.POPULATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.GALACTICA_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.*;

public class GalacticaOps extends BattlestarOps {

    GalacticaOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public void damage() {
        resolveDamage(draw(GALACTICA_DAMAGE));
    }

    /**
     * The drawn tokens are in no pile until resolved or returned.
     */
    public List<GalacticaDamage> drawDamage(int count) {
        return draw(GALACTICA_DAMAGE, count);
    }

    public void returnDamage(GalacticaDamage galacticaDamage) {
        record(new CardsAddedOnTop(GALACTICA_DAMAGE, List.of(galacticaDamage)));
        shuffle(GALACTICA_DAMAGE);
    }

    public void resolveDamage(GalacticaDamage galacticaDamage) {
        if (GalacticaDamage.FUEL == galacticaDamage || GalacticaDamage.FOOD == galacticaDamage) {
            loseResource(Resource.valueOf(galacticaDamage.name()), 1);
            // "This token is then removed from the game." (rule 11.7.2.1)
            record(new CardsRemovedFromGame(GALACTICA_DAMAGE, List.of(galacticaDamage)));
        } else {
            damageLocation(Location.valueOf(galacticaDamage.name()));
        }
    }

    // Samuel T. Anders' upper result.
    public void pushBackBoardingParty() {
        record(new BoardingPartyPushedBack());
    }

    public void setUp() {
        val vipers = galacticaBoard().reserves().stream()
                .filter(s -> s.getClass() == Viper.class)
                .limit(2)
                .toList();
        record(new ShipMoved(vipers.get(0).id(), RESERVES, GALACTICA_SPACE, GALACTICA_SPACE_2));
        record(new ShipMoved(vipers.get(1).id(), RESERVES, GALACTICA_SPACE, GALACTICA_SPACE_4));
        placeCivilianShip(GALACTICA_SPACE_1);
        placeCivilianShip(GALACTICA_SPACE_1);
        takeFromSupply(Basestar.class, GALACTICA_SPACE_7_8);
        for (int i = 0; i < 3; i++) {
            takeFromSupply(Raider.class, GALACTICA_SPACE_7_8);
        }
    }

    /**
     * The levels a game option starts the resources with. It is no gain and no loss, so nothing answers it.
     */
    public void setStartingResources(ResourceModifiers modifiers) {
        if (!modifiers.equals(ResourceModifiers.NONE)) {
            record(new StartingResourcesSet(modifiers.startingLevel(FUEL), modifiers.startingLevel(FOOD),
                    modifiers.startingLevel(MORALE), modifiers.startingLevel(POPULATION)));
        }
    }

    public void decreasePopulation(int populationLost) {
        loseResource(POPULATION, populationLost);
    }

    public int decreaseMorale(int moraleLost) {
        return loseResource(MORALE, moraleLost);
    }

    public void decreaseResource(Resource resource, int amount) {
        loseResource(resource, amount);
    }

    public void increaseResource(Resource resource, int amount) {
        record(new ResourceIncreased(resource, amount));
    }

    public void increaseJumpPreparation() {
        record(new JumpPreparationIncreased());
    }

    public void decreaseJumpPreparation() {
        record(new JumpPreparationDecreased());
    }

    public void resetJumpPreparation() {
        record(new JumpPreparationReset());
    }

    /**
     * Puts the top cards of the Destination deck at its bottom, without a look at them.
     */
    public void buryDestinationCards(int count) {
        val deck = game.decks().deck(DESTINATION);
        val buried = draw(DESTINATION, Math.min(count, deck.size()));
        record(new CardsAddedToBottom(DESTINATION, buried));
    }

    /**
     * The drawn cards are in no pile until placed or returned.
     */
    public List<DestinationCard> drawDestinationCards(int count) {
        return draw(DESTINATION, count);
    }

    public void returnDestinationCardToBottom(DestinationCard card) {
        record(new CardsAddedToBottom(DESTINATION, List.of(card)));
    }

    public void discardDestinationCard(DestinationCard card) {
        record(new CardsDiscarded(DESTINATION, List.of(card)));
    }

    public void reachDestination(DestinationCard card) {
        record(new DestinationReached(card));
    }

    /**
     * The Cylon Locations overlay turns to its "Hub Destroyed" side, and whoever stood on the "Resurrection Ship" stands
     * on "Hub Destroyed" (rule 9.5.1).
     */
    public void flipCylonOverlay() {
        val onTheShip = game.boards().galactica().charactersIn(RESURRECTION_SHIP);
        record(new CylonOverlayFlipped());
        onTheShip.forEach(character -> record(new CharacterMoved(character, HUB_DESTROYED)));
    }

    public void advanceBoardingParty() {
        if (!galacticaBoard().boardingPartyTrack().isEmpty()) {
            record(new BoardingPartyAdvanced());
        }
    }

    public void destroyCenturion(int centurionId) {
        record(new ShipMoved(centurionId, BOARDING_PARTY, CENTURION_SUPPLY, null));
    }

    public int launchHumanFighter(ShipType shipType, Location location, Integer unmannedViperId) {
        val shipClass = switch (shipType) {
            case VIPER, VIPER_MARK_VII, ASSAULT_RAPTOR -> shipType.shipClass();
            default -> throw new FrakCallTheAdmiralException();
        };
        val inReserves = galacticaBoard().reserves().stream()
                .filter(s -> s.getClass() == shipClass)
                .findFirst();
        if (inReserves.isPresent()) {
            val id = inReserves.get().id();
            record(new ShipMoved(id, RESERVES, GALACTICA_SPACE, location));
            return id;
        }
        // no such ship in reserves: the unmanned viper in space is relaunched from where it is
        val unmanned = galacticaBoard().shipInSpace(unmannedViperId, HumanFighter.class);
        record(new ShipMoved(unmanned.id(), GALACTICA_SPACE, GALACTICA_SPACE, location));
        return unmanned.id();
    }

    /**
     * Builds an assault raptor: one from the supply goes to the "Reserves" (rule 11.3.2.1).
     */
    public void buildAssaultRaptor() {
        val assaultRaptor = galacticaBoard().supply().stream()
                .filter(AssaultRaptor.class::isInstance)
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
        record(new ShipMoved(assaultRaptor.id(), HUMAN_SUPPLY, RESERVES, null));
    }

    public void placeCivilianShip(Location location) {
        CivilianShip civ = game.decks().civilianShips().top(1).getFirst();
        record(new ShipMoved(civ.id(), CIVILIAN_DECK, GALACTICA_SPACE, location));
    }

    public Optional<Integer> placeRaider(Location location) {
        return takeFromSupply(Raider.class, location);
    }

    /**
     * Destroys the civilian ship on top of the civilian ship deck, as when one is drawn to be destroyed (rule 13.6).
     */
    public void destroyDrawnCivilianShip() {
        ship(game.decks().civilianShips().top(1).getFirst().id()).destroyFromDeck();
    }

    public Optional<Integer> placeBasestar(Location location) {
        return takeFromSupply(Basestar.class, location);
    }

    public Optional<Integer> placeHeavyRaider(Location location) {
        return takeFromSupply(HeavyRaider.class, location);
    }

    /**
     * Takes Cylon ships of the type out of the game, from the supply: the ones on the Cylon Fleet board stay there (the
     * errata of rule A2.3.12). Fewer go when the supply holds fewer.
     */
    public void removeFromGame(Class<? extends CylonShip> type, int count) {
        for (int i = 0; i < count; i++) {
            game.cylonShips().next(type).ifPresent(ship -> record(new ShipMoved(ship.id(), CYLON_SUPPLY, REMOVED, null)));
        }
    }

    public void removeCenturionsFromGame(int count) {
        for (int i = 0; i < count; i++) {
            game.cylonShips().nextCenturion()
                    .ifPresent(centurion -> record(new ShipMoved(centurion.id(), CENTURION_SUPPLY, REMOVED, null)));
        }
    }

    public void placeCenturion() {
        game.cylonShips().nextCenturion()
                .ifPresent(centurion -> record(new ShipMoved(centurion.id(), CENTURION_SUPPLY, BOARDING_PARTY, null)));
    }

    @Override
    protected GalacticaBoard board() {
        return galacticaBoard();
    }

}
