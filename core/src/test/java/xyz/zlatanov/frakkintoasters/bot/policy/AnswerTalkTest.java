package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.CanPass;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question.About;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal.Asked;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Suspect;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * What the bots answer to the questions of Kara Thrace, a person: who is asked by name always answers.
 */
class AnswerTalkTest {

    private static final String KARA = "Kara \"Starbuck\" Thrace: ";

    private static SkillCard card(int value, SkillCardType type) {
        return new SkillCard(value, type);
    }

    // "Admiral Grilled" (9: Politics, Leadership) with 11 in the bots' hands, where Kara Thrace puts in nothing. She is the
    // last to have her turn.
    private static TalkTable admiralGrilled() {
        val table = new TalkTable(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE, KARA_STARBUCK_THRACE)
                .human(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, KARA_STARBUCK_THRACE)
                .hand(SAUL_TIGH, card(1, EXECUTIVE_ORDER))
                .hand(TORY_FOSTER, card(4, INVESTIGATIVE_COMMITTEE), card(2, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER))
                .hand(TOM_ZAREK, card(3, CONSOLIDATE_POWER))
                .hand(SHERMAN_DOC_COTTLE, card(3, SCIENTIFIC_RESEARCH))
                .destiny(card(3, DECLARE_EMERGENCY), card(1, REPAIR));
        return table.plays(KARA_STARBUCK_THRACE, new PlayCardsIntoSkillCheckEvent(table.seat(KARA_STARBUCK_THRACE), List.of()));
    }

    private static List<String> answers(TalkTable table, Line question) {
        table.says(KARA_STARBUCK_THRACE, question).check(SkillCheckType.ADMIRAL_GRILLED);
        return table.chat.subList(1, table.chat.size());
    }

    private static List<String> answers(Line question) {
        return answers(admiralGrilled().human(SHERMAN_DOC_COTTLE), question);
    }

    @Test
    void whoIsAskedForMoreCardsNamesThoseHeAddsOrRefuses() {
        assertEquals("Tory Foster: I'll add 1 mid, 1 low", answers(new Question(About.ADD, TORY_FOSTER)).getFirst());
        assertEquals("Saul Tigh: I won't add more", answers(new Question(About.ADD, SAUL_TIGH)).getFirst());
    }

    @Test
    void aQuestionToEveryoneIsAnsweredOnlyByWhoHasSomethingToSay() {
        val cards = answers(new Question(About.ADD, null));
        assertTrue(cards.contains("Tom Zarek: I'll add 1 mid"), cards.toString());
        assertTrue(cards.stream().noneMatch(line -> line.contains("won't")), cards.toString());
        val suspects = answers(new Question(About.SUSPECT, null));
        assertTrue(suspects.stream().noneMatch(line -> line.contains("suspect")), suspects.toString());
    }

    @Test
    void oneIsEnoughToSaveTheCardsAndOneToDisagree() {
        val said = answers(new Question(About.SAVE, null));

        assertEquals(List.of("Sherman \"Doc\" Cottle: Let's save our cards: we can't pass this", "Tory Foster: We can pass this"),
                said.stream().filter(line -> line.contains("pass this")).toList());
        assertEquals("Saul Tigh: Let's save our cards: we can't pass this",
                answers(new Question(About.SAVE, SAUL_TIGH)).getFirst());
    }

    // He keeps it for the check otherwise.
    @Test
    void whoHoldsTheCardAPersonAsksForSaysSoAndPlaysIt() {
        for (val to : new Character[]{null, SHERMAN_DOC_COTTLE}) {
            val table = admiralGrilled().human(SHERMAN_DOC_COTTLE);
            assertEquals("Sherman \"Doc\" Cottle: I'll play Scientific Research",
                    answers(table, new Question(About.PLAY, SCIENTIFIC_RESEARCH, to)).getFirst());
            assertTrue(table.seen().playedBefore(SCIENTIFIC_RESEARCH));
        }
        val unasked = admiralGrilled().human(SHERMAN_DOC_COTTLE).check(SkillCheckType.ADMIRAL_GRILLED);
        assertFalse(unasked.seen().playedBefore(SCIENTIFIC_RESEARCH));
    }

