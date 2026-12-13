package xyz.zlatanov.frakkintoasters.event.location.cylon;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbility.GALACTICA_DAMAGE;
import static xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbility.JUMP_OR_PURSUIT;

public class BasestarBridgeAbilityResultEventProcessor extends EventProcessor<BasestarBridgeAbilityResultEvent> {

    private static final int HIGHEST_ROLL_FOR_JUMP = 3;

    /**
     * @param ability one that rolls: the jump track or the pursuit track, or Galactica's damage below the raiders' count
     */
    public static RollFor rollFor(GameView game, BasestarBridgeAbility ability) {
        if (ability == JUMP_OR_PURSUIT) {
            return RollFor.of(RollSource.BASESTAR_BRIDGE_JUMP_OR_PURSUIT, roll -> roll <= HIGHEST_ROLL_FOR_JUMP);
        }
        val raiders = game.boards().galactica().shipsInSpace(Raider.class).size();
        return RollFor.of(RollSource.BASESTAR_BRIDGE_GALACTICA_DAMAGE, roll -> damages(roll, raiders));
    }

    private static boolean damages(int roll, int raiders) {
        return roll < raiders;
    }

    @Override
    protected boolean isValid() {
        return event.ability() == JUMP_OR_PURSUIT || event.ability() == GALACTICA_DAMAGE;
    }

    @Override
    public Followup process() {
        val roll = game.turn().dieRoll().result();
        return switch (event.ability()) {
            case JUMP_OR_PURSUIT -> roll <= HIGHEST_ROLL_FOR_JUMP
                    ? single(new DecreaseJumpPreparationEvent())
                    : single(new AdvancePursuitTrackEvent());
            case GALACTICA_DAMAGE -> galacticaDamage(roll);
            default -> throw new FrakCallTheAdmiralException("No die roll for " + event.ability());
        };
    }

    private Followup galacticaDamage(int roll) {
        if (!damages(roll, galacticaBoard.shipsInSpace(Raider.class).size())) {
            return NONE;
        }
        // The lost resource tokens leave the game, so the pile may hold a single token: that one is the damage.
        if (game.decks().deck(DeckId.GALACTICA_DAMAGE).size() < 2) {
            return single(new DamageGalacticaEvent());
        }
        val tokens = ops.galactica().drawDamage(2);
        val playerNumber = player.number();
        return one(
                // The token that isn't resolved goes back to the pile.
                new ChooseGalacticaDamageEvent(playerNumber, tokens.get(0), tokens.get(1)),
                new ChooseGalacticaDamageEvent(playerNumber, tokens.get(1), tokens.get(0)));
    }
}
