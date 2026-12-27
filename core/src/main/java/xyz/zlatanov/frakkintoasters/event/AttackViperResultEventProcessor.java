package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.AttackTable.Effect;
import xyz.zlatanov.frakkintoasters.event.character.CharacterPenalties;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import static xyz.zlatanov.frakkintoasters.event.AttackTable.Effect.DAMAGED;
import static xyz.zlatanov.frakkintoasters.event.AttackTable.Effect.DESTROYED;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;

public class AttackViperResultEventProcessor extends EventProcessor<AttackViperResultEvent> {

    static final int ROLL_TO_DESTROY                  = 8;
    static final int LOWEST_ROLL_TO_DESTROY_A_RAPTOR  = 7;
    static final int LOWEST_ROLL_TO_DAMAGE_A_VIPER    = 5;
    static final int LOWEST_ROLL_TO_DAMAGE_A_MARK_VII = 6;

    @Override
    protected boolean isValid() {
        return galacticaBoard.shipsInSpace(HumanFighterView.class).stream().anyMatch(s -> s.id() == event.humanFighterId());
    }

    @Override
    public Followup process() {
        val effect = effect(game, event.humanFighterId(), game.turn().dieRoll().result());
        if (effect == DESTROYED) {
            ops.ship(event.humanFighterId()).destroy();
        } else if (effect == DAMAGED) {
            ops.ship(event.humanFighterId()).damage();
        }
        return Followup.NONE;
    }

    public static RollFor rollFor(GameView game, int humanFighterId) {
        return RollFor.of(RAIDER_ATTACK, result -> effect(game, humanFighterId, result));
    }

    /**
     * @return whether a roll that only damages other vipers destroys this one ("Forced to Eject")
     */
    public static boolean isForcedToEject(GameView game, int humanFighterId, int result) {
        return result < ROLL_TO_DESTROY && CharacterPenalties.destroyedInsteadOfDamaged(game, humanFighterId);
    }

    // null for a miss
    private static Effect effect(GameView game, int humanFighterId, int result) {
        val fighter = game.boards().galactica().shipInSpace(humanFighterId, HumanFighterView.class);
        if (fighter instanceof AssaultRaptor) {
            return result >= LOWEST_ROLL_TO_DESTROY_A_RAPTOR ? DESTROYED : null; // assault raptors can't be damaged
        }
        if (result >= ROLL_TO_DESTROY) {
            return DESTROYED;
        }
        if (result < (fighter instanceof ViperMarkVII ? LOWEST_ROLL_TO_DAMAGE_A_MARK_VII : LOWEST_ROLL_TO_DAMAGE_A_VIPER)) {
            return null;
        }
        // "Forced to Eject": Brendan "Hot Dog" Costanza's viper is destroyed instead.
        return CharacterPenalties.destroyedInsteadOfDamaged(game, humanFighterId) ? DESTROYED : DAMAGED;
    }
}
