package evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The ground of the world: the plant that fills each cell, the life that plant still has and the meat.
 *
 * <p>The world is closed: right joins left and bottom joins top, so the plants of a patch grow
 * across an edge as if the grid had no border.
 *
 * <p>The organisms are kept grouped by the cell their anchor falls on, which is how a search reads the
 * neighbourhood of one cell instead of walking every bacterium in the world.
 */
final class CellGrid {
    /** Full life of a plant, and full energy of an organism. */
    static final int MAX_INTENSITY = 255;
    /** Bytes of a colour, in BGRA. */
    static final int BYTES_PER_PIXEL = 4;
    /**
     * The three plants of the background, as palette indices: the dull version of each colour, so
     * that no plant ever looks like the bright mix of lime, yellow and blue the bacteria paint.
     */
    static final int GREEN = Palette.DARKGREEN.getIndex();
    static final int YELLOW = Palette.DARKGOLDENROD.getIndex();
    static final int BLUE = Palette.DARKBLUE.getIndex();
    /** The three plants, in the order a new island picks one of them. */
    private static final int[] PLANTS = {GREEN, YELLOW, BLUE};
    /** Life a plant cell loses every generation before the neighbours take their share. */
    private static final int LIFE_PER_GENERATION = 4;
    /** Extra life lost for each plant around a cell: the plants of a patch eat from the same patch. */
    private static final int LIFE_PER_NEIGHBOUR = 3;
    /**
     * Life the meat loses every generation, well under the life a plant loses: a corpse stays on the
     * ground long after the plant that fed it is gone, so the world fills with meat as the plants
     * run out.
     */
    private static final int MEAT_DECAY = 1;
    /**
     * Birth chance of one cell of the growth front, in percent, scaled by the life of the plant
     * that reproduces: the chance falls as the plant ages and loses life, so an old plant barely
     * gives birth. The fullest chance goes to a plant just under {@link #MATURE_LIFE}.
     */
    private static final int BIRTH_PERCENT = 65;
    /**
     * Life under which a plant reproduces: a plant with this life or more is still a child: it does
     * not spread yet and only who smells eats it. The two things always go together.
     */
    private static final int MATURE_LIFE = 170;
    /**
     * Life under which a plant is too old to reproduce: as in the real world, neither the very
     * young nor the very old give birth, only the adults between the two bounds. From here on the
     * plant is straw, which feeds little who does not smell.
     */
    private static final int OLD_LIFE = 50;
    /** A new island is dropped every this many generations. */
    private static final int GENERATIONS_PER_ISLAND = 7;
    /** Cells a new island starts with, dropped inside a square of three by three. */
    private static final int ISLAND_CELLS = 3;

    /** Plant that fills each cell, as a palette index; 0 where the cell is empty. */
    private final byte[][] background;
    /** Life of the plant of each cell, from 0 (empty) to {@link #MAX_INTENSITY}. */
    private final byte[][] state;
    /** Life the plants have one generation later, copied over {@link #state} at the end. */
    private final byte[][] nextState;
    /**
     * Life of the meat of each cell, from 0 (no meat) to {@link #MAX_INTENSITY}. Meat never grows:
     * it is only what a bacterium that died left behind, and it fades away generation after
     * generation.
     */
    private final byte[][] meat;
    /**
     * Cells holding each plant, by the palette index of the plant. Kept up to date on every change
     * of {@link #state} —sown, born, eaten, faded— so that counting the plants never walks the
     * grid.
     */
    private final int[] plantCells = new int[256];
    /** Cells holding meat, kept up to date on every change of {@link #meat} the same way. */
    private int meatCellCount;
    /** Generations grown so far: says every generation whether a new island is dropped. */
    private int generations;
    /** The organisms, grouped by the cell their anchor falls on. A cell nobody ever stood on holds no list. */
    private final List<Organism>[][] organismsOfCell;

