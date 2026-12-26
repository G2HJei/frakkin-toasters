package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class AnswersTest {

    // The pick holds every card he may play before the check, and takes two of them; two of these don't go together.
    @Test
    void aRandomAnswerPlaysOneRecklessOrRestoreOrderCardAtMostBeforeACheck() {
        val cards = List.of(new SkillCard(3, INVESTIGATIVE_COMMITTEE), new SkillCard(1, SUPPORT_THE_PEOPLE),
                new SkillCard(2, JURY_RIGGED), new SkillCard(3, RESTORE_ORDER));
        val answers = new LegalAnswers(List.of(), List.of(new ShapedAnswer(
                new PlayCardsBeforeSkillCheckEvent(1, cards.subList(0, 1)),
                new Pick.SkillCardPick("skillCards", cards, 1, 2, false, 0))));

        for (int seed = 0; seed < 50; seed++) {
            val answer = (PlayCardsBeforeSkillCheckEvent) Answers.random(answers, new Random(seed));
            assertTrue(answer.skillCards().stream().filter(card -> card.type().recklessOrRestoreOrder()).count() <= 1,
                    answer::toString);
        }
    }
}
