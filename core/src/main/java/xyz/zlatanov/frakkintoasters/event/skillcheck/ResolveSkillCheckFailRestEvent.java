package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.Event;

// The rest of the active skill check's fail, built once its morale loss is done, because that may execute "Emotionally
// Fragile" Dee: her titles pass on, and her player has a new character or is a revealed Cylon. The effect is in
// SkillCheckResultFollowups, with the rest of the card.
public record ResolveSkillCheckFailRestEvent() implements Event {
}