    @SuppressWarnings({"unchecked", "rawtypes"})
    // The matrix of lists has to be built raw and cast: a type argument is not a class.
    CellGrid(int columns, int rows) {
        background = new byte[rows][columns];
        state = new byte[rows][columns];
        nextState = new byte[rows][columns];
        meat = new byte[rows][columns];
        organismsOfCell = (List<Organism>[][]) new List[rows][columns];
    }

    int rows() {
        return background.length;
    }

    int columns() {
        return background[0].length;
    }

    /** Adds an organism. The cell its anchor falls on must already be its own: it is indexed by it. */
    void addOrganism(Organism organism) {
        cell(organism.getX(), organism.getY()).add(organism);
    }

    /** Forgets an organism, so that a search no longer finds it. */
    void removeOrganism(Organism organism) {
        organismsOfCell[organism.getY()][organism.getX()].remove(organism);
    }

    /**
     * Moves the anchor of an organism to another cell, which is where a search finds it from then
     * on.
     */
    void moveOrganism(Organism organism, int cellX, int cellY) {
        organismsOfCell[organism.getY()][organism.getX()].remove(organism);
        organism.setX(cellX);
        organism.setY(cellY);
        cell(cellX, cellY).add(organism);
    }

    /** Organisms whose anchor lies on one cell, or null when nobody stands there. */
    List<Organism> organismsAt(int cellX, int cellY) {
        return organismsOfCell[cellY][cellX];
    }

    /** The list of one cell, created the first time an organism stands on it. */
    private List<Organism> cell(int cellX, int cellY) {
        List<Organism> found = organismsOfCell[cellY][cellX];
        if (found == null) {
            found = new ArrayList<>();
            organismsOfCell[cellY][cellX] = found;
        }
        return found;
    }

    /** Plant that fills one cell, as a palette index, or 0 when the cell is empty. */
    int plantAt(int cellX, int cellY) {
        return state[cellY][cellX] == 0 ? 0 : background[cellY][cellX];
    }

    /** Life of the plant of one cell, or 0 when it is empty. */
    int lifeAt(int cellX, int cellY) {
        return state[cellY][cellX] & 0xFF;
    }

    /** Whether the plant of one cell is young: see {@link #MATURE_LIFE}. */
    boolean isYoung(int cellX, int cellY) {
        return lifeAt(cellX, cellY) >= MATURE_LIFE;
    }

    /** Whether the plant of one cell is straw: see {@link #OLD_LIFE}. */
    boolean isStraw(int cellX, int cellY) {
        int life = lifeAt(cellX, cellY);
        return life > 0 && life < OLD_LIFE;
    }

    /** Takes the plant of one cell away, as a bacterium eating it does, and answers the life it had. */
    int eat(int cellX, int cellY) {
        int life = state[cellY][cellX] & 0xFF;
        if (life != 0) {
            plantCells[background[cellY][cellX] & 0xFF]--;
        }
        state[cellY][cellX] = 0;
        background[cellY][cellX] = 0;
        return life;
    }

    /** Life of the meat of one cell, or 0 when there is none. */
    int meatAt(int cellX, int cellY) {
        return meat[cellY][cellX] & 0xFF;
    }

    /** Takes the meat of one cell away, as a bacterium eating it does, and answers the life it had. */
    int eatMeat(int cellX, int cellY) {
        int life = meat[cellY][cellX] & 0xFF;
        if (life != 0) {
            meatCellCount--;
        }
        meat[cellY][cellX] = 0;
        return life;
    }

    /** Cells of the grid that hold one plant, by the palette index of the plant. */
    int plants(int species) {
        return plantCells[species];
    }

    /** Cells of the grid that hold meat. */
    int meatCells() {
        return meatCellCount;
    }

    /**
     * Leaves the meat of a bacterium that died on a square of {@code side} by {@code side} cells,
     * the anchor on its first one, each one with the given life and over the edges of the closed
     * world as well. Where a cell already holds meat it keeps the greater of the two lives, so a
     * corpse never lowers the meat that was there. A corpse with no life at all leaves nothing
     * behind.
     */
    void dropMeat(int cellX, int cellY, int side, int life) {
        if (life <= 0) {
            return;
        }
        for (int row = 0; row < side; row++) {
            for (int column = 0; column < side; column++) {
                int y = wrap(cellY + row, rows());
                int x = wrap(cellX + column, columns());
                int had = meat[y][x] & 0xFF;
                if (had == 0) {
                    meatCellCount++;
                }
                meat[y][x] = (byte) Math.max(had, life);
            }
        }
    }

