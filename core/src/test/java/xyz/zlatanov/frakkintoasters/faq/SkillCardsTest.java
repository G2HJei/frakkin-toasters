package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.CardRemoved;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.CriticalSituationEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.KeepChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OrderChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TakeBackChangeOfPlansEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class SkillCardsTest extends FaqHarness {

    private static final Followup ACT_TWICE_2 = actTwice(2);
    private static final Followup ACT_TWICE_3 = actTwice(3);

    private static Followup actTwice(int playerNumber) {
        val action = new GrantEvent(playerNumber, GrantEvent.Grant.ACTION, GrantEvent.GrantedBy.EXECUTIVE_ORDER);
        return all(action, action);
    }

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, LAURA_ROSLIN, ADMIRALS_QUARTERS);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    @Test
    void aLeaderWhoStopsInfiltratingLosesTheActionAfterACriticalSituation() {
        infiltrate(1);
        hand(1, card(3, CRITICAL_SITUATION));

        run(new MovementStepEvent(), new ActionStepEvent());
        submit(1, new CriticalSituationEvent(1, card(3, CRITICAL_SITUATION)));
        submit(1, new ReturnToResurrectionShipEvent(1));

        assertIdle();
        assertAt(RESURRECTION_SHIP, CAVIL);
    }

    // "Red Tape only checks the printed values of the cards."
    @Test
    void redTapeLeavesTheCardsEstablishNetworkDoubled() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, RED_TAPE), card(0, ESTABLISH_NETWORK));
        hand(3, card(3, REPAIR), card(5, MAXIMUM_FIREPOWER));

        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, RED_TAPE), card(0, ESTABLISH_NETWORK)),
                List.of(card(3, REPAIR), card(5, MAXIMUM_FIREPOWER)));
        choose(1, new ResolveSkillCheckAbilityEvent(ESTABLISH_NETWORK));

        assertEquals(List.of(card(5, MAXIMUM_FIREPOWER)), removed());
    }

    // "Quick thinking looks at the printed value of the card."
    @Test
    void quickThinkingTakesACardEstablishNetworkDoubled() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        hand(2, card(0, QUICK_THINKING), card(0, ESTABLISH_NETWORK));
        hand(3, card(3, REPAIR), card(4, MAXIMUM_FIREPOWER));

        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, QUICK_THINKING), card(0, ESTABLISH_NETWORK)),
                List.of(card(3, REPAIR), card(4, MAXIMUM_FIREPOWER)));
        choose(1, new ResolveSkillCheckAbilityEvent(ESTABLISH_NETWORK));

        assertRefused(1, new QuickThinkingEvent(card(4, MAXIMUM_FIREPOWER)));
        submit(1, new QuickThinkingEvent(card(3, REPAIR)));
        assertEquals(List.of(card(3, REPAIR)), player(1).skillCards().cards());
    }

    private List<SkillCard> removed() {
        return facts(CardRemoved.class).stream().map(CardRemoved::card).toList();
    }

    private void redTapeAndTrustInstincts() {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER), card(5, MAXIMUM_FIREPOWER), card(6, BUILD_NUKE));
        hand(2, card(0, RED_TAPE), card(0, TRUST_INSTINCTS));
        checkWith(SkillCheckType.CRIPPLED_RAIDER, List.of(card(0, RED_TAPE), card(0, TRUST_INSTINCTS)), List.of());
        assertEquals(1, asked());
    }

    // "How many skill cards does a player draw for 'Install Upgrades' if the check results in a partial pass?" "Zero."
    @Test
    void installUpgradesDrawsNothingOnAPartialPass() {
        assertEquals(1, upgradesAt(card(2, EXECUTIVE_ORDER)));
        assertEquals(0, upgradesAt(card(3, EXECUTIVE_ORDER)));
        assertEquals(2, upgradesAt(card(3, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER)));
    }

    // "Elections Loom": 8, a partial pass from 5. The Destiny deck adds 2.
    private int upgradesAt(SkillCard... cards) {
        setUpGame();
        president(4);
        hand(2, card(0, INSTALL_UPGRADES));
        hand(3, cards);
        val before = player(1).skillCards().size();
        checkWith(SkillCheckType.ELECTIONS_LOOM, List.of(card(0, INSTALL_UPGRADES)), List.of(cards));
        return player(1).skillCards().size() - before;
    }

    // "These occur at the same time (they are both changing the pass result). Current player determines the order. If CoP goes
    // second, no execution and humans draw 2."
    @Test
    void changeOfPlansAfterIntolerantDrawsAndExecutesNobody() {
        changeOfPlansBesideIntolerant();
        choose(3, new KeepChangeOfPlansEvent(3));

        choose(1, new OrderChangeOfPlansEvent(false));

        assertFalse(asksFor(IntolerantEvent.class));
        assertAsksFor(DrawSkillCardsEvent.class);
        assertAt(ADMIRALS_QUARTERS, LAURA_ROSLIN);
    }

    // "If CoP goes first, execution and no human draw."
    @Test
    void changeOfPlansBeforeIntolerantExecutesAndDrawsNothing() {
        changeOfPlansBesideIntolerant();
        choose(3, new KeepChangeOfPlansEvent(3));

        choose(1, new OrderChangeOfPlansEvent(true));
        assertEquals(2, asked());
        choose(2, new IntolerantEvent(2, 4));
        submit(4, new SelectCharacterEvent(4, GAIUS_BALTAR));

        assertIdle();
        assertEquals(List.of(card(3, CHANGE_OF_PLANS)), game().decks().deck(LEADERSHIP).discardedCards().stream()
                .filter(card(3, CHANGE_OF_PLANS)::equals).toList());
        assertEquals(0, player(1).skillCards().size());
    }

    // "Before the current player chooses the order, the player who wishes to play "Change of Plans" has the opportunity to
    // return the card to his hand instead."
    @Test
    void changeOfPlansGoesBackToTheHandBesideIntolerant() {
        changeOfPlansBesideIntolerant();

        choose(3, new TakeBackChangeOfPlansEvent(3));

        assertTrue(player(3).skillCards().cards().contains(card(3, CHANGE_OF_PLANS)));
        assertEquals(2, asked());
        assertEquals(2, options().size());
        choose(2, new SendToBrigEvent(4));
        assertIdle();
        assertAt(BRIG, LAURA_ROSLIN);
    }

    private void changeOfPlansBesideIntolerant() {
        seat(2, HELENA_CAIN, ARMORY);
        setUp(ops -> ops.player(2).gainMiracleToken());
        hand(3, card(5, EXECUTIVE_ORDER), card(5, DECLARE_EMERGENCY), card(3, CHANGE_OF_PLANS));
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));

        check(SkillCheckType.ADMIRALS_QUARTERS, 4);
        playIn(3, List.of(card(5, EXECUTIVE_ORDER), card(5, DECLARE_EMERGENCY)));
        passUntil(PlayInterruptCardEvent.class);
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        assertEquals(3, asked());
    }

    private int mutinyCards(int playerNumber) {
        return player(playerNumber).mutinyCards().size();
    }

    private void infiltrate(int playerNumber) {
        seat(playerNumber, CAVIL, RESURRECTION_SHIP);
        setUp(ops -> ops.player(playerNumber).infiltrateGalactica(WEAPONS_CONTROL));
    }

    private void checkWith(SkillCheckType type, List<SkillCard> of2, List<SkillCard> of3) {
        check(type);
        playIn(2, of2);
        playIn(3, of3);
        while (asksFor(PlayCardsIntoSkillCheckEvent.class)) {
            pass();
        }
    }

    private void playIn(int playerNumber, List<SkillCard> cards) {
        while (!asksFor(PlayCardsIntoSkillCheckEvent.class) || asked() != playerNumber) {
            pass();
        }
        submit(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, cards));
    }
}
