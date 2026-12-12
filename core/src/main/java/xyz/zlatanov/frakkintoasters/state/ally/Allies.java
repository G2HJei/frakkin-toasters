package xyz.zlatanov.frakkintoasters.state.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.AlliesView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The allies on the board, in the order they came into play. Their cards are in no deck meanwhile.
 */
public class Allies implements AlliesView {

    private final List<AllyInPlay> inPlay = new ArrayList<>();

    @Override
    public List<AllyInPlay> inPlay() {
        return List.copyOf(inPlay);
    }

    @Override
    public Optional<AllyInPlay> ally(AllyCard card) {
        return inPlay.stream().filter(ally -> ally.card() == card).findFirst();
    }

    @Override
    public List<AllyInPlay> at(Location location) {
        return inPlay.stream().filter(ally -> ally.location() == location).toList();
    }

    @Mutates
    public void place(AllyCard card, Integer drawnBy) {
        if (ally(card).isPresent()) {
            throw new FrakCallTheAdmiralException(card + " is in play already");
        }
        inPlay.add(new AllyInPlay(card, drawnBy, null, null));
    }

    @Mutates
    public void putToken(AllyCard card, TraumaToken token, Integer placedBy) {
        val ally = get(card);
        if (ally.token() != null) {
            throw new FrakCallTheAdmiralException(card + " holds a token already");
        }
        inPlay.set(inPlay.indexOf(ally), new AllyInPlay(card, ally.drawnBy(), token, placedBy));
    }

    /**
     * @return the token it held, null for none
     */
    @Mutates
    public TraumaToken takeToken(AllyCard card) {
        val ally = get(card);
        inPlay.set(inPlay.indexOf(ally), new AllyInPlay(card, ally.drawnBy(), null, null));
        return ally.token();
    }

    @Mutates
    public AllyInPlay remove(AllyCard card) {
        val ally = get(card);
        inPlay.remove(ally);
        return ally;
    }

    private AllyInPlay get(AllyCard card) {
        return ally(card).orElseThrow(() -> new FrakCallTheAdmiralException(card + " isn't in play"));
    }
}
