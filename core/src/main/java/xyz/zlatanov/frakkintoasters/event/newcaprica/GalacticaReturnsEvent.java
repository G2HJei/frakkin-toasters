package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Event;

// The fleet marker reached "Auto Jump" while Galactica was away: it jumps back into New Caprica's orbit (rule 14.5).
public record GalacticaReturnsEvent() implements Event {
}
