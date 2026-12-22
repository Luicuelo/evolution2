package evolution;

import evolution.Genome.Stimulus;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The rules of the world. The same Random seed always gives the same run. */
final class Simulation {
    static final int TURN_TICKS = 10;
    static final int GENERATION_TICKS = 25;

    static final int FOOD_INFLUENCE = 2;
    static final int BACTERIUM_INFLUENCE = 4;

    static final float METABOLISM = 2;
    static final int ATTEMPT_COST = 5;
    static final int CHILD_ENERGY = Action.SPLIT.getCost() + ATTEMPT_COST;
    static final int FISSION_PERCENT = 2;
    static final int ATTACK_DAMAGE = 120;
    static final float PLANT_WORTH = 1.05f;
    static final float MEAT_WORTH = 1.2f;
    /** What a flagellated bacterium pays to advance and to live, and gets from eating. */
    static final float FLAGELLUM_FACTOR = 0.8f;

    private static final int WARM_UP = 400;
    private static final int SEEDS = 200;
    private static final int SEED_ATTEMPTS = 5000;

    /** Places in the census. The first three split the herbivores by favourite plant. */
    static final int CARNIVORES = 3;
    static final int HERBIVORES = 4;
    static final int PREDATORS = 5;

    private static final Influence FOOD = new Influence(FOOD_INFLUENCE);
    private static final Influence BACTERIA = new Influence(BACTERIUM_INFLUENCE);

    private final CellGrid grid;
    private final Random random;
    private final List<Organism> organisms = new ArrayList<>();

    private long tick;
    private long lastId;
    private long births;
    private final int[] census = new int[6];
    private final int[][][] geneSums = new int[Kind.COUNT][Stimulus.COUNT][Action.COUNT];

    private int windowBirths;
    private double windowBlue;
    private double windowCarnivore;

    Simulation(CellGrid grid, Random random) {
        this(grid, random, WARM_UP, SEEDS);
    }

    Simulation(CellGrid grid, Random random, int warmUp, int seeds) {
        this.grid = grid;
        this.random = random;
        for (int i = 0; i < warmUp; i++) {
            grid.grow(random);
        }
        for (int i = 0; i < seeds; i++) {
            seed();
        }
    }

    private void seed() {
        int x;
        int y;
        int attempts = 0;
        do {
            x = random.nextInt(grid.getWidth());
            y = random.nextInt(grid.getHeight());
        } while (grid.getPlant(grid.index(x, y)) < 0 && ++attempts < SEED_ATTEMPTS);
        add(new Organism(++lastId, 0, 0, Genome.random(random), x, y,
                random.nextInt(Direction.COUNT), Organism.MAX_ENERGY));
    }

    /** Brings a bacterium into the world. */
    void add(Organism organism) {
        organisms.add(organism);
        grid.add(organism);
        count(organism, 1);
    }

    private void count(Organism organism, int sign) {
        if (organism.isCarnivore()) {
            census[CARNIVORES] += sign;
            if (organism.isPredator()) {
                census[PREDATORS] += sign;
            }
        } else {
            census[HERBIVORES] += sign;
            census[organism.getFavouritePlant()] += sign;
        }
        int[][] sums = geneSums[organism.kind.ordinal()];
        for (Stimulus stimulus : Stimulus.READING) {
            Chromosome chromosome = organism.genome.get(stimulus);
            for (int i = 0; i < chromosome.size(); i++) {
                sums[stimulus.ordinal()][chromosome.get(i).ordinal()] += sign;
            }
        }
    }

    // ---- The clock --------------------------------------------------------------------------

    void tick() {
        boolean turnStarts = tick % TURN_TICKS == 0;
        if (turnStarts) {
            sweep(true);
        }
        sweep(false);
        tick++;
        if (tick % GENERATION_TICKS == 0) {
            grid.grow(random);
        }
    }

    /** Goes over the bacteria alive at the start, dropping the dead; children wait at the end. */
    private void sweep(boolean turnStarts) {
        int size = organisms.size();
        int kept = 0;
        for (int i = 0; i < size; i++) {
            Organism organism = organisms.get(i);
            if (organism.isAlive()) {
                if (turnStarts) {
                    startTurn(organism);
                } else {
                    act(organism);
                }
            }
            if (organism.isAlive()) {
                organisms.set(kept++, organism);
            } else {
                grid.remove(organism);
                grid.dropMeat(organism);
                count(organism, -1);
            }
        }
        organisms.subList(kept, size).clear();
    }

