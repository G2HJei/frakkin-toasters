package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.ignorableDiscard;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.AT_ONCE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class SimultaneousDiscardsTest extends TestHarness {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        for (int number = 1; number <= 3; number++) {
            player(number).gainSkillCards(new SkillCard(number, REPAIR));
        }
    }

    private Followup eachDiscards1() {
        return SimultaneousDiscards.of(game, playersFrom(game, 1),
                (player, kind) -> ignorableDiscard(game, player, ForcedDiscards.discard(game, player, kind, 1)));
    }

    // "Headstrong" chooses nothing: his random cards come after the others picked, as they would show cards.
    @Test
    void theRandomDiscardComesLast() {
        player(2).character(LEE_APOLLO_ADAMA);

        assertEquals(all(new OweDiscardEvent(1, 1), new OweDiscardEvent(3, 1), new PickOwedDiscardsEvent(),
                new DiscardRandomSkillCardsEvent(2, 1)), eachDiscards1());
    }

    @Test
    void aCylonMayIgnoreItBeforeAnyonePicks() {
        player(2).character(KARA_STARBUCK_THRACE);
        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);

        assertEquals(all(single(new OweDiscardEvent(1, 1)), single(new OweDiscardEvent(2, 1)),
                optional(3, new OweDiscardEvent(3, 1)), single(new PickOwedDiscardsEvent())), eachDiscards1());
    }

    // "For Love" is asked for before anyone picks, as she makes a discard smaller.
    @Test
    void athenaIsAskedBeforeAnyonePicks() {
        player(2).character(SHARON_ATHENA_AGATHON);

        assertEquals(all(single(new ForcedDiscardEvent(1, AT_ONCE, 1, false)), optional(2, new OweDiscardEvent(2, 1)),
                single(new ForcedDiscardEvent(3, AT_ONCE, 1, false)), single(new PickOwedDiscardsEvent())), eachDiscards1());
    }

    @Test
    void aSingleChoiceIsNoSecret() {
        player(2).character(LEE_APOLLO_ADAMA);
        ops.player(3).discard(new SkillCard(3, REPAIR));

        assertEquals(all(discard(1, 1), new DiscardRandomSkillCardsEvent(2, 1), discard(3, 1)), eachDiscards1());
    }
}
