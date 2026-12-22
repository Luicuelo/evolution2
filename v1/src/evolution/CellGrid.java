package evolution;

import java.util.Arrays;
import java.util.Random;

/**
 * The toroidal world and its picture. Plants and meat are independent layers, and each cell
 * knows the bacteria anchored in it; paint() stamps all of that on a BGRA framebuffer.
 */
final class CellGrid {
    static final int BYTES_PER_PIXEL = 4;
    /** Plant species as stored in a cell are 1..3; 0 is no plant. */
    static final int SPECIES = 3;

    static final int PLANT_LIFE = 255;
    private static final int PLANT_DECAY = 4;
    private static final int CROWD_DECAY = 3;
    private static final int ADULT_MIN = 50;
    private static final int ADULT_MAX = 200;
    private static final float BIRTH_CHANCE = 0.75f;
    private static final int ISLAND_PERIOD = 7;
    private static final int ISLAND_CELLS = 3;
    private static final int CORPSE_LIFE = 127;
    /** Below this energy the contour of a bacterium fades too. */
    private static final float SOLID_FADE = 50;

    private static final Palette[] PLANT_COLORS = { Palette.DARKGOLDENROD, Palette.DARKGREEN, Palette.DARKBLUE };
    private static final Palette MEAT_COLOR = Palette.PINK;

    private final int width;
    private final int height;
    private final int cellSize;

    private byte[] species;
    private int[] life;
    private byte[] nextSpecies;
    private int[] nextLife;
    private final int[] meat;
    private final Organism[] anchored;

    private final int[] plantCells = new int[SPECIES];
    private int meatCellCount;
    private int generation;

    private final int[] cells;
    private final byte[] pixels;

    CellGrid(int pixelWidth, int pixelHeight, int cellSize) {
        if (cellSize < 1 || pixelWidth / cellSize < 32 || pixelHeight / cellSize < 32) {
            throw new IllegalArgumentException("The world needs at least 32 x 32 cells");
        }
        this.cellSize = cellSize;
        width = pixelWidth / cellSize;
        height = pixelHeight / cellSize;
        int size = width * height;
        species = new byte[size];
        nextSpecies = new byte[size];
        life = new int[size];
        nextLife = new int[size];
        meat = new int[size];
        anchored = new Organism[size];
        cells = new int[size];
        pixels = new byte[size * cellSize * cellSize * BYTES_PER_PIXEL];
    }

    // ---- Geometry ---------------------------------------------------------------------------

    int getWidth() {
        return width;
    }

    int getHeight() {
        return height;
    }

    int getCellSize() {
        return cellSize;
    }

    int wrapX(int x) {
        return x < 0 ? x + width : x >= width ? x - width : x;
    }

    int wrapY(int y) {
        return y < 0 ? y + height : y >= height ? y - height : y;
    }

    /** The index of a cell at most one world away from the grid. */
    int index(int x, int y) {
        return wrapY(y) * width + wrapX(x);
    }

    // ---- Plants -----------------------------------------------------------------------------

    /** One generation: every plant and every birth is worked out from the previous state. */
    void grow(Random random) {
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int up = wrapY(y - 1) * width;
            int down = wrapY(y + 1) * width;
            for (int x = 0; x < width; x++) {
                int left = x == 0 ? width - 1 : x - 1;
                int right = x == width - 1 ? 0 : x + 1;
                int cell = row + x;
                int neighbours = alive(up + left) + alive(up + x) + alive(up + right)
                        + alive(row + left) + alive(row + right)
                        + alive(down + left) + alive(down + x) + alive(down + right);
                byte kind = species[cell];
                int remaining = 0;
                if (kind != 0) {
                    remaining = life[cell] - PLANT_DECAY - CROWD_DECAY * neighbours;
                    if (remaining <= 0) {
                        remaining = 0;
                        plantCells[kind - 1]--;
                        kind = 0;
                    }
                } else if (neighbours == 1 || neighbours == 2) {
                    int parent = older(up + left, older(up + x, older(up + right, older(row + left,
                            older(row + right, older(down + left, older(down + x, older(down + right, -1))))))));
                    if (parent >= 0 && random.nextFloat() < BIRTH_CHANCE * life[parent] / PLANT_LIFE) {
                        kind = species[parent];
                        remaining = PLANT_LIFE;
                        plantCells[kind - 1]++;
                    }
                }
                nextSpecies[cell] = kind;
                nextLife[cell] = remaining;
            }
        }
        byte[] oldSpecies = species;
        species = nextSpecies;
        nextSpecies = oldSpecies;
        int[] oldLife = life;
        life = nextLife;
        nextLife = oldLife;

