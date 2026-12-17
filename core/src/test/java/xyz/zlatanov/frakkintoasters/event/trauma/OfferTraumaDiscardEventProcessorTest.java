package xyz.zlatanov.frakkintoasters.event.trauma;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.Game;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_1;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

class OfferTraumaDiscardEventProcessorTest extends EventTestHarness<OfferTraumaDiscardEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void thePlayerPicksTheTokenHeDiscards() {
        player(1).gainTrauma(BENEVOLENT);

        execute(new OfferTraumaDiscardEvent(1, 1));

        assertFollowup(single(new PlayerDecisionEvent<>(1, DiscardTraumaEvent.class, DISCARD_EXACTLY_1)));
    }

    @Test
    void nothingWithoutAToken() {
        execute(new OfferTraumaDiscardEvent(1, 1));
    }

    @Test
    void aDiscardOfNoneIsInvalid() {
        assertInvalid(new OfferTraumaDiscardEvent(1, 0));
    }
}
