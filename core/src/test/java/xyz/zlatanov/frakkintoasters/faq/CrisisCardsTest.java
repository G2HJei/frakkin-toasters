package xyz.zlatanov.frakkintoasters.faq;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class CrisisCardsTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR));
    }

    // "The Cylon may choose to apply any negative effect he desires, for whatever reason. Each Cylon may make this choice
    // independently." (Corey)
    @Test
    void eachCylonChoosesWhetherToTakeANegativeEffect() {
        reveal(2, CYLON_REDUCE_MORALE);
        reveal(3, CYLON_SEND_TO_BRIG);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        discardsRepair(1);
        assertEquals(2, asked());
        discardsRepair(2);
        assertEquals(3, asked());
        pass();
        discardsRepair(4);
        passAll();

        assertEquals(List.of(SkillCardColor.TREACHERY), colorsHeld(2));
        assertEquals(List.of(SkillCardColor.TREACHERY, SkillCardColor.ENGINEERING), colorsHeld(3));
    }

    // "Each player discards and draws in turn starting with the current player and proceeding clockwise." (Tim)
    @Test
    void eachPlayerDiscardsAndDrawsInTurn() {
        reveal(1, CYLON_REDUCE_MORALE);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        for (int player = 1; player <= 4; player++) {
            assertEquals(player, asked());
            for (int other = 1; other <= 4; other++) {
                assertEquals(other < player ? List.of(SkillCardColor.TREACHERY) : List.of(SkillCardColor.ENGINEERING), colorsHeld(other));
            }
            discardsRepair(player);
        }
        passAll();
    }

    private void everyoneHolds(SkillCard card) {
        for (int player = 1; player <= 4; player++) {
            hand(player, card);
        }
    }

    private void discardsRepair(int player) {
        assertEquals(player, asked());
        submit(player, new DiscardSkillCardsEvent(player, List.of(card(1, REPAIR))));
    }

    private List<SkillCardColor> colorsHeld(int player) {
        return player(player).skillCards().cards().stream()
                .map(card -> card.type().color())
                .toList();
    }
}