        for (int cell = 0; cell < meat.length; cell++) {
            if (meat[cell] > 0 && --meat[cell] == 0) {
                meatCellCount--;
            }
        }
        if (generation++ % ISLAND_PERIOD == 0) {
            sowIsland(random);
        }
    }

    private int alive(int cell) {
        return species[cell] != 0 ? 1 : 0;
    }

    /** Whichever has more life of an adult candidate and the best so far, or -1. */
    private int older(int candidate, int best) {
        int age = life[candidate];
        if (age < ADULT_MIN || age >= ADULT_MAX) {
            return best;
        }
        return best < 0 || age > life[best] ? candidate : best;
    }

    /** Three cells of a 3 x 3 square, all of one species; an occupied cell is left as it is. */
    private void sowIsland(Random random) {
        int x = random.nextInt(width);
        int y = random.nextInt(height);
        byte kind = (byte) (1 + random.nextInt(SPECIES));
        int left = ISLAND_CELLS;
        for (int i = 0; i < 9; i++) {
            if (random.nextInt(9 - i) < left) {
                left--;
                int cell = index(x + i % 3, y + i / 3);
                if (species[cell] == 0) {
                    species[cell] = kind;
                    life[cell] = PLANT_LIFE;
                    plantCells[kind - 1]++;
                }
            }
        }
    }

    /** The species in a cell, 0..2, or -1 if there is no plant. */
    int getPlant(int cell) {
        return species[cell] - 1;
    }

    int getPlantLife(int cell) {
        return life[cell];
    }

    void removePlant(int cell) {
        plantCells[species[cell] - 1]--;
        species[cell] = 0;
        life[cell] = 0;
    }

    int getPlantCells(int plant) {
        return plantCells[plant];
    }

    int getPlantCells() {
        return plantCells[0] + plantCells[1] + plantCells[2];
    }

    // ---- Meat -------------------------------------------------------------------------------

    /** Leaves the corpse of a bacterium; it never lowers the meat already in a cell. */
    void dropMeat(Organism dead) {
        int amount = Math.round(CORPSE_LIFE * (1 - dead.carnivore));
        if (amount == 0) {
            return;
        }
        int side = dead.isCarnivore() ? 1 : 2;
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int cell = index(dead.x + x, dead.y + y);
                if (meat[cell] == 0) {
                    meatCellCount++;
                }
                meat[cell] = Math.max(meat[cell], amount);
            }
        }
    }

    int getMeat(int cell) {
        return meat[cell];
    }

    void removeMeat(int cell) {
        meat[cell] = 0;
        meatCellCount--;
    }

    int getMeatCells() {
        return meatCellCount;
    }

    // ---- Bacteria ---------------------------------------------------------------------------

    void add(Organism organism) {
        int cell = organism.y * width + organism.x;
        organism.previous = null;
        organism.next = anchored[cell];
        if (organism.next != null) {
            organism.next.previous = organism;
        }
        anchored[cell] = organism;
    }

    void remove(Organism organism) {
        if (organism.previous != null) {
            organism.previous.next = organism.next;
        } else {
            anchored[organism.y * width + organism.x] = organism.next;
        }
        if (organism.next != null) {
            organism.next.previous = organism.previous;
        }
        organism.next = null;
        organism.previous = null;
    }

    void move(Organism organism, int x, int y) {
        remove(organism);
        organism.x = wrapX(x);
        organism.y = wrapY(y);
        add(organism);
    }

    /** The first bacterium of a cell; the others follow through Organism.next. */
    Organism getFirst(int cell) {
        return anchored[cell];
    }

    // ---- Picture ----------------------------------------------------------------------------

    /** Stamps the whole state. The frame only moves the flagella. */
    void paint(int frame) {
        for (int cell = 0; cell < cells.length; cell++) {
            cells[cell] = meat[cell] > 0 ? MEAT_COLOR.getFade(meat[cell])
                    : species[cell] != 0 ? PLANT_COLORS[species[cell] - 1].getFade(life[cell] / 2)
                            : Palette.OPAQUE;
        }
        for (Organism first : anchored) {
            for (Organism organism = first; organism != null; organism = organism.next) {
                stamp(organism, frame);
            }
        }
        toPixels();
    }

    private void stamp(Organism organism, int frame) {
        float energy = Math.max(0, organism.energy);
        int inner = Palette.scale(organism.color, energy / Organism.MAX_ENERGY);
        int contour = energy >= SOLID_FADE ? organism.color : Palette.scale(organism.color, energy / SOLID_FADE);
        Sprite sprite = Sprite.get(organism.direction, organism.flagellated,
                (int) ((frame + organism.id) % Sprite.FRAMES));
        for (int i = 0; i < sprite.dx.length; i++) {
            cells[index(organism.x + sprite.dx[i], organism.y + sprite.dy[i])] = sprite.solid[i] ? contour : inner;
        }
    }

    private void toPixels() {
        int stride = width * cellSize * BYTES_PER_PIXEL;
        int cell = 0;
        for (int y = 0; y < height; y++) {
            int start = y * cellSize * stride;
            int pixel = start;
            for (int x = 0; x < width; x++) {
                int color = cells[cell++];
                for (int i = 0; i < cellSize; i++) {
                    pixels[pixel++] = (byte) color;
                    pixels[pixel++] = (byte) (color >> 8);
                    pixels[pixel++] = (byte) (color >> 16);
                    pixels[pixel++] = (byte) (color >> 24);
                }
            }
            for (int i = 1; i < cellSize; i++) {
                System.arraycopy(pixels, start, pixels, start + i * stride, stride);
            }
        }
    }

    /** The framebuffer itself, BGRA, not a copy. */
    byte[] getPixels() {
        return pixels;
    }

    /** Takes every plant and all the meat out of the world, for the checks. */
    void clearFood() {
        Arrays.fill(species, (byte) 0);
        Arrays.fill(life, 0);
        Arrays.fill(meat, 0);
        Arrays.fill(plantCells, 0);
        meatCellCount = 0;
    }

    /** Puts a plant in an empty cell, for the checks. */
    void putPlant(int cell, int plant, int amount) {
        species[cell] = (byte) (plant + 1);
        life[cell] = amount;
        plantCells[plant]++;
    }
}
