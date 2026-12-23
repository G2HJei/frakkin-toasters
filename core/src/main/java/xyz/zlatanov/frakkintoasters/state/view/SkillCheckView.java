package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.skill.*;

import java.util.List;

public interface SkillCheckView {
    SkillCheckType type();

    /**
     * The player the location action that started this skill check is about: the character chosen at the "Admiral's
     * Quarters" or the "Airlock", or the one in the "Brig". {@code null} for other skill checks.
     */
    Integer targetPlayerNumber();

    /**
     * The revealed Cylon who played the Super Crisis Card of this skill check at "Caprica", e.g. for "Human Prisoner".
     * {@code null} for other skill checks.
     */
    Integer playedBy();

    DeckView<SkillCard> cards();

    DeckView<SkillCard> matchingPile();

    DeckView<SkillCard> nonMatchingPile();

    /**
     * The cards of the matching pile, then those of the non-matching pile, once the cards are shuffled and divided.
     */
    List<SkillCard> dividedCards();

    boolean playedBeforeRevealed();

    /**
     * How often the cards played before the check were revealed: twice once more were played after "Support the People"'s
     * draws.
     */
    int timesRevealed();

    /**
     * The cards played before the check, without those {@link #playedLater} holds until their reveal.
     */
    List<SkillCard> playedBeforeSkillCheck();

    List<SkillCard> playedBeforeSkillCheck(int playerNumber);

    /**
     * The cards the player played before the check after "Support the People"'s draws, face down until they are revealed.
     */
    List<SkillCard> playedLater(int playerNumber);

    List<List<PlayedCard>> playedBeforeConflicts();

    private boolean playedBefore(SkillCardType type) {
        return playedBeforeSkillCheck().stream().anyMatch(card -> card.type() == type);
    }

    /**
     * "Investigative Committee": the cards are played into this check face up, except the Destiny cards. It was played
     * before the check, and those cards stay with it until it ends.
     */
    default boolean investigated() {
        return playedBeforeRevealed() && playedBeforeSkillCheck().stream()
                .anyMatch(card -> card.type() == SkillCardType.INVESTIGATIVE_COMMITTEE);
    }

    List<SkillCard> shownCards(int playerNumber);

    /**
     * The cards every player put in face up, which also lie in {@link #cards()} until the shuffle.
     */
    List<SkillCard> shownCards();

    List<SkillCardType> resolvedAbilities();

    /**
     * "Establish Network", once resolved: the Engineering cards in the check count twice their strength.
     */
    default boolean engineeringDoubled() {
        return resolvedAbilities().contains(SkillCardType.ESTABLISH_NETWORK);
    }

    /**
     * Whether the cards of a color count positive though the check doesn't name it: Engineering after "Scientific
     * Research", Treachery after "At Any Cost", Politics for the Chief of Staff.
     */
    default boolean countsPositive(SkillCardColor color) {
        return switch (color) {
            case ENGINEERING -> playedBefore(SkillCardType.SCIENTIFIC_RESEARCH);
            case TREACHERY -> playedBefore(SkillCardType.AT_ANY_COST);
            case POLITICS -> politicsCountPositive();
            default -> false;
        };
    }

    /**
     * All Hands on Deck, once resolved: "for each skill card in this check with a strength of 0, add 1 to the check's
     * total strength".
     */
    default boolean zeroStrengthAddsOne() {
        return resolvedAbilities().contains(SkillCardType.ALL_HANDS_ON_DECK);
    }

    /**
     * The pile a card lies on once the cards are divided: the matching one when the check names its color or the color
     * counts positive, when its strength is 1 and 1s count positive, or when its strength is 0 and All Hands on Deck
     * adds 1 for it; otherwise the non-matching one.
     *
     * @param oneStrengthCountsPositive "Inspirational Leader", which only the game knows: {@link
     *                                  GameView#oneStrengthCountsPositive()}
     */
    SkillCheckPile pileOf(SkillCard card, boolean oneStrengthCountsPositive);

    int cardValue(SkillCard card);

    /**
     * The strength a card counts with in this check ("Blind Devotion", Establish Network), also of one that isn't on a
     * pile yet: {@link #cardValue} only takes the cards of the piles.
     */
    int strength(SkillCard card);

    boolean emergencyDeclared();

    /**
     * @return what the cards in play changed the difficulty by, e.g. "Assign Arbitrator" or "Accept Prophecy"
     */
    int difficultyAdjustment();

    /**
     * @return whether the Politics Cards in the check count positive, after "Assign Chief of Staff"
     */
    boolean politicsCountPositive();

    /**
     * @return whether the cards were shuffled and divided into their piles. Before that, a card put into the check goes
     * face down onto the pile of cards
     */
    boolean cardsDivided();

    /**
     * @return the color whose cards count as strength 0 in the check after "Blind Devotion", {@code null} when none
     */
    SkillCardColor zeroStrengthColor();

    /**
     * The matching pile strength minus the non-matching pile strength, {@code null} until the strength is totaled.
     */
    Integer totalStrength();

    SkillCheckResult result();

    /**
     * Change of Plans was played, so the pass result is not resolved. The skill check still counts as passed.
     */
    boolean passResultReplaced();

    /**
     * Iron Will was resolved and the total strength was within 4 of the difficulty, so the fail result is not resolved.
     * The skill check still counts as failed.
     */
    boolean failResultPrevented();
}
