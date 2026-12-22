package evolution;

import java.util.Arrays;
import java.util.Random;

/** The 70/20/5/5 die per position, shared by the action chromosomes and the trait chains. */
final class Recombination {
    private static final int LEADING_PERCENT = 70;
    private static final int OTHER_PERCENT = 20;
    private static final int BOTH_PERCENT = 5;

    private Recombination() {
    }

    /**
     * Chooses the genes of the child: a value i >= 0 is gene i of the leading chain and
     * ~i is gene i of the other one. A position past the end of a chain gives no gene.
     */
    static int[] pick(int leading, int other, Random random) {
        int length = Math.max(leading, other);
        int[] picks = new int[2 * length];
        int size = 0;
        for (int i = 0; i < length; i++) {
            int die = random.nextInt(100);
            boolean both = die >= LEADING_PERCENT + OTHER_PERCENT
                    && die < LEADING_PERCENT + OTHER_PERCENT + BOTH_PERCENT;
            if ((die < LEADING_PERCENT || both) && i < leading) {
                picks[size++] = i;
            }
            if ((die >= LEADING_PERCENT && die < LEADING_PERCENT + OTHER_PERCENT || both) && i < other) {
                picks[size++] = ~i;
            }
        }
        return Arrays.copyOf(picks, size);
    }
}
