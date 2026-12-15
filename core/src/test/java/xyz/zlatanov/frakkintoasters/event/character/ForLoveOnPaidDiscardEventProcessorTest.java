package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHARON_ATHENA_AGATHON;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FOR_LOVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DOGFIGHT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class ForLoveOnPaidDiscardEventProcessorTest extends EventTestHarness<ForLoveOnPaidDiscardEvent> {

    private static final SkillCard TREACHERY = new SkillCard(0, DOGFIGHT); // what the fake deck hands her
    private static final SkillCard CARD      = new SkillCard(1, CONSOLIDATE_POWER);
    private static final SkillCard OTHER     = new SkillCard(2, REPAIR);

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);
    }

    // He keeps 1 of the cards he named, of his choice.
    @Test
    void heKeepsOneOfTheNamedCards() {
        player(1).gainSkillCards(CARD, OTHER, CARD);
        treacheryDeck.nextCard(TREACHERY);

        execute(new ForLoveOnPaidDiscardEvent(2, 1, List.of(CARD, OTHER, CARD)));

        assertSkillCards(2, TREACHERY);
        assertTrue(game.turn().hasUsed(2, FOR_LOVE));
        assertFollowup(one(new DiscardSkillCardsEvent(1, List.of(OTHER, CARD)),
                new DiscardSkillCardsEvent(1, List.of(CARD, CARD))));
    }

    // "Selfish" may name more cards than any discard of a number of cards: 8 of 9 are still a choice of the one kept.
    @Test
    void aCostOfManyCards() {
        val named = IntStream.rangeClosed(1, 9).mapToObj(value -> new SkillCard(value % 6, CONSOLIDATE_POWER)).toList();
        player(1).gainSkillCards(named.toArray(SkillCard[]::new));
        treacheryDeck.nextCard(TREACHERY);

        execute(new ForLoveOnPaidDiscardEvent(2, 1, named));

        assertFollowup(one(named.stream().distinct().map(kept -> {
            val rest = new ArrayList<>(named);
            rest.remove(kept);
            return new DiscardSkillCardsEvent(1, List.copyOf(rest));
        }).toArray(DiscardSkillCardsEvent[]::new)));
    }

    @Test
    void aCostOfOneCardBecomesNone() {
        player(1).gainSkillCards(CARD);

        execute(new ForLoveOnPaidDiscardEvent(2, 1, List.of(CARD)));
    }

    @Test
    void onceATurn() {
        player(1).gainSkillCards(CARD, OTHER);
        ops.player(2).useAbility(FOR_LOVE);

        assertInvalid(new ForLoveOnPaidDiscardEvent(2, 1, List.of(CARD, OTHER)));
    }

    @Test
    void onlyCardsHeHolds() {
        player(1).gainSkillCards(CARD);

        assertInvalid(new ForLoveOnPaidDiscardEvent(2, 1, List.of(CARD, OTHER)));
    }

    @Test
    void onlyAthena() {
        player(2).gainSkillCards(CARD, OTHER);

        assertInvalid(new ForLoveOnPaidDiscardEvent(1, 2, List.of(CARD, OTHER)));
    }
}
