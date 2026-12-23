package evolution;

/** One bacterium: where it is, what it carries and the orders its genes have given it. */
final class Organism {
    /** Matter of the body itself: the father pays it and the corpse gives it back. */
    static final int BODY = 1200;
    static final int RESERVE_MAX = 4000;
    /** The reserve it takes to split. */
    static final int SPLIT_RESERVE = 2600;

    final long id;
    final long fatherId;
    final long motherId;
    final int generation;
    final long born;
    final Genome genome;
    /** What rules the body: its genome, but in a neutral world, where genes do nothing. */
    final Genome body;

    float x;
    float y;
    /** Radians, clockwise from east, because y points down. */
    float heading;
    /** Where the heading points; kept because it is asked for all the time. */
    float cos;
    float sin;
    /** Where it is turning to: the genes order at once, the body takes its time. */
    float goal;
    float speed;
    int reserve;
    int children;
    boolean dead;

    /** The place each food smells strongest from, as seen at the start of the turn. */
    final float[] foodX = new float[Food.COUNT];
    final float[] foodY = new float[Food.COUNT];
    /** The nearest of its kind and of the other, or null. */
    Organism mate;
    Organism stranger;

    /** The orders of this turn: the stimulus in the high byte and the place in its chain in the low one. */
    private short[] orders = new short[16];
    private int size;
    private int done;
    private int last;

    Organism(long id, Organism father, Organism mother, Genome genome, Genome body, long born) {
        this.id = id;
        fatherId = father == null ? 0 : father.id;
        motherId = mother == null ? 0 : mother.id;
        generation = father == null ? 0 : father.generation + 1;
        this.genome = genome;
        this.body = body;
        this.born = born;
    }

    void setHeading(float angle) {
        heading = angle;
        cos = (float) Math.cos(angle);
        sin = (float) Math.sin(angle);
    }

    // ---- The orders of the turn -------------------------------------------------------------

    void forget() {
        size = 0;
        done = 0;
        last = 0;
    }

    /** Puts a whole chain after the orders there are. */
    void obey(Stimulus stimulus) {
        int length = body.getLength(stimulus);
        if (size + length > orders.length) {
            orders = java.util.Arrays.copyOf(orders, 2 * (size + length));
        }
        for (int i = 0; i < length; i++) {
            orders[size++] = (short) (stimulus.ordinal() << 8 | i);
        }
    }

    int getOrders() {
        return size;
    }

    /** To be called every tick before taking the orders of that tick. */
    void startTick() {
        last = done;
    }

    /** The next order, or -1. */
    int takeOrder() {
        return done < size ? orders[done++] : -1;
    }

    static Stimulus getStimulus(int order) {
        return Stimulus.ALL[order >> 8];
    }

    static int getPlace(int order) {
        return order & 0xFF;
    }

    /** Whether the chain of a stimulus is among the orders of this turn. */
    boolean feels(Stimulus stimulus) {
        for (int i = 0; i < size; i++) {
            if (orders[i] >> 8 == stimulus.ordinal()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a gene is one of those obeyed in the last tick. */
    boolean isObeying(Stimulus stimulus, int place) {
        for (int i = last; i < done; i++) {
            if (orders[i] == (stimulus.ordinal() << 8 | place)) {
                return true;
            }
        }
        return false;
    }

    // ---- Its looks --------------------------------------------------------------------------

    /** 0 when it is starving, 1 when it is ready to split. */
    float getFullness() {
        return Math.min(1, reserve / (float) SPLIT_RESERVE);
    }

    /** Cells from end to end: the well fed are longer. */
    float getLength() {
        return 4.5f + 3.5f * reserve / RESERVE_MAX;
    }
}
