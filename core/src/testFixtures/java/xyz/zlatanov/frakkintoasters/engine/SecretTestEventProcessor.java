package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class SecretTestEventProcessor extends EventProcessor<SecretTestEvent> {

    @Override
    protected boolean isValid() {
        return !event.playsACard() || player.hasMiracleToken();
    }

    @Override
    public Followup process() {
        if (event.playsACard()) {
            ops.player(player.number()).loseMiracleTokens();
        }
        return NONE;
    }
}
