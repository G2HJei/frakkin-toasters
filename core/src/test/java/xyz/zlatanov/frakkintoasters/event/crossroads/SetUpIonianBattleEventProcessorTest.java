package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;

class SetUpIonianBattleEventProcessorTest extends EventTestHarness<SetUpIonianBattleEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(3).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, LEE_APOLLO_ADAMA);
    }

    // The 4 vipers come from the "Reserves", so Lee "Apollo" Adama's "Alert Viper Pilot" may put him in one of them,
    // and his action comes at once, before the fleet marker goes back to the start (ruling 8, rule 15.2).
    @Test
    void apolloMayPilotABattleViperBeforeTheReset() {
        execute(new SetUpIonianBattleEvent());

        assertEquals(2, galacticaBoard.shipsIn(GALACTICA_SPACE_2, Viper.class).size());
        assertEquals(2, galacticaBoard.shipsIn(GALACTICA_SPACE_4, Viper.class).size());
        val launched = galacticaBoard.shipsInSpace(Viper.class).stream().map(Ship::id).sorted().toList();
        assertFollowup(all(new OfferAlertViperPilotEvent(launched), new ResetJumpPreparationEvent()));
    }
}
