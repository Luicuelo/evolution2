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
    private static final int WARM_UP = 40;
    private static final float GROWTH = 0.18f;
    /** Soil at which a plant grows at half its best. */
    private static final float HALF_FED = 200;
    /** Plant from which a pasture sows around it, and up to which a cell can be taken by another one. */
    private static final int STRONG = 300;
    private static final int WEAK = 60;
    private static final int SEED = 50;
    /** How far seeds fall, and how many of them each visit. */
    private static final int THROW = 3;
    private static final int SEEDS = 2;
    /** Every so many ticks a pasture blooms: the least radius, up to twice as much, and the plant it gets. */
    private static final int BLOOM_TICKS = 180;
    private static final int BLOOM_MIN = 17;
    private static final int BLOOM = 650;
    private static final float ROT = 0.03f;

    final int width;
    final int height;
    private final int[] soil;
    private final int[] plant;
    private final byte[] species;
    private final int[] meat;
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
            climate[i] = noise(dice);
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
    private float[] noise(Dice dice) {
        float[] map = new float[width * height];
        for (int knots = 4, weight = 3; weight > 0; knots *= 2, weight -= 2) {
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
        if (tick % BLOOM_TICKS == 0) {
            bloom(dice);
        }
    }

    private void visit(int x, int y, Dice dice) {
        int cell = y * width + x;
        int mass = plant[cell];
        float growth = GROWTH * mass * (PLANT_MAX - mass) / PLANT_MAX * soil[cell] / (soil[cell] + HALF_FED);
        int change = Math.min(soil[cell], dice.round(growth));
        soil[cell] -= change;
        setPlant(cell, mass + change);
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

    /**
     * A seed takes root where nothing lives, or where another pasture has been grazed down; but only
     * if its own is the one with the most living plants around. So zones advance as a front.
     */
    private void sow(int from, int to) {
        if (plant[to] > (species[to] == species[from] ? 0 : WEAK) || getStrongest(to) != species[from]) {
            return;
        }
        take(to, species[from]);
        setPlant(from, plant[from] - SEED);
        setPlant(to, plant[to] + SEED);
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

    /** The scarcest pasture blooms where the ground has been grazed down, out of what the soil keeps. */
    private void bloom(Dice dice) {
        int centerX = dice.below(width);
        int centerY = dice.below(height);
        int[] cells = new int[Food.PLANTS];
        for (byte kind : species) {
            cells[kind]++;
        }
        int scarcest = 0;
        for (int i = 1; i < Food.PLANTS; i++) {
            if (cells[i] < cells[scarcest]) {
                scarcest = i;
            }
        }
        int radius = BLOOM_MIN + dice.below(BLOOM_MIN);
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                int cell = cell(centerX + x, centerY + y);
                if (x * x + y * y <= radius * radius && plant[cell] <= WEAK) {
                    take(cell, scarcest);
                    int risen = Math.min(soil[cell], BLOOM);
                    soil[cell] -= risen;
                    setPlant(cell, plant[cell] + risen);
                }
            }
        }
    }

    /** Soil seeps towards the poorer of two cells. */
    private void spread(int a, int b) {
        int flow = (soil[a] - soil[b]) / 4;
        soil[a] -= flow;
        soil[b] += flow;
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
