package xyz.zlatanov.frakkintoasters;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.*;

import java.util.ArrayList;
import java.util.List;

public abstract class EventProcessor<T extends Event> {

    protected GameView game;
    protected T        event;
    protected GameOps  ops; //set by run(), so init() and isValid() can't change state

    protected PlayerView          player;
    protected GalacticaBoardView  galacticaBoard;
    protected PegasusBoardView    pegasusBoard;
    protected CylonFleetBoardView cylonFleetBoard;

    private boolean prepared;
    private boolean skipped;

    /**
     * It has no ops, so a rejected event changes nothing.
     */
    public final EventProcessor<T> prepare(GameView game, T event) {
        return prepare(game, event, false);
    }

    /**
     * For an event a processor queued. One of a player eliminated since does nothing: the effect it belongs to goes on
     * without him (rule 15.4.1.1), e.g. after a Crossroads phase that a jump in the middle of an action began.
     */
    public final EventProcessor<T> prepareQueued(GameView game, T event) {
        return prepare(game, event, true);
    }

    /**
     * Whether {@link #prepare} takes the event. The search for the legal answers judges thousands of candidates, and an
     * exception for each one rejected takes longer than the check.
     */
    public final boolean accepts(GameView game, T event) {
        setContext(game, event);
        init();
        return isAllowed();
    }

    private EventProcessor<T> prepare(GameView game, T event, boolean queued) {
        setContext(game, event);
        init();
        if (queued && player != null && player.eliminated()) {
            skipped = true;
        } else {
            validate();
        }
        prepared = true;
        return this;
    }

    public final Followup run(GameOps ops) {
        if (!prepared || this.ops != null) {
            throw new FrakCallTheAdmiralException();
        }
        this.ops = ops;
        return skipped ? Followup.NONE : process();
    }

    public abstract Followup process();

    protected void init() { //todo probably remove
        //allows initialization of helper fields in subclasses with heavy logic
    }

    protected boolean isValid() {
        return true;
    }

    // A player number sent by a client may name nobody, or an eliminated player, whom nothing picks (rule 15.4.1.1).
    protected boolean isPlayer(Integer playerNumber) {
        return playerNumber != null && playerNumber >= 1 && game.allPlayers().size() >= playerNumber
                && !game.player(playerNumber).eliminated();
    }

    // Each card takes one copy out of the player's hand, because the decks hold equal cards (8 "Executive Order" 1s).
    protected boolean holdsSkillCards(List<SkillCard> cards) {
        val hand = new ArrayList<>(player.skillCards().cards());
        return cards != null && cards.stream().allMatch(hand::remove);
    }

    private void setContext(GameView game, T event) {
        if (this.game != null) {
            throw new FrakCallTheAdmiralException();
        }
        this.game = game;
        this.event = event;
        this.galacticaBoard = game.boards().galactica();
        this.pegasusBoard = game.boards().pegasus();
        this.cylonFleetBoard = game.boards().cylonFleet();
        if (event instanceof PlayerEvent playerEvent) {
            this.player = game.player(playerEvent.playerNumber());
        }
    }

    private void validate() {
        if (!isAllowed()) {
            throw new InvalidActionException("Invalid action!");
        }
    }

    // an eliminated player acts no more (rule 15.4.1.1)
    private boolean isAllowed() {
        return (player == null || !player.eliminated()) && isValid();
    }

}
