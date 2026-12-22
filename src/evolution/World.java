package evolution;

/**
 * The ground: a torus of cells holding soil, one plant and meat. All three are the same matter in
 * whole units, and every method here only moves it from one place to another, so the total never
 * changes: what the living take is what the dead and the idle give back.
 */
final class World {
    static final int PLANT_MAX = 1000;
    /** The ground is revisited a slice of rows per tick, whole every this many ticks. */
    static final int ROUND = 25;
    /** Side of the blocks of cells in which smells are added up. */
    static final int BLOCK = 4;

    private static final int START_SOIL = 500;
    private static final int START_PLANT = 300;
    private static final int WARM_UP = 80;
    private static final float GROWTH = 0.275f;
    /** Soil at which a plant grows at half its best. */
    private static final float HALF_FED = 200;
    /** Plant from which a pasture sows around it, and up to which a cell can be taken by another one. */
    private static final int STRONG = 200;
    private static final int WEAK = 40;
    private static final int SEED = 50;
    /** Meat is manure: what a seed takes of it to start with, and how many times faster grass grows on plenty. */
    private static final int MANURE = 160;
    private static final float MANURED = 4;
    /** How far seeds fall, and how many of them each visit. */
    private static final int THROW = 2;
    private static final int SEEDS = 1;
    /** Plants per cell, among those around, at which there is nothing left for any of them to grow. */
    private static final float CROWD = 600;
    /** A bare cell sprouts once in this many visits, hardly ever with a seed the wind has brought. */
    private static final int SPROUT_VISITS = 600;
    private static final int WIND = 100;
    private static final int[] RING_X = { 1, 1, 0, -1, -1, -1, 0, 1, 3, 2, 0, -2, -3, -2, 0, 2 };
    private static final int[] RING_Y = { 0, 1, 1, 1, 0, -1, -1, -1, 0, 2, 3, 2, 0, -2, -3, -2 };
    private static final float ROT = 0.03f;

    final int width;
    final int height;
    private final int[] soil;
    private final int[] plant;
    private final byte[] species;
    private final int[] meat;
    /** How good the ground of each cell is, around 1 and always the same: fronts do not advance evenly. */
    private final float[] fertility;
    private final int[][] smell;
    private final int blocks;

    World(int width, int height, Dice dice) {
        if (width % BLOCK != 0 || height % BLOCK != 0 || height % ROUND != 0 || width < 100 || height < 100) {
            throw new IllegalArgumentException("The sides must be multiples of 100");
        }
        this.width = width;
        this.height = height;
        int size = width * height;
        soil = new int[size];
        plant = new int[size];
        species = new byte[size];
        meat = new int[size];
        blocks = width / BLOCK;
        smell = new int[Food.COUNT][blocks * (height / BLOCK)];
        // Where each pasture starts: the one with the highest of three smooth maps. After that they fight.
        float[][] climate = new float[Food.PLANTS][];
        for (int i = 0; i < climate.length; i++) {
            climate[i] = noise(dice, 4);
        }
        fertility = noise(dice, 25);
        for (int cell = 0; cell < size; cell++) {
            fertility[cell] = 0.2f + 1.6f * fertility[cell];
        }
        for (int cell = 0; cell < size; cell++) {
            soil[cell] = START_SOIL;
            int best = 0;
            for (int i = 1; i < Food.PLANTS; i++) {
                if (climate[i][cell] > climate[best][cell]) {
                    best = i;
                }
            }
            species[cell] = (byte) best;
            setPlant(cell, START_PLANT);
        }
        for (int tick = 1; tick < WARM_UP * ROUND; tick++) {
            grow(tick, dice);
        }
    }

