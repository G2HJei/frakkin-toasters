package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DOGFIGHT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;

class ResolveRevealedCardsEventProcessorTest extends EventTestHarness<ResolveRevealedCardsEvent> {

    // An ability on a card that came after the reveal resolves as those of the revealed ones do.
    @Test
    void theAbilitiesOfTheCardsAddedAfterTheRevealResolve() {
        game.startSkillCheck(ADMIRALS_QUARTERS).cards().addOnTop(new SkillCard(2, LAUNCH_SCOUT));
        val dogfight = new SkillCard(5, DOGFIGHT);
        ops.skillCheck().shuffleAndDivideCards();
        ops.player(2).receiveSkillCard(dogfight);
        ops.skillCheck().addRevealedCards(2, List.of(dogfight));

        execute(new ResolveRevealedCardsEvent());

        assertFollowup(all(
                new DetermineSkillCheckAbilitiesOrderEvent(1, List.of(dogfight)),
                new ResolveConsequencesEvent(),
                new TotalSkillCheckStrengthEvent()));
    }

    @Test
    void shouldNotAllowBeforeTheReveal() {
        game.startSkillCheck(ADMIRALS_QUARTERS).cards().addOnTop(new SkillCard(2, LAUNCH_SCOUT));
        assertInvalid(new ResolveRevealedCardsEvent());
    }
}
