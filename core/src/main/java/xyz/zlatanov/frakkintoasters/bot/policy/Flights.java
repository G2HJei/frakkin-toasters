package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.ArrayList;
import java.util.List;

/**
 * What each fighter in space goes for: a Cylon ship to attack or a civilian ship to escort, each fighter another one, the
 * pair worth most first. A launch and a move are worth what they add to that plan, so the activations after them follow
 * it. The bot keeps no plan between its answers: it makes the same one again from the board.
 */
final class Flights {

    // a target is worth this much of itself for each area on the way
    private static final double AWAY  = 0.7;
    // and this much of it is left for the activation that deals with it, which the launch or move isn't yet
    private static final double AHEAD = 0.8;
    /**
     * How much more the civilian ship in most danger counts for a pilot, who acts for it every turn.
     */
    static final double         PILOT = 2;

    // id null for a fighter not launched yet
    private record Fighter(Integer id, Location area, boolean piloted) {
    }

    private record Target(Location area, double worth, boolean mostEndangered) {
    }

    private final Board         board;
    private final List<Fighter> fighters = new ArrayList<>();
    private final List<Target>  targets  = new ArrayList<>();
    private final double        now;

    Flights(Board board, List<ShipProjection> ships) {
        this.board = board;
        for (val ship : ships) {
            if (ship.location() == null || !ship.location().isSpaceLocation()) {
                continue;
            }
            if (Board.FIGHTERS.contains(ship.type())) {
                fighters.add(new Fighter(ship.id(), ship.location(), ship.pilot() != null));
                continue;
            }
            val civilian = ship.type() == ShipType.CIVILIAN;
            val worth = civilian ? board.escort(ship) : ActionValues.hit(ShipType.VIPER, ship) * board.kill(ship);
            if (worth > 0) {
                targets.add(new Target(ship.location(), worth, civilian && board.mostEndangered(ship.id())));
            }
        }
        this.now = plan(fighters);
    }

    /**
     * What one more fighter launched into the area does there and from there.
     */
    double launch(Location area, boolean piloted) {
        if (area == null) {
            return 0;
        }
        val more = new ArrayList<>(fighters);
        more.add(new Fighter(null, area, piloted));
        return shield(area, 1) + plan(more) - now;
    }

    /**
     * What the fighter does more in the area than where it is.
     */
    double move(int id, Location to) {
        val fighter = fighter(id);
        if (fighter == null || to == null || fighter.area() == to) {
            return 0;
        }
        val moved = without(fighter);
        moved.add(new Fighter(id, to, fighter.piloted()));
        return shield(fighter.area(), -1) + shield(to, 1) + plan(moved) - now;
    }

    /**
     * What the fighter's landing takes from the plan, 0 or less.
     */
    double land(int id) {
        val fighter = fighter(id);
        return fighter == null ? 0 : shield(fighter.area(), -1) + plan(without(fighter)) - now;
    }

    // the danger that many more fighters take from the area
    private double shield(Location area, int more) {
        return board.danger(area, 0, 0) - board.danger(area, more, 0);
    }

    private double plan(List<Fighter> fighters) {
        val left = new ArrayList<>(targets);
        val free = new ArrayList<>(fighters);
        double total = 0;
        while (!free.isEmpty() && !left.isEmpty()) {
            double most = 0;
            Fighter sent = null;
            Target taken = null;
            for (val fighter : free) {
                for (val target : left) {
                    val worth = worth(fighter, target);
                    if (worth > most) {
                        most = worth;
                        sent = fighter;
                        taken = target;
                    }
                }
            }
            if (sent == null) {
                break;
            }
            free.remove(sent);
            left.remove(taken);
            total += most;
        }
        return AHEAD * total;
    }

    private static double worth(Fighter fighter, Target target) {
        return target.worth() * (fighter.piloted() && target.mostEndangered() ? PILOT : 1)
                * Math.pow(AWAY, Board.distance(fighter.area(), target.area()));
    }

    private Fighter fighter(int id) {
        return fighters.stream().filter(fighter -> fighter.id() == id).findFirst().orElse(null);
    }

    private List<Fighter> without(Fighter gone) {
        return new ArrayList<>(fighters.stream().filter(fighter -> fighter != gone).toList());
    }
}
