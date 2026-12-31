package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;

/**
 * What the bots say about a skill check, what they then do and what they make of each other's words, in positions of real
 * games.
 */
class CheckTalkTest {

    private static SkillCard card(int value, SkillCardType type) {
        return new SkillCard(value, type);
    }

    private static PlayCardsIntoSkillCheckEvent into(TalkTable table, Character character, SkillCard... cards) {
        return new PlayCardsIntoSkillCheckEvent(table.seat(character), List.of(cards));
    }

    // "Admiral Grilled" (9: Politics, Leadership), Kara Thrace the last to put cards in and secretly a Cylon
    private static TalkTable admiralGrilled() {
        return admiralGrilled(card(6, STATE_OF_EMERGENCY));
    }

    private static TalkTable admiralGrilled(SkillCard cottles) {
        return new TalkTable(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE, KARA_STARBUCK_THRACE)
                .human(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE).cylon(KARA_STARBUCK_THRACE)
                .hand(SAUL_TIGH, card(1, EXECUTIVE_ORDER))
                .hand(TORY_FOSTER, card(4, INVESTIGATIVE_COMMITTEE), card(2, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER))
                .hand(TOM_ZAREK, card(3, CONSOLIDATE_POWER))
                .hand(SHERMAN_DOC_COTTLE, cottles)
                .hand(KARA_STARBUCK_THRACE, card(3, INVESTIGATIVE_COMMITTEE), card(2, EXECUTIVE_ORDER),
                        card(5, MAXIMUM_FIREPOWER), card(1, LAUNCH_SCOUT))
                .destiny(card(3, DECLARE_EMERGENCY), card(1, REPAIR));
    }

    @Test
    void whoReplacesTheCardsHePromisedIsSuspectedBeforeThoseWhoKeptTheirWord() {
        val table = admiralGrilled();
        table.says(KARA_STARBUCK_THRACE, new Pledge(0, 1, 1))
                .plays(KARA_STARBUCK_THRACE, into(table, KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER), card(1, LAUNCH_SCOUT)))
                .check(SkillCheckType.ADMIRAL_GRILLED);

