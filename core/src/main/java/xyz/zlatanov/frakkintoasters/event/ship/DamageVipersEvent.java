package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.Event;

// Damage vipers in space areas, in the "Reserves", or in either, e.g. "Damage 2 vipers in space areas."
//
// @param chooser the player the card names to choose the vipers, e.g. the CAG for "Training a Rookie"; null for the player
//                taking an action, or the current player when nobody is (rule 11.3.2.2)
public record DamageVipersEvent(int count, Area area, Integer chooser) implements Event {

    public DamageVipersEvent(int count, Area area) {
        this(count, area, null);
    }

    public enum Area {
        SPACE,
        RESERVES,
        SPACE_OR_RESERVES,
        // either, without the assault raptors: the card moves the vipers to the "Damaged Vipers" box ("Training a Rookie")
        VIPERS_ONLY,
        // only the vipers in space nobody pilots (Samuel T. Anders' lower result)
        UNMANNED_SPACE
    }
}