    private void startTurn(Organism organism) {
        organism.clearQueue();
        organism.energy -= organism.flagellated ? METABOLISM * FLAGELLUM_FACTOR : METABOLISM;
        if (!organism.isAlive()) {
            return;
        }
        for (Stimulus stimulus : Stimulus.READING) {
            if (stimulus != Stimulus.NONE && organism.genome.get(stimulus).size() > 0
                    && fires(organism, stimulus)) {
                organism.enqueue(stimulus);
            }
        }
        if (organism.getQueued() == 0) {
            organism.enqueue(Stimulus.NONE);
        }
    }

    private void act(Organism organism) {
        int steps = (organism.getQueued() + TURN_TICKS - 1) / TURN_TICKS;
        while (steps-- > 0 && organism.hasStep() && organism.isAlive()) {
            Action action = organism.nextAction();
            execute(organism, action, organism.takeCause());
        }
    }

    // ---- Senses -----------------------------------------------------------------------------

    /** ALONE is the other way round: it holds when the search finds nobody. */
    private boolean fires(Organism organism, Stimulus stimulus) {
        return (find(organism, stimulus) >= 0) != (stimulus == Stimulus.ALONE);
    }

    private static Influence influence(Stimulus stimulus) {
        return switch (stimulus) {
            case YELLOW, GREEN, BLUE, PLANT, MEAT -> FOOD;
            default -> BACTERIA;
        };
    }

    /** The place, in the influence of a stimulus, of its nearest target, or -1. */
    private int find(Organism organism, Stimulus stimulus) {
        Influence influence = influence(stimulus);
        int[] dx = influence.dx[organism.direction];
        int[] dy = influence.dy[organism.direction];
        for (int i = 0; i < influence.size; i++) {
            int cell = grid.index(organism.x + dx[i], organism.y + dy[i]);
            boolean found = switch (stimulus) {
                case YELLOW -> grid.getPlant(cell) == Genome.YELLOW_GENE;
                case GREEN -> grid.getPlant(cell) == Genome.GREEN_GENE;
                case BLUE -> grid.getPlant(cell) == Genome.BLUE_GENE;
                case PLANT -> grid.getPlant(cell) >= 0;
                case MEAT -> grid.getMeat(cell) > 0;
                case BACTERIUM, HERBIVORE, PREDATOR, ALONE -> findIn(cell, organism, stimulus) != null;
                case NONE -> false;
            };
            if (found) {
                return i;
            }
        }
        return -1;
    }

    private Organism findIn(int cell, Organism seer, Stimulus stimulus) {
        for (Organism other = grid.getFirst(cell); other != null; other = other.next) {
            if (other != seer && other.isAlive() && switch (stimulus) {
                case BACTERIUM -> other.isCarnivore() == seer.isCarnivore();
                case HERBIVORE -> !other.isCarnivore();
                case PREDATOR -> other.isPredator();
                case ALONE -> true;
                default -> false;
            }) {
                return other;
            }
        }
        return null;
    }

    // ---- Actions ----------------------------------------------------------------------------

    private void execute(Organism organism, Action action, Stimulus cause) {
        switch (action) {
            case EAT -> eat(organism);
            case ATTACK -> attack(organism);
            case SPLIT -> split(organism);
            case TURN_TO -> face(organism, cause, 0);
            case TURN_AWAY -> face(organism, cause, 4);
            case TURN_LEFT -> turn(organism, -1);
            case TURN_RIGHT -> turn(organism, 1);
            case ADVANCE -> advance(organism);
        }
    }

    /** Charges an action; false if the bacterium died paying it. */
    private static boolean pay(Organism organism, float cost) {
        organism.energy -= cost;
        return organism.isAlive();
    }

    /** Looks for the target again, now, and turns straight to it or to the opposite side. */
    private void face(Organism organism, Stimulus cause, int turn) {
        if (!pay(organism, Action.TURN_TO.getCost())) {
            return;
        }
        int target = find(organism, cause);
        if (target >= 0) {
            Influence influence = influence(cause);
            int heading = Direction.toward(influence.dx[organism.direction][target],
                    influence.dy[organism.direction][target]);
            if (heading >= 0) {
                organism.direction = Direction.turn(heading, turn);
            }
        }
    }

    private static void turn(Organism organism, int steps) {
        if (pay(organism, Action.TURN_LEFT.getCost())) {
            organism.direction = Direction.turn(organism.direction, steps);
        }
    }

    private void advance(Organism organism) {
        float cost = Action.ADVANCE.getCost();
        if (pay(organism, organism.flagellated ? cost * FLAGELLUM_FACTOR : cost)) {
            grid.move(organism, organism.x + Direction.DX[organism.direction],
                    organism.y + Direction.DY[organism.direction]);
        }
    }

