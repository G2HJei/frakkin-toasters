package xyz.zlatanov.frakkintoasters.event.mission;

import xyz.zlatanov.frakkintoasters.event.Event;

// The jump's step 3 (rule 12.1.1): the card on "Active Mission" leaves it, and the "Bridge" can be activated again.
public record RemoveMissionCardEvent() implements Event {
}
