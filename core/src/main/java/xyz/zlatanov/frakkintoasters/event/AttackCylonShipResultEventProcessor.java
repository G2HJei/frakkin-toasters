package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBasestarEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import static xyz.zlatanov.frakkintoasters.event.AttackCylonShipEventProcessor.canAttack;
import static xyz.zlatanov.frakkintoasters.event.AttackCylonShipEventProcessor.fighter;
import static xyz.zlatanov.frakkintoasters.event.DestroyRaidersEventProcessor.destroyRaidersIn;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.STRUCTURAL_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;

public class AttackCylonShipResultEventProcessor extends EventProcessor<AttackCylonShipResultEvent> {

    static final int LOWEST_ROLL_TO_DESTROY_A_RAIDER       = 3;
    static final int LOWEST_ROLL_TO_DESTROY_A_HEAVY_RAIDER = 7;
    static final int LOWEST_ROLL_TO_DAMAGE_WITH_GALACTICA  = 5;
    static final int LOWEST_ROLL_TO_DAMAGE_WITH_A_RAPTOR   = 7;
    static final int LOWEST_ROLL_TO_DAMAGE_WITH_A_VIPER    = 8;
    static final int STRUCTURAL_DAMAGE_BONUS               = 2;

    // It is queued before the roll, so what the roll's cards and abilities did may have taken the fighter or its
    // target away, e.g. "Hotshot"'s discard drew a second Mutiny Card and sent the pilot to the "Brig".
    @Override
    protected boolean isValid() {
        return true;
    }

    @Override
    public Followup process() {
        if (!canAttack(game, event.humanFighterId(), event.cylonShipId())) {
            return NONE; // the attack is gone with its fighter or its target
        }
        val dieRoll = game.turn().dieRoll();
        val target = galacticaBoard.shipInSpace(event.cylonShipId(), Ship.class);
        if (dieRoll.cards().contains(BEST_OF_THE_BEST)) {
            return destroyRaidersIn(game, galacticaBoard.locate(target), dieRoll.result());
        }
        // "Hotshot" and "Longshot" are no die roll, so "Structural Damage" adds nothing to them (Corey Konieczka in the
        // BoardGameGeek FAQ; rule A2.1.1.13).
        val bonus = dieRoll.fixed() ? 0 : bonusAgainst(target);
        if (!hits(game, event.humanFighterId(), target, dieRoll.result() + bonus)) {
            return NONE;
        }
        if (target instanceof BasestarView basestar) {
            return single(new DamageBasestarEvent(basestar.id()));
        }
        ops.ship(event.cylonShipId()).destroy();
        return NONE;
    }

    public static RollFor rollFor(GameView game, Integer humanFighterId, int cylonShipId) {
        val target = game.boards().galactica().shipInSpace(cylonShipId, Ship.class);
        val kind = switch (target) {
            case Raider ignored -> RollKind.ATTACK_ON_RAIDER;
            case HeavyRaider ignored -> RollKind.ATTACK_ON_HEAVY_RAIDER;
            case BasestarView ignored -> RollKind.ATTACK_ON_BASESTAR;
            default -> throw new FrakCallTheAdmiralException("Not a Cylon ship: " + target);
        };
        return RollFor.of(kind, result -> hits(game, humanFighterId, target, result + bonusAgainst(target)));
    }

    // "Structural Damage": "all attacks against the basestar gain +2 to their die rolls", "Pegasus CIC"'s too (Corey
    // Konieczka in the BoardGameGeek FAQ)
    public static int bonusAgainst(Ship target) {
        return target instanceof BasestarView basestar && basestar.damage().contains(STRUCTURAL_DAMAGE) ? STRUCTURAL_DAMAGE_BONUS : 0;
    }

    // a hit destroys a raider or a heavy raider, and damages a basestar
    private static boolean hits(GameView game, Integer humanFighterId, Ship target, int result) {
        return switch (target) {
            case Raider ignored -> result >= LOWEST_ROLL_TO_DESTROY_A_RAIDER;
            case HeavyRaider ignored -> result >= LOWEST_ROLL_TO_DESTROY_A_HEAVY_RAIDER;
            case BasestarView ignored -> result >= fighter(game, humanFighterId)
                    .map(AttackCylonShipResultEventProcessor::lowestRollToDamage)
                    .orElse(LOWEST_ROLL_TO_DAMAGE_WITH_GALACTICA);
            default -> throw new FrakCallTheAdmiralException("Not a Cylon ship: " + target);
        };
    }

    private static int lowestRollToDamage(HumanFighterView fighter) {
        return fighter instanceof AssaultRaptor ? LOWEST_ROLL_TO_DAMAGE_WITH_A_RAPTOR : LOWEST_ROLL_TO_DAMAGE_WITH_A_VIPER;
    }
}
