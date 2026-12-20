package xyz.zlatanov.frakkintoasters.operation;

import java.util.Set;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.POPULATION;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.EMOTIONALLY_FRAGILE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.MEMENTO;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.AbilityTriggered;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDrawn;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.ResourceDecreased;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.LossReduced;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.CylonFleetBoard;
import xyz.zlatanov.frakkintoasters.state.board.GalacticaBoard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.CYLON_SUPPLY;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.GALACTICA_SPACE;

public abstract class AbstractOps {

    static final int EMOTIONALLY_FRAGILE_MORALE = 2;

    protected final Game         game;
    protected final FactRecorder recorder;

    protected AbstractOps(Game game, FactRecorder recorder) {
        this.game = game;
        this.recorder = recorder;
    }

    /**
     * The only way ops change state: ops compute a fact from the current state and record it, and nothing else writes to
     * the components.
     */
    protected void record(Fact fact) {
        recorder.record(fact);
    }

    protected void shuffle(DeckId id) {
        Deck<Object> deck = game.decks().deck(id);
        List<Object> all = new ArrayList<>(deck.cards());
        all.addAll(deck.discardedCards());
        List<Object> order = game.randomness().shuffled(all);
        if (id == CIVILIAN_SHIPS) {
            order = new ArrayList<>(dealCivilianShipIds(order.stream().map(CivilianShip.class::cast).toList()));
        }
        record(new DeckShuffled(id, order));
    }

    // A ship keeps its id on the board, so the id of a ship that comes out of the deck must say nothing about its
    // cargo: every shuffle deals the ids of the ships in the deck to their cargo anew.
    protected List<CivilianShip> dealCivilianShipIds(List<CivilianShip> ships) {
        val ids = game.randomness().shuffled(ships.stream().map(CivilianShip::id).toList());
        val dealt = new ArrayList<CivilianShip>();
        for (int i = 0; i < ships.size(); i++) {
            val cargo = ships.get(i);
            dealt.add(new CivilianShip(ids.get(i), cargo.fuelCost(), cargo.moraleCost(), cargo.populationCost()));
        }
        return dealt;
    }

    /**
     * The card is in no pile afterwards, so the caller has to record where it went.
     */
    protected <T> T draw(DeckId id) {
        return this.<T>draw(id, 1).getFirst();
    }

    /**
     * The cards are in no pile afterwards, so the caller has to record where they went. They are one fact, or one on each
     * side of the shuffle when they empty a pile that is reshuffled.
     */
    protected <T> List<T> draw(DeckId id, int count) {
        Deck<T> deck = game.decks().deck(id);
        List<T> cards = new ArrayList<>();
        while (cards.size() < count) {
            reshuffleIfEmptied(id); // the cards were discarded after a draw emptied the pile
            if (deck.isEmpty()) {
                throw new FrakCallTheAdmiralException();
            }
            List<T> drawn = deck.top(Math.min(count - cards.size(), deck.size()));
            record(new CardsDrawn(id, drawn));
            cards.addAll(drawn);
            reshuffleIfEmptied(id);
        }
        return cards;
    }

    private void reshuffleIfEmptied(DeckId id) {
        Deck<Object> deck = game.decks().deck(id);
        if (deck.autoShuffle() && deck.isEmpty() && deck.discardSize() > 0) {
            shuffle(id);
        }
    }

    /**
     * Damage cards go on top of their deck, and the caller shuffles it.
     */
    protected void discardToDeck(Object card) {
        switch (card) {
            case GalacticaDamage damage -> record(new CardsAddedOnTop(GALACTICA_DAMAGE, List.of(damage)));
            case BasestarDamage damage -> record(new CardsAddedOnTop(BASESTAR_DAMAGE, List.of(damage)));
            case PegasusDamage damage -> record(new CardsAddedOnTop(PEGASUS_DAMAGE, List.of(damage)));
            case null, default -> discardToDecks(List.of(card));
        }
    }

