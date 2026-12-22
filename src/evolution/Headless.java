package evolution;

import java.util.Locale;

/** Runs a world without a window and writes a CSV line every 1000 ticks. */
final class Headless {
    private static final int PERIOD = 1000;

    private Headless() {
    }

    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("usage: java evolution.Headless <seed> <ticks> [neutral]");
            System.exit(1);
        }
        long ticks = Long.parseLong(args[1]);
        Simulation simulation = new Simulation(Long.parseLong(args[0]), args.length > 2 && args[2].equals("neutral"));
        System.out.println("tick,bacteria,yellow,green,blue,carnivores,species,pureness,roam,births,starved,killed,"
                + "plants,meat,soil,matter");
        write(simulation);
        while (simulation.getTick() < ticks) {
            simulation.tick();
            if (simulation.getTick() % PERIOD == 0) {
                write(simulation);
            }
        }
    }

    private static void write(Simulation simulation) {
        int[] census = new int[Food.COUNT];
        double pureness = 0;
        double roam = 0;
        for (Organism o : simulation.getOrganisms()) {
            Food favourite = o.genome.getFavourite();
            census[favourite.ordinal()]++;
            pureness += o.genome.getDiet(favourite.ordinal());
            roam += o.genome.get(Genome.ROAM);
        }
        int living = Math.max(1, simulation.getOrganisms().size());
        long common = simulation.getLivingSpecies().stream().filter(s -> s.living >= 10).count();
        World world = simulation.world;
        System.out.printf(Locale.ROOT, "%d,%d,%d,%d,%d,%d,%d,%.3f,%.3f,%d,%d,%d,%d,%d,%d,%d%n", simulation.getTick(),
                simulation.getOrganisms().size(), census[0], census[1], census[2], census[3], common,
                pureness / living, roam / living, simulation.getBirths(), simulation.getStarved(),
                simulation.getKilled(), world.getTotal(Food.YELLOW) + world.getTotal(Food.GREEN)
                        + world.getTotal(Food.BLUE), world.getTotal(Food.MEAT), world.getTotalSoil(),
                simulation.getMatter());
    }
}