    @Test
    void whoDoesNotHoldTheCardRefusesOnlyWhereHeIsAskedByName() {
        assertEquals("Saul Tigh: I won't play Scientific Research",
                answers(new Question(About.PLAY, SCIENTIFIC_RESEARCH, SAUL_TIGH)).getFirst());
        val said = answers(new Question(About.PLAY, JURY_RIGGED, null));
        assertTrue(said.stream().noneMatch(line -> line.contains("Jury Rigged")), said.toString());
    }

    // Playing it would do for the Cylons what he keeps to himself.
    @Test
    void aHiddenCylonPlaysNoCardForWhoAsks() {
        val table = admiralGrilled().cylon(SHERMAN_DOC_COTTLE);

        assertEquals("Sherman \"Doc\" Cottle: I won't play Scientific Research",
                answers(table, new Question(About.PLAY, SCIENTIFIC_RESEARCH, SHERMAN_DOC_COTTLE)).getFirst());
        assertFalse(table.seen().playedBefore(SCIENTIFIC_RESEARCH));
    }

    @Test
    void onlyAPersonIsAnsweredAndOnce() {
        val table = admiralGrilled().human(SHERMAN_DOC_COTTLE).checkUpTo(TOM_ZAREK, SkillCheckType.ADMIRAL_GRILLED);
        assertNotEquals(Optional.of(new Suspect(null)), table.answersAPerson(TOM_ZAREK));

        table.says(KARA_STARBUCK_THRACE, new Question(About.SUSPECT, TOM_ZAREK)).hear();
        assertEquals(Optional.of(new Suspect(null)), table.answersAPerson(TOM_ZAREK));
        assertNotEquals(Optional.of(new Suspect(null)), table.answersAPerson(TORY_FOSTER), "she wasn't asked");

        table.says(TOM_ZAREK, new Suspect(null)).hear();
        assertNotEquals(Optional.of(new Suspect(null)), table.answersAPerson(TOM_ZAREK));
    }

    // Tory Foster saw Cottle's card, and nobody has a reason to suspect a human.
    @Test
    void aHumanNamesWhomHeSuspectsAndAHiddenCylonNoOtherOne() {
        val table = admiralGrilled().cylon(SHERMAN_DOC_COTTLE);
        table.setUp(ops -> ops.player(table.seat(TORY_FOSTER)).lookAtLoyaltyCard(table.seat(SHERMAN_DOC_COTTLE)));
        table.checkUpTo(TOM_ZAREK, SkillCheckType.ADMIRAL_GRILLED);

        assertEquals(Optional.of(new Suspect(SHERMAN_DOC_COTTLE)), asked(table, TORY_FOSTER));
        assertEquals(Optional.of(new Suspect(null)), asked(table, SHERMAN_DOC_COTTLE));
    }

    // Tory Foster accuses Zarek of being one, having seen his card: it is a human's word against his to the table.
    @Test
    void aHiddenCylonNamesTheHumanTheTableSuspects() {
        val table = admiralGrilled().cylon(SHERMAN_DOC_COTTLE);
        table.setUp(ops -> ops.player(table.seat(TORY_FOSTER)).lookAtLoyaltyCard(table.seat(TOM_ZAREK)));
        table.says(TORY_FOSTER, new Line.Claim(TOM_ZAREK, true)).hear();
        table.checkUpTo(TOM_ZAREK, SkillCheckType.ADMIRAL_GRILLED);

        assertEquals(Optional.of(new Suspect(TOM_ZAREK)), asked(table, SHERMAN_DOC_COTTLE));
    }

    private static Optional<Line> asked(TalkTable table, Character character) {
        table.says(KARA_STARBUCK_THRACE, new Question(About.SUSPECT, character)).hear();
        return table.answersAPerson(character);
    }

