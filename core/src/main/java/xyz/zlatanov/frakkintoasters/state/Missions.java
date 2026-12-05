package xyz.zlatanov.frakkintoasters.state;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.MissionsView;

import java.util.ArrayList;
import java.util.List;

@Getter
@Accessors(fluent = true)
public class Missions implements MissionsView {

    private MissionCard    active;
    private boolean        activeFaceDown;
    private MissionOutcome outcome;
    @Getter(AccessLevel.NONE)
    private final List<MissionCard> reached = new ArrayList<>();

    @Override
    public List<MissionCard> reached() {
        return List.copyOf(reached);
    }

    @Mutates
    public void activate(MissionCard card) {
        if (active != null) {
            throw new FrakCallTheAdmiralException("A mission is already active: " + active);
        }
        active = card;
        activeFaceDown = false;
        outcome = null;
    }

    @Mutates
    public void resolve(MissionOutcome outcome) {
        this.outcome = outcome;
    }

    @Mutates
    public void turnFaceDown() {
        activeFaceDown = true;
    }

    @Mutates
    public void reach(MissionCard card) {
        reached.add(clear(card));
    }

    /**
     * @return the active card, which the caller puts where it goes
     */
    @Mutates
    public MissionCard clear(MissionCard card) {
        if (active != card) {
            throw new FrakCallTheAdmiralException("Not the active mission: " + card);
        }
        val cleared = active;
        active = null;
        activeFaceDown = false;
        outcome = null;
        return cleared;
    }
}
