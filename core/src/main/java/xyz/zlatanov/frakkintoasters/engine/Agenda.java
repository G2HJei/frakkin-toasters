package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Followup.AllOf;
import xyz.zlatanov.frakkintoasters.event.Followup.None;
import xyz.zlatanov.frakkintoasters.event.Followup.OneOf;
import xyz.zlatanov.frakkintoasters.event.Followup.Single;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class Agenda {

    public record Frame(Followup followup, int parentScope) {
    }

    private final Deque<Frame> frames = new ArrayDeque<>();


    public void push(Followup followup, int parentScope) {
        switch (followup) {
            case None ignored -> {
            }
            case AllOf all -> all.followups().reversed().forEach(child -> push(child, parentScope));
            case Single single -> frames.push(new Frame(single, parentScope));
            case OneOf oneOf -> frames.push(new Frame(oneOf, parentScope));
        }
    }

    public Optional<Frame> top() {
        return Optional.ofNullable(frames.peek());
    }

    /**
     * @return the frames under the top one, the next to run first
     */
    public List<Frame> queued() {
        return frames.stream().skip(1).toList();
    }

    public Frame take() {
        if (frames.isEmpty() || !(frames.peek().followup() instanceof Single)) {
            throw new FrakCallTheAdmiralException("No event on top of the agenda");
        }
        return frames.pop();
    }

    /**
     * @return the player's first decision in the set on top, which leaves the set; the set leaves the agenda once every
     * decision in it is answered
     */
    public PlayerDecisionEvent<?> answer(int player) {
        if (!(frames.peek() instanceof Frame(Single(SimultaneousDecisionsEvent set), int parentScope))) {
            throw new FrakCallTheAdmiralException("No set of decisions on top of the agenda");
        }
        val decision = decisionOf(set, player)
                .orElseThrow(() -> new FrakCallTheAdmiralException("Player " + player + " has no decision in " + set));
        frames.pop();
        val left = new ArrayList<PlayerDecisionEvent<?>>(set.decisions());
        left.remove(decision);
        if (!left.isEmpty()) {
            frames.push(new Frame(single(new SimultaneousDecisionsEvent(left)), parentScope));
        }
        return decision;
    }

    public static Optional<PlayerDecisionEvent<?>> decisionOf(SimultaneousDecisionsEvent set, int player) {
        return set.decisions().stream()
                .filter(decision -> decision.playerNumber() == player)
                .<PlayerDecisionEvent<?>>map(decision -> decision)
                .findFirst();
    }

    public void select(Followup option) {
        if (!(frames.peek() instanceof Frame(OneOf oneOf, int parentScope))
                || !oneOf.options().contains(option)) {
            throw new FrakCallTheAdmiralException("Not an option of the choice on top of the agenda: " + option);
        }
        frames.pop();
        push(option, parentScope);
    }

    public boolean isEmpty() {
        return frames.isEmpty();
    }

    public void clear() {
        frames.clear();
    }
}
