package xyz.zlatanov.frakkintoasters.operation;

import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.EngineRoomActivated;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.PegasusDestroyed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.PegasusBoard;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.List;

public class PegasusOps extends BattlestarOps {

    PegasusOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public void damage() {
        resolveDamage(draw(DeckId.PEGASUS_DAMAGE));
    }

    /**
     * The drawn tokens are in no pile until resolved or returned.
     */
    public List<PegasusDamage> drawDamage(int count) {
        return count == 0 ? List.of() : draw(DeckId.PEGASUS_DAMAGE, count);
    }

    public void returnDamage(PegasusDamage pegasusDamage) {
        record(new CardsAddedOnTop(DeckId.PEGASUS_DAMAGE, List.of(pegasusDamage)));
        shuffle(DeckId.PEGASUS_DAMAGE);
    }

    public void resolveDamage(PegasusDamage pegasusDamage) {
        damageLocation(Location.valueOf(pegasusDamage.name()));
    }

    /**
     * Takes the Pegasus board out of the game (rule 11.7.2.4). The characters on it go to "Sickbay" first.
     */
    public void destroy() {
        board().characters().keySet().forEach(character -> player(character).moveTo(Location.SICKBAY));
        record(new PegasusDestroyed());
    }

    public void activateEngineRoom() {
        record(new EngineRoomActivated());
    }

    @Override
    protected PegasusBoard board() {
        return game.boards().pegasus();
    }
}
