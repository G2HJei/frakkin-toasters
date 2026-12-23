package xyz.zlatanov.frakkintoasters.operation;

import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.AbilityTriggered;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINY;

/**
 * Puts components where an engine test needs them and no op of the rules would put them. It sits in the ops' package,
 * because recording a fact is theirs alone.
 */
@NoArgsConstructor(access = PRIVATE)
public class TestOps {

    // The cards don't come out of their decks, as GiveSkillCardEvent's don't.
    public static void stackDestinyDeck(GameOps ops, List<SkillCard> topFirst) {
        ops.record(new CardsAddedOnTop(DESTINY, topFirst));
    }

    // Only a loss of population triggers one in play ("Memento"), and that needs Brendan "Hot Dog" Costanza.
    public static void triggerAbility(GameOps ops, int playerNumber, CharacterAbility ability) {
        ops.record(new AbilityTriggered(playerNumber, ability));
    }

    public static void fillTraumaPool(GameOps ops, int benevolent, int antagonistic, int disaster) {
        ops.record(new TraumaFact.PoolFilled(benevolent, antagonistic, disaster));
    }

    // Cards of a deck that the game builds later or from the whole enum, so a test knows what a draw gives.
    public static void stackDeck(GameOps ops, DeckId deck, List<?> topFirst) {
        ops.record(new CardsAddedOnTop(deck, topFirst));
    }

    // The whole deck: what it holds else leaves it, and nothing is shuffled.
    public static void setPiles(GameOps ops, DeckId deck, List<?> drawPile, List<?> discardPile) {
        ops.record(new DeckShuffled(deck, drawPile));
        if (!discardPile.isEmpty()) {
            ops.record(new CardsDiscarded(deck, discardPile));
        }
    }
}
