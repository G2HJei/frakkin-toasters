package xyz.zlatanov.frakkintoasters.event.jump;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent.Risk;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class RiskShipsEventProcessorTest extends EventTestHarness<RiskShipsEvent> {

    @BeforeEach
    void anAdmiral() {
        player(2).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    @Test
    void theAdmiralRollsADieForTheReward() {
        execute(new RiskShipsEvent(2, Risk.ICY_MOON));

        assertFollowup(rollDie(2, new RollFor(RollKind.OTHER, List.of(3), RollSource.ICY_MOON), new RiskResultEvent(Risk.ICY_MOON)));
    }

    // "In order to risk a ship, there must be at least one of the required type of ship in the Reserves." (rule 13.5)
    @Test
    void theShipsHaveToBeInTheReserves() {
        galacticaBoard.reserves().stream()
                .filter(Raptor.class::isInstance)
                .forEach(raptor -> ops.ship(raptor.id()).destroy());

        assertInvalid(new RiskShipsEvent(2, Risk.TYLIUM_PLANET));
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void oneViperIsTooFewToRisk() {
        keepInReserves(1, 0);
        assertInvalid(new RiskShipsEvent(2, Risk.CYLON_REFINERY));
    }

    @Test
    void aViperAndAnAssaultRaptorAreTwoVipers() {
        keepInReserves(1, 1);

        execute(new RiskShipsEvent(2, Risk.CYLON_REFINERY));

        assertFollowup(rollDie(2, new RollFor(RollKind.OTHER, List.of(6), RollSource.CYLON_REFINERY), new RiskResultEvent(Risk.CYLON_REFINERY)));
    }

    private void keepInReserves(int vipers, int assaultRaptors) {
        keepInReserves(Viper.class, vipers);
        keepInReserves(AssaultRaptor.class, assaultRaptors);
    }

    private void keepInReserves(Class<? extends HumanFighter> type, int count) {
        galacticaBoard.reserves().stream().filter(type::isInstance).skip(count).forEach(ship -> ops.ship(ship.id()).destroy());
    }

    @Test
    void onlyTheAdmiralRisksShips() {
        assertInvalid(new RiskShipsEvent(1, Risk.ICY_MOON));
    }
}