    /**
     * One fact for each discard pile, with its cards in their order.
     */
    protected void discardToDecks(List<?> cards) {
        val piles = new LinkedHashMap<DeckId, List<Object>>();
        cards.forEach(card -> piles.computeIfAbsent(discardPileOf(card), ignored -> new ArrayList<>()).add(card));
        piles.forEach((deck, discarded) -> record(new CardsDiscarded(deck, discarded)));
    }

    private static DeckId discardPileOf(Object card) {
        return switch (card) {
            case SkillCard skillCard -> DeckId.of(skillCard.type().color());
            case MutinyCard ignored -> MUTINY;
            case QuorumCard ignored -> DeckId.QUORUM;
            case null, default -> throw new FrakCallTheAdmiralException();
        };
    }

    /**
     * Places a Cylon ship of the type in a space area of the main game board, as every effect that places one does
     * (rule 11.4.2). Nothing is placed when there is none of the type left.
     */
    protected Optional<Integer> takeFromSupply(Class<? extends CylonShip> type, Location location) {
        val fromSupply = game.cylonShips().next(type);
        if (fromSupply.isPresent()) {
            record(new ShipMoved(fromSupply.get().id(), CYLON_SUPPLY, GALACTICA_SPACE, location));
            return Optional.of(fromSupply.get().id());
        }
        // Out of ships in the supply: one from the Cylon Fleet board, the lowest-numbered space area first.
        val fromFleetBoard = LocationsArea.CYLON_FLEET_SPACE.locations().stream()
                .flatMap(area -> cylonFleetBoard().shipsIn(area, type).stream())
                .findFirst();
        fromFleetBoard.ifPresent(ship -> record(new ShipMoved(ship.id(), ShipZone.CYLON_FLEET_SPACE, GALACTICA_SPACE, location)));
        return fromFleetBoard.map(Ship::id);
    }

    /**
     * Every loss goes through here (rule 13.2): "Preventative Policy" makes the next loss of a resource this turn 1
     * smaller, not one in the Crossroads phase, which interrupts the turn: the reduction waits for the turn to resume.
     */
    protected int loseResource(Resource resource, int amount) {
        if (amount > 0 && !game.turnInterrupted() && game.turn().lossReductions().contains(resource)) {
            record(new LossReduced(resource));
            amount--;
        }
        if (amount > 0) {
            record(new ResourceDecreased(resource, amount));
            if (resource == POPULATION) {
                triggerMemento();
            }
            if (resource == MORALE) {
                triggerEmotionallyFragile();
            }
        }
        return Math.max(amount, 0);
    }

    // Brendan "Hot Dog" Costanza's "Memento" answers a population loss right after the event that lost it, once a turn:
    // not in the Crossroads phase, which interrupts the turn.
    private void triggerMemento() {
        for (val player : game.players()) {
            if (player.hasAbility(MEMENTO)
                    && !game.turnInterrupted()
                    && !game.turn().hasUsed(player.number(), MEMENTO)
                    && !game.turn().triggeredAbilities().getOrDefault(player.number(), Set.of()).contains(MEMENTO)) {
                record(new AbilityTriggered(player.number(), MEMENTO));
            }
        }
    }

    // Anastasia "Dee" Dualla's "Emotionally Fragile": morale reduced to 2 or less executes her, right after the event.
    private void triggerEmotionallyFragile() {
        if (game.boards().galactica().morale() > EMOTIONALLY_FRAGILE_MORALE) {
            return;
        }
        for (val player : game.players()) {
            if (player.hasAbility(EMOTIONALLY_FRAGILE)
                    && !game.turn().triggeredAbilities().getOrDefault(player.number(), Set.of()).contains(EMOTIONALLY_FRAGILE)) {
                record(new AbilityTriggered(player.number(), EMOTIONALLY_FRAGILE));
            }
        }
    }

    protected GalacticaBoard galacticaBoard() {
        return game.boards().galactica();
    }

    protected CylonFleetBoard cylonFleetBoard() {
        return game.boards().cylonFleet();
    }
}
