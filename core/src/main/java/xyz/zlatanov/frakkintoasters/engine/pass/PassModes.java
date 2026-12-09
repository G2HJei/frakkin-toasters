package xyz.zlatanov.frakkintoasters.engine.pass;

import lombok.val;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.ASK;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.PASS_ONCE;

/**
 * A player's auto-pass toggles ({@link PassToggles}), each with its mode. A toggle that isn't there asks, so an "Ask"
 * is never kept, nor a mode its toggle doesn't take: two equal settings are equal maps.
 */
public record PassModes(Map<String, PassMode> modes) {

    public static final PassModes NONE = new PassModes(Map.of());

    public PassModes {
        val kept = new HashMap<String, PassMode>();
        modes.forEach((toggle, mode) -> {
            if (mode != null && mode != ASK && PassToggles.allows(toggle, mode)) {
                kept.put(toggle, mode);
            }
        });
        modes = Map.copyOf(kept);
    }

    public PassMode modeOf(String toggle) {
        return modes.getOrDefault(toggle, ASK);
    }

    public boolean isEmpty() {
        return modes.isEmpty();
    }

    /**
     * @return without these toggles' "Pass once": they passed for the player, or their check ended, and ask again
     */
    public PassModes usedUp(Collection<String> toggles) {
        val left = new HashMap<>(modes);
        toggles.stream().filter(toggle -> modeOf(toggle) == PASS_ONCE).forEach(left::remove);
        return new PassModes(left);
    }
}
