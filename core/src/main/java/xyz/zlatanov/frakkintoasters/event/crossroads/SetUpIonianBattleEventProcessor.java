package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.jump.ResetJumpPreparationEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.crossroads.PlaceBattleShipsEventProcessor.placeBattle;

public class SetUpIonianBattleEventProcessor extends EventProcessor<SetUpIonianBattleEvent> {

    @Override
    public Followup process() {
        return allOf(placeBattle(game, ops), single(new ResetJumpPreparationEvent())); // the fleet marker back to the start
    }
}
