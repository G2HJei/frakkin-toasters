package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class SkillCheckPolicyTest extends PolicyHarness {

    private static final List<SkillCardColor> WATER_SABOTAGED_COLORS = SkillCheckType.WATER_SABOTAGED.skillCheckColors();

    private final SkillCheckPolicy policy = new SkillCheckPolicy();

    // "Water Sabotaged" (13: Politics, Leadership, Tactics) fails for 2 food. The seat is the current player, who
    // plays last: the others' cards and the Destiny cards are in.
    private void waterSabotaged(int food, int cardsIn) {
        food(food);
        val check = game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);
        for (int i = 0; i < cardsIn; i++) {
            check.cards().addOnTop(new SkillCard(3, CONSOLIDATE_POWER));
        }
    }

    private Event answer(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return ((BotMove.Submit) proposal.move()).event();
    }

    private List<SkillCard> cardsIn(Situation situation) {
        return ((PlayCardsIntoSkillCheckEvent) answer(situation)).skillCards();
    }

    @Test
    void aHumanPutsHisMatchingCardsIntoACheckWhoseFailEmptiesAResource() {
        waterSabotaged(2, 6);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(4, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT),
                new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.size() >= 2, cards.toString());
        assertTrue(cards.stream().allMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    @Test
    void aHumanKeepsHisCardsOutOfACheckHeCantPass() {
        waterSabotaged(8, 2);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, EXECUTIVE_ORDER), new SkillCard(5, REPAIR));

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    @Test
    void aHiddenCylonPutsStrengthAgainstACheckWhoseFailEmptiesAResource() {
        hiddenCylon(1);
        waterSabotaged(2, 6);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().anyMatch(card -> !WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
        assertTrue(cards.stream().noneMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    // "Investigative Committee": everyone sees the cards as they go in, so a card against the check gives him away.
    @Test
    void aHiddenCylonDoesntSabotageInSightOfEveryoneForLittle() {
        hiddenCylon(1);
        waterSabotaged(8, 6);
        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE))).revealPlayedBefore();
        hand(1, new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));
        assertTrue(decide(1, PlayCardsIntoSkillCheckEvent.class).projection().skillCheck().investigated());

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // "Jury Rigged" takes 4 off the difficulty, which carries a check close to passing.
    @Test
    void aHumanPlaysJuryRiggedBeforeACheckItCarries() {
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, JURY_RIGGED), new SkillCard(1, SUPPORT_THE_PEOPLE));

        val played = (PlayCardsBeforeSkillCheckEvent) answer(decide(1, PlayCardsBeforeSkillCheckEvent.class));

        assertEquals(List.of(new SkillCard(1, JURY_RIGGED)), played.skillCards());
    }

    @Test
    void aHiddenCylonNeverHelpsBeforeACheck() {
        hiddenCylon(1);
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, JURY_RIGGED));

        val played = (PlayCardsBeforeSkillCheckEvent) answer(decide(1, PlayCardsBeforeSkillCheckEvent.class));

        assertEquals(List.of(), played.skillCards());
    }
}
