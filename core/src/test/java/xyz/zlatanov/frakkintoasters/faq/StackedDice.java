package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Randomness;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

// The die shows the faces a test stacked, and only those: a roll it didn't expect fails it.
class StackedDice extends Randomness {

    private static final int DIE_BOUND = 9;

    private final Deque<Integer> faces = new ArrayDeque<>();

    void stack(List<Integer> next) {
        faces.addAll(next);
    }

    int left() {
        return faces.size();
    }

    @Override
    public int nextInt(int origin, int bound) {
        if (origin != 1 || bound != DIE_BOUND) {
            return super.nextInt(origin, bound);
        }
        val face = faces.poll();
        if (face == null) {
            throw new AssertionError("A die roll the test didn't expect");
        }
        return face;
    }
}
