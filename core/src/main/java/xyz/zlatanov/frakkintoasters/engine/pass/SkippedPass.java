package xyz.zlatanov.frakkintoasters.engine.pass;

import java.util.List;

/**
 * @param toggles the toggle that skips each offer: its most specific one that doesn't ask, which a "Pass once" it is
 *                uses up
 */
public record SkippedPass(PassOffer offer, List<String> toggles) {

    public SkippedPass {
        toggles = List.copyOf(toggles);
    }
}
