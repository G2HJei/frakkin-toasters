package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterOccupationForcesAttacked;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesResultEventProcessor.ROLL_FOR;

public class AttackOccupationForcesEventProcessor extends EventProcessor<AttackOccupationForcesEvent> {

    public static boolean canAttack(GameView game, PlayerView player) {
        return player.isHuman() && game.locate(player.character())
                .filter(location -> game.boards().newCaprica().occupationForces(location) > 0)
                .isPresent();
    }

    @Override
    protected boolean isValid() {
        return canAttack(game, player);
    }

    @Override
    public Followup process() {
        return rollDie(new BeforeDieRoll(ROLL_FOR, player.number()), new AfterOccupationForcesAttacked(),
                new AttackOccupationForcesResultEvent(player.number(), game.locate(player.character()).orElseThrow()));
    }
}