    /**
     * One generation of the background plants. Every cell is counted against the generation that
     * ends, and the life of the generation that starts is left in {@link #nextState} until the
     * whole grid has been worked out: what is written in one cell never counts for the next one.
     *
     * <p>An empty cell with one or two plants around it gives birth with {@link #BIRTH_PERCENT}
     * scaled by the life of the plant that reproduces, so the chance falls with age, and a cell
     * with three or more around it never does, which is what keeps an island from filling up:
     * only its ragged front grows. A living cell loses {@link #LIFE_PER_GENERATION} plus
     * {@link #LIFE_PER_NEIGHBOUR} for each plant around it, because the neighbours eat from the
     * same patch, and it is empty again at zero. Meat loses {@link #MEAT_DECAY} as well, so a corpse
     * outlives the plants around it but does not stay on the ground for ever.
     */
    void grow(Random random) {
        if (generations % GENERATIONS_PER_ISLAND == 0) {
            seed(random);
        }
        generations++;
        nextGeneration(random);
    }

    /** Works out the whole grid one generation later and keeps it. */
    private void nextGeneration(Random random) {
        for (int cellY = 0; cellY < rows(); cellY++) {
            for (int cellX = 0; cellX < columns(); cellX++) {
                int neighbours = plantsAround(cellY, cellX);
                int life = state[cellY][cellX] & 0xFF;
                if (life != 0) {
                    int left = life - LIFE_PER_GENERATION - neighbours * LIFE_PER_NEIGHBOUR;
                    nextState[cellY][cellX] = (byte) Math.max(left, 0);
                    if (left <= 0) {
                        plantCells[background[cellY][cellX] & 0xFF]--;
                    }
                } else if (neighbours >= 1 && neighbours <= 2) {
                    // The plant that reproduces is the most alive one around: old plants lose the race.
                    int parent = parentAround(cellY, cellX);
                    int chance = BIRTH_PERCENT * (parent >> 8) / MAX_INTENSITY;
                    if (random.nextInt(100) < chance) {
                        nextState[cellY][cellX] = (byte) MAX_INTENSITY;
                        background[cellY][cellX] = (byte) parent;   // low byte: the species
                        plantCells[parent & 0xFF]++;
                    } else {
                        nextState[cellY][cellX] = 0;
                    }
                } else {
                    nextState[cellY][cellX] = 0;
                }
            }
        }
        for (int cellY = 0; cellY < rows(); cellY++) {
            byte[] lifeRow = state[cellY];
            byte[] nextRow = nextState[cellY];
            byte[] plantRow = background[cellY];
            byte[] meatRow = meat[cellY];
            for (int cellX = 0; cellX < columns(); cellX++) {
                if (nextRow[cellX] == 0) {
                    plantRow[cellX] = 0;    // no life left: the plant leaves the cell as well
                }
                lifeRow[cellX] = nextRow[cellX];
                if (meatRow[cellX] != 0) {
                    int left = Math.max((meatRow[cellX] & 0xFF) - MEAT_DECAY, 0);
                    meatRow[cellX] = (byte) left;
                    if (left == 0) {
                        meatCellCount--;
                    }
                }
            }
        }
    }

