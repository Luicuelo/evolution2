package evolution;

import java.util.Arrays;

/**
 * The ground: a torus of cells holding soil, seeds, one plant and meat. All are the same matter in
 * whole units, and every method here only moves it from one place to another, so the total never
 * changes: what the living take is what the dead and the idle give back.
 */
final class World {
    static final int PLANT_MAX = 1000;
    /** The ground is revisited a slice of rows per tick, whole every this many ticks. */
    static final int ROUND = 25;
    /** Side of the blocks of cells in which smells are added up. */
    static final int BLOCK = 4;

    private static final int START_SOIL = 470;
    private static final int START_SEEDS = 3;
    private static final int START_PLANT = 500;
    /** How many hills a side the maps of where each plant is sown have, and how high the land must be: the rest is void. */
    private static final int PATCHES = 10;
    static final float LAND = 0.8f;
    private static final int WARM_UP = 30;
    private static final float GROWTH = 0.4f;
    /** Soil at which a plant grows at half its best. */
    private static final float HALF_FED = 200;
    /** Plant from which it is grown up, and leaves seeds. */
    static final int MATURE = 150;
    /** What a seed is made of, and what comes up from it. */
    static final int SEED = 10;
    private static final int SPROUT = 50;
    /** Visits a plant lives before it dries up, what it then loses in each, and the rest that falls at once. */
    private static final float LIFE = 80;
    private static final float WITHERING = 0.12f;
    private static final int DRY = 25;
    /** What a sprout takes of manure to start with, and how many times faster grass grows on plenty. */
    private static final int MANURE = 160;
    private static final int MANURED = 4;
    /** How far seeds usually fall, one in how many visits, and how many fit in a cell. */
    private static final float THROW = 3.5f;
    private static final int SOWING = 3;
    static final int SEEDS_MAX = 3;
    /** The part of the seeds that rots in each visit, and in how many of them one comes up in a bare cell. */
    private static final float SEED_ROT = 0.05f;
    private static final int SPROUTING = 3;
    /** Plants per cell, among those around, at which there is nothing left for any of them to grow. */
    private static final float CROWD = 600;
    /** Side, in blocks, of the square around a seed that must be mostly of its kind. */
    private static final int HOME = 3;
    /** Plants there must be in that square for a seed to come up, unless it lies on this much manure. */
    private static final int SHELTER = 4500;
    private static final int RICH = 120;
    /** Every how many ticks the wind starts an island somewhere, how wide it is and what comes up in each cell. */
    private static final int GUST = 16;
    private static final int CLUMP = 5;
    private static final int CLUMP_PLANT = 200;
    private static final int[] RING_X = { 1, 1, 0, -1, -1, -1, 0, 1, 3, 2, 0, -2, -3, -2, 0, 2 };
    private static final int[] RING_Y = { 0, 1, 1, 1, 0, -1, -1, -1, 0, 2, 3, 2, 0, -2, -3, -2 };
    /** The parts of the meat and of the manure of a cell that turn into something else in each visit. */
    private static final float ROT = 0.012f;
    private static final float MANURE_LOSS = 0.02f;

    final int width;
    final int height;
    private final int[] soil;
    private final int[] plant;
    /** What the plant of each cell is, and the visits left before it is old. */
    private final byte[] species;
    private final int[] life;
    /** The seeds of each plant waiting in the ground of each cell: that is all there is to a zone. */
    private final int[][] seeds;
    private final int[] meat;
    /** What meat turns into: it feeds the plants that come upon it before it is lost in the soil. */
    private final int[] manure;
    /** How good the ground of each cell is, around 1 and always the same: fronts do not advance evenly. */
    private final float[] fertility;
    private final int[][] smell;
    private final int[][] seedSmell;
    private final int blocks;
    /** Without wind nothing comes from far away: what there is, is all there will be. */
    boolean windy = true;