    /** Two octaves of value noise that join at the edges of the torus. */
    private float[] noise(Dice dice, int coarse) {
        float[] map = new float[width * height];
        for (int knots = coarse, weight = 3; weight > 0; knots *= 2, weight -= 2) {
            float[] values = new float[knots * knots];
            for (int i = 0; i < values.length; i++) {
                values[i] = dice.unit() * weight / 4;
            }
            for (int y = 0; y < height; y++) {
                float v = y * knots / (float) height;
                for (int x = 0; x < width; x++) {
                    float u = x * knots / (float) width;
                    int left = (int) u;
                    int top = (int) v;
                    int right = (left + 1) % knots;
                    int bottom = (top + 1) % knots;
                    float a = smooth(u - left);
                    float b = smooth(v - top);
                    map[y * width + x] += (1 - b) * ((1 - a) * values[top * knots + left] + a * values[top * knots + right])
                            + b * ((1 - a) * values[bottom * knots + left] + a * values[bottom * knots + right]);
                }
            }
        }
        return map;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    // ---- Geometry ---------------------------------------------------------------------------

    /** The cell of a place at most one world away. */
    int cell(int x, int y) {
        return (y < 0 ? y + height : y >= height ? y - height : y) * width
                + (x < 0 ? x + width : x >= width ? x - width : x);
    }

    float wrapX(float x) {
        return x < 0 ? Math.min(x + width, Math.nextDown((float) width)) : x >= width ? x - width : x;
    }

    float wrapY(float y) {
        return y < 0 ? Math.min(y + height, Math.nextDown((float) height)) : y >= height ? y - height : y;
    }

    /** The short way round between two places. */
    float deltaX(float from, float to) {
        float d = to - from;
        return d > width / 2f ? d - width : d < -width / 2f ? d + width : d;
    }

    float deltaY(float from, float to) {
        float d = to - from;
        return d > height / 2f ? d - height : d < -height / 2f ? d + height : d;
    }

    // ---- The ground lives -------------------------------------------------------------------

    void grow(long tick, Dice dice) {
        int slice = height / ROUND;
        // Interleaved rows, so that no edge ever sweeps the picture.
        for (int i = 0; i < slice; i++) {
            int y = i * ROUND + (int) (tick * 7 % ROUND);
            for (int x = 0; x < width; x++) {
                visit(x, y, dice);
            }
        }
    }

    private void visit(int x, int y, Dice dice) {
        int cell = y * width + x;
        int mass = plant[cell];
        if (mass == 0) {
            sprout(cell, dice);
        } else {
            // The more plants around, the less there is for each: the edge of a meadow outgrows its middle.
            float room = Math.max(0, 1 - getPlants(x, y) / CROWD);
            float manure = 1 + (MANURED - 1) * Math.min(1, meat[cell] / 50f);
            float growth = GROWTH * fertility[cell] * manure * room * mass
                    * (PLANT_MAX - mass) / PLANT_MAX * soil[cell] / (soil[cell] + HALF_FED);
            int change = Math.min(Math.min(soil[cell], PLANT_MAX - mass), dice.round(growth));
            soil[cell] -= change;
            setPlant(cell, mass + change);
        }
        for (int i = 0; i < SEEDS && plant[cell] >= STRONG; i++) {
            sow(cell, cell(x + dice.below(2 * THROW + 1) - THROW, y + dice.below(2 * THROW + 1) - THROW));
        }
        if (meat[cell] > 0) {
            int rotten = Math.min(meat[cell], dice.round(ROT * meat[cell]) + 1);
            addMeat(cell, -rotten);
            soil[cell] += rotten;
        }
        spread(cell, y * width + (x + 1) % width);
        spread(cell, (y + 1) % height * width + x);
    }

    /** Seeds sleep in the bare ground of a zone, and one wakes up now and then. */
    private void sprout(int cell, Dice dice) {
        if (soil[cell] < SEED || dice.below(SPROUT_VISITS) != 0) {
            return;
        }
        if (dice.below(WIND) == 0) {
            species[cell] = (byte) dice.below(Food.PLANTS);
        }
        soil[cell] -= SEED;
        setPlant(cell, SEED);
    }

    /** Plants per cell around one, from the cells of two rings: round, so that no grid shows in the grass. */
    private float getPlants(int x, int y) {
        int mass = 4 * plant[y * width + x];
        for (int i = 0; i < RING_X.length; i++) {
            mass += plant[cell(x + RING_X[i], y + RING_Y[i])];
        }
        return mass / (4f + RING_X.length);
    }

    /**
     * A seed takes root where nothing lives, or where another pasture has been grazed down; but only
     * if its own is the one with the most living plants around. So zones advance as a front.
     * On meat it starts full grown, and can sow in its turn at once: over the dead, fronts run.
     */
    private void sow(int from, int to) {
        if (plant[to] > (species[to] == species[from] ? 0 : WEAK) || getStrongest(to) != species[from]) {
            return;
        }
        take(to, species[from]);
        setPlant(from, plant[from] - SEED);
        int eaten = Math.min(meat[to], MANURE);
        addMeat(to, -eaten);
        setPlant(to, plant[to] + SEED + eaten);
    }

    /** The pasture with the most living matter in the 25 blocks around a cell. */
    private int getStrongest(int cell) {
        int x = cell % width / BLOCK;
        int y = cell / width / BLOCK;
        int rows = height / BLOCK;
        int best = 0;
        int most = -1;
        for (int kind = 0; kind < Food.PLANTS; kind++) {
            int mass = 0;
            for (int i = 0; i < 25; i++) {
                mass += smell[kind][(y + i / 5 - 2 + rows) % rows * blocks + (x + i % 5 - 2 + blocks) % blocks];
            }
            if (mass > most) {
                most = mass;
                best = kind;
            }
        }
        return best;
    }

    /** Changes the pasture of a cell; its plant is the same matter, now of the other kind. */
    private void take(int cell, int kind) {
        int mass = plant[cell];
        setPlant(cell, 0);
        species[cell] = (byte) kind;
        setPlant(cell, mass);
    }

    /** Soil seeps towards the poorer of two cells, and plants of a kind even out by their roots. */
    private void spread(int a, int b) {
        int flow = (soil[a] - soil[b]) / 4;
        soil[a] -= flow;
        soil[b] += flow;
        if (species[a] == species[b] && plant[a] > 0 && plant[b] > 0) {
            int runner = (plant[a] - plant[b]) / 8;
            setPlant(a, plant[a] - runner);
            setPlant(b, plant[b] + runner);
        }
    }

    // ---- Moving matter ----------------------------------------------------------------------

    private void setPlant(int cell, int mass) {
        smell[species[cell]][block(cell)] += mass - plant[cell];
        plant[cell] = mass;
    }

    private void addMeat(int cell, int amount) {
        smell[Food.MEAT.ordinal()][block(cell)] += amount;
        meat[cell] += amount;
    }

    private int block(int cell) {
        return cell / width / BLOCK * blocks + cell % width / BLOCK;
    }

    void addSoil(int cell, int amount) {
        soil[cell] += amount;
    }

    /** Takes a bite of the plant of a cell. Eaten whole it is dead: only seeds from around can bring it back. */
    int graze(int cell, int bite) {
        int taken = Math.min(bite, plant[cell]);
        setPlant(cell, plant[cell] - taken);
        return taken;
    }

    int takeMeat(int cell, int bite) {
        int taken = Math.min(bite, meat[cell]);
        addMeat(cell, -taken);
        return taken;
    }

    /** Leaves meat on the nine cells around a place. */
    void dropMeat(float x, float y, int amount) {
        for (int i = 0; i < 9; i++) {
            int part = amount / (9 - i);
            amount -= part;
            addMeat(cell((int) x + i % 3 - 1, (int) y + i / 3 - 1), part);
        }
    }

    // ---- Reading ----------------------------------------------------------------------------

    int getSoil(int cell) {
        return soil[cell];
    }

    int getPlant(int cell) {
        return plant[cell];
    }

    /** The pasture of a cell, as the ordinal of its food. */
    int getSpecies(int cell) {
        return species[cell];
    }

    int getMeat(int cell) {
        return meat[cell];
    }

    /** How strongly a place smells of a food, from 0 to 1. */
    float getSmell(int food, float x, float y) {
        int blockX = Math.floorMod((int) Math.floor(x), width) / BLOCK;
        int blockY = Math.floorMod((int) Math.floor(y), height) / BLOCK;
        float full = BLOCK * BLOCK * PLANT_MAX * (food == Food.MEAT.ordinal() ? 0.25f : 1);
        return Math.min(1, smell[food][blockY * blocks + blockX] / full);
    }

    /** The pasture with the most cells. */
    Food getWidest() {
        int[] cells = new int[Food.PLANTS];
        for (byte kind : species) {
            cells[kind]++;
        }
        int best = 0;
        for (int kind = 1; kind < cells.length; kind++) {
            if (cells[kind] > cells[best]) {
                best = kind;
            }
        }
        return Food.ALL[best];
    }

    /** All the matter of one kind of food in the world. */
    long getTotal(Food food) {
        long total = 0;
        for (int amount : smell[food.ordinal()]) {
            total += amount;
        }
        return total;
    }

    long getTotalSoil() {
        long total = 0;
        for (int amount : soil) {
            total += amount;
        }
        return total;
    }
}
