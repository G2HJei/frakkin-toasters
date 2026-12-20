package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Event;

// Destroys the top Locked ship, else the top Prepared one, else nothing (rule 8.6.1.2). What it carried is lost.
public record DestroyStackedShipEvent() implements Event {
}
