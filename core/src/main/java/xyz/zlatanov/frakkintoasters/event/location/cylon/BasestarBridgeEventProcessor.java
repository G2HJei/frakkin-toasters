package xyz.zlatanov.frakkintoasters.event.location.cylon;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;

import java.util.Arrays;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;

public class BasestarBridgeEventProcessor extends LocationActionProcessor<BasestarBridgeEvent> {

    @Override
    protected boolean isValidAction() {
        return event.firstAbility() != null;
    }

    // "he chooses two of the four listed abilities to resolve, one at a time. Note that he may only resolve each ability
    // once per activation of the location." (rule 9.7) "You choose both actions at the same time and then resolve them one
    // at a time" (Tim Uren in the BoardGameGeek FAQ), so he picks the second before the first resolves.
    @Override
    protected Followup act() {
        val playerNumber = player.number();
        val first = event.firstAbility();
        return one(Arrays.stream(BasestarBridgeAbility.values())
                .filter(second -> second != first)
                .map(second -> all(new BasestarBridgeAbilityEvent(playerNumber, first), new BasestarBridgeAbilityEvent(playerNumber, second)))
                .toArray(Followup[]::new));
    }
}
