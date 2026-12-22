package evolution;

import java.util.Locale;
import java.util.Random;

/** Runs the engine without a window and writes the start and a CSV line every 1000 ticks. */
final class Headless {
    private static final int PERIOD = 1000;

    private Headless() {
    }

    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("usage: java evolution.Headless <seed> <ticks> [cell-size]");
            System.exit(1);
        }
        long seed = Long.parseLong(args[0]);
        long ticks = Long.parseLong(args[1]);
        int cellSize = args.length > 2 ? Integer.parseInt(args[2]) : 2;
        Simulation simulation = new Simulation(new CellGrid(800, 800, cellSize), new Random(seed));
        System.out.println("tick,bacteria,yellow,green,blue,carnivores,plants,meat,births,"
                + "meanBlue,meanCarnivore,bornBlue,bornCarnivore");
        write(simulation);
        while (simulation.getTick() < ticks) {
            simulation.tick();
            if (simulation.getTick() % PERIOD == 0) {
                write(simulation);
                simulation.clearWindow();
            }
        }
    }

    private static void write(Simulation simulation) {
        double blue = 0;
        double carnivore = 0;
        for (Organism organism : simulation.getOrganisms()) {
            blue += organism.genome.getPlantShare(Genome.BLUE_GENE);
            carnivore += organism.carnivore;
        }
        int living = simulation.getOrganisms().size();
        int divisor = Math.max(1, living);
        System.out.printf(Locale.ROOT, "%d,%d,%d,%d,%d,%d,%d,%d,%d,%.4f,%.4f,%.4f,%.4f%n",
                simulation.getTick(), living,
                simulation.getCensus(Genome.YELLOW_GENE), simulation.getCensus(Genome.GREEN_GENE),
                simulation.getCensus(Genome.BLUE_GENE), simulation.getCensus(Simulation.CARNIVORES),
                simulation.getGrid().getPlantCells(), simulation.getGrid().getMeatCells(), simulation.getBirths(),
                blue / divisor, carnivore / divisor, simulation.getBornBlue(), simulation.getBornCarnivore());
    }
}
