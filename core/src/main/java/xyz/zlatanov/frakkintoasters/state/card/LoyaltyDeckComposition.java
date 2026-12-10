package xyz.zlatanov.frakkintoasters.state.card;

import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHARON_BOOMER_VALERII;

/**
 * The Loyalty deck the game starts with (rule A3.8.3, the Loyalty deck table): public, so a player may reason about
 * how many Cylons there are.
 *
 * @param notCylonCards the "You Are Not a Cylon" cards, the extra ones of Boomer and Baltar included
 * @param cylonCards    the "You Are a Cylon" cards
 * @param mutineer      whether the Mutineer card is in it
 */
public record LoyaltyDeckComposition(int notCylonCards, int cylonCards, boolean mutineer) {

    // Each adds a "You Are Not a Cylon" card to the deck (rule A3.8.3), for Baltar's second card at the start of the game
    // and Boomer's in the Sleeper Agent phase.
    public static final List<Character> CHARACTERS_WITH_EXTRA_CARDS = List.of(SHARON_BOOMER_VALERII, GAIUS_BALTAR);

    /**
     * @param extraCards the characters that add a "You Are Not a Cylon" card (Boomer and Baltar)
     */
    public static LoyaltyDeckComposition of(int playerCount, boolean withCylonLeader, int extraCards) {
        return new LoyaltyDeckComposition(notCylonDraws(playerCount, withCylonLeader) + extraCards,
                cylonDraws(playerCount, withCylonLeader), withMutineer(playerCount, withCylonLeader));
    }

    public int size() {
        return notCylonCards + cylonCards + (mutineer ? 1 : 0);
    }

    private static boolean withMutineer(int playerCount, boolean withCylonLeader) {
        return playerCount == 4 && !withCylonLeader
                || playerCount == 5 && withCylonLeader
                || playerCount == 6 && !withCylonLeader
                || playerCount == 7;
    }

    private static int notCylonDraws(int playerCount, boolean withCylonLeader) {
        if (playerCount == 3 || playerCount == 4 && withCylonLeader) {
            return 6;
        } else if (playerCount == 4 || playerCount == 5 && withCylonLeader) {
            return 8;
        } else if (playerCount == 5 || playerCount == 6 && withCylonLeader) {
            return 9;
        } else {
            return 11;
        }
    }

    private static int cylonDraws(int playerCount, boolean withCylonLeader) {
        return playerCount < 5 || playerCount == 5 && withCylonLeader ? 1 : 2;
    }
}