    /** Plants around one cell: its eight neighbours, over the edges of the world as well. */
    private int plantsAround(int cellY, int cellX) {
        int above = cellY == 0 ? rows() - 1 : cellY - 1;
        int below = cellY + 1 == rows() ? 0 : cellY + 1;
        int left = cellX == 0 ? columns() - 1 : cellX - 1;
        int right = cellX + 1 == columns() ? 0 : cellX + 1;
        byte[] lifeAbove = state[above];
        byte[] lifeRow = state[cellY];
        byte[] lifeBelow = state[below];
        return (lifeAbove[left] != 0 ? 1 : 0) + (lifeAbove[cellX] != 0 ? 1 : 0)
                + (lifeAbove[right] != 0 ? 1 : 0) + (lifeRow[left] != 0 ? 1 : 0)
                + (lifeRow[right] != 0 ? 1 : 0) + (lifeBelow[left] != 0 ? 1 : 0)
                + (lifeBelow[cellX] != 0 ? 1 : 0) + (lifeBelow[right] != 0 ? 1 : 0);
    }

    /**
     * Plant that reproduces into an empty cell: the adult plant around it with the most life,
     * packed as {@code life << 8 | species}. Children and old plants pack as zero and lose to an
     * adult, so a cell beside a fresh ring of newborns does not give birth. Answers zero as well
     * when every plant around is a child or too old, and then the cell does not give birth either.
     */
    private int parentAround(int cellY, int cellX) {
        int above = cellY == 0 ? rows() - 1 : cellY - 1;
        int below = cellY + 1 == rows() ? 0 : cellY + 1;
        int left = cellX == 0 ? columns() - 1 : cellX - 1;
        int right = cellX + 1 == columns() ? 0 : cellX + 1;
        byte[] lifeAbove = state[above];
        byte[] lifeRow = state[cellY];
        byte[] lifeBelow = state[below];
        byte[] plantAbove = background[above];
        byte[] plantRow = background[cellY];
        byte[] plantBelow = background[below];
        return Math.max(Math.max(alive(lifeAbove, plantAbove, left), alive(lifeAbove, plantAbove, cellX)),
                Math.max(Math.max(alive(lifeAbove, plantAbove, right), alive(lifeRow, plantRow, left)),
                        Math.max(Math.max(alive(lifeRow, plantRow, right), alive(lifeBelow, plantBelow, left)),
                                Math.max(alive(lifeBelow, plantBelow, cellX),
                                        alive(lifeBelow, plantBelow, right)))));
    }

    /**
     * One neighbour packed as {@code life << 8 | species}, so that the biggest packed value is the
     * neighbour with the most life. A child, a plant too old and an empty cell all pack as zero:
     * only an adult between {@link #OLD_LIFE} and {@link #MATURE_LIFE} reproduces.
     */
    private static int alive(byte[] life, byte[] plants, int cellX) {
        int neighbour = life[cellX] & 0xFF;
        return neighbour >= OLD_LIFE && neighbour < MATURE_LIFE
                ? neighbour << 8 | (plants[cellX] & 0xFF) : 0;
    }

    /** Drops a new island: a few cells of one plant, inside a square of three by three. */
    private void seed(Random random) {
        int species = PLANTS[random.nextInt(PLANTS.length)];
        int centreX = random.nextInt(columns());
        int centreY = random.nextInt(rows());
        plant(centreX, centreY, species);
        for (int cell = 1; cell < ISLAND_CELLS; cell++) {
            int cellX = (centreX + random.nextInt(3) - 1 + columns()) % columns();
            int cellY = (centreY + random.nextInt(3) - 1 + rows()) % rows();
            plant(cellX, cellY, species);
        }
    }

    /** Puts one cell of a plant on a cell of the grid, unless a plant is already there. */
    private void plant(int cellX, int cellY, int species) {
        if (state[cellY][cellX] == 0) {
            background[cellY][cellX] = (byte) species;
            state[cellY][cellX] = (byte) MAX_INTENSITY;
            plantCells[species]++;
        }
    }

    /**
     * Wraps a row or a column of the closed world: the one past the last is the first, and the one
     * before the first is the last.
     */
    private static int wrap(int cell, int size) {
        int wrapped = cell % size;
        return wrapped < 0 ? wrapped + size : wrapped;
    }

    /** The short way round from one place to another of a side of the world. */
    static float delta(float from, float to, int size) {
        float way = to - from;
        return way > size / 2f ? way - size : way < -size / 2f ? way + size : way;
    }
}
