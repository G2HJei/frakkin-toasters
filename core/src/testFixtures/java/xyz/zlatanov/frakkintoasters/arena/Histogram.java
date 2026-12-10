package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;

/**
 * Durations in buckets of 10 microseconds up to 100 ms, so a run of millions of decisions keeps a few kilobytes.
 */
final class Histogram {

    private static final long BUCKET  = 10_000;
    private static final int  BUCKETS = 10_000;

    private final long[] counts = new long[BUCKETS + 1];
    private       long   total;
    private       long   max;

    void add(long nanos) {
        counts[(int) Math.min(BUCKETS, Math.max(0, nanos) / BUCKET)]++;
        total++;
        max = Math.max(max, nanos);
    }

    void addAll(Histogram other) {
        for (int i = 0; i <= BUCKETS; i++) {
            counts[i] += other.counts[i];
        }
        total += other.total;
        max = Math.max(max, other.max);
    }

    long total() {
        return total;
    }

    long maxNanos() {
        return max;
    }

    /**
     * @return the upper bound of the bucket the share of the durations falls into, in nanoseconds
     */
    long percentile(double share) {
        if (total == 0) {
            return 0;
        }
        val wanted = (long) Math.ceil(share * total);
        var seen = 0L;
        for (int i = 0; i <= BUCKETS; i++) {
            seen += counts[i];
            if (seen >= wanted) {
                return i == BUCKETS ? max : (i + 1) * BUCKET;
            }
        }
        return max;
    }
}
