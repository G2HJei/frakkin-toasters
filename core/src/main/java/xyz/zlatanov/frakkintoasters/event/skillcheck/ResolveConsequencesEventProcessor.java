package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.GiveTitlesToNextInLineEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.chooseAnotherPlayerForSickbay;

public class ResolveConsequencesEventProcessor extends EventProcessor<ResolveConsequencesEvent> {

    @Override
    public Followup process() {
        return switch (game.activeSkillCheck().type()) {
            // "The current player chooses another player to send to "Sickbay.""
            case DIVISIVE_BEHAVIOR, IN_THE_RING -> chooseAnotherPlayerForSickbay(game);
            case HAUNTED_BY_THE_PAST -> single(new GiveTitlesToNextInLineEvent(game.turn().currentPlayerNumber()));
            case POWER_FAILURE -> single(new DamageBattlestarEvent());
            case THREAT_OF_SUPER_NOVA -> single(new ActivateCylonBasestarsEvent());
            case FIRE_ALL_MISSILES -> all(new DamageBattlestarEvent(), new DamageBattlestarEvent());
            default -> NONE;
        };
    }
}
