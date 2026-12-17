package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.ally.ShuffleNotACylonInEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtAllLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.OfferTraumaDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.*;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

/**
 * Both results of each of the 7 Crossroads Cards, as {@code CrossroadsCardFollowups} builds them. Kara "Starbuck" Thrace
 * is player 1, who reveals the card, Laura Roslin player 2 and the President, William Adama player 3 and the Admiral,
 * Gaius Baltar player 4.
 */
class CrossroadsCardsTest extends TestHarness {

    private static final int YOU = 1;

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(Character.KARA_STARBUCK_THRACE);
        player(2).character(Character.LAURA_ROSLIN);
        player(3).character(Character.WILLIAM_ADAMA);
        player(4).character(Character.GAIUS_BALTAR);
        president(Character.LAURA_ROSLIN);
        admiral(Character.WILLIAM_ADAMA);
        moveTo(HANGAR_DECK, Character.KARA_STARBUCK_THRACE);
        moveTo(PRESIDENTS_OFFICE, Character.LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, Character.WILLIAM_ADAMA);
        moveTo(RESEARCH_LAB, Character.GAIUS_BALTAR);
    }

    @ParameterizedTest
    @EnumSource(CrossroadsCard.class)
    void everyResultBuilds(CrossroadsCard card) {
        assertNotNull(results().benevolent(card));
        assertNotNull(results().antagonistic(card));
        assertEquals(results().benevolent(card), results().result(card, BENEVOLENT));
        assertEquals(results().antagonistic(card), results().result(card, ANTAGONISTIC));
    }

    @Test
    void disturbingVision() {
        player(1).gainTrauma(BENEVOLENT);
        revealCylon(4);

        assertEquals(allOf(DiscardTraumaEventProcessor.offer(game, YOU, 2), single(new DiscardRandomSkillCardsEvent(YOU, 2))),
                results().benevolent(DISTURBING_VISION));
        assertEquals(allOf(all(new DrawTraumaEvent(4, 2)), single(new ExecuteEvent(3))),
                results().antagonistic(DISTURBING_VISION));
    }

    // Without a Cylon player or an Admiral, nothing.
    @Test
    void disturbingVisionWithoutCylonsOrAdmiral() {
        admiral(null);

        assertEquals(NONE, results().antagonistic(DISTURBING_VISION));
    }

    @Test
    void miraculousReturn() {
        int first = basestarAt(GALACTICA_SPACE_3).id();
        int second = basestarAt(GALACTICA_SPACE_5_6).id();

        assertEquals(all(gain(MORALE, 1), new ReturnDestroyedViperEvent(), new ActivateRaidersEvent(), new ActivateRaidersEvent()),
                results().benevolent(MIRACULOUS_RETURN));
        assertEquals(allOf(all(lose(MORALE, 1), new DrawAndDestroyCivilianShipsEvent(1)),
                        one(new DamageChosenBasestarEvent(YOU, first), new DamageChosenBasestarEvent(YOU, second))),
                results().antagonistic(MIRACULOUS_RETURN));
    }

    @Test
    void perjury() {
        player(1).gainTrauma(ANTAGONISTIC);

        assertEquals(allOf(single(new DiscardRandomSkillCardsEvent(YOU, 2)),
                        one(DiscardTraumaEventProcessor.offer(game, YOU, 2), single(new NoOpEvent(YOU)))),
                results().benevolent(PERJURY));
        // "Any time a player draws cards, they must be from within his Skill set unless expressly noted otherwise."
        // (rule A2.1.1.4)
        assertEquals(allOf(single(new DrawTraumaEvent(YOU, 2)),
                        one(new PlayerDecisionEvent<>(YOU, DrawSkillCardsEvent.class, DRAW_EXACTLY_2), new NoOpEvent(YOU))),
                results().antagonistic(PERJURY));
    }

    // He picks the area of each raider to go, one at a time.
    @Test
    void scanned() {
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_4);

        assertEquals(one(new ScanRaidersEvent(YOU, GALACTICA_SPACE_1, 4), new ScanRaidersEvent(YOU, GALACTICA_SPACE_4, 4)),
                ScanRaidersEventProcessor.offer(game, YOU, 4));
        assertEquals(allOf(ScanRaidersEventProcessor.offer(game, YOU, 4), single(lose(MORALE, 1))), results().benevolent(SCANNED));
        assertEquals(all(new ActivateRaidersEvent(), new IncreaseJumpPreparationEvent()), results().antagonistic(SCANNED));
    }

    @Test
    void strangeMusic() {
        player(3).loyaltyCards().addOnTop(NOT_CYLON);
        revealCylon(4);

        // another player with hidden Loyalty Cards: player 4's are face up
        assertEquals(allOf(one(new LookAtAllLoyaltyCardsEvent(YOU, 3)), single(new OfferTraumaDiscardEvent(YOU, 1))),
                results().benevolent(STRANGE_MUSIC));
        // a human of his choice, himself too
        assertEquals(allOf(single(new ShuffleNotACylonInEvent()),
                        one(target(STRANGE_MUSIC, ANTAGONISTIC, 1), target(STRANGE_MUSIC, ANTAGONISTIC, 2), target(STRANGE_MUSIC, ANTAGONISTIC, 3)),
                        all(new DrawTraumaEvent(4, 1))),
                results().antagonistic(STRANGE_MUSIC));
    }

    // No Cylon Leader draws a Loyalty Card, also on the humans' side (rule 6.2.1.3).
    @Test
    void strangeMusicDealsNoLoyaltyCardToACylonLeader() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(Character.KARA_STARBUCK_THRACE);
        player(2).character(Character.LAURA_ROSLIN);
        player(3).character(Character.CAVIL).infiltrateGalactica();

        assertFalse(CrossroadsTargetEventProcessor.isTarget(game, YOU, STRANGE_MUSIC, ANTAGONISTIC, 3));
        assertTrue(CrossroadsTargetEventProcessor.isTarget(game, YOU, STRANGE_MUSIC, ANTAGONISTIC, 2));
    }

    @Test
    void testimony() {
        assertEquals(one(target(TESTIMONY, BENEVOLENT, 2), target(TESTIMONY, BENEVOLENT, 3), target(TESTIMONY, BENEVOLENT, 4)),
                results().benevolent(TESTIMONY));
        assertEquals(one(target(TESTIMONY, ANTAGONISTIC, 2), target(TESTIMONY, ANTAGONISTIC, 3), target(TESTIMONY, ANTAGONISTIC, 4)),
                results().antagonistic(TESTIMONY));
    }

    @Test
    void theOperaHouse() {
        assertEquals(allOf(single(new DrawTraumaEvent(YOU, 3)),
                        one(target(THE_OPERA_HOUSE, BENEVOLENT, 2), target(THE_OPERA_HOUSE, BENEVOLENT, 3), target(THE_OPERA_HOUSE, BENEVOLENT, 4))),
                results().benevolent(THE_OPERA_HOUSE));
        assertEquals(NONE, results().antagonistic(THE_OPERA_HOUSE));
    }

    private static CrossroadsTargetEvent target(CrossroadsCard card, TraumaToken result, int target) {
        return new CrossroadsTargetEvent(YOU, card, result, target);
    }

    private void revealCylon(int playerNumber) {
        player(playerNumber).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
    }

    private CrossroadsCardFollowups results() {
        return new CrossroadsCardFollowups(game, YOU);
    }
}
