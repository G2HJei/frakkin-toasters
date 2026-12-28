package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyDeckComposition;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.DeckView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Collection;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.COWARD;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class CreateLoyaltyDeckEventProcessor extends EventProcessor<CreateLoyaltyDeckEvent> {

    @Override
    public Followup process() {
        val withCylonLeader = withCylonLeader();
        creteLoyaltyDecks(withCylonLeader);
        if (game.options().startingCylon() != null) {
            stackForStartingCylon(game.options().startingCylon());
        }
        dealLoyaltyCards();
        if (withCylonLeader) {
            dealMotiveCards();
        }
        return followup();
    }

    private void creteLoyaltyDecks(boolean withCylonLeader) {
        val deck = LoyaltyDeckComposition.of(game.allPlayers().size(), withCylonLeader, extraCards());
        ops.loyaltyDeck()
                .createNotACylon()
                .create(deck.notCylonCards(), deck.cylonCards(), deck.mutineer());
    }

    private void dealLoyaltyCards() {
        for (val player : game.players()) {
            if (player.hasAbility(COWARD)) {
                ops.player(player.number()).useAbility(COWARD);
            }
            if (cardsDealtTo(player) > 0) {
                ops.player(player.number()).drawLoyaltyCards(cardsDealtTo(player));
            }
        }
    }

    // He is dealt his cards with everyone else's: a card he got apart from them would tell the others who he is.
    private void stackForStartingCylon(int startingCylon) {
        val dealtBefore = game.players().stream()
                .takeWhile(player -> player.number() != startingCylon)
                .mapToInt(CreateLoyaltyDeckEventProcessor::cardsDealtTo)
                .sum();
        ops.loyaltyDeck().placeCylonCardAt(dealtBefore);
    }

    private static int cardsDealtTo(PlayerView player) {
        if (player.character().type() == CYLON_LEADER) {
            return 0;    // A Cylon Leader gets Motive Cards instead (rule A3.8.5).
        }
        return player.hasAbility(COWARD) ? 2 : 1; // Gaius Baltar's "Coward"
    }

    private void dealMotiveCards() {
        val cylonPlayerNumber = game.players()
                .stream()
                .filter(p -> p.character().type() == CYLON_LEADER)
                .map(PlayerView::number)
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
        if (game.options().balancedMotives()) {
            ops.player(cylonPlayerNumber).drawBalancedMotiveCards();
        } else {
            ops.player(cylonPlayerNumber).drawMotiveCards();
        }
    }

    // "When a human player receives the Mutineer card facedown at the start of the game, he must immediately reveal it."
    private Followup followup() {
        return Followup.all(game.players().stream()
                .filter(player -> player.loyaltyCards().cards().contains(MUTINEER))
                .map(player -> new RevealMutineerEvent(player.number(), true))
                .toArray(Event[]::new));
    }

    private boolean withCylonLeader() {
        return game.players().stream()
                .map(PlayerView::character)
                .map(Character::type)
                .anyMatch(CYLON_LEADER::equals);
    }

    private int extraCards() {
        return (int) game.players().stream()
                .map(PlayerView::character)
                .filter(LoyaltyDeckComposition.CHARACTERS_WITH_EXTRA_CARDS::contains)
                .count();
    }
}
