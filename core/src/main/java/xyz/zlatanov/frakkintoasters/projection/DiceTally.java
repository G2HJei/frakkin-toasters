package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipResultEvent;
import xyz.zlatanov.frakkintoasters.event.AttackGalacticaResultEvent;
import xyz.zlatanov.frakkintoasters.event.AttackViperResultEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.projection.GameReport.DiceStatistics;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;

/**
 * The luck of a game's dice: the faces they showed, the rerolled ones too, and how the attacks came out once the cards
 * and abilities had changed them.
 */
final class DiceTally {

    private int rolls;
    private int faces;
    private int raiderAttacks;
    private int raiderHits;
    private int viperAttacks;
    private int viperHits;

    void read(Fact fact) {
        if (fact instanceof GameFact.DieRolled(int value)) {
            rolls++;
            faces += value;
        }
    }

    // To call as the scope of an attack's result opens, while the game holds the finished roll.
    void open(GameView game, Event event) {
        val roll = game.turn().dieRoll();
        // a roll from before the rolls were labeled doesn't say what hits
        if (roll == null || roll.value() == null || roll.steps() == null && !roll.cards().contains(BEST_OF_THE_BEST)) {
            return;
        }
        val hit = roll.steps() == null || roll.outcome() > 0; // "Best of the Best" destroys a raider on any face
        val byRaider = (event instanceof AttackViperResultEvent || event instanceof AttackGalacticaResultEvent)
                && roll.kind() == RollKind.RAIDER_ATTACK;
        if (byRaider) {
            raiderAttacks++;
            raiderHits += hit ? 1 : 0;
        } else if (event instanceof AttackCylonShipResultEvent(var fighterId, int ignored) && isViper(game, fighterId)) {
            viperAttacks++;
            viperHits += hit ? 1 : 0;
        }
    }

    DiceStatistics statistics() {
        return new DiceStatistics(rolls, faces, raiderAttacks, raiderHits, viperAttacks, viperHits);
    }

    // not an assault raptor, which hits more; Galactica attacks without a fighter
    private static boolean isViper(GameView game, Integer fighterId) {
        return fighterId != null && game.boards().galactica().shipsInSpace(HumanFighterView.class).stream()
                .anyMatch(fighter -> fighter.id() == fighterId && fighter instanceof Viper);
    }
}
