package xyz.zlatanov.frakkintoasters.event.character;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHARON_ATHENA_AGATHON;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

// A cost in the cards the player named, e.g. to move to another ship: "For Love" may make it smaller too (FAQ).
class PaidDiscardEventProcessorTest extends EventTestHarness<PaidDiscardEvent> {

    private static final SkillCard CARD  = new SkillCard(1, CONSOLIDATE_POWER);
    private static final SkillCard OTHER = new SkillCard(2, REPAIR);

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(1).gainSkillCards(CARD, OTHER);
    }

    // Without her the cost is the discard it always was, so those games keep their journals.
    @Test
    void plainWithoutAthena() {
        player(2).character(SAUL_TIGH);

        assertEquals(new DiscardSkillCardsEvent(1, List.of(CARD)), ForcedDiscards.cost(game, 1, List.of(CARD)));
        execute(new PaidDiscardEvent(1, List.of(CARD), false));
        assertFollowup(new DiscardSkillCardsEvent(1, List.of(CARD)));
    }

    // The option to go on names nobody, so she chooses.
    @Test
    void athenaIsAsked() {
        player(2).character(SHARON_ATHENA_AGATHON);

        assertEquals(new PaidDiscardEvent(1, List.of(CARD, OTHER), false),
                ForcedDiscards.cost(game, 1, List.of(CARD, OTHER)));
        execute(new PaidDiscardEvent(1, List.of(CARD, OTHER), false));

        assertFollowup(one(new ForLoveOnPaidDiscardEvent(2, 1, List.of(CARD, OTHER)),
                new PaidDiscardEvent(1, List.of(CARD, OTHER), true)));
    }

    @Test
    void theNamedCardsOnceSheWasAsked() {
        player(2).character(SHARON_ATHENA_AGATHON);

        execute(new PaidDiscardEvent(1, List.of(CARD), true));

        assertFollowup(new DiscardSkillCardsEvent(1, List.of(CARD)));
    }

    @Test
    void onlyCardsHeHolds() {
        player(2).character(SHARON_ATHENA_AGATHON);

        assertInvalid(new PaidDiscardEvent(1, List.of(CARD, CARD), false));
    }

    @Test
    void notAnEmptyCost() {
        player(2).character(SHARON_ATHENA_AGATHON);

        assertInvalid(new PaidDiscardEvent(1, List.of(), false));
    }
}
