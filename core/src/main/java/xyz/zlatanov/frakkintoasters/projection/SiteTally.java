package xyz.zlatanov.frakkintoasters.projection;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SiteFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SiteFigures.SiteFiguresBuilder;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * What only the site's statistics count, but for what the report counts already.
 */
@Accessors(fluent = true)
final class SiteTally {

    // the skill checks that send someone to the "Brig" or execute him
    private static final Map<SkillCheckType, Location> SENTENCES = Map.of(
            SkillCheckType.ADMIRALS_QUARTERS, Location.ADMIRALS_QUARTERS,
            SkillCheckType.AIRLOCK, Location.AIRLOCK,
            SkillCheckType.RESISTANCE_HQ, Location.RESISTANCE_HQ);

    @Getter
    private SiteFigures figures = SiteFigures.NONE;

    void read(GameView game, Fact fact) {
        switch (fact) {
            case SkillCheckFact.ResultDetermined(var result) when result == SkillCheckResult.PASS -> condemn(game);
            case MissionFact.Resolved(var outcome) -> count(site -> site.missions(Map.of(outcome, 1)));
            case NewCapricaFact.ShipPrepared ignored -> count(site -> site.shipsPrepared(1));
            case NewCapricaFact.OccupationForceDestroyed ignored -> count(site -> site.occupationForcesDestroyed(1));
            default -> {
            }
        }
    }

    void destiny(boolean helps, int strength) {
        count(site -> helps ? site.destinyForChecks(strength) : site.destinyAgainstChecks(strength));
    }

    void lost(GameView game, ShipType ship) {
        if (ship == ShipType.CIVILIAN && game.boards().newCaprica().inPlay()) {
            count(site -> site.shipsLostOnNewCaprica(1));
        }
    }

    private void condemn(GameView game) {
        val skillCheck = game.activeSkillCheck();
        val location = SENTENCES.get(skillCheck.type());
        if (location == null) {
            return;
        }
        val target = game.player(skillCheck.targetPlayerNumber());
        if (target.isRevealedCylon() || target.character().type() == CharacterType.CYLON_LEADER) {
            return;
        }
        val one = Map.of(location, 1);
        count(site -> site.condemned(one).condemnedCylons(PlayTally.isHiddenCylon(target) ? one : Map.of()));
    }

    private void count(UnaryOperator<SiteFiguresBuilder> counted) {
        figures = Totals.sum(figures, counted.apply(SiteFigures.builder()).build());
    }
}
