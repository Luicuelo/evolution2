package evolution;

/** The only source of chance: small, fast and the same on every machine (SplitMix64). */
final class Dice {
    private long state;

    Dice(long seed) {
        state = seed;
    }

    private long next() {
        long z = state += 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }

    /** A number in [0, 1). */
    float unit() {
        return (next() >>> 40) * 0x1p-24f;
    }

    /** A number in [-1, 1). */
    float signed() {
        return 2 * unit() - 1;
    }

    int below(int bound) {
        return (int) ((next() >>> 32) * bound >>> 32);
    }

    /** Close to a normal of mean 0 and deviation 1: the sum of twelve dice. */
    float bell() {
        float sum = -6;
        for (int i = 0; i < 12; i++) {
            sum += unit();
        }
        return sum;
    }

    /** Rounds up or down so that the mean is the exact value: small amounts are not lost. */
    int round(float value) {
        int whole = (int) value;
        return unit() < value - whole ? whole + 1 : whole;
    }
}
