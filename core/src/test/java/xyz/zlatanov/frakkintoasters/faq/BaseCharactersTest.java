package xyz.zlatanov.frakkintoasters.faq;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.character.BlindDevotionEvent;
import xyz.zlatanov.frakkintoasters.event.character.CommandAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class BaseCharactersTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(3);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, TOM_ZAREK, ADMINISTRATION);
    }

    // "If the other player uses the XO to move, does the player formerly in command still get a second unmanned viper
    // activation?" "Yes, unless he reveals as a Cylon or is executed before that activation."
    @Test
    void theSecondActivationOfCommandComesAfterAlertViperPilotsExecutiveOrder() {
        seat(2, LEE_APOLLO_ADAMA, ARMORY);
        hand(2, card(1, EXECUTIVE_ORDER));

        run(new CommandEvent(1, false));
        submit(1, new ActivateViperEvent(1, ViperActivation.launch(VIPER, GALACTICA_SPACE_2)));
        choose(2, new AlertViperPilotEvent(2, ids(HumanFighter.class).getFirst()));
        submit(2, new ExecutiveOrderEvent(2, card(1, EXECUTIVE_ORDER), 1));
        choose(1, all(new GrantEvent(1, GrantEvent.Grant.MOVE, GrantEvent.GrantedBy.EXECUTIVE_ORDER),
                new GrantEvent(1, GrantEvent.Grant.ACTION, GrantEvent.GrantedBy.EXECUTIVE_ORDER)));
        submit(1, new MoveEvent(1, FTL_CONTROL, null));
        assertAt(FTL_CONTROL, SAUL_TIGH);

        submit(1, new ActivateUnmannedViperEvent(1, ViperActivation.launch(VIPER, GALACTICA_SPACE_2)));
        assertEquals(2, ids(HumanFighter.class).size());
        assertIdle();
    }

    // "As soon as Lee reveals his "You are a Cylon" card, all of his character abilities are ignored."
    @Test
    void headstrongIsGoneAtTheDiscardOfTheReveal() {
        seat(2, LEE_APOLLO_ADAMA, ARMORY);
        deal(2, CYLON_REDUCE_MORALE);
        hand(2, card(1, REPAIR), card(2, REPAIR), card(3, CALCULATIONS), card(4, CALCULATIONS));

        run(new RevealCylonEvent(2, CYLON_REDUCE_MORALE));

        submit(2, new DiscardSkillCardsEvent(2, List.of(card(1, REPAIR)), null));
        assertEquals(3, player(2).skillCards().size());
    }

    // "Can Adama or Chief Tyrol use their OPG on a super crisis card?" "No."
    @Test
    void adamaAndTyrolDoNothingAboutASuperCrisis() {
        seat(1, WILLIAM_ADAMA, ADMIRALS_QUARTERS);
        seat(2, CHIEF_GALEN_TYROL, HANGAR_DECK);
        setUp(ops -> {
            ops.player(1).gainMiracleToken();
            ops.player(2).gainMiracleToken();
        });

        assertTrue(isOffered(new ResolveCrisisCardEvent(CrisisCard.SECURITY_BREACH), BlindDevotionEvent.class));
        assertTrue(isOffered(new ResolveCrisisCardEvent(CrisisCard.SECURITY_BREACH), CommandAuthorityEvent.class));
        assertFalse(isOffered(new ResolveSuperCrisisCardEvent(3, SuperCrisisCard.CYLON_INTRUDERS), BlindDevotionEvent.class));
        assertFalse(isOffered(new ResolveSuperCrisisCardEvent(3, SuperCrisisCard.CYLON_INTRUDERS), CommandAuthorityEvent.class));
    }

    private boolean isOffered(Event crisis, Class<? extends Event> ability) {
        destiny(card(5, STRATEGIC_PLANNING), card(5, STRATEGIC_PLANNING));
        hand(3, card(5, STRATEGIC_PLANNING));
        run(crisis);
        var offered = false;
        while (!idle()) {
            offered |= asksFor(ability);
            if (asksFor(PlayCardsIntoSkillCheckEvent.class) && asked() == 3) {
                submit(3, new PlayCardsIntoSkillCheckEvent(3, player(3).skillCards().cards()));
            } else {
                pass();
            }
        }
        return offered;
    }

    // A revealed Boomer gets 1 card: "if the Exodus expansion is used, the Exodus rulebook specifies that she draws only
    // one ... The Daybreak expansion has included this ruling in its rulebook." (rule 6.1.2.2)
    @Test
    void aRevealedBoomerGetsOneCardInTheSleeperAgentPhase() {
        seat(2, SHARON_BOOMER_VALERII, ARMORY);
        reveal(2, CYLON_REDUCE_MORALE);
        stack(LOYALTY, NOT_CYLON, NOT_CYLON, NOT_CYLON, NOT_CYLON);

        run(new SleeperAgentPhaseEvent());

        assertEquals(1, facts(PlayerFact.CardsGained.class).stream().filter(gained -> gained.playerNumber() == 2 && gained.pile() == PlayerPile.LOYALTY)
                .mapToInt(gained -> gained.cards().size()).sum());
    }

    // "Helo can only apply his Moral Compass to change the main choice ... Helo must make a decision on his Moral Compass
    // before the choice within the choice is made."
    @Test
    void moralCompassChangesOnlyTheMainChoice() {
        seat(2, KARL_HELO_AGATHON, ARMORY);
        setUp(ops -> {
            ops.player(2).gainMiracleToken();
            ops.playCrisisCard(REQUESTED_RESIGNATION);
        });
        president(3);
        admiral(1);

        run(new ResolveCrisisCardEvent(REQUESTED_RESIGNATION));
        choose(1, new ChooseCrisisSectionEvent(1, REQUESTED_RESIGNATION, BOTTOM));

        assertEquals(2, asked());
        assertAsksFor(MoralCompassEvent.class);
        choose(2, new ResolveCrisisSectionEvent(REQUESTED_RESIGNATION, BOTTOM));
        assertAsksFor(ChooseCrisisTargetEvent.class);
        submit(3, new ChooseCrisisTargetEvent(3, REQUESTED_RESIGNATION, null));
        assertIdle();
        assertAt(BRIG, TOM_ZAREK);
    }

    // "If Helo is using his reroll ability and no Strategic Planning was played for the first roll, any human may play
    // one before the second roll."
    @Test
    void aStrategicPlanningMayBePlayedOnTheRerollOfEcoOfficer() {
        seat(1, KARL_HELO_AGATHON, COMMAND);
        hand(2, card(1, STRATEGIC_PLANNING));
        rolls(1, 4);

        run(rollDie(1, RollFor.OTHER, new NoOpEvent(1)));
        submit(2, PlayInterruptCardEvent.pass(2));
        submit(1, new UseRollAbilityEvent(1, ECO_OFFICER, null, null));

        assertAsksFor(PlayInterruptCardEvent.class);
        assertEquals(1, rollsLeft());
        submit(2, PlayInterruptCardEvent.play(2, card(1, STRATEGIC_PLANNING)));
        assertIdle();
        assertEquals(6, game().turn().dieRoll().result());
    }

    // Not a second one: "Limit of 1 "Strategic Planning" card used per die roll."
    @Test
    void theRerollKeepsTheStrategicPlanningOfTheFirstRoll() {
        seat(1, KARL_HELO_AGATHON, COMMAND);
        hand(2, card(1, STRATEGIC_PLANNING), card(2, STRATEGIC_PLANNING));
        rolls(1, 4);

        run(rollDie(1, RollFor.OTHER, new NoOpEvent(1)));
        submit(2, PlayInterruptCardEvent.play(2, card(1, STRATEGIC_PLANNING)));
        submit(1, new UseRollAbilityEvent(1, ECO_OFFICER, null, null));

        assertIdle();
        assertEquals(6, game().turn().dieRoll().result());
    }
}
