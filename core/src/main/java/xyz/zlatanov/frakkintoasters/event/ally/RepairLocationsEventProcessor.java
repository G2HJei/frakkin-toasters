package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;

import java.util.HashSet;

public class RepairLocationsEventProcessor extends EventProcessor<RepairLocationsEvent> {

    @Override
    protected boolean isValid() {
        val galactica = game.boards().galactica();
        return event.locations() != null && !event.locations().isEmpty() && event.locations().size() <= 2
                && new HashSet<>(event.locations()).size() == event.locations().size()
                && event.locations().stream().allMatch(location -> location != null
                && LocationsArea.GALACTICA.locations().contains(location) && galactica.isDamaged(location));
    }

    @Override
    public Followup process() {
        event.locations().forEach(location -> ops.galactica().repairLocation(location));
        return Followup.NONE;
    }
}