        assertEquals("Kara \"Starbuck\" Thrace: I'll add 1 mid, 1 low", table.chat.getFirst());
        assertTrue(table.chat.contains("Sherman \"Doc\" Cottle: I'll add 1 high"), table.chat.toString());
        assertTrue(table.chat.contains("Tom Zarek: I'll add 1 mid"), table.chat.toString());
        // the same two cards without a word: anyone who put cards in may have played them
        val silent = admiralGrilled();
        silent.plays(KARA_STARBUCK_THRACE, into(silent, KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER), card(1, LAUNCH_SCOUT)))
                .check(SkillCheckType.ADMIRAL_GRILLED);
        val liar = table.suspicion(TORY_FOSTER, KARA_STARBUCK_THRACE);
        assertTrue(liar > silent.suspicion(TORY_FOSTER, KARA_STARBUCK_THRACE), "" + liar);
        assertTrue(liar > table.suspicion(TORY_FOSTER, SHERMAN_DOC_COTTLE) + 0.2, "" + liar);
    }

    @Test
    void aHumanPutsInWhatHePromisedUnlessEnoughIsInWithoutIt() {
        val table = admiralGrilled().check(SkillCheckType.ADMIRAL_GRILLED);

        // who plays what he promised doesn't say so again
        assertEquals(List.of("Sherman \"Doc\" Cottle: I'll add 1 high", "Tom Zarek: I'll add 1 mid",
                "Tory Foster: I'll add 1 mid, 1 low", "Saul Tigh: I'll add 1 low"),
                table.chat.stream().filter(line -> !line.startsWith("Kara")).toList());
        assertEquals(List.of(1, 2, 1, 1), List.of(table.cardsIn(SAUL_TIGH), table.cardsIn(TORY_FOSTER), table.cardsIn(TOM_ZAREK),
                table.cardsIn(SHERMAN_DOC_COTTLE)));
        assertEquals(PASS, table.result());

        // whom he knows for human puts in 24 before Zarek has his turn
        val strong = List.of(card(4, INVESTIGATIVE_COMMITTEE), card(5, CONSOLIDATE_POWER), card(5, CONSOLIDATE_POWER),
                card(5, CONSOLIDATE_POWER), card(5, CONSOLIDATE_POWER));
        val enough = admiralGrilled().hand(TORY_FOSTER, strong.subList(1, 5).toArray(SkillCard[]::new)).looks(TOM_ZAREK, TORY_FOSTER);
        enough.plays(TORY_FOSTER, into(enough, TORY_FOSTER, strong.toArray(SkillCard[]::new)))
                .names(TORY_FOSTER, new Pledge(4, 1, 0)).check(SkillCheckType.ADMIRAL_GRILLED);
        assertTrue(enough.chat.contains("Tom Zarek: I'll add 1 mid"), enough.chat.toString());
        assertEquals(0, enough.cardsIn(TOM_ZAREK));
    }

    // "Consult the Hybrid" (10: Politics, Leadership) before Helena Cain's cards: Ellen Tigh holds 13, which passes it
    // without the Destiny cards. Everyone saw Sharon Valerii draw four Tactics cards.
    private static TalkTable consultTheHybrid() {
        return consultTheHybridWithNoCardToAskFor()
                .draws(SHARON_BOOMER_VALERII, card(1, GUTS_AND_INITIATIVE), card(2, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT),
                        card(1, LAUNCH_SCOUT), card(1, JURY_RIGGED));
    }

    private static TalkTable consultTheHybridWithNoCardToAskFor() {
        return consultTheHybrid(ELLEN_TIGH, GAIUS_BALTAR, CHIEF_GALEN_TYROL, SHARON_BOOMER_VALERII, HELENA_CAIN);
    }

    private static TalkTable consultTheHybrid(Character... inOrder) {
        return new TalkTable(inOrder)
                .human(ELLEN_TIGH, GAIUS_BALTAR, SHARON_BOOMER_VALERII, HELENA_CAIN)
                .hand(ELLEN_TIGH, card(5, CONSOLIDATE_POWER), card(4, EXECUTIVE_ORDER), card(3, INVESTIGATIVE_COMMITTEE), card(1, CONSOLIDATE_POWER))
                .hand(GAIUS_BALTAR, card(4, INVESTIGATIVE_COMMITTEE), card(2, CONSOLIDATE_POWER), card(2, EXECUTIVE_ORDER))
                .hand(HELENA_CAIN, card(4, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER))
                .destiny(card(5, REPAIR), card(5, MAXIMUM_FIREPOWER));
    }

    @Test
    void whoPassesACheckWithAnothersCardAsksForItAndTheOthersKeepTheirs() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL).check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals(List.of("Ellen Tigh: I can solo pass this if somebody plays Guts and Initiative",
                "Sharon \"Boomer\" Valerii: I'll play Guts and Initiative", "Ellen Tigh: I'm playing 1 high, 2 mid"), table.chat);
        assertEquals(PASS, table.result());
        // 5, 4 and 3 pass it without the Destiny cards
        assertEquals(Map.of(table.seat(ELLEN_TIGH), 3), table.seen().cardsIn());
        // a second Reckless card would only go back to the hand
        assertFalse(table.seen().playedBefore(JURY_RIGGED));
    }

    @Test
    void whoPassesACheckOnlyWithACardNobodyMayHoldAsksForNone() {
        val table = consultTheHybridWithNoCardToAskFor().human(CHIEF_GALEN_TYROL)
                .hand(SHARON_BOOMER_VALERII, card(1, GUTS_AND_INITIATIVE))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertTrue(table.chat.stream().noneMatch(line -> line.contains("I can solo pass this")), table.chat.toString());
    }

    // "Consult the Hybrid" counts no Engineering card, and only Tyrol knows of his strong one.
    private static TalkTable tyrolsCards() {
        return new TalkTable(GAIUS_BALTAR, SHARON_BOOMER_VALERII, CALLANDRA_CALLY_TYROL, CHIEF_GALEN_TYROL)
                .human(GAIUS_BALTAR, SHARON_BOOMER_VALERII, CALLANDRA_CALLY_TYROL, CHIEF_GALEN_TYROL)
                .hand(GAIUS_BALTAR, card(3, INVESTIGATIVE_COMMITTEE))
                .hand(CHIEF_GALEN_TYROL, card(2, EXECUTIVE_ORDER), card(5, REPAIR))
                .draws(CALLANDRA_CALLY_TYROL, card(3, SCIENTIFIC_RESEARCH), card(1, REPAIR), card(1, REPAIR))
                .destiny(card(1, REPAIR), card(1, REPAIR));
    }

    @Test
    void whoNeedsACardBeforeTheCheckForHisHandAsksForItAndGetsIt() {
        val table = tyrolsCards().check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals(List.of("Chief Galen Tyrol: Can somebody play Scientific Research?",
                "Callandra \"Cally\" Tyrol: I'll play Scientific Research", "Chief Galen Tyrol: I'll add 1 high, 1 low"),
                table.chat.subList(0, 3));
        assertTrue(table.seen().playedBefore(SCIENTIFIC_RESEARCH));
        assertEquals(PASS, table.result());
    }

    // Cally Tyrol, a hidden Cylon, keeps hers in silence, and nobody asks again.
    @Test
    void aCylonLeavesTheAskForACardUnanswered() {
        val table = new TalkTable(GAIUS_BALTAR, SHARON_BOOMER_VALERII, CALLANDRA_CALLY_TYROL, CHIEF_GALEN_TYROL)
                .human(GAIUS_BALTAR, SHARON_BOOMER_VALERII, CHIEF_GALEN_TYROL).cylon(CALLANDRA_CALLY_TYROL)
                .hand(GAIUS_BALTAR, card(3, INVESTIGATIVE_COMMITTEE))
                .hand(CHIEF_GALEN_TYROL, card(2, EXECUTIVE_ORDER), card(5, REPAIR))
                .draws(CALLANDRA_CALLY_TYROL, card(3, SCIENTIFIC_RESEARCH), card(1, REPAIR), card(1, REPAIR))
                .destiny(card(1, REPAIR), card(1, REPAIR))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals(1, table.chat.stream().filter(line -> line.contains("Can somebody play")).count(), table.chat.toString());
        assertTrue(table.chat.stream().noneMatch(line -> line.contains("I'll play")), table.chat.toString());
        assertFalse(table.seen().playedBefore(SCIENTIFIC_RESEARCH));
    }

    // All of them answer like new players wherever nobody counts on them.
    @Test
    void aBotThatSlipsKeepsItsWordAllTheSame() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL)
                .tuned(new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 0.65, 1.0))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals("Ellen Tigh: I can solo pass this if somebody plays Guts and Initiative", table.chat.getFirst());
        assertTrue(table.seen().playedBefore(GUTS_AND_INITIATIVE));
        assertTrue(table.cardsIn(ELLEN_TIGH) >= 3, "" + table.cardsIn(ELLEN_TIGH));
        assertEquals(PASS, table.result());
    }

    // Tyrol puts in two cards of 3 against it: nobody but him can have.
    @Test
    void whoPlaysAfterCardsNobodyAskedForStepsIn() {
        val table = consultTheHybrid().cylon(CHIEF_GALEN_TYROL)
                .hand(CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH), card(3, SCIENTIFIC_RESEARCH));
        table.plays(CHIEF_GALEN_TYROL, into(table, CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH), card(3, SCIENTIFIC_RESEARCH)))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals(PASS, table.result());
        assertEquals(0, table.cardsIn(GAIUS_BALTAR));
        // Ellen Tigh named hers: one more is enough
        assertEquals(1, table.cardsIn(HELENA_CAIN));
        assertTrue(table.suspicion(HELENA_CAIN, CHIEF_GALEN_TYROL) > 0.5);
        assertTrue(table.suspicion(HELENA_CAIN, ELLEN_TIGH) < 0.2);
    }

    // Tyrol puts in 9 against her 13, and Helena Cain, who plays before her, helps out with 8.
    @Test
    void whoCannotPassItAloneAnyMorePlaysWithThoseWhoSteppedIn() {
        val table = consultTheHybrid(GAIUS_BALTAR, CHIEF_GALEN_TYROL, SHARON_BOOMER_VALERII, HELENA_CAIN, ELLEN_TIGH)
                .draws(SHARON_BOOMER_VALERII, card(1, GUTS_AND_INITIATIVE), card(2, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT),
                        card(1, LAUNCH_SCOUT), card(1, JURY_RIGGED))
                .cylon(CHIEF_GALEN_TYROL);
        table.plays(CHIEF_GALEN_TYROL, into(table, CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH), card(3, SCIENTIFIC_RESEARCH),
                        card(3, SCIENTIFIC_RESEARCH)))
                .hand(CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH), card(3, SCIENTIFIC_RESEARCH), card(3, SCIENTIFIC_RESEARCH))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals("Ellen Tigh: I can solo pass this if somebody plays Guts and Initiative", table.chat.getFirst());
        assertTrue(table.cardsIn(HELENA_CAIN) > 0 && table.cardsIn(ELLEN_TIGH) > 0, table.seen().cardsIn().toString());
        assertEquals(PASS, table.result());
    }

    // He adds one card at most, and who passes it alone has reckoned with that.
    @Test
    void theCardOfARevealedCylonFreesNobodyOfASolo() {
        val table = consultTheHybrid().hand(ELLEN_TIGH, card(5, CONSOLIDATE_POWER))
                .cylon(CHIEF_GALEN_TYROL).hand(CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH));
        table.setUp(ops -> ops.player(table.seat(CHIEF_GALEN_TYROL)).revealLoyaltyCard(LoyaltyCard.CYLON_REDUCE_MORALE));
        table.plays(CHIEF_GALEN_TYROL, into(table, CHIEF_GALEN_TYROL, card(3, SCIENTIFIC_RESEARCH)))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals("Ellen Tigh: I can solo pass this if somebody plays Guts and Initiative", table.chat.getFirst());
        assertEquals(Set.of(table.seat(ELLEN_TIGH), table.seat(CHIEF_GALEN_TYROL)), table.seen().cardsIn().keySet());
        assertEquals(PASS, table.result());
    }

    // "Detention" allows two cards (rule 10.3.1): 9 don't pass it.
    @Test
    void whoMayPutInFewCardsPromisesNoMore() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL).at(ELLEN_TIGH, Location.DETENTION)
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertTrue(table.chat.stream().noneMatch(line -> line.contains("I can solo pass this")), table.chat.toString());
        assertTrue(table.cardsIn(ELLEN_TIGH) > 0 && table.cardsIn(HELENA_CAIN) > 0, table.seen().cardsIn().toString());
    }

    // Sharon Valerii holds a single card.
    @Test
    void aSoloThatCannotBeTrueBindsNobody() {
        val table = consultTheHybridWithNoCardToAskFor().human(CHIEF_GALEN_TYROL)
                .hand(SHARON_BOOMER_VALERII, card(1, LAUNCH_SCOUT));
        table.says(SHARON_BOOMER_VALERII, new Solo(null))
                .plays(SHARON_BOOMER_VALERII, into(table, SHARON_BOOMER_VALERII)).check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals("Sharon \"Boomer\" Valerii: I can solo pass this", table.chat.getFirst());
        assertTrue(table.cardsIn(GAIUS_BALTAR) > 0, table.seen().cardsIn().toString());
    }

    // Gaius Baltar plays "Jury Rigged" all the same: one Reckless card stays, and the current player picks it.
    @Test
    void ofTwoRecklessCardsTheOneAskedForStays() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL).hand(GAIUS_BALTAR, card(2, JURY_RIGGED));
        table.plays(GAIUS_BALTAR, new PlayCardsBeforeSkillCheckEvent(table.seat(GAIUS_BALTAR), List.of(card(2, JURY_RIGGED))))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertTrue(table.seen().playedBefore(GUTS_AND_INITIATIVE));
        assertFalse(table.seen().playedBefore(JURY_RIGGED));
        assertEquals(PASS, table.result());
    }

    @Test
    void aSoloWhoseCardDoesNotComeFalls() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL);
        // a person who holds the card and keeps it
        table.plays(SHARON_BOOMER_VALERII, new PlayCardsBeforeSkillCheckEvent(table.seat(SHARON_BOOMER_VALERII), List.of()))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals("Ellen Tigh: I can solo pass this if somebody plays Guts and Initiative", table.chat.getFirst());
        assertTrue(table.cardsIn(ELLEN_TIGH) > 0 && table.cardsIn(HELENA_CAIN) > 0, table.seen().cardsIn().toString());
    }

    // Helena Cain's 14 pass it too: whoever says so first does, and the other one keeps his cards.
    @Test
    void aPersonsSoloStandsBeforeABots() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL)
                .hand(HELENA_CAIN, card(5, DECLARE_EMERGENCY), card(6, STATE_OF_EMERGENCY), card(6, STATE_OF_EMERGENCY));
        table.says(HELENA_CAIN, new Solo(null))
                .plays(HELENA_CAIN, into(table, HELENA_CAIN, card(4, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER),
                        card(5, DECLARE_EMERGENCY), card(6, STATE_OF_EMERGENCY), card(6, STATE_OF_EMERGENCY)))
                .check(SkillCheckType.CONSULT_THE_HYBRID);

        assertEquals(Map.of(table.seat(HELENA_CAIN), 5), table.seen().cardsIn());
        assertEquals(PASS, table.result());
    }

    // "In the Ring" (12: Politics, Leadership, Tactics), Romo Lampkin the last and secretly a Cylon
    private static TalkTable inTheRing() {
        return new TalkTable(BRENDAN_HOTDOG_COSTANZA, TOM_ZAREK, CHIEF_GALEN_TYROL, GAIUS_BALTAR, ROMO_LAMPKIN)
                .human(BRENDAN_HOTDOG_COSTANZA, TOM_ZAREK, CHIEF_GALEN_TYROL, GAIUS_BALTAR).cylon(ROMO_LAMPKIN)
                .hand(BRENDAN_HOTDOG_COSTANZA, card(1, JURY_RIGGED))
                .hand(TOM_ZAREK, card(5, INVESTIGATIVE_COMMITTEE))
                .hand(CHIEF_GALEN_TYROL, card(6, STATE_OF_EMERGENCY), card(3, DECLARE_EMERGENCY))
                .hand(GAIUS_BALTAR, card(5, INVESTIGATIVE_COMMITTEE))
                .hand(ROMO_LAMPKIN, card(1, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER), card(5, INVESTIGATIVE_COMMITTEE),
                        card(5, INVESTIGATIVE_COMMITTEE), card(4, INVESTIGATIVE_COMMITTEE))
                .destiny(card(2, REPAIR), card(3, REPAIR));
    }

    @Test
    void whoSaysThatHePassesACheckAloneAndDoesNotIsFoundOut() {
        val table = inTheRing();
        table.says(ROMO_LAMPKIN, new Solo(null))
                .plays(ROMO_LAMPKIN, into(table, ROMO_LAMPKIN, card(1, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER)));
        val before = table.suspicion(TOM_ZAREK, ROMO_LAMPKIN);

        table.check(SkillCheckType.IN_THE_RING);

        assertEquals(List.of("Romo Lampkin: I can solo pass this", "Brendan \"Hot Dog\" Costanza: I'll play Jury Rigged"),
                table.chat);
        assertEquals(FAIL, table.result());
        assertEquals(Map.of(table.seat(ROMO_LAMPKIN), 2), table.seen().cardsIn());
        val after = table.suspicion(TOM_ZAREK, ROMO_LAMPKIN);
        assertTrue(before < 0.3 && after > 0.6, before + " and " + after);
        // the others kept their cards for him: that says nothing of them
        assertTrue(table.suspicion(TOM_ZAREK, CHIEF_GALEN_TYROL) <= before);
    }

    // Nobody else has a strong card. Where Cottle named one too, either of them may have lied.
    @Test
    void whoCallsHisCardsSomethingElseIsFoundOut() {
        val alone = whoCallsAPilotingCardAStrongOne(card(4, EXECUTIVE_ORDER));
        val withCottle = whoCallsAPilotingCardAStrongOne(card(6, STATE_OF_EMERGENCY));

        assertEquals("Kara \"Starbuck\" Thrace: I'm playing 1 high", alone.chat.getLast());
        val suspected = alone.suspicion(TORY_FOSTER, KARA_STARBUCK_THRACE);
        assertTrue(suspected > 0.5, "" + suspected);
        assertTrue(alone.suspicion(TORY_FOSTER, SHERMAN_DOC_COTTLE) < 0.2);
        assertTrue(withCottle.suspicion(TORY_FOSTER, KARA_STARBUCK_THRACE) < suspected);
        assertTrue(withCottle.suspicion(TORY_FOSTER, SHERMAN_DOC_COTTLE) > alone.suspicion(TORY_FOSTER, SHERMAN_DOC_COTTLE));
    }

    private static TalkTable whoCallsAPilotingCardAStrongOne(SkillCard cottles) {
        val table = admiralGrilled(cottles);
        return table.plays(KARA_STARBUCK_THRACE, into(table, KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER)))
                .names(KARA_STARBUCK_THRACE, new Pledge(1, 0, 0)).check(SkillCheckType.ADMIRAL_GRILLED);
    }

    // Kara Thrace holds Politics and Leadership cards that help it and Tactics and Piloting cards that don't.
    @Test
    void aHiddenCylonNamesWhatHelpsAsItIsAndCallsTheRestSomethingElse() {
        val table = admiralGrilled().checkUpTo(KARA_STARBUCK_THRACE, SkillCheckType.ADMIRAL_GRILLED);

        assertEquals(Optional.of(new Playing(new Pledge(0, 1, 1))),
                table.saysOf(KARA_STARBUCK_THRACE, card(3, INVESTIGATIVE_COMMITTEE), card(2, EXECUTIVE_ORDER)));
        val one = table.saysOf(KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER)).orElseThrow();
        assertEquals(1, ((Playing) one).cards().cards());
        val two = table.saysOf(KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER), card(1, LAUNCH_SCOUT)).orElseThrow();
        assertEquals(2, ((Playing) two).cards().cards());
        assertEquals(Optional.empty(), table.saysOf(KARA_STARBUCK_THRACE));
    }

    @Test
    void theCardsAHiddenCylonPromisedStandForThoseHePlays() {
        val table = admiralGrilled().says(KARA_STARBUCK_THRACE, new Pledge(0, 1, 0))
                .checkUpTo(KARA_STARBUCK_THRACE, SkillCheckType.ADMIRAL_GRILLED);

        assertEquals(Optional.empty(), table.saysOf(KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER)));
        assertEquals(Optional.empty(), table.saysOf(KARA_STARBUCK_THRACE, card(3, INVESTIGATIVE_COMMITTEE)));
        assertEquals(Optional.of(new Playing(new Pledge(0, 0, 1))), table.saysOf(KARA_STARBUCK_THRACE, card(2, EXECUTIVE_ORDER)));
    }

    // Saul Tigh chooses where he leaves the "Brig" for, its check over without any cards.
    @Test
    void nobodyTalksAboutACheckThatHasItsResult() {
        assertEquals("Tory Foster: I can solo pass this", intoTheBrig().brig(false).chat.getFirst());
        assertEquals(List.of(), intoTheBrig().brig(true).chat);
    }

    private static TalkTable intoTheBrig() {
        return new TalkTable(TORY_FOSTER, TOM_ZAREK, KARA_STARBUCK_THRACE, SAUL_TIGH)
                .human(TORY_FOSTER, TOM_ZAREK, SAUL_TIGH).cylon(KARA_STARBUCK_THRACE).at(SAUL_TIGH, Location.BRIG)
                .hand(TORY_FOSTER, card(5, INVESTIGATIVE_COMMITTEE), card(5, CONSOLIDATE_POWER), card(5, CONSOLIDATE_POWER),
                        card(5, CONSOLIDATE_POWER))
                .destiny(card(1, REPAIR), card(1, REPAIR));
    }

    // "Investigative Committee": the cards go in face up.
    @Test
    void nobodyNamesCardsThatEveryoneSees() {
        val table = admiralGrilled();
        table.plays(TORY_FOSTER, new PlayCardsBeforeSkillCheckEvent(table.seat(TORY_FOSTER), List.of(card(4, INVESTIGATIVE_COMMITTEE))))
                .checkUpTo(KARA_STARBUCK_THRACE, SkillCheckType.ADMIRAL_GRILLED);

        assertTrue(table.chat.stream().noneMatch(line -> line.contains("I'm playing")), table.chat.toString());
        assertEquals(Optional.empty(), table.saysOf(KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER)));
    }

    // "Investigative Committee": Kara Thrace puts 25 against the check where everyone sees it, and those after her keep the
    // cards they had promised.
    @Test
    void nobodyKeepsHisWordInACheckEveryoneSeesLost() {
        val table = new TalkTable(KARA_STARBUCK_THRACE, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE, SAUL_TIGH)
                .human(TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE, SAUL_TIGH).cylon(KARA_STARBUCK_THRACE)
                .hand(KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER), card(5, MAXIMUM_FIREPOWER), card(5, MAXIMUM_FIREPOWER),
                        card(5, REPAIR), card(5, REPAIR))
                .hand(TORY_FOSTER, card(4, INVESTIGATIVE_COMMITTEE), card(1, REPAIR))
                .hand(TOM_ZAREK, card(3, CONSOLIDATE_POWER), card(1, REPAIR))
                .hand(SHERMAN_DOC_COTTLE, card(6, STATE_OF_EMERGENCY), card(1, REPAIR))
                .hand(SAUL_TIGH, card(5, EXECUTIVE_ORDER), card(1, REPAIR))
                .destiny(card(3, DECLARE_EMERGENCY), card(1, REPAIR));
        table.plays(TORY_FOSTER, new PlayCardsBeforeSkillCheckEvent(table.seat(TORY_FOSTER), List.of(card(4, INVESTIGATIVE_COMMITTEE))))
                .plays(KARA_STARBUCK_THRACE, into(table, KARA_STARBUCK_THRACE, card(5, MAXIMUM_FIREPOWER), card(5, MAXIMUM_FIREPOWER),
                        card(5, MAXIMUM_FIREPOWER), card(5, REPAIR), card(5, REPAIR)))
                .check(SkillCheckType.ADMIRAL_GRILLED);

        assertTrue(table.chat.containsAll(List.of("Tom Zarek: I'll add 1 mid", "Saul Tigh: I'll add 1 high")), table.chat.toString());
        assertEquals(List.of(0, 0, 0), List.of(table.cardsIn(TOM_ZAREK), table.cardsIn(SHERMAN_DOC_COTTLE), table.cardsIn(SAUL_TIGH)));
        // and nobody misses them
        assertNull(table.seen().pledge(table.seat(SAUL_TIGH), speaker -> true));
    }

    // Tyrol keeps his 6 and can't put it in any more.
    @Test
    void whoseCardsAreInHasNothingMoreToPromise() {
        assertEquals(Optional.of(new Pledge(1, 1, 0)), whatTyrolPromisesOnTheTurnOf(CHIEF_GALEN_TYROL));
        assertEquals(Optional.empty(), whatTyrolPromisesOnTheTurnOf(GAIUS_BALTAR));
    }

    private static Optional<Line> whatTyrolPromisesOnTheTurnOf(Character character) {
        val table = inTheRing();
        return table.plays(CHIEF_GALEN_TYROL, into(table, CHIEF_GALEN_TYROL, card(3, DECLARE_EMERGENCY)))
                .checkUpTo(character, SkillCheckType.IN_THE_RING).answersAPerson(CHIEF_GALEN_TYROL);
    }

    // "Colonial Day" (10: Politics, Tactics) with 6 in the humans' hands
    @Test
    void whatCannotBePassedIsNotWorthTheCards() {
        val table = new TalkTable(KARA_STARBUCK_THRACE, LAURA_ROSLIN, SAUL_TIGH, CALLANDRA_CALLY_TYROL, ANASTASIA_DEE_DUALLA)
                .human(LAURA_ROSLIN, SAUL_TIGH, CALLANDRA_CALLY_TYROL, ANASTASIA_DEE_DUALLA).cylon(KARA_STARBUCK_THRACE)
                .hand(SAUL_TIGH, card(2, LAUNCH_SCOUT), card(1, LAUNCH_SCOUT))
                .hand(CALLANDRA_CALLY_TYROL, card(2, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER))
                .destiny(card(2, REPAIR), card(2, EXECUTIVE_ORDER));
        table.says(CALLANDRA_CALLY_TYROL, new Pledge(0, 0, 2)).check(SkillCheckType.COLONIAL_DAY);

        assertEquals("Callandra \"Cally\" Tyrol: I'll add 2 low", table.chat.getFirst());
        assertTrue(table.chat.stream().anyMatch(line -> line.endsWith(": Let's save our cards: we can't pass this")),
                table.chat.toString());
        assertEquals(0, table.cardsIn(SAUL_TIGH) + table.cardsIn(CALLANDRA_CALLY_TYROL));
    }

    // Zarek has no card to keep: that he adds none says nothing of what the others will.
    @Test
    void whoHasNoCardsDoesNotCallTheCheckLostForThat() {
        val table = new TalkTable(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE, KARA_STARBUCK_THRACE)
                .human(SAUL_TIGH, TORY_FOSTER, TOM_ZAREK, SHERMAN_DOC_COTTLE).cylon(KARA_STARBUCK_THRACE)
                .hand(SAUL_TIGH, card(1, EXECUTIVE_ORDER))
                .hand(TORY_FOSTER, card(5, CONSOLIDATE_POWER), card(4, CONSOLIDATE_POWER), card(2, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER))
                .hand(SHERMAN_DOC_COTTLE, card(6, STATE_OF_EMERGENCY))
                .hand(KARA_STARBUCK_THRACE, card(3, CONSOLIDATE_POWER), card(5, MAXIMUM_FIREPOWER), card(5, MAXIMUM_FIREPOWER), card(1, LAUNCH_SCOUT))
                .destiny(card(3, DECLARE_EMERGENCY), card(1, REPAIR));
        table.check(SkillCheckType.ADMIRAL_GRILLED);

        assertEquals("Sherman \"Doc\" Cottle: I'll add 1 high", table.chat.getFirst());
        assertTrue(table.chat.stream().noneMatch(line -> line.contains("Let's save our cards")), table.chat.toString());
    }

    // "Terrorist Investigations" (12: Politics, Leadership): a fail costs 1 morale
    private static TalkTable terroristInvestigations() {
        return new TalkTable(SAUL_TIGH, LAURA_ROSLIN, KARL_HELO_AGATHON, GAIUS_BALTAR, CALLANDRA_CALLY_TYROL)
                .human(SAUL_TIGH, LAURA_ROSLIN, KARL_HELO_AGATHON, GAIUS_BALTAR, CALLANDRA_CALLY_TYROL)
                .hand(SAUL_TIGH, card(1, JURY_RIGGED), card(4, DECLARE_EMERGENCY))
                .hand(LAURA_ROSLIN, card(3, INVESTIGATIVE_COMMITTEE), card(3, DECLARE_EMERGENCY))
                .hand(KARL_HELO_AGATHON, card(3, STRATEGIC_PLANNING))
                .hand(GAIUS_BALTAR, card(3, INVESTIGATIVE_COMMITTEE))
                .hand(CALLANDRA_CALLY_TYROL, card(1, JURY_RIGGED), card(3, DECLARE_EMERGENCY))
                .destiny(card(2, REPAIR), card(2, EXECUTIVE_ORDER));
    }

    @Test
    void whatCostsLittleIsNotWorthTheCards() {
        val table = terroristInvestigations().check(SkillCheckType.TERRORIST_INVESTIGATIONS);

        assertEquals(List.of("Callandra \"Cally\" Tyrol: Let's save our cards: failing this costs little"), table.chat);
        assertEquals(Map.of(), table.seen().cardsIn());
        assertTrue(table.seen().revealedBefore().values().stream().allMatch(List::isEmpty));
    }

    @Test
    void nobodyIsBlamedForSavingHisCards() {
        val table = consultTheHybrid().human(CHIEF_GALEN_TYROL);
        val before = table.suspicion(ELLEN_TIGH, HELENA_CAIN);
        table.says(GAIUS_BALTAR, new Save(Reason.CANT_PASS)).check(SkillCheckType.CONSULT_THE_HYBRID);

        assertTrue(table.suspicion(ELLEN_TIGH, HELENA_CAIN) <= before + 0.01, table.chat.toString());
    }
}
