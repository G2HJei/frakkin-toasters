package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.List;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.RESERVES;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.SPACE;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.UNMANNED_SPACE;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.VIPERS_ONLY;

public class DamageVipersEventProcessor extends EventProcessor<DamageVipersEvent> {

    @Override
    public Followup process() {
        val candidates = candidates(game, event.area());
        if (event.count() <= 0 || candidates.isEmpty()) {
            return NONE;
        }
        // One viper at a time. Unless the card names him, the player taking an action chooses, the current player when
        // nobody is (rule 11.3.2.2).
        int chooser = event.chooser() != null ? event.chooser() : game.actingPlayer().number();
        val options = AlikeShips.firstOfEachKind(game, candidates).stream()
                .map(fighter -> new DamageChosenViperEvent(chooser, fighter.id()))
                .toArray(Event[]::new);
        val rest = new DamageVipersEvent(event.count() - 1, event.area(), event.chooser());
        return all(one(options), single(rest));
    }

    /**
     * @return the fighters a "damage vipers" effect can pick in the area: vipers and Mark VIIs, and assault raptors, which
     * count as vipers (rule 11.3.2.2), but can't go to the "Damaged Vipers" box. The "Reserves" first, then space, whose
     * ships nothing touches while Galactica is away (rule 14.4)
     */
    public static List<HumanFighterView> candidates(GameView game, DamageVipersEvent.Area area) {
        val galactica = game.boards().galactica();
        Stream<HumanFighterView> inReserves = area == SPACE || area == UNMANNED_SPACE ? Stream.empty() : galactica.reserves().stream()
                .filter(HumanFighterView.class::isInstance)
                .map(HumanFighterView.class::cast);
        Stream<HumanFighterView> inSpace = area == RESERVES || game.galacticaAway() ? Stream.empty()
                : galactica.shipsInSpace(HumanFighterView.class).stream();
        return Stream.concat(inReserves, inSpace)
                .filter(fighter -> fighter instanceof Viper
                        || fighter instanceof AssaultRaptor && area != UNMANNED_SPACE && area != VIPERS_ONLY)
                .filter(fighter -> area != UNMANNED_SPACE || fighter.pilot() == null)
                .toList();
    }
}
