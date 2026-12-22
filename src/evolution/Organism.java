package evolution;

/** One bacterium: where it is, what it carries and what it has decided to do. */
final class Organism {
    /** Matter of the body itself: the mother pays it and the corpse gives it back. */
    static final int BODY = 700;
    static final int RESERVE_MAX = 4000;
    private static final int SPLIT_MIN = 1300;
    private static final int SPLIT_RANGE = 2000;
    /** Cells per tick at full gene. */
    static final float SPEED = 0.6f;

    final long id;
    final long fatherId;
    final long motherId;
    final int generation;
    final long born;
    final Genome genome;
    /** What rules the body: its genome, but in a neutral world, where genes do nothing. */
    final Genome body;
    final Species species;

    float x;
    float y;
    /** Radians, clockwise from east, because y points down. */
    float heading;
    /** Where the heading points; kept because it is asked for all the time. */
    float cos;
    float sin;
    float goal;
    float speed;
    int reserve;
    int children;
    boolean eating;
    boolean alarmed;
    boolean dead;
    int rest;

    /** The nearest of each, as seen the last time it looked. */
    Organism mate;
    Organism stranger;


    Organism(long id, Organism father, Organism mother, Genome genome, Genome body, Species species, long born) {
        this.id = id;
        fatherId = father == null ? 0 : father.id;
        motherId = mother == null ? 0 : mother.id;
        generation = father == null ? 0 : father.generation + 1;
        this.genome = genome;
        this.body = body;
        this.species = species;
        this.born = born;
    }

    void setHeading(float angle) {
        heading = angle;
        cos = (float) Math.cos(angle);
        sin = (float) Math.sin(angle);
    }

    /** The reserve at which it splits. */
    int getSplitReserve() {
        return SPLIT_MIN + Math.round(SPLIT_RANGE * body.get(Genome.SPLIT));
    }

    /** 0 when it is ready to split, 1 when it is starving. */
    float getHunger() {
        return Math.max(0, 1 - reserve / (float) getSplitReserve());
    }

    /** Cells from end to end: the well fed are longer. */
    float getLength() {
        return 4.5f + 3.5f * reserve / RESERVE_MAX;
    }
}
