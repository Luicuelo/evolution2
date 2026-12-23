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
        System.out.println("tick,herbivores,carnivores,hunters,genes,pureness,births,starved,killed,impaled,defence,smell,"
                + "plants,seeds,meat,soil,matter");
        write(simulation);
        while (simulation.getTick() < ticks) {
            simulation.tick();
            if (simulation.getTick() % PERIOD == 0) {
                write(simulation);
            }
        }
    }

    private static void write(Simulation simulation) {
        int carnivores = 0;
        int hunters = 0;
        double genes = 0;
        double pureness = 0;
        double defence = 0;
        double smell = 0;
        for (Organism o : simulation.getOrganisms()) {
            genes += o.genome.getSize();
            if (o.genome.isCarnivore()) {
                carnivores++;
                hunters += o.genome.isHunter() ? 1 : 0;
            } else {
                defence += o.genome.getDefence();
                smell += o.genome.getSmell();
                pureness += o.genome.getDiet(o.genome.getPasture().ordinal()) / (1 - o.genome.getMeat());
            }
        }
        int living = simulation.getOrganisms().size();
        World world = simulation.world;
        System.out.printf(Locale.ROOT, "%d,%d,%d,%d,%.1f,%.3f,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%d,%d,%d%n", simulation.getTick(),
                living - carnivores, carnivores, hunters, genes / Math.max(1, living),
                pureness / Math.max(1, living - carnivores), simulation.getBirths(), simulation.getStarved(),
                simulation.getKilled(), simulation.getImpaled(), defence / Math.max(1, living - carnivores),
                smell / Math.max(1, living - carnivores), world.getTotal(Food.YELLOW) + world.getTotal(Food.GREEN)
                        + world.getTotal(Food.BLUE), world.getTotalSeeds(), world.getTotal(Food.MEAT), world.getTotalSoil(),
                simulation.getMatter());
    }
}
