package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY_NOT_CYLON;

//todo maybe create SetupUpOps and move the code there
public class LoyaltyDeckOps extends AbstractOps {

    private static final int               PLAIN_NOT_CYLON_CARDS = 18;
    private static final List<LoyaltyCard> PERSONAL_GOALS        = Arrays.stream(values())
            .filter(card -> card.personalGoalResource() != null).toList();
    private static final List<LoyaltyCard> FINAL_FIVE            = Arrays.stream(values())
            .filter(LoyaltyCard::isFinalFive).toList();

    LoyaltyDeckOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    /**
     * 18 plain cards, and with their options the 8 Personal Goals and the 5 Final Five (Appendix, the Loyalty Cards'
     * component list).
     */
    public LoyaltyDeckOps createNotACylon() {
        val cards = new ArrayList<>(Collections.nCopies(PLAIN_NOT_CYLON_CARDS, NOT_CYLON));
        if (game.options().personalGoals()) {
            cards.addAll(PERSONAL_GOALS);
        }
        if (game.options().finalFive()) {
            cards.addAll(FINAL_FIVE);
        }
        record(new CardsAddedOnTop(LOYALTY_NOT_CYLON, cards));
        shuffle(LOYALTY_NOT_CYLON);
        return this;
    }

    public LoyaltyDeckOps create(int notCylonDraws, int cylonDraws, boolean withMutineer) {
        List<LoyaltyCard> notACylonLoyalties = draw(LOYALTY_NOT_CYLON, notCylonDraws);
        record(new CardsAddedOnTop(LOYALTY, notACylonLoyalties));
        record(new CardsAddedOnTop(LOYALTY, drawCylonLoyalties(cylonDraws)));
        if (withMutineer) {
            record(new CardsAddedOnTop(LOYALTY, List.of(MUTINEER)));
        }
        shuffle(LOYALTY);
        return this;
    }

    /**
     * A "You Are a Cylon" card of the shuffled deck trades places with the card at the position, from the top. Any of them:
     * the top one would leave the others deeper in the deck than a shuffle does.
     */
    public LoyaltyDeckOps placeCylonCardAt(int position) {
        val order = new ArrayList<>(game.decks().<LoyaltyCard>deck(LOYALTY).cards());
        val cylonCards = IntStream.range(0, order.size()).filter(at -> order.get(at).isCylon()).boxed().toList();
        Collections.swap(order, position, game.randomness().shuffled(cylonCards).getFirst());
        record(new DeckShuffled(LOYALTY, order));
        return this;
    }

    /**
     * Adds a "You Are Not a Cylon" card to the Loyalty deck and shuffles it, e.g. before dealing a card to the player of
     * an executed human (rule 7.1).
     */
    public LoyaltyDeckOps addNotACylon() {
        if (game.decks().deck(LOYALTY_NOT_CYLON).isEmpty()) {
            return this; // every "You Are Not a Cylon" card is in the game already
        }
        LoyaltyCard card = draw(LOYALTY_NOT_CYLON);
        record(new CardsAddedOnTop(LOYALTY, List.of(card)));
        shuffle(LOYALTY);
        return this;
    }

    /**
     * The cylon loyalty cards are not a deck of the game: a random selection of them is dealt, and the chosen cards are
     * what gets recorded.
     */
    private List<LoyaltyCard> drawCylonLoyalties(int count) {
        val cylonLoyalties = Arrays.stream(values())
                .filter(LoyaltyCard::isCylon)
                .toList();
        return game.randomness().shuffled(cylonLoyalties).subList(0, count);
    }
}
