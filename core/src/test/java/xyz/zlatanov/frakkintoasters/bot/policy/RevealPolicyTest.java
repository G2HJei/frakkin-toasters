package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseBattlestarDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DRAW_TREACHERY_CARDS;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;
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

    // Staying hidden where the choice is to act or stay, he takes a neutral action: in the "President's Office", a draw.
    @Test
    void aHiddenCylonWhoStaysHiddenTakesANeutralAction() {
        hiddenCylon(ROSLIN);

        val proposal = proposal(choose(ROSLIN, new PlayerDecisionEvent<>(ROSLIN, ActionEvent.class), new NoOpEvent(ROSLIN)));

        assertTrue(proposal.reason().startsWith("hidden: "), proposal.reason());
        val move = (BotMove.Choose) proposal.move();
        assertEquals(0, move.option());
        assertTrue(TurnPolicy.neutral(move.then()), String.valueOf(move.then()));
    }

    // Morale from 4 to 3 costs the humans less than his sabotage hidden is worth; from 2 to 1 it is worth revealing for.
    @Test
    void aHiddenCylonRevealsOnlyForAPowerThatHurtsTheHumansBadly() {
        hiddenCylon(GAETA);
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 4);
        assertFalse(proposal(decide(GAETA, ActionEvent.class)).move() instanceof BotMove.Submit(RevealCylonEvent ignored));

        galacticaBoard.decreaseMorale(2);
        val proposal = proposal(decide(GAETA, ActionEvent.class));
        assertEquals(new BotMove.Submit(new RevealCylonEvent(GAETA, CYLON_REDUCE_MORALE)), proposal.move());
        assertTrue(proposal.reason().startsWith("the power"), proposal.reason());
    }

    // "Send to Brig" sends a second human there: fewer hands for the checks, fewer actions.
    @Test
    void aSecondHumanToTheBrigCountsMore() {
        hiddenCylon(GAETA);
        val situation = decide(GAETA, ActionEvent.class);
        val alone = RevealPolicy.power(situation, new Outcomes(situation), CYLON_SEND_TO_BRIG);
        moveTo(Location.BRIG, LEE_APOLLO_ADAMA);

        val second = decide(GAETA, ActionEvent.class);
        assertTrue(RevealPolicy.power(second, new Outcomes(second), CYLON_SEND_TO_BRIG) > 1.3 * alone);
    }

    @Test
    void aHiddenCylonRevealsOnceTheTableSuspectsHimPastHisPatience() {
        hiddenCylon(ROSLIN);
        tuning = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.01, 0.65);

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

    // Pegasus in play: the pairs hold its tokens too, and the one that destroys Galactica still hurts the humans most.
    @Test
    void damageGalacticaWeighsThePairsWithPegasusTokens() {
        for (val location : List.of(Location.WEAPONS_CONTROL, Location.HANGAR_DECK, Location.FTL_CONTROL,
                Location.COMMAND)) {
            galacticaBoard.damage(location);
        }
        val galactica = new ChooseBattlestarDamageTokensEvent(GAETA, List.of(ARMORY, ADMIRALS_QUARTERS), List.of(),
                List.of(), List.of(PegasusDamage.ENGINE_ROOM));
        val situation = choose(GAETA,
                new ChooseBattlestarDamageTokensEvent(GAETA, List.of(ARMORY), List.of(PegasusDamage.ENGINE_ROOM),
                        List.of(ADMIRALS_QUARTERS), List.of()),
                galactica,
                new ChooseBattlestarDamageTokensEvent(GAETA, List.of(ADMIRALS_QUARTERS),
                        List.of(PegasusDamage.ENGINE_ROOM), List.of(ARMORY), List.of()));

        val option = ((BotMove.Choose) proposal(situation).move()).option();

        assertEquals(galactica, ((Followup.Single) situation.choose().options().get(option)).event());
    }
}