    /** Plants grow to start with where the land is higher than that: LAND leaves islands, and 0 no void at all. */
    World(int width, int height, float land, Dice dice) {
        if (width % BLOCK != 0 || height % BLOCK != 0 || height % ROUND != 0 || width < 100 || height < 100) {
            throw new IllegalArgumentException("The sides must be multiples of 100");
        }
        this.width = width;
        this.height = height;
        int size = width * height;
        soil = new int[size];
        plant = new int[size];
        species = new byte[size];
        life = new int[size];
        seeds = new int[Food.PLANTS][size];
        meat = new int[size];
        manure = new int[size];
        blocks = width / BLOCK;
        smell = new int[Food.COUNT][blocks * (height / BLOCK)];
        seedSmell = new int[Food.PLANTS][smell[0].length];
        // What is sown in each cell to start with: the plant with the highest of three smooth maps.
        float[][] climate = new float[Food.PLANTS][];
        for (int i = 0; i < climate.length; i++) {
            climate[i] = noise(dice, PATCHES);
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
            if (climate[best][cell] < land) {
                soil[cell] += START_SEEDS * SEED + START_PLANT;
                continue;
            }
            addSeeds(cell, best, START_SEEDS);
            root(cell, best, START_PLANT, dice);
            life[cell] = dice.below(life[cell]);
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
        if (windy && tick % GUST == 0) {
            blow(dice);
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

    /** The wind drops a handful of a plant anywhere, made of the soil it falls on. Says the cell in the middle. */
    int blow(Dice dice) {
        int x = dice.below(width);
        int y = dice.below(height);
        int kind = dice.below(Food.PLANTS);
        for (int i = 0; i < CLUMP * CLUMP; i++) {
            int cell = cell(x + i % CLUMP - CLUMP / 2, y + i / CLUMP - CLUMP / 2);
            if (plant[cell] == 0 && soil[cell] >= CLUMP_PLANT) {
                soil[cell] -= CLUMP_PLANT;
                root(cell, kind, CLUMP_PLANT, dice);
            }
        }
        return y * width + x;
    }

    private void visit(int x, int y, Dice dice) {
        int cell = y * width + x;
        rot(cell, dice);
        if (plant[cell] == 0) {
            sprout(cell, dice);
        } else if (life[cell] <= 0) {
            wither(cell);
        } else {
            life[cell]--;
            thrive(x, y, cell, dice);
        }
        spread(cell, y * width + (x + 1) % width);
        spread(cell, (y + 1) % height * width + x);
    }

    /** Little by little meat turns into manure, and manure and seeds into soil. */
    private void rot(int cell, Dice dice) {
        if (manure[cell] > 0) {
            int lost = Math.min(manure[cell], dice.round(MANURE_LOSS * manure[cell]) + 1);
            manure[cell] -= lost;
            soil[cell] += lost;
        }
        if (meat[cell] > 0) {
            int rotten = Math.min(meat[cell], dice.round(ROT * meat[cell]) + 1);
            addMeat(cell, -rotten);
            manure[cell] += rotten;
        }
        for (int kind = 0; kind < Food.PLANTS; kind++) {
            if (seeds[kind][cell] > 0) {
                int rotten = dice.round(SEED_ROT * seeds[kind][cell]);
                addSeeds(cell, kind, -rotten);
                soil[cell] += rotten * SEED;
            }
        }
    }

    /** Young, a plant only grows; grown up, it leaves seeds around too. */
    private void thrive(int x, int y, int cell, Dice dice) {
        int mass = plant[cell];
        // The more plants around, the less there is for each: the edge of a meadow outgrows its middle.
        float room = Math.max(0, 1 - getPlants(x, y) / CROWD);
        float boost = 1 + (MANURED - 1) * Math.min(1, manure[cell] / 50f);
        float growth = GROWTH * fertility[cell] * boost * room * mass
                * (PLANT_MAX - mass) / PLANT_MAX * soil[cell] / (soil[cell] + HALF_FED);
        int change = Math.min(Math.min(soil[cell], PLANT_MAX - mass), dice.round(growth));
        soil[cell] -= change;
        setPlant(cell, mass + change);
        if (plant[cell] >= MATURE && dice.below(SOWING) == 0) {
            int to = cell(x + Math.round(THROW * dice.bell()), y + Math.round(THROW * dice.bell()));
            if (countSeeds(to) < SEEDS_MAX) {
                setPlant(cell, plant[cell] - SEED);
                addSeeds(to, species[cell], 1);
            }
        }
    }

    /** An old plant leaves no more seeds, and dries up until there is nothing left of it. */
    private void wither(int cell) {
        int lost = plant[cell] <= DRY ? plant[cell] : Math.max(1, (int) (WITHERING * plant[cell]));
        setPlant(cell, plant[cell] - lost);
        soil[cell] += lost;
    }

    /** Where no plant stands one of the seeds comes up, any of them. On manure it does sooner, and half grown. */
    private void sprout(int cell, Dice dice) {
        int count = countSeeds(cell);
        if (count == 0) {
            return;
        }
        if (dice.below(manure[cell] > 0 ? 1 : SPROUTING) != 0) {
            return;
        }
        int pick = dice.below(count);
        int kind = 0;
        while (pick >= seeds[kind][cell]) {
            pick -= seeds[kind++][cell];
        }
        if (!isAtHome(cell, kind)) {
            return;
        }
        addSeeds(cell, kind, -1);
        int eaten = Math.min(manure[cell], MANURE);
        manure[cell] -= eaten;
        int drawn = Math.min(soil[cell], SPROUT - SEED);
        soil[cell] -= drawn;
        root(cell, kind, SEED + drawn + eaten, dice);
    }

    /**
     * Whether a seed has enough of its own around to come up, and no more of any other plant. So an island
     * only grows at its shore, pastures keep apart, and one that is razed stays bare: its seeds wait for
     * the shore to come back, or for somebody to die on them.
     */
    private boolean isAtHome(int cell, int kind) {
        int x = cell % width / BLOCK;
        int y = cell / width / BLOCK;
        int rows = height / BLOCK;
        int[] mass = new int[Food.PLANTS];
        for (int i = 0; i < HOME * HOME; i++) {
            int block = (y + i / HOME - HOME / 2 + rows) % rows * blocks + (x + i % HOME - HOME / 2 + blocks) % blocks;
            for (int other = 0; other < mass.length; other++) {
                mass[other] += smell[other][block];
            }
        }
        return (mass[kind] >= SHELTER || manure[cell] >= RICH) && mass[kind] >= Math.max(mass[0], Math.max(mass[1], mass[2]));
    }

    /** Some live twice as long as others, so that meadows do not die all at once. */
    private void root(int cell, int kind, int mass, Dice dice) {
        species[cell] = (byte) kind;
        life[cell] = Math.round(LIFE * (0.67f + 0.67f * dice.unit()));
        setPlant(cell, mass);
    }

    /** Plants per cell around one, from the cells of two rings: round, so that no grid shows in the grass. */
    private float getPlants(int x, int y) {
        int mass = 4 * plant[y * width + x];
        for (int i = 0; i < RING_X.length; i++) {
            mass += plant[cell(x + RING_X[i], y + RING_Y[i])];
        }
        return mass / (4f + RING_X.length);
    }

    /** Soil seeps towards the poorer of two cells. */
    private void spread(int a, int b) {
        int flow = (soil[a] - soil[b]) / 4;
        soil[a] -= flow;
        soil[b] += flow;
    }

    // ---- Moving matter ----------------------------------------------------------------------

    /** Changes the seeds of a kind in a cell; each is SEED units of matter. */
    private void addSeeds(int cell, int kind, int count) {
        seeds[kind][cell] += count;
        seedSmell[kind][block(cell)] += count * SEED;
    }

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

    /** Takes a bite of the plant of a cell. Eaten whole it is dead, and the place is for the seeds there are. */
    int graze(int cell, int bite) {
        int taken = Math.min(bite, plant[cell]);
        setPlant(cell, plant[cell] - taken);
        return taken;
    }

    /** Takes seeds of a kind, and says how many. */
    int takeSeeds(int cell, int kind, int bite) {
        int taken = Math.min(bite, seeds[kind][cell]);
        addSeeds(cell, kind, -taken);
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

    /** The same with manure. */
    void dropManure(float x, float y, int amount) {
        for (int i = 0; i < 9; i++) {
            int part = amount / (9 - i);
            amount -= part;
            manure[cell((int) x + i % 3 - 1, (int) y + i / 3 - 1)] += part;
        }
    }

    /** Takes soil from the nine cells around one, as much as there is up to an amount. */
    int dig(int cell, int amount) {
        int dug = 0;
        for (int i = 0; i < 9; i++) {
            int near = cell(cell % width + i % 3 - 1, cell / width + i / 3 - 1);
            int part = Math.min(soil[near], amount - dug);
            soil[near] -= part;
            dug += part;
        }
        return dug;
    }

    // ---- Reading ----------------------------------------------------------------------------

    int getSoil(int cell) {
        return soil[cell];
    }

    int getPlant(int cell) {
        return plant[cell];
    }

    /** Whether the plant of a cell is drying up. */
    boolean isOld(int cell) {
        return life[cell] <= 0;
    }

    int getSeeds(int cell, int kind) {
        return seeds[kind][cell];
    }

    private int countSeeds(int cell) {
        return seeds[0][cell] + seeds[1][cell] + seeds[2][cell];
    }

    /** What the plant of a cell is, or was if there is none, as the ordinal of its food. */
    int getSpecies(int cell) {
        return species[cell];
    }

    int getManure(int cell) {
        return manure[cell];
    }

    int getMeat(int cell) {
        return meat[cell];
    }

    /** How strongly a place smells of a food, from 0 to 1, with its seeds or without. */
    float getSmell(int food, float x, float y, boolean withSeeds) {
        int blockX = Math.floorMod((int) Math.floor(x), width) / BLOCK;
        int blockY = Math.floorMod((int) Math.floor(y), height) / BLOCK;
        float full = BLOCK * BLOCK * PLANT_MAX * (food == Food.MEAT.ordinal() ? 0.25f : 1);
        int block = blockY * blocks + blockX;
        int all = smell[food][block] + (withSeeds ? seedSmell[food][block] : 0);
        return Math.min(1, all / full);
    }

    /** The plant with the most seeds. */
    Food getWidest() {
        int best = 0;
        for (int kind = 1; kind < Food.PLANTS; kind++) {
            if (getSeedMatter(kind) > getSeedMatter(best)) {
                best = kind;
            }
        }
        return Food.ALL[best];
    }

    private long getSeedMatter(int kind) {
        return Arrays.stream(seedSmell[kind]).asLongStream().sum();
    }

    /** All the matter in seeds. */
    long getTotalSeeds() {
        return getSeedMatter(0) + getSeedMatter(1) + getSeedMatter(2);
    }

    /** All the matter of one kind of food in the world. */
    long getTotal(Food food) {
        long total = 0;
        for (int amount : smell[food.ordinal()]) {
            total += amount;
        }
        return total;
    }

    /** All the soil, with the manure in it. */
    long getTotalSoil() {
        return Arrays.stream(soil).asLongStream().sum() + Arrays.stream(manure).asLongStream().sum();
    }
}
