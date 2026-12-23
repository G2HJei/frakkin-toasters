package xyz.zlatanov.frakkintoasters.event.action.quorum;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyHeavyRaiderEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

import static java.util.stream.Collectors.toSet;
import static xyz.zlatanov.frakkintoasters.event.DestroyRaidersEventProcessor.destroyRaidersIn;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

public class CivilianSelfDefenseEventProcessor extends QuorumCardEventProcessor<CivilianSelfDefenseEvent> {

    private static final int RAIDERS = 3;

    public static boolean canPlay(GameView game) {
        return !game.galacticaAway() && !civilianShipAreas(game).isEmpty(); // rule 14.4
    }

    @Override
    public QuorumCard card() {
        return QuorumCard.CIVILIAN_SELF_DEFENSE;
    }

    @Override
    protected boolean isValidPlay() {
        val area = civilianShipArea(game, event.civilianShipId());
        if (!canPlay(game) || area.isEmpty()) {
            return false;
        }
        // "You must choose a legal target if able" (Corey Konieczka in the BoardGameGeek FAQ)
        return event.target() == null
                ? civilianShipAreas(game).stream().noneMatch(this::hasTarget)
                : (event.target() == RAIDER || event.target() == HEAVY_RAIDER)
                && !galacticaBoard.shipsIn(area.get(), event.target().shipClass()).isEmpty();
    }

    @Override
    protected Followup resolve() {
        val area = civilianShipArea(game, event.civilianShipId()).orElseThrow();
        val destroy = switch (event.target()) {
            case null -> NONE;
            case RAIDER -> destroyRaidersIn(game, area, RAIDERS);
            default -> single(new DestroyHeavyRaiderEvent(galacticaBoard.shipsIn(area, HeavyRaider.class).stream()
                    .map(Ship::id)
                    .min(Comparator.naturalOrder())
                    .orElseThrow()));
        };
        return allOf(destroy, rollDie(player.number(), CivilianSelfDefenseResultEventProcessor.ROLL_FOR,
                new CivilianSelfDefenseResultEvent(event.civilianShipId())));
    }

    private boolean hasTarget(Location area) {
        return !galacticaBoard.shipsIn(area, Raider.class).isEmpty() || !galacticaBoard.shipsIn(area, HeavyRaider.class).isEmpty();
    }

    private static Set<Location> civilianShipAreas(GameView game) {
        return game.boards().galactica().shipsInSpace().entrySet().stream()
                .filter(entry -> entry.getKey() instanceof CivilianShip)
                .map(java.util.Map.Entry::getValue)
                .collect(toSet());
    }

    static Optional<Location> civilianShipArea(GameView game, int shipId) {
        return game.boards().galactica().shipsInSpace().entrySet().stream()
                .filter(entry -> entry.getKey() instanceof CivilianShip && entry.getKey().id() == shipId)
                .map(java.util.Map.Entry::getValue)
                .findFirst();
    }
}
