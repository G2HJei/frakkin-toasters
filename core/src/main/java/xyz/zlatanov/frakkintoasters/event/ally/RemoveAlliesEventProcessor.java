package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Set;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval.LOCATION_DAMAGED;

public class RemoveAlliesEventProcessor extends EventProcessor<RemoveAlliesEvent> {

    /**
     * @param damagedBefore Galactica's damaged locations before the effect
     * @return then, followed by the removal of the allies on each location the effect damaged. Then alone under the other
     * objectives, so their followups stay as they were
     */
    public static Followup afterDamage(GameView game, Set<Location> damagedBefore, Followup then) {
        if (game.objective() != ObjectiveCard.IONIAN_NEBULA) {
            return then;
        }
        val removals = new ArrayList<Followup>();
        if (then != NONE) {
            removals.add(then);
        }
        game.boards().galactica().damagedLocations().stream()
                .filter(location -> !damagedBefore.contains(location) && !game.allies().at(location).isEmpty())
                .forEach(location -> removals.add(Followup.single(new RemoveAlliesEvent(location))));
        if (removals.isEmpty()) {
            return NONE;
        }
        return removals.size() == 1 ? removals.getFirst() : all(removals.toArray(Followup[]::new));
    }

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA && event.location() != null
                && !game.allies().at(event.location()).isEmpty();
    }

    // All of them leave first, then each is replaced; a new one may stand in the damaged location (choices.md).
    @Override
    public Followup process() {
        val allies = game.allies().at(event.location());
        allies.forEach(ally -> ops.allies().remove(ally.card(), LOCATION_DAMAGED));
        return all(IntStream.range(0, allies.size()).mapToObj(i -> new ReplaceAllyEvent()).toArray(Event[]::new));
    }
}
