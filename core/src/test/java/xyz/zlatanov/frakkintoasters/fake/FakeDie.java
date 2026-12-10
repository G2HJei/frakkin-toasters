package xyz.zlatanov.frakkintoasters.fake;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Randomness;

public class FakeDie extends Die {

    private int        nextRoll = 0;
    // the rolls after the one set, when seeded
    private Randomness seeded;

    public void nextRoll(int next) {
        nextRoll = next;
    }

    // whether the roll set by nextRoll is still to come
    public boolean holdsRoll() {
        return nextRoll != 0;
    }

    public void seed(long seed) {
        seeded = Randomness.seeded(seed);
    }

    @Override
    public int roll() {
        if (nextRoll >= 1 && nextRoll <= 8) {
            val toReturn = nextRoll;
            nextRoll = 0;
            return toReturn;
        }
        return seeded == null ? super.roll() : seeded.nextInt(1, 9);
    }
}
