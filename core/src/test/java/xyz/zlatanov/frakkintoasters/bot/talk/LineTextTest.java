package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Claim;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Denial;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.RollRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.GUTS_AND_INITIATIVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.JURY_RIGGED;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class LineTextTest {

    private static final List<Character> TABLE = List.of(KARA_STARBUCK_THRACE, SAUL_TIGH, GAIUS_BALTAR_ALT,
            SAMUEL_T_ANDERS, WILLIAM_ADAMA);

    static Stream<Line> everyLine() {
        val lines = new ArrayList<Line>(List.of(new Pledge(1, 2, 1), new Pledge(0, 0, 1), new Pledge(10, 0, 3),
                new Playing(new Pledge(2, 0, 1)), new Playing(new Pledge(0, 12, 0)), new Solo(null),
                new Save(Save.Reason.CANT_PASS), new Save(Save.Reason.COSTS_LITTLE), new OrderRequest(null),
                new RollRequest(), new Denial()));
        for (val card : LineText.CARDS) {
            lines.add(new Offer(card));
            if (card.playableBeforeSkillCheck()) {
                lines.add(new Solo(card));
            }
        }
        for (val kind : Promise.Kind.values()) {
            if (kind != Promise.Kind.USE_LOCATION) {
                lines.add(new OrderRequest(new Promise(kind)));
            }
        }
        for (val location : LineText.LOCATIONS) {
            lines.add(new OrderRequest(new Promise(Promise.Kind.USE_LOCATION, location)));
        }
        for (val character : Character.values()) {
            lines.add(new Claim(character, true));
            lines.add(new Claim(character, false));
        }
        return lines.stream();
    }

    @ParameterizedTest
    @MethodSource("everyLine")
    void everyLineReadsBackAsItself(Line line) {
        // two sheets of a character are never in the same game (rule A3.7.2.1), and he has the same name on both
        val named = line instanceof Claim(var character, var ignored) ? List.of(character) : TABLE;
        assertEquals(List.of(line), LineText.read(LineText.write(line), named), () -> LineText.write(line));
    }

    @Test
    void theLinesNameACardALocationAndACharacterAsTheTableDoes() {
        assertEquals("I can solo pass this if somebody plays Guts and Initiative",
                LineText.write(new Solo(GUTS_AND_INITIATIVE)));
        assertEquals("Give me an Executive Order: I'll use FTL Control",
                LineText.write(new OrderRequest(new Promise(Promise.Kind.USE_LOCATION, Location.FTL_CONTROL))));
        assertEquals("Kara \"Starbuck\" Thrace is a Cylon", LineText.write(new Claim(KARA_STARBUCK_THRACE, true)));
        assertEquals("I'll add 1 high, 2 low", LineText.write(new Pledge(1, 0, 2)));
        assertEquals("I'm playing 1 high, 2 low", LineText.write(new Playing(new Pledge(1, 0, 2))));
    }

    // low is strength 0 to 2, mid 3 and 4, high 5 and 6 (choices.md)
    @Test
    void aPledgeCountsItsCardsByTheirStrength() {
        val cards = Stream.of(0, 1, 2, 3, 4, 5, 6).map(strength -> new SkillCard(strength, SkillCardType.REPAIR)).toList();
        assertEquals(new Pledge(2, 2, 3), Pledge.of(cards));
    }

    private static List<Line> read(String text) {
        return LineText.read(text, TABLE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"i'll add 1 high, 2 mid, 1 low", "I will add 1 high, 2 medium and 1 low!", "I can add one high, two mid, one low",
            "I’ll add 2 mid, 1 high, a low", "Ill add 1 high 2 mids 1 low card.", "  I'll  add 1 HIGH,2 MID,1 LOW  "})
    void aPledgeIsReadWhateverItsForm(String text) {
        assertEquals(List.of(new Pledge(1, 2, 1)), read(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"i'm playing 1 high, 1 low", "I am playing one high and a low card.", "Im adding 1 low, 1 high!",
            "I am adding 1 high, 1 low"})
    void theCardsNamedAtPlayAreReadWhateverTheirForm(String text) {
        assertEquals(List.of(new Playing(new Pledge(1, 0, 1))), read(text));
    }

    @Test
    void theOtherLinesAreReadWhateverTheirForm() {
        assertEquals(List.of(new Solo(null)), read("i can solo pass this..."));
        assertEquals(List.of(new Solo(JURY_RIGGED)), read("I can solo pass this, if anyone plays \"Jury Rigged\"."));
        assertEquals(List.of(new Offer(STRATEGIC_PLANNING)), read("I can play strategic planning"));
        assertEquals(List.of(new Save(Save.Reason.CANT_PASS)), read("Lets save our cards - we cannot pass this"));
        assertEquals(List.of(new Save(Save.Reason.COSTS_LITTLE)), read("Let us save our cards, failing this costs little!"));
        assertEquals(List.of(new OrderRequest(new Promise(Promise.Kind.USE_LOCATION, Location.ADMIRALS_QUARTERS))),
                read("Give me an executive order, I will use Admirals Quarters"));
        assertEquals(List.of(new RollRequest()), read("Can someone play Strategic Planning on my roll"));
        assertEquals(List.of(new Denial()), read("I am human!!"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Kara \"Starbuck\" Thrace", "Kara Starbuck Thrace", "Kara Thrace", "starbuck", "\"Starbuck\"",
            "Kara", "THRACE"})
    void aCharacterIsReadByAnyOfHisNames(String name) {
        assertEquals(List.of(new Claim(KARA_STARBUCK_THRACE, true)), read(name + " is a Cylon"));
    }

    @Test
    void aNameIsReadOnlyWhereItIsOneCharactersInTheGame() {
        assertEquals(List.of(new Claim(SAUL_TIGH, false)), read("Tigh is human"));
        assertEquals(List.of(), LineText.read("Tigh is human", List.of(SAUL_TIGH, ELLEN_TIGH)));
        assertEquals(List.of(new Claim(ELLEN_TIGH, false)), LineText.read("Ellen is human", List.of(SAUL_TIGH, ELLEN_TIGH)));
        assertEquals(List.of(), read("Boomer is human"), "she isn't in the game");
        assertEquals(List.of(new Claim(GAIUS_BALTAR_ALT, true)), read("Baltar is a Cylon"), "his other sheet has the same name");
        assertEquals(List.of(new Claim(SAMUEL_T_ANDERS, true)), read("Samuel T. Anders is a Cylon"));
        assertEquals(List.of(), read("T is a Cylon"));
        assertEquals(List.of(new Claim(BRENDAN_HOTDOG_COSTANZA, true)),
                LineText.read("Hotdog is a Cylon", List.of(BRENDAN_HOTDOG_COSTANZA)));
        assertEquals(List.of(new Claim(CAPRICA_SIX, true)), LineText.read("Six is a Cylon", List.of(CAPRICA_SIX)));
    }

    @Test
    void everySentenceThatIsALineIsRead() {
        assertEquals(List.of(new Solo(null), new Claim(SAUL_TIGH, true)),
                read("Wait. I can solo pass this! Tigh is a Cylon, I saw it.\nTigh is a Cylon"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // negations
            "I can't solo pass this", "I can not solo pass this", "I won't add 1 high", "I'm not human", "Tigh is not a Cylon",
            "Tigh isn't human", "Don't give me an Executive Order",
            // questions
            "I can solo pass this?", "Tigh is a Cylon?", "Is Tigh a Cylon?", "I'll add 1 high?", "Give me an Executive Order?",
            // somebody else's words
            "\"I can solo pass this\"", "“Tigh is a Cylon”", "He said \"wait. Tigh is a Cylon. Really\"",
            "Tigh said I can solo pass this",
            // other words
            "I think Tigh is a Cylon", "He is human", "I'll add something", "I'll add 0 high", "I'll add 1 high, 1 high",
            "I'll add 2 cards", "I'll add 1 high or 2 low", "I'll play a card", "I'll play Repair", "I can solo pass",
            "I can solo pass this if somebody plays Strategic Planning", "I can solo pass this if somebody helps",
            "Give me an Executive Order: I'll use the Brig", "Give me an Executive Order: I'll be nice",
            "", "?!", "{character} is human"})
    void whatMeansSomethingElseIsNoLine(String text) {
        assertEquals(List.of(), read(text));
    }

    @Test
    void aPromiseNamesOnlyTheLocationsAHumanGoesToForTheirAction() {
        assertTrue(LineText.LOCATIONS.containsAll(List.of(Location.COMMAND, Location.PRESS_ROOM, Location.ENGINE_ROOM,
                Location.CAPTAINS_CABIN, Location.HYBRID_TANK, Location.RESISTANCE_HQ)));
        assertTrue(LineText.LOCATIONS.stream().noneMatch(location -> location.isSpaceLocation()
                || location.isCylonLocation() || location.isHazardousLocation()));
    }
}
