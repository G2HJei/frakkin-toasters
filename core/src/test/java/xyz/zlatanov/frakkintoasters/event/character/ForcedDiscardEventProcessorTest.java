package xyz.zlatanov.frakkintoasters.event.character;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_DOWN_TO_3;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.DOWN_TO;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.RANDOM;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHARON_ATHENA_AGATHON;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HEADSTRONG;

class ForcedDiscardEventProcessorTest extends EventTestHarness<ForcedDiscardEvent> {

    // Without Sharon "Athena" Agathon a discard is what it always was, so those games keep their journals.
    @Test
    void plainWithoutAthena() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SAUL_TIGH);

        assertEquals(FollowupUtils.discard(1, 2), ForcedDiscards.discard(game, 1, CHOSEN, 2));
        assertEquals(new DiscardRandomSkillCardsEvent(1, 2), ForcedDiscards.discard(game, 1, RANDOM, 2));
        assertEquals(new DiscardAllSkillCardsEvent(1), ForcedDiscards.discard(game, 1, HAND, 0));
        execute(new ForcedDiscardEvent(1, CHOSEN, 2, false));
        assertFollowup(FollowupUtils.discard(1, 2));
    }

    @Test
    void athenaIsAsked() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);
        player(1).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER));

        assertEquals(new ForcedDiscardEvent(1, CHOSEN, 2, false), ForcedDiscards.discard(game, 1, CHOSEN, 2));
        execute(new ForcedDiscardEvent(1, CHOSEN, 2, false));

        // the option to go on names nobody, so she chooses
        assertFollowup(one(new ForLoveEvent(2, 1, CHOSEN, 2), new ForcedDiscardEvent(1, CHOSEN, 2, true)));
    }

    @Test
    void notAskedTwice() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);
        player(1).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER));

        execute(new ForcedDiscardEvent(1, CHOSEN, 2, true));

        assertFollowup(FollowupUtils.discard(1, 2));
    }

    // "Headstrong" is still why his discard is random after she was asked, but not where the card says so.
    @Test
    void headstrongIsKeptWhileAthenaIsAsked() {
        player(1).character(LEE_APOLLO_ADAMA);
        player(2).character(SHARON_ATHENA_AGATHON);

        assertEquals(new ForcedDiscardEvent(1, HEADSTRONG, 2, false), ForcedDiscards.discard(game, 1, CHOSEN, 2));
        assertEquals(new ForcedDiscardEvent(1, RANDOM, 2, false), ForcedDiscards.discardRandom(game, 1, 2));
        execute(new ForcedDiscardEvent(1, HEADSTRONG, 2, true));
        assertFollowup(new DiscardRandomSkillCardsEvent(1, 2, true));
    }

    // Her own discards aren't hers to make smaller.
    @Test
    void notForAthenaHerself() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);
        player(2).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER));

        assertEquals(new DiscardRandomSkillCardsEvent(2, 1), ForcedDiscards.discard(game, 2, RANDOM, 1));
        execute(new ForcedDiscardEvent(2, RANDOM, 1, false));
        assertFollowup(new DiscardRandomSkillCardsEvent(2, 1));
    }

    @Test
    void nothingToMakeSmaller() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);

        execute(new ForcedDiscardEvent(1, CHOSEN, 2, false));

        assertFollowup(FollowupUtils.discard(1, 2));
    }

    // "For Love" may reduce any discard (FAQ): a discard down to 3 and a cost too.
    @Test
    void theFaqsDiscardsWithAthena() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SHARON_ATHENA_AGATHON);
        player(1).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(2, CONSOLIDATE_POWER),
                new SkillCard(3, CONSOLIDATE_POWER), new SkillCard(4, CONSOLIDATE_POWER));

        assertEquals(new ForcedDiscardEvent(1, DOWN_TO, 3, false), ForcedDiscards.downTo(game, 1, 3));
        assertEquals(new ForcedDiscardEvent(1, CHOSEN, 3, false), ForcedDiscards.cost(game, 1, 3));
        execute(new ForcedDiscardEvent(1, DOWN_TO, 3, false));
        assertFollowup(one(new ForLoveEvent(2, 1, DOWN_TO, 3), new ForcedDiscardEvent(1, DOWN_TO, 3, true)));
    }

    @Test
    void aDiscardDownToWithoutAthena() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(SAUL_TIGH);

        assertEquals(new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, DISCARD_DOWN_TO_3),
                ForcedDiscards.downTo(game, 1, 3));
        execute(new ForcedDiscardEvent(1, DOWN_TO, 3, true));
        assertFollowup(new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, DISCARD_DOWN_TO_3));
    }
}
