package evolution;

import java.util.List;
import java.util.Random;

/** A world with its clock: the ground, the bacteria on it and the tick they are at. A seed always gives the same story. */
final class World {
    static final int WIDTH = 800;
    static final int HEIGHT = 800;

    final CellGrid cells;
    final Simulation simulation;
    private long tick;

    World(long seed) {
        this(seed, WIDTH, HEIGHT);
    }

    World(long seed, int columns, int rows) {
        cells = new CellGrid(columns, rows);
        simulation = new Simulation(new Random(seed));
        simulation.initialize(cells);
    }

    void tick() {
        simulation.step(cells, tick);
        tick++;
    }

    long getTick() {
        return tick;
    }

    List<Organism> getBacteria() {
        return simulation.getBacteria();
    }
}
