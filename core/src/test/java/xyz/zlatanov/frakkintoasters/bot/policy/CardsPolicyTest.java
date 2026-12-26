package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CardWorth;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class CardsPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int APOLLO = 4;

    private final CardsPolicy policy = new CardsPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    private Map<SkillCardColor, Integer> drawn(Situation situation) {
        return ((DrawSkillCardsEvent) ((BotMove.Submit) move(situation)).event()).selection();
    }

    private List<SkillCard> discarded(Situation situation) {
        return ((DiscardSkillCardsEvent) ((BotMove.Submit) move(situation)).event()).cards();
    }

    // Gaeta draws from Tactics, Engineering, Leadership and Politics: a hand full of the color the checks count most
    // turns his draw to another one.
    @Test
    void aHumanDrawsTheColorsTheChecksCountAndBalancesHisHand() {
        val colors = List.of(SkillCardColor.TACTICS, SkillCardColor.ENGINEERING, SkillCardColor.LEADERSHIP,
                SkillCardColor.POLITICS);
        val most = colors.stream().max(Comparator.comparingDouble(CardWorth::need)).orElseThrow();
        assertEquals(Map.of(most, 1), drawn(decide(GAETA, DrawSkillCardsEvent.class, DRAW_EXACTLY_1)));

        for (int card = 0; card < 6; card++) {
            hand(GAETA, new SkillCard(1, typeOf(most)));
        }
        val next = drawn(decide(GAETA, DrawSkillCardsEvent.class, DRAW_EXACTLY_1));
        assertFalse(next.containsKey(most), next.toString());
    }

    // "Support the People": each human with 4 cards or less may draw 2, a hidden Cylon too.
    @Test
    void anOfferedDrawIsTaken() {
        val offer = choose(GAETA, new PlayerDecisionEvent<>(GAETA, DrawSkillCardsEvent.class, DRAW_EXACTLY_2),
                new NoOpEvent(GAETA));
        assertEquals(new BotMove.Choose(0, null), move(offer));

        hiddenCylon(GAETA);
        assertEquals(new BotMove.Choose(0, null), move(choose(GAETA,
                new PlayerDecisionEvent<>(GAETA, DrawSkillCardsEvent.class, DRAW_EXACTLY_2), new NoOpEvent(GAETA))));
    }

    @Test
    void aRevealedCylonDrawsTreachery() {
        revealed(APOLLO, CYLON_SEND_TO_BRIG);

        assertEquals(Map.of(SkillCardColor.TREACHERY, 2),
                drawn(decide(APOLLO, DrawSkillCardsEvent.class, DRAW_EXACTLY_2_OF_ANY_COLOR)));
    }

    @Test
    void aHumanDiscardsHisTreacheryFirst() {
        hand(GAETA, new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(1, A_BETTER_MACHINE), new SkillCard(1, LAUNCH_SCOUT));

        assertEquals(List.of(new SkillCard(1, A_BETTER_MACHINE)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // The same card, when everyone picks his discard at once.
    @Test
    void aHumanPicksTheDiscardHeWouldMake() {
        hand(GAETA, new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(1, A_BETTER_MACHINE), new SkillCard(1, LAUNCH_SCOUT));

        assertEquals(new BotMove.Submit(new PickDiscardEvent(GAETA, List.of(new SkillCard(1, A_BETTER_MACHINE)), DISCARD_EXACTLY_1)),
                move(decide(GAETA, PickDiscardEvent.class, DISCARD_EXACTLY_1)));
    }

    // Of two Leadership cards a human lets the weaker one go, though its ability counts for more.
    @Test
    void aHumanDiscardsTheWeakerCard() {
        hand(GAETA, new SkillCard(1, EXECUTIVE_ORDER), new SkillCard(4, ALL_HANDS_ON_DECK));

        assertEquals(List.of(new SkillCard(1, EXECUTIVE_ORDER)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // "Establish Network" has no strength, yet a discard counts it at 3.
    @Test
    void aDiscardKeepsEstablishNetworkOverAWeakCardOfItsColor() {
        hand(GAETA, new SkillCard(0, ESTABLISH_NETWORK), new SkillCard(1, CALCULATIONS));

        assertEquals(List.of(new SkillCard(1, CALCULATIONS)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // A discard counts "Repair" at the damaged locations it may repair, Pegasus' only while she isn't destroyed.
    @Test
    void aDiscardCountsRepairByTheDamagedLocations() {
        hand(GAETA, new SkillCard(2, REPAIR), new SkillCard(1, CALCULATIONS));
        assertEquals(List.of(new SkillCard(2, REPAIR)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));

        pegasusBoard.damage(Location.MAIN_BATTERIES);
        assertEquals(List.of(new SkillCard(1, CALCULATIONS)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));

        pegasusBoard.destroy();
        assertEquals(List.of(new SkillCard(2, REPAIR)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));

        galacticaBoard.damage(Location.ARMORY);
        assertEquals(List.of(new SkillCard(1, CALCULATIONS)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // "Major Victory" counts 2 more with morale below 4.
    @Test
    void aDiscardKeepsMajorVictoryWhileMoraleIsLow() {
        hand(GAETA, new SkillCard(1, MAJOR_VICTORY), new SkillCard(2, IRON_WILL));
        assertEquals(List.of(new SkillCard(1, MAJOR_VICTORY)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));

        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 3);
        assertEquals(List.of(new SkillCard(2, IRON_WILL)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    @Test
    void aRevealedCylonKeepsHisTreachery() {
        revealed(APOLLO, CYLON_SEND_TO_BRIG);
        hand(APOLLO, new SkillCard(1, A_BETTER_MACHINE), new SkillCard(1, EXECUTIVE_ORDER));

        assertEquals(List.of(new SkillCard(1, EXECUTIVE_ORDER)),
                discarded(decide(APOLLO, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // A chosen "Bait" discard draws a Mutiny Card, and a second one sends a human to the "Brig".
    @Test
    void aHumanWhoHoldsAMutinyCardKeepsHisBait() {
        player(GAETA).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.SEND_A_MESSAGE);
        hand(GAETA, new SkillCard(0, BAIT), new SkillCard(1, LAUNCH_SCOUT));

        assertEquals(List.of(new SkillCard(1, LAUNCH_SCOUT)),
                discarded(decide(GAETA, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1)));
    }

    // "Bait and Switch" shuffles two Treachery cards into the Destiny deck, "Send a Message" attacks a centurion.
    // With nobody boarding, "Send a Message" only damages Galactica; "Bait and Switch" draws two cards for its harm.
    @Test
    void aHumanKeepsTheMutinyCardThatHarmsTheHumansLeastAndACylonTheOther() {
        player(GAETA).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.BAIT_AND_SWITCH);
        player(GAETA).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.SEND_A_MESSAGE);

        assertEquals(new BotMove.Submit(new Discard1MutinyCardEvent(GAETA, MutinyCard.SEND_A_MESSAGE)),
                move(decide(GAETA, Discard1MutinyCardEvent.class)));

        hiddenCylon(GAETA);
        assertEquals(new BotMove.Submit(new Discard1MutinyCardEvent(GAETA, MutinyCard.BAIT_AND_SWITCH)),
                move(decide(GAETA, Discard1MutinyCardEvent.class)));
    }

    private static SkillCardType typeOf(SkillCardColor color) {
        return switch (color) {
            case TACTICS -> LAUNCH_SCOUT;
            case ENGINEERING -> REPAIR;
            case LEADERSHIP -> EXECUTIVE_ORDER;
            case POLITICS -> CONSOLIDATE_POWER;
            default -> throw new IllegalArgumentException(color.name());
        };
    }

    // Roslin draws 3 Politics and 2 Leadership cards a turn, and her 3 before the first turn from them.
    // The "Press Room" lets the Mutiny Card go that the next one would send its holder to the "Brig" for.
    @Test
    void aMutinyCardThatMayGoGoes() {
        player(1).mutinyCards().addOnTop(MutinyCard.BAIT_AND_SWITCH);
        val situation = chooseOf(1, new Followup.Single(new PlayerDecisionEvent<>(1, Discard1MutinyCardEvent.class)),
                new Followup.Single(new NoOpEvent(1)));

        assertEquals(new BotMove.Choose(0, null), policy.propose(situation).getFirst().move());
    }

    @Test
    void theCardsBeforeTheFirstTurnArePoliticsFirst() {
        val pick = (PickDrawEvent) ((BotMove.Submit) move(decide(2, PickDrawEvent.class, DRAW_EXACTLY_3))).event();

        assertEquals(Map.of(SkillCardColor.POLITICS, 3), pick.selection());
    }
}
