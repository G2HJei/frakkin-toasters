package xyz.zlatanov.frakkintoasters.event.jump;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PutBack;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;

class GasCloudEventProcessorTest extends EventTestHarness<GasCloudEvent> {

    private static final List<CrisisCard> TOP_3 = List.of(RAIDERS_INBOUND, RETURN_TO_DUTY, DETENTE);

    @BeforeEach
    void anAdmiral() {
        player(2).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    private static Followup putBack(int admiral) {
        return PutBack.options(TOP_3, (top, bottom) -> new PlaceCrisisCardsEvent(admiral, top, bottom));
    }

    // "The Admiral may look at the top 3 cards of the Crisis deck, then place them on the top or bottom of the deck in
    // any order": all 3 at once.
    @Test
    void theAdmiralLooksAtTheTopThreeCardsAndPutsThemBack() {
        crisisDeck.nextCard(RAIDERS_INBOUND, RETURN_TO_DUTY, DETENTE);

        execute(new GasCloudEvent(2));

        assertFollowup(putBack(2));
    }

    // Gaius Baltar's "Delusional Intuition" counts every Crisis Card he draws, these too.
    @Test
    void baltarAsAdmiralDrawsASkillCardAfterDrawingThem() {
        player(1).character(GAIUS_BALTAR);
        admiral(GAIUS_BALTAR);
        crisisDeck.nextCard(RAIDERS_INBOUND, RETURN_TO_DUTY, DETENTE);

        execute(new GasCloudEvent(1));

        assertFollowup(all(single(new DelusionalIntuitionEvent(1)), putBack(1)));
    }
}
