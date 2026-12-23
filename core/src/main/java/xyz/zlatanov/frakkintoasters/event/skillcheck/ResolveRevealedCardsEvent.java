package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.Event;

// After "Human Delusion", which may have added cards to the revealed ones: "Quick Fix", the skill check abilities, the
// "consequence" and the total strength. Queued only when "Caprica" Six is asked.
public record ResolveRevealedCardsEvent() implements Event {
}
