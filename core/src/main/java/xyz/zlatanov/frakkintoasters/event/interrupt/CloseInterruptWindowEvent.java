package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;

/**
 * @param abilitiesNext the window asked for its cards alone, so the character abilities for its die roll are asked for
 *                      once they have resolved ({@code OpenRollAbilityWindowEvent})
 */
public record CloseInterruptWindowEvent(boolean abilitiesNext) implements Event {

    public CloseInterruptWindowEvent() {
        this(false);
    }
}
