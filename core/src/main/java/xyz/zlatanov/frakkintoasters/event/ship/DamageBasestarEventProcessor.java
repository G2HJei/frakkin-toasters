package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.CRITICAL_HIT;

public class DamageBasestarEventProcessor extends EventProcessor<DamageBasestarEvent> {

    private static final int DAMAGE_TO_DESTROY = 3;
    private static final int PERSONNEL_TRAUMA  = 2;

    @Override
    public Followup process() {
        if (basestar().isEmpty()) {
            return NONE; // the first of two damages destroyed it, e.g. at "Pegasus CIC"
        }
        val area = galacticaBoard.locate(basestar().orElseThrow());
        ops.ship(event.basestarId()).damage();
        val basestar = basestar().orElseThrow();
        val destroyed = damage(basestar) >= DAMAGE_TO_DESTROY;
        val effect = effect(basestar.damage().getLast(), area);
        if (effect != NONE) {
            // an alternate token resolves as it is attached, before a third damage destroys the basestar (choices.md)
            return destroyed ? all(effect, single(new DestroyBasestarEvent(event.basestarId()))) : effect;
        }
        return destroyed ? DestroyBasestarEventProcessor.destroy(ops, event.basestarId()) : NONE;
    }

    // The Ionian Nebula's two tokens with an effect (rule A2.5.10). The attacking player is the one acting: nobody
    // attacks at "Derelict Basestar", so its current player picks (choices.md).
    private Followup effect(BasestarDamage token, Location area) {
        return switch (token) {
            case COLLATERAL_DAMAGE -> CollateralDamageEventProcessor.offer(game, game.actingPlayer().number(), area);
            case DAMAGE_TO_PERSONNEL -> damageToPersonnel();
            case STRUCTURAL_DAMAGE, DISABLED_WEAPONS, DISABLED_HANGAR_BAY, CRITICAL_HIT -> NONE;
        };
    }

    // Each Cylon player draws 2 trauma tokens, from the current player on.
    private Followup damageToPersonnel() {
        val draws = playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(player -> !player.isHuman())
                .map(PlayerView::number)
                .filter(number -> DrawTraumaEventProcessor.hasTrauma(game, number))
                .map(number -> new DrawTraumaEvent(number, PERSONNEL_TRAUMA))
                .toArray(DrawTraumaEvent[]::new);
        return draws.length == 0 ? NONE : all(draws);
    }

    private Optional<BasestarView> basestar() {
        return galacticaBoard.shipsInSpace(BasestarView.class).stream()
                .filter(basestar -> basestar.id() == event.basestarId())
                .findFirst();
    }

    private static int damage(BasestarView basestar) {
        val tokens = basestar.damage();
        return tokens.size() + (tokens.contains(CRITICAL_HIT) ? 1 : 0); // a critical hit counts as two (rule 11.7.3)
    }
}
