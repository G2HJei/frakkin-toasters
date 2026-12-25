package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AbusePowerChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.TreatmentGiveEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEvent;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CALLANDRA_CALLY_TYROL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class AbilityPolicyTest extends PolicyHarness {

    private final AbilityPolicy policy = new AbilityPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // "Water Sabotaged" fails for 2 food: the last 2 here.
    @Test
    void aOncePerGamePassSavesTheLastFood() {
        food(2);
        game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);

        assertEquals(new BotMove.Choose(0, null), move(choose(1, new MysteriousIntuitionEvent(1, true),
                new MysteriousIntuitionEvent(1, false), new NoOpEvent(1))));
    }

    // Before the Sleeper Agent phase a human may still become a Cylon: three cards aren't worth the use.
    @Test
    void aOncePerGameAbilityIsKeptEarlyForMoreThanCards() {
        assertEquals(new BotMove.Choose(1, null),
                move(choose(1, new FastLearnerEvent(1, SkillCardColor.TACTICS), new NoOpEvent(1))));
    }

    // "Scientific Research" made Engineering count, so Repair lies on the matching pile: 15 against Maximum Firepower's 3
    // leaves the check at 12 of 13. Cally's "Quick Fix" discards the card that holds it back, not the one that helps.
    @Test
    void quickFixDiscardsTheCardAgainstTheCheck() {
        ops.player(1).removeCharacter();
        player(1).character(CALLANDRA_CALLY_TYROL);
        food(2);
        val check = game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);
        check.playedBefore(2, List.of(new SkillCard(2, SCIENTIFIC_RESEARCH))).revealPlayedBefore();
        val repair = new SkillCard(5, REPAIR);
        val firepower = new SkillCard(3, MAXIMUM_FIREPOWER);
        check.matchingPile().addOnTop(repair, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER));
        check.nonMatchingPile().addOnTop(firepower);
        check.divideCards();

        assertEquals(new BotMove.Choose(1, null), move(choose(1, new QuickFixEvent(1, repair),
                new QuickFixEvent(1, firepower), new NoOpEvent(1))));
    }

    // With food nearly out "Food Rationing" does more than "Encourage Mutiny", whichever of the cards comes first.
    @Test
    void skilledPoliticianPlaysTheCardThatHelpsMost() {
        food(2);
        assertEquals(new BotMove.Choose(1, null), move(choose(1,
                new SkilledPoliticianChoiceEvent(1, QuorumCard.ENCOURAGE_MUTINY, List.of(QuorumCard.FOOD_RATIONING)),
                new SkilledPoliticianChoiceEvent(1, QuorumCard.FOOD_RATIONING, List.of(QuorumCard.ENCOURAGE_MUTINY)))));
    }

    // "Feed the People" is worth its 2 jump spaces while food is nearly out; "Send a Message" only damages Galactica.
    @Test
    void abusePowerPlaysTheCardThatHelpsMost() {
        food(1);
        assertEquals(new BotMove.Choose(1, null), move(choose(1,
                new AbusePowerChoiceEvent(1, MutinyCard.SEND_A_MESSAGE, List.of(MutinyCard.FEED_THE_PEOPLE)),
                new AbusePowerChoiceEvent(1, MutinyCard.FEED_THE_PEOPLE, List.of(MutinyCard.SEND_A_MESSAGE)))));
    }

    // The Doc gives his weakest cards away.
    @Test
    void treatmentGivesTheWeakestCards() {
        assertEquals(new BotMove.Choose(1, null), move(choose(1,
                new TreatmentGiveEvent(1, 2, List.of(new SkillCard(5, REPAIR))),
                new TreatmentGiveEvent(1, 2, List.of(new SkillCard(1, REPAIR))))));
    }
}
