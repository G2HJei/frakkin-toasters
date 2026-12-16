package xyz.zlatanov.frakkintoasters.event.crisis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.treachery;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;

class ResolveCrisisSectionThenEventProcessorTest extends EventTestHarness<ResolveCrisisSectionThenEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(ANASTASIA_DEE_DUALLA);
        president(LAURA_ROSLIN);
        admiral(ANASTASIA_DEE_DUALLA);
    }

    // "Declare Martial Law": -1 morale, then the Admiral becomes the President.
    @Test
    void theAdmiralBecomesPresident() {
        execute(new ResolveCrisisSectionThenEvent(DECLARE_MARTIAL_LAW, TOP));

        assertFollowup(new MakePresidentEvent(ANASTASIA_DEE_DUALLA));
    }

    // The morale loss executed "Emotionally Fragile" Dee, the Admiral, before the title came (F-7c5468).
    @Test
    void nothingForAnAdmiralWhoWasExecuted() {
        ops.player(2).removeCharacter();

        execute(new ResolveCrisisSectionThenEvent(DECLARE_MARTIAL_LAW, TOP));
    }

    // "Pressure the Supply Ships": +1 food and -1 morale, then the Admiral discards 2 cards and draws 2 Treachery.
    @Test
    void theAdmiralDiscardsAndDrawsTreachery() {
        execute(new ResolveCrisisSectionThenEvent(PRESSURE_THE_SUPPLY_SHIPS, TOP));

        assertFollowup(all(discard(2, 2), treachery(2, 2)));
    }

    // "Build Cylon Detector": -1 morale, then the Admiral discards 2 cards.
    @Test
    void theAdmiralDiscards() {
        execute(new ResolveCrisisSectionThenEvent(BUILD_CYLON_DETECTOR, BOTTOM));

        assertFollowup(discard(2, 2));
    }

    // "Dangerous Plots": -1 morale, then the current player discards 3 cards.
    @Test
    void theCurrentPlayerDiscards() {
        execute(new ResolveCrisisSectionThenEvent(DANGEROUS_PLOTS, BOTTOM));

        assertFollowup(discard(1, 3));
    }

    // "Forced Water Mining": +1 food and -1 morale, then each player discards a random card.
    @Test
    void eachPlayerDiscardsARandomCard() {
        execute(new ResolveCrisisSectionThenEvent(FORCED_WATER_MINING, BOTTOM));

        assertFollowup(all(new DiscardRandomSkillCardsEvent(1, 1), new DiscardRandomSkillCardsEvent(2, 1)));
    }

    // "One Last Cocktail": on a 6 or lower -1 morale, then the President is sent to "Sickbay".
    @Test
    void thePresidentGoesToSickbay() {
        execute(new ResolveCrisisSectionThenEvent(ONE_LAST_COCKTAIL, BOTTOM));

        assertFollowup(new SendToSickbayEvent(1));
    }

    @Test
    void onlyForASectionInTwoParts() {
        assertInvalid(new ResolveCrisisSectionThenEvent(RIOTS_JUMP, TOP));
    }

    @Test
    void onlyTheTopOfTheCard() {
        assertInvalid(new ResolveCrisisSectionThenEvent(DECLARE_MARTIAL_LAW, BOTTOM));
    }
}
