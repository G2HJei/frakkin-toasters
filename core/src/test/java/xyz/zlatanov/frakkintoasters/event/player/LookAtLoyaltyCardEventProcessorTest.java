package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.loyalty.ResolveFinalFiveCardEvent;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.card.SeenLoyaltyCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.FINAL_FIVE_DAMAGE_GALACTICA_TWICE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.DETECTOR_SABOTAGE;

class LookAtLoyaltyCardEventProcessorTest extends EventTestHarness<LookAtLoyaltyCardEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(GAIUS_BALTAR);
        player(3).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void shouldLookAtACardOfTheTarget() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG);

        execute(new LookAtLoyaltyCardEvent(1, 2));

        assertEquals(List.of(new SeenLoyaltyCard(2, CYLON_SEND_TO_BRIG)), player(1).seenLoyaltyCards());
        assertEquals(List.of(), player(2).seenLoyaltyCards());
    }

    // 1 random Loyalty Card, which only the player looking at it knows.
    @Test
    void shouldLookAtOneOfTheCards() {
        player(2).loyaltyCards().addOnTop(NOT_CYLON, CYLON_SEND_TO_BRIG);

        execute(new LookAtLoyaltyCardEvent(1, 2));

        assertEquals(1, player(1).seenLoyaltyCards().size());
        assertEquals(2, player(2).loyaltyCards().size());
    }

    @Test
    void shouldNotExamineAPlayerWithoutACard() {
        assertInvalid(new LookAtLoyaltyCardEvent(1, 2));
        assertFalse(LookAtLoyaltyCardEventProcessor.anyoneToExamine(game, 1));
    }

    // Another player's look at a Final Five card makes it resolve.
    @Test
    void shouldResolveAFinalFiveCardItSees() {
        player(2).loyaltyCards().addOnTop(FINAL_FIVE_DAMAGE_GALACTICA_TWICE);

        execute(new LookAtLoyaltyCardEvent(1, 2));

        assertFollowup(new ResolveFinalFiveCardEvent(2, FINAL_FIVE_DAMAGE_GALACTICA_TWICE, 1));
    }

    // He sees his own cards anyway, so he can't examine them, which would resolve nothing.
    @Test
    void shouldNotExamineHisOwnCards() {
        player(1).loyaltyCards().addOnTop(FINAL_FIVE_DAMAGE_GALACTICA_TWICE);

        assertInvalid(new LookAtLoyaltyCardEvent(1, 1));
        assertFalse(LookAtLoyaltyCardEventProcessor.canExamine(game, 1, 1));
    }

    @Test
    void shouldNotExamineARevealedCylon() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);

        assertInvalid(new LookAtLoyaltyCardEvent(1, 2));
        assertFalse(LookAtLoyaltyCardEventProcessor.canExamine(game, 1, 2));
    }

    @Test
    void shouldHaveNobodyToExamineOnceEveryOtherPlayerIsARevealedCylon() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        player(3).loyaltyCards().addOnTop(NOT_CYLON);

        assertTrue(LookAtLoyaltyCardEventProcessor.anyoneToExamine(game, 1));

        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);

        assertFalse(LookAtLoyaltyCardEventProcessor.anyoneToExamine(game, 1));
        assertInvalid(new LookAtLoyaltyCardEvent(1, 3));
    }

    // "Players may not look at other players' Loyalty Cards."
    @Test
    void shouldNotLookWhileDetectorSabotageIsInPlay() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG);
        ops.keepCrisisCardInPlay(DETECTOR_SABOTAGE);

        execute(new LookAtLoyaltyCardEvent(1, 2));

        assertEquals(List.of(), player(1).seenLoyaltyCards());
    }
}
