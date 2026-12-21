package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.WATER_SABOTAGED;

class PositionValueTest extends TestHarness {

    private static final PositionValue.Weights WEIGHTS = PositionValue.Weights.DEFAULT;

    @BeforeEach
    void setUp() {
        setUpGame(4);
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, FELIX_GAETA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(HANGAR_DECK, LEE_APOLLO_ADAMA);
    }

    // "Water Sabotaged" fails for 2 food: little at 8, the game at 2.
    @Test
    void theSameFailMattersMoreTheLowerTheResource() {
        val table = EffectTable.standard();
        val fail = table.effect(EffectKey.check(WATER_SABOTAGED, FAIL));
        val pass = table.effect(EffectKey.check(WATER_SABOTAGED, PASS));
        assertEquals(-2, fail.get(Measure.FOOD));

        val atEight = PositionValue.stakes(position(), fail, pass, WEIGHTS);
        galacticaBoard.decreaseFood(galacticaBoard.food() - 2);
        val atTwo = PositionValue.stakes(position(), fail, pass, WEIGHTS);

        assertTrue(atEight < -1 && atEight > -4, "about two resources at 8: " + atEight);
        assertTrue(atTwo < -WEIGHTS.cliff(), "a lost game at 2: " + atTwo);
    }

    @Test
    void aPositionReadsWhatTheProjectionShows() {
        place(GALACTICA_SPACE_1, basestar(), raider(), raider());
        place(GALACTICA_SPACE_2, viper(), civilianShip());
        galacticaBoard.damage(ARMORY);
        player(2).skillCards().addOnTop(new SkillCard(2, CONSOLIDATE_POWER));

        val position = position();

        assertEquals(galacticaBoard.fuel(), position.level(Measure.FUEL));
        assertEquals(1, position.level(Measure.BASESTARS));
        assertEquals(2, position.level(Measure.RAIDERS));
        assertEquals(1, position.level(Measure.GALACTICA_DAMAGE));
        assertEquals(1, position.level(Measure.SKILL_CARDS));
        assertEquals(galacticaBoard.reserves().stream().filter(Viper.class::isInstance).count() + 1,
                position.level(Measure.VIPERS));
        assertEquals(civilianShips.size() + 1, position.level(Measure.CIVILIAN_SHIPS));
        assertEquals(1, position.civiliansInSpace());
    }

    @Test
    void eachResourceIsWorthLessTheMoreThereIs() {
        val levels = new double[]{1, 2, 4, 8, 12};
        for (int i = 1; i < levels.length; i++) {
            val lower = PositionValue.resource(levels[i - 1] + 1, WEIGHTS) - PositionValue.resource(levels[i - 1], WEIGHTS);
            val higher = PositionValue.resource(levels[i] + 1, WEIGHTS) - PositionValue.resource(levels[i], WEIGHTS);
            assertTrue(lower > higher, "a unit at " + levels[i - 1] + " against one at " + levels[i]);
        }
        assertEquals(1, PositionValue.resource(9, WEIGHTS) - PositionValue.resource(8, WEIGHTS), 0.15);
        assertEquals(-WEIGHTS.cliff(), PositionValue.resource(0, WEIGHTS));
    }

    @Test
    void distanceCountsMoreAsTheFinalJumpNears() {
        val early = PositionValue.stakes(at(1), Effect.of(Map.of(Measure.DISTANCE, 1)), WEIGHTS);
        val late = PositionValue.stakes(at(7), Effect.of(Map.of(Measure.DISTANCE, 1)), WEIGHTS);
        assertTrue(late > early);
    }

    // One short of Kobol's 8 the fleet still needs a jump, as it does two short: the seventh unit of distance is worth
    // less than a fuel spent on it, and far less than the sixth.
    @Test
    void theLastUnitShortOfTheFinalJumpCountsLittle() {
        val seventh = PositionValue.stakes(at(6), Effect.of(Map.of(Measure.DISTANCE, 1)), WEIGHTS);
        val fuel = -PositionValue.stakes(at(6), Effect.of(Map.of(Measure.FUEL, -1)), WEIGHTS);
        val sixth = PositionValue.stakes(at(5), Effect.of(Map.of(Measure.DISTANCE, 1)), WEIGHTS);

        assertTrue(seventh < fuel, seventh + " against a fuel's " + fuel);
        assertTrue(seventh < sixth / 2, seventh + " against the sixth's " + sixth);
    }

    // Twelve Locked ships would take more population than the fleet has: one prepared still counts, as the curve is
    // flat past the cliff.
    @Test
    void aPreparedShipCountsWhenTheStacksWouldCostTheGame() {
        val occupied = new Position.Occupation(NewCapricaStep.OCCUPIED, 12, 0, 0, 0, 0, 0);
        val position = Position.of(ObjectiveCard.NEW_CAPRICA, Effect.of(Map.of(Measure.FUEL, 6, Measure.FOOD, 6,
                Measure.MORALE, 6, Measure.POPULATION, 6, Measure.DISTANCE, 7)));
        assertTrue(position.plus(PositionValue.leftBehind(position.with(occupied))).level(Measure.POPULATION) < 0);

        val locked = PositionValue.value(position.with(occupied), WEIGHTS);
        val prepared = PositionValue.value(position.with(occupied.withShips(11, 1)), WEIGHTS);
        assertTrue(prepared > locked + 0.1, prepared + " against " + locked);
        assertTrue(PositionValue.value(position, WEIGHTS) > prepared, "what stays behind costs");
    }

    @Test
    void nothingStaysBehindOutsideThePhase() {
        assertNull(position().occupation());
        assertTrue(PositionValue.leftBehind(position()).isNone());
    }

    private static Position at(int distance) {
        return Position.of(ObjectiveCard.KOBOL, Effect.of(Map.of(Measure.FUEL, 8, Measure.FOOD, 8, Measure.MORALE, 8,
                Measure.POPULATION, 8, Measure.DISTANCE, distance)));
    }

    private Position position() {
        return Position.of(GameProjection.of(game, Optional.empty(), Viewer.player(1)));
    }
}
