package xyz.zlatanov.frakkintoasters.event.ship;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterBasestarOrCenturionDestroyed;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.*;

class DamageBasestarEventProcessorTest extends EventTestHarness<DamageBasestarEvent> {

    Basestar basestar;

    @BeforeEach
    void setUp() {
        basestar = basestarAt(GALACTICA_SPACE_1);
    }

    @Test
    void shouldDrawADamageToken() {
        basestarDamageDeck.nextCard(DISABLED_WEAPONS);

        execute(new DamageBasestarEvent(basestar.id()));

        assertEquals(List.of(DISABLED_WEAPONS), basestar.damage());
        assertEquals(3, basestarDamageDeck.cards().size());
    }

    // "Major Victory": "Play after you destroy a basestar or a centurion on the Boarding Party track."
    @Test
    void shouldDestroyTheBasestarAt3Damage() {
        basestarDamageDeck.nextCard(STRUCTURAL_DAMAGE, DISABLED_HANGAR_BAY, DISABLED_WEAPONS);
        basestar.damage(basestarDamageDeck.draw()).damage(basestarDamageDeck.draw());

        execute(new DamageBasestarEvent(basestar.id()));

        assertDestroyed();
    }

    @Test
    void shouldCountACriticalHitAsTwo() {
        basestarDamageDeck.nextCard(CRITICAL_HIT, DISABLED_WEAPONS);
        basestar.damage(basestarDamageDeck.draw());

        execute(new DamageBasestarEvent(basestar.id()));

        assertDestroyed();
    }

    @Test
    void shouldDoNothingOnceTheBasestarIsDestroyed() {
        execute(new DamageBasestarEvent(basestar().id()));

        assertEquals(4, basestarDamageDeck.cards().size());
    }

    // The Ionian Nebula's alternate tokens (rule A2.5.10). The attacking player, the one acting, picks how many of the area's 4 raiders go: at most 3.
    @Test
    void collateralDamageOffersUpToThreeRaidersOfTheArea() {
        ionianGame();
        for (int i = 0; i < 4; i++) {
            raiderAt(GALACTICA_SPACE_1);
        }
        raiderAt(GALACTICA_SPACE_2);
        basestarDamageDeck.nextCard(COLLATERAL_DAMAGE);

        execute(new DamageBasestarEvent(basestar.id()));

        assertEquals(List.of(COLLATERAL_DAMAGE), basestar.damage());
        assertFollowup(one(new CollateralDamageEvent(1, GALACTICA_SPACE_1, 0), new CollateralDamageEvent(1, GALACTICA_SPACE_1, 1),
                new CollateralDamageEvent(1, GALACTICA_SPACE_1, 2), new CollateralDamageEvent(1, GALACTICA_SPACE_1, 3)));
    }

    @Test
    void collateralDamageWithoutRaidersThereDoesNothing() {
        ionianGame();
        raiderAt(GALACTICA_SPACE_2);
        basestarDamageDeck.nextCard(COLLATERAL_DAMAGE);

        execute(new DamageBasestarEvent(basestar.id()));

        assertFollowup(NONE);
    }

    // Revealed Cylons only, from the current player on.
    @Test
    void damageToPersonnelMakesEachCylonPlayerDrawTwoTrauma() {
        ionianGame();
        revealCylon(4);
        revealCylon(2);
        player(3).character(Character.LAURA_ROSLIN);
        basestarDamageDeck.nextCard(DAMAGE_TO_PERSONNEL);

        execute(new DamageBasestarEvent(basestar.id()));

        assertEquals(List.of(DAMAGE_TO_PERSONNEL), basestar.damage());
        assertFollowup(all(new DrawTraumaEvent(2, 2), new DrawTraumaEvent(4, 2)));
    }

    @Test
    void damageToPersonnelWithoutCylonsDoesNothing() {
        ionianGame();
        basestarDamageDeck.nextCard(DAMAGE_TO_PERSONNEL);

        execute(new DamageBasestarEvent(basestar.id()));

        assertFollowup(NONE);
    }

    // It counts as one damage, and resolves before the third damage destroys the basestar.
    @Test
    void aThirdDamageResolvesTheTokenBeforeTheBasestarIsDestroyed() {
        ionianGame();
        revealCylon(2);
        basestarDamageDeck.nextCard(STRUCTURAL_DAMAGE, DISABLED_WEAPONS, DAMAGE_TO_PERSONNEL);
        basestar.damage(basestarDamageDeck.draw()).damage(basestarDamageDeck.draw());

        execute(new DamageBasestarEvent(basestar.id()));

        assertEquals(List.of(STRUCTURAL_DAMAGE, DISABLED_WEAPONS, DAMAGE_TO_PERSONNEL), basestar.damage());
        assertFollowup(all(single(new DrawTraumaEvent(2, 2)), single(new DestroyBasestarEvent(basestar.id()))));
    }

    private void revealCylon(int playerNumber) {
        player(playerNumber).character(playerNumber == 2 ? Character.SAUL_TIGH : Character.GAIUS_BALTAR);
        player(playerNumber).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
    }

    private void ionianGame() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        basestar = basestarAt(GALACTICA_SPACE_1);
    }

    private void assertDestroyed() {
        assertFollowup(new OpenInterruptWindowEvent(new AfterBasestarOrCenturionDestroyed()));
        assertTrue(basestar.damage().isEmpty());
        assertEquals(4, basestarDamageDeck.cards().size()); // the tokens go back into the pile
        assertTrue(galacticaBoard.shipsIn(GALACTICA_SPACE_1).isEmpty());
    }
}