    @Test
    void whoSaysThatTheCheckCanBePassedTakesTheAdviceToSaveTheCardsBack() {
        val table = admiralGrilled().human(SHERMAN_DOC_COTTLE).checkUpTo(TOM_ZAREK, SkillCheckType.ADMIRAL_GRILLED);
        table.says(TORY_FOSTER, new Save(Reason.CANT_PASS)).hear();
        assertTrue(table.seen().saved(speaker -> true));

        table.says(KARA_STARBUCK_THRACE, new CanPass()).hear();

        assertFalse(table.seen().saved(speaker -> true));
        assertTrue(table.seen().saved(speaker -> speaker == table.seat(TORY_FOSTER)));
        assertTrue(table.seen().saved(speaker -> speaker != table.seat(KARA_STARBUCK_THRACE)), "to who doesn't believe her");
    }

    // Kara Thrace's hand is as good as Zarek's, who said nothing.
    @Test
    void nobodyCountsOnTheCardsOfWhoWontAddAny() {
        val table = admiralGrilled().human(SHERMAN_DOC_COTTLE)
                .hand(KARA_STARBUCK_THRACE, card(3, INVESTIGATIVE_COMMITTEE), card(3, INVESTIGATIVE_COMMITTEE),
                        card(3, INVESTIGATIVE_COMMITTEE))
                .checkUpTo(TOM_ZAREK, SkillCheckType.ADMIRAL_GRILLED);
        val before = pass(table);

        table.says(KARA_STARBUCK_THRACE, new Refusal(Asked.ADD)).hear();

        assertTrue(pass(table) < before, pass(table) + " after " + before);
    }

    private static double pass(TalkTable table) {
        return new Outcomes(table.situation(TOM_ZAREK)).odds().orElseThrow().odds().pass();
    }

    @Test
    void nobodyAnswersAnAskForAnExecutiveOrderBeforeHeTakesHisAction() {
        val table = admiralGrilled().human(SHERMAN_DOC_COTTLE);
        for (val step : List.of(GameStep.ACTION, GameStep.CRISIS)) {
            table.setUp(ops -> ops.changeStep(step));
            table.says(TORY_FOSTER, new OrderRequest(null)).hear();
            assertEquals(Optional.empty(), table.answersAPerson(KARA_STARBUCK_THRACE), "he chooses then, or it is the next one's");
            assertEquals(Optional.empty(), table.answersAPerson(TOM_ZAREK), "it isn't his turn");
        }
    }

    // Kara Thrace asks what he makes of a check worth lying about: at times he says the truth.
    @Test
    void aHiddenCylonAnswersAsAHumanWouldOrThatTheCheckCannotBePassed() {
        val table = admiralGrilled().cylon(SHERMAN_DOC_COTTLE)
                .hand(TOM_ZAREK, card(5, CONSOLIDATE_POWER), card(5, CONSOLIDATE_POWER))
                .checkUpTo(SAUL_TIGH, SkillCheckType.ADMIRAL_GRILLED);
        val question = new Question(About.SAVE, SHERMAN_DOC_COTTLE);
        table.says(KARA_STARBUCK_THRACE, question).hear();

        val always = table.tuned(lying(1)).answersAPerson(SHERMAN_DOC_COTTLE);
        val never = table.tuned(lying(0)).answersAPerson(SHERMAN_DOC_COTTLE);

        assertEquals(Optional.of(new Save(Reason.CANT_PASS)), always);
        assertEquals(Optional.of(new CanPass()), never);
    }

    private static BotTuning lying(double often) {
        return PolicyHarness.CALM.withTalk(PolicyHarness.CALM.talk().withLying(often).withLieFrom(0));
    }

    @Test
    void theAnswersNameNoReason() {
        for (val about : List.of(About.ADD, About.SUSPECT)) {
            for (val to : List.of(SAUL_TIGH, SHERMAN_DOC_COTTLE)) {
                val answer = answers(new Question(about, to)).getFirst();
                assertFalse(answer.substring(answer.indexOf(": ") + 2).contains(":"), answer);
            }
        }
    }
}
