package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.Centurion;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;

public interface GalacticaBoardView extends BattlestarBoardView, SpaceLocationsBoardView {

    List<Location> VIPER_LAUNCH_SPACES = List.of(GALACTICA_SPACE_2, GALACTICA_SPACE_4);

    /**
     * @return whether the Cylon Locations overlay shows its "Hub Destroyed" side (rule 9.5.1)
     */
    boolean hubDestroyed();

    int fuel();

    int food();

    int morale();

    int population();

    default int level(Resource resource) {
        return switch (resource) {
            case FUEL -> fuel();
            case FOOD -> food();
            case MORALE -> morale();
            case POPULATION -> population();
        };
    }

    JumpPreparation jumpPreparation();

    Set<Ship> reserves();

    Set<Viper> damagedShips();

    /**
     * The ships the humans haven't built yet: the assault raptors a "Raptor Specialist" can build (rule 11.3.2.1).
     */
    Set<Ship> supply();

    Map<Centurion, BoardingParty> boardingPartyTrack();

    Optional<HumanFighterView> pilotedFighter(Character character);
}
