package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CylonFleetEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HubDestroyedEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.TacticalPlotEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.DatastreamEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.RaiderBayEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.cylon.ResurrectionShipEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PressRoomEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.QuorumChamberEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.galactica.*;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.ActionCosts;
import xyz.zlatanov.frakkintoasters.event.character.CharacterBans;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.BreedersCanyonEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.OccupationAuthorityEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ResistanceHqEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardCylonEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.actsByResolute;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.REBEL_BASESTAR;

public interface LocationEvent extends ActionEvent {

    Location location();

    /**
     * The Action step asks for a location action only then, so the decision always has a legal answer.
     */
    static boolean canAct(GameView game, PlayerView player) {
        return game.locate(player.character()).filter(location -> canAct(game, player, location)).isPresent();
    }

    static boolean canAct(GameView game, PlayerView player, Location location) {
        return canAct(game, player, location, actsByResolute(game, player));
    }

    /**
     * @param eitherSide whether he may take a New Caprica location's action of the other side, as "Resolute" lets (FAQ)
     */
    static boolean canAct(GameView game, PlayerView player, Location location, boolean eitherSide) {
        // Characters may move into a damaged location, but may not use its action (rule 11.7.2.2).
        if (game.boards().galactica().isDamaged(location) || game.boards().pegasus().isDamaged(location)) {
            return false;
        }
        if (game.isDestroyed(location)) {
            return false; // nobody is left there after "Bomb on Colonial One", and nobody can come back (rule 9.4)
        }
        return canActIgnoringDamage(game, player, location, eitherSide);
    }

    /**
     * @return whether the player can take the action of the location by its own rules, damaged or not, e.g. through an
     * "Unorthodox Plan"
     */
    static boolean canActIgnoringDamage(GameView game, PlayerView player, Location location) {
        return canActIgnoringDamage(game, player, location, actsByResolute(game, player));
    }

    private static boolean canActIgnoringDamage(GameView game, PlayerView player, Location location, boolean eitherSide) {
        if (!game.inPlay(location)) {
            return false; // e.g. the "Resurrection Ship" once the hub is destroyed
        }
        if (game.galacticaAway() && location.area() != NEW_CAPRICA) {
            return false; // nobody is elsewhere, and no ability acts there from afar (FAQ)
        }
        if (location.area() == REBEL_BASESTAR && !CharacterMoves.onTheBasestarsSide(game, player)) {
            return false; // the other side may stand there, after another "Cylon Civil War", but not act (rule 9.10.1)
        }
        if (!CharacterBans.canActivate(game, player, location) || !ActionCosts.canPayLocationCost(game, player, location)) {
            return false;
        }
        // rule 9.8.1
        val humanAction = eitherSide || player.isHuman();
        val cylonAction = eitherSide || !player.isHuman();
        return switch (location) {
            case ADMIRALS_QUARTERS -> AdmiralsQuartersEventProcessor.canAct(game);
            case ARMORY -> ArmoryEventProcessor.canAct(game);
            case FTL_CONTROL -> FTLControlEventProcessor.canAct(game);
            case HANGAR_DECK -> HangarDeckEventProcessor.canAct(game, player);
            case RESEARCH_LAB -> ResearchLabEventProcessor.canAct(game);
            case WEAPONS_CONTROL -> WeaponsControlEventProcessor.canAct(game);
            case PRESS_ROOM -> PressRoomEventProcessor.canAct(game, player);
            case QUORUM_CHAMBER -> QuorumChamberEventProcessor.canAct(game, player);
            case PEGASUS_CIC -> PegasusCicEventProcessor.canAct(game);
            case ENGINE_ROOM -> EngineRoomEventProcessor.canAct(player);
            case AIRLOCK -> AirlockEventProcessor.canAct(game);
            case CYLON_FLEET -> CylonFleetEventProcessor.canAct(game);
            case RESURRECTION_SHIP -> ResurrectionShipEventProcessor.canAct(game);
            case HUB_DESTROYED -> HubDestroyedEventProcessor.canAct(player);
            case HYBRID_TANK -> HybridTankEventProcessor.canAct(game, player);
            case DATASTREAM -> DatastreamEventProcessor.canAct(game, player);
            case RAIDER_BAY -> RaiderBayEventProcessor.canAct(game, player);
            case BRIDGE -> BridgeEventProcessor.canAct(game, player);
            case TACTICAL_PLOT -> TacticalPlotEventProcessor.canAct(game, player);
            case CAPTAINS_CABIN -> CaptainsCabinEventProcessor.canAct(game, player);
            case COMMAND, COMMUNICATIONS, PRESIDENTS_OFFICE, MAIN_BATTERIES, CAPRICA, HUMAN_FLEET,
                 BASESTAR_BRIDGE, BRIG, DETENTION, ADMINISTRATION -> true;
            case RESISTANCE_HQ -> humanAction && ResistanceHqEventProcessor.canAct(game, player);
            case OCCUPATION_AUTHORITY -> cylonAction || humanAction && OccupationAuthorityEventProcessor.canAct(game, player);
            case BREEDERS_CANYON -> cylonAction || humanAction && BreedersCanyonEventProcessor.canAct(game);
            case SHIPYARD -> cylonAction && ShipyardCylonEventProcessor.canAct(game)
                    || humanAction && ShipyardEventProcessor.canAct(game);
            // No action.
            case SICKBAY, MEDICAL_CENTER -> false;
            case GALACTICA_SPACE_3, GALACTICA_SPACE_1, GALACTICA_SPACE_2, GALACTICA_SPACE_4,
                 GALACTICA_SPACE_7_8, GALACTICA_SPACE_5_6, CYLON_FLEET_SPACE_1, CYLON_FLEET_SPACE_2,
                 CYLON_FLEET_SPACE_3, CYLON_FLEET_SPACE_4, CYLON_FLEET_SPACE_5_6, CYLON_FLEET_SPACE_7_8 -> false;
        };
    }
}
