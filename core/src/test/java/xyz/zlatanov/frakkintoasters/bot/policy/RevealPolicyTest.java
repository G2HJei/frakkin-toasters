package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DRAW_TREACHERY_CARDS;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage.*;

class RevealPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;

    private final RevealPolicy policy = new RevealPolicy();

    private Policy.Proposal proposal(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal;
    }

    @Test
    void aHiddenCylonRevealsWhenHisPowerWinsTheGame() {
        hiddenCylon(GAETA);
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 1);

        val proposal = proposal(decide(GAETA, ActionEvent.class));

        assertEquals(new BotMove.Submit(new RevealCylonEvent(GAETA, CYLON_REDUCE_MORALE)), proposal.move());
        assertEquals("it wins now", proposal.reason());
    }

    // At the start, with the President's title and the whole game ahead, he does more harm hidden.
    @Test
    void aHiddenPresidentStaysHiddenEarlyAndTakesAnotherAction() {
        hiddenCylon(ROSLIN);

        val proposal = proposal(decide(ROSLIN, ActionEvent.class));

        val event = ((BotMove.Submit) proposal.move()).event();
        assertFalse(event instanceof RevealCylonEvent, event.toString());
        assertTrue(proposal.reason().startsWith("hidden: "), proposal.reason());
    }

    @Test
    void aHiddenCylonRevealsOnceTheTableSuspectsHimPastHisPatience() {
        hiddenCylon(ROSLIN);
        tuning = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.01, 2, 0.65);

        val proposal = proposal(decide(ROSLIN, ActionEvent.class));

        assertEquals(new BotMove.Submit(new RevealCylonEvent(ROSLIN, CYLON_REDUCE_MORALE)), proposal.move());
        assertTrue(proposal.reason().startsWith("exposed"), proposal.reason());
    }

    // With 4 locations damaged, "Damage Galactica" is worth keeping for the human who gets it.
    @Test
    void anExecutedCylonShowsHisWeakestPowerAndPassesOnTheOther() {
        player(GAETA).loyaltyCards().addOnTop(CYLON_DAMAGE_GALACTICA, CYLON_DRAW_TREACHERY_CARDS);
        for (val location : List.of(Location.WEAPONS_CONTROL, Location.HANGAR_DECK, Location.FTL_CONTROL,
                Location.COMMAND)) {
            galacticaBoard.damage(location);
        }
        val weakest = new RevealCylonOnExecutionEvent(GAETA, CYLON_DRAW_TREACHERY_CARDS);
        val situation = choose(GAETA, new RevealCylonOnExecutionEvent(GAETA, CYLON_DAMAGE_GALACTICA), weakest);

        val option = ((BotMove.Choose) proposal(situation).move()).option();

        assertEquals(weakest, ((Followup.Single) situation.choose().options().get(option)).event());
    }

    // With 4 locations damaged, two more destroy Galactica.
    @Test
    void damageGalacticaResolvesTheTokensThatHurtTheHumansMost() {
        for (val location : List.of(Location.WEAPONS_CONTROL, Location.HANGAR_DECK, Location.FTL_CONTROL,
                Location.COMMAND)) {
            galacticaBoard.damage(location);
        }
        val locations = new ChooseGalacticaDamageTokensEvent(GAETA, List.of(ARMORY, ADMIRALS_QUARTERS), List.of(FUEL));
        val situation = choose(GAETA,
                new ChooseGalacticaDamageTokensEvent(GAETA, List.of(FUEL, ARMORY), List.of(ADMIRALS_QUARTERS)),
                locations,
                new ChooseGalacticaDamageTokensEvent(GAETA, List.of(FUEL, ADMIRALS_QUARTERS), List.of(ARMORY)));

        val option = ((BotMove.Choose) proposal(situation).move()).option();

        assertEquals(locations, ((Followup.Single) situation.choose().options().get(option)).event());
    }
}