    /** The meal comes first and is paid for afterwards, so it can save a starving bacterium. */
    private void eat(Organism organism) {
        int gain = 0;
        for (int dy = -FOOD_INFLUENCE; dy <= FOOD_INFLUENCE; dy++) {
            for (int dx = -FOOD_INFLUENCE; dx <= FOOD_INFLUENCE; dx++) {
                int cell = grid.index(organism.x + dx, organism.y + dy);
                int plant = grid.getPlant(cell);
                if (plant >= 0 && random.nextFloat() < organism.affinity[plant]) {
                    gain += Math.round(organism.affinity[plant] * grid.getPlantLife(cell) * PLANT_WORTH);
                    grid.removePlant(cell);
                }
                int meat = grid.getMeat(cell);
                if (meat > 0 && random.nextFloat() < organism.carnivore) {
                    gain += Math.round(organism.carnivore * meat * MEAT_WORTH);
                    grid.removeMeat(cell);
                }
            }
        }
        if (organism.flagellated) {
            gain = Math.round(gain * FLAGELLUM_FACTOR);
        }
        organism.energy = Math.min(Organism.MAX_ENERGY, organism.energy + gain);
        pay(organism, Action.EAT.getCost());
    }

    /** Only carnivores attack, and only herbivores suffer; without a victim it is free. */
    private void attack(Organism organism) {
        if (!organism.isCarnivore() || !hasVictim(organism) || !pay(organism, Action.ATTACK.getCost())) {
            return;
        }
        for (int dy = -FOOD_INFLUENCE; dy <= FOOD_INFLUENCE; dy++) {
            for (int dx = -FOOD_INFLUENCE; dx <= FOOD_INFLUENCE; dx++) {
                Organism other = grid.getFirst(grid.index(organism.x + dx, organism.y + dy));
                for (; other != null; other = other.next) {
                    // A victim left at zero is collected in its own tick.
                    if (!other.isCarnivore() && other.isAlive() && random.nextFloat() < organism.carnivore) {
                        other.energy -= ATTACK_DAMAGE;
                    }
                }
            }
        }
    }

    private boolean hasVictim(Organism organism) {
        for (int dy = -FOOD_INFLUENCE; dy <= FOOD_INFLUENCE; dy++) {
            for (int dx = -FOOD_INFLUENCE; dx <= FOOD_INFLUENCE; dx++) {
                if (findIn(grid.index(organism.x + dx, organism.y + dy), organism, Stimulus.HERBIVORE) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** With a mate at hand, a sexual birth; without one, a small chance of fission. */
    private void split(Organism father) {
        if (father.energy <= CHILD_ENERGY) {
            return;
        }
        father.energy -= ATTEMPT_COST;
        Organism mother = father;
        int place = find(father, Stimulus.BACTERIUM);
        if (place >= 0) {
            int cell = grid.index(father.x + BACTERIA.dx[father.direction][place],
                    father.y + BACTERIA.dy[father.direction][place]);
            mother = findIn(cell, father, Stimulus.BACTERIUM);
        } else if (random.nextInt(100) >= FISSION_PERCENT) {
            return;
        }
        father.energy -= Action.SPLIT.getCost();
        int side = random.nextInt(Direction.COUNT);
        Organism child = new Organism(++lastId, father.id, mother.id,
                Genome.mixed(father.genome, mother.genome, random),
                grid.wrapX(father.x + Direction.DX[side]), grid.wrapY(father.y + Direction.DY[side]),
                father.direction, CHILD_ENERGY);
        add(child);
        births++;
        windowBirths++;
        windowBlue += child.genome.getPlantShare(Genome.BLUE_GENE);
        windowCarnivore += child.carnivore;
    }

    // ---- What can be read -------------------------------------------------------------------

    CellGrid getGrid() {
        return grid;
    }

    long getTick() {
        return tick;
    }

    long getBirths() {
        return births;
    }

    List<Organism> getOrganisms() {
        return organisms;
    }

    int getCensus(int place) {
        return census[place];
    }

    /** Genes of an action in the chromosomes of a stimulus, over all the living of a kind. */
    int getGeneSum(Kind kind, Stimulus stimulus, Action action) {
        return geneSums[kind.ordinal()][stimulus.ordinal()][action.ordinal()];
    }

    /** Mean blue share of those born since the last clearWindow(). */
    double getBornBlue() {
        return windowBirths == 0 ? 0 : windowBlue / windowBirths;
    }

    double getBornCarnivore() {
        return windowBirths == 0 ? 0 : windowCarnivore / windowBirths;
    }

    void clearWindow() {
        windowBirths = 0;
        windowBlue = 0;
        windowCarnivore = 0;
    }
}
