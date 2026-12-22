package evolution;

/**
 * The ground: a torus of cells holding soil, one plant and meat. All three are the same matter in
 * whole units, and every method here only moves it from one place to another, so the total never
 * changes: what the living take is what the dead and the idle give back.
 */
final class World {
    static final int PLANT_MAX = 1000;
    /** Grazing never takes the roots, so a pasture always grows back. */
    static final int ROOTS = 60;
    /** The ground is revisited a slice of rows per tick, whole every this many ticks. */
    static final int ROUND = 25;
    /** Side of the blocks of cells in which smells are added up. */
    static final int BLOCK = 4;

    private static final int START_SOIL = 500;
    private static final int START_PLANT = 300;
    private static final int WARM_UP = 40;
    private static final float GROWTH = 0.19f;
    private static final float WITHER = 0.06f;
    /** Soil at which a plant grows at half its best. */
    private static final float HALF_FED = 200;
    /** Bare ground sprouts once in this many visits, with this much, taken from its soil. */
    private static final int SPORE_VISITS = 12;
    private static final int SPROUT = 40;
    private static final float ROT = 0.03f;
    /** Ticks the climate takes to move one cell. */
    private static final int CLIMATE_TICKS = 400;
    private static final int[] CLIMATE_X = { 1, -1, 0 };
    private static final int[] CLIMATE_Y = { 0, 1, -1 };

    final int width;
    final int height;
    private final int[] soil;
    private final int[] plant;
    private final byte[] species;
    private final int[] meat;
    /** Where each pasture feels at home: a smooth map for each, slowly sliding over the ground. */
    private final float[][] climate = new float[Food.PLANTS][];
    private final float[][] home;
    private final int[][] smell;
    private final int blocks;
    private int slideX;
    private int slideY;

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
        home = new float[Food.PLANTS][size];
        blocks = width / BLOCK;
        smell = new int[Food.COUNT][blocks * (height / BLOCK)];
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
        for (int tick = 0; tick < WARM_UP * ROUND; tick++) {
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
        if (tick % CLIMATE_TICKS == 0) {
            slideX = (int) (tick / CLIMATE_TICKS % width);
            slideY = (int) (tick / CLIMATE_TICKS % height);
            settleClimate();
        }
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
        int kind = species[cell];
        int mass = plant[cell];
        if (mass > 0) {
            float comfort = home[kind][cell];
            float growth = GROWTH * comfort * mass * (PLANT_MAX - mass) / PLANT_MAX * soil[cell] / (soil[cell] + HALF_FED);
            int change = Math.min(soil[cell], dice.round(growth));
            if (comfort < 0.2f) {
                change -= Math.min(mass, dice.round(WITHER * mass) + 1);
            }
            soil[cell] -= change;
            setPlant(cell, mass + change);
            if (mass > PLANT_MAX / 8 && dice.below(8) == 0) {
                sow(cell, kind, cell(x + dice.below(3) - 1, y + dice.below(3) - 1));
            }
        } else if (soil[cell] >= SPROUT && dice.below(SPORE_VISITS) == 0) {
            int best = 0;
            for (int i = 1; i < Food.PLANTS; i++) {
                if (home[i][cell] > home[best][cell]) {
                    best = i;
                }
            }
            species[cell] = (byte) best;
            soil[cell] -= SPROUT;
            setPlant(cell, SPROUT);
        }
        if (meat[cell] > 0) {
            int rotten = Math.min(meat[cell], dice.round(ROT * meat[cell]) + 1);
            addMeat(cell, -rotten);
            soil[cell] += rotten;
        }
        spread(cell, y * width + (x + 1) % width);
        spread(cell, (y + 1) % height * width + x);
    }

    /** A runner to a neighbouring cell, which takes it if it is bare or its plant is weaker there. */
    private void sow(int from, int kind, int to) {
        if (species[to] != kind) {
            if (plant[to] > 0 && (plant[to] > PLANT_MAX / 5 && home[species[to]][to] >= 0.2f
                    || home[kind][to] <= home[species[to]][to])) {
                return;
            }
            soil[to] += plant[to];
            setPlant(to, 0);
            species[to] = (byte) kind;
        }
        int runner = Math.min(20, PLANT_MAX - plant[to]);
        setPlant(from, plant[from] - runner);
        setPlant(to, plant[to] + runner);
    }

    /** Works out where each pasture is at home; only needed when the climate has moved. */
    private void settleClimate() {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int cell = y * width + x;
                float a = climateAt(0, x, y);
                float b = climateAt(1, x, y);
                float c = climateAt(2, x, y);
                home[0][cell] = comfort(a, Math.max(b, c));
                home[1][cell] = comfort(b, Math.max(a, c));
                home[2][cell] = comfort(c, Math.max(a, b));
            }
        }
    }

    /** How much at home a pasture is, 0 to 1: a half where it is as good as its best rival. */
    private static float comfort(float own, float rival) {
        return Math.max(0, Math.min(1, 0.5f + 5 * (own - rival)));
    }

    private float climateAt(int kind, int x, int y) {
        return climate[kind][cell(x + CLIMATE_X[kind] * slideX, y + CLIMATE_Y[kind] * slideY)];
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

    /** Takes a bite of the plant of a cell, down to its roots. */
    int graze(int cell, int bite) {
        int taken = Math.max(0, Math.min(bite, plant[cell] - ROOTS));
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
