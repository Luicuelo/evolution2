package evolution;

import evolution.Genome.Stimulus;

import java.util.Arrays;
import java.util.Random;

/** Checks of the rules, one small world per rule. Needs no library: java evolution.Checks */
final class Checks {
    private static int failures;

    private Checks() {
    }

    public static void main(String[] args) {
        costs();
        eating();
        attacking();
        splitting();
        senses();
        torus();
        corpses();
        plants();
        inheritance();
        traits();
        bookkeeping();
        repeatable();
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECKS FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, boolean passed) {
        System.out.println((passed ? "ok    " : "FAIL  ") + what);
        if (!passed) {
            failures++;
        }
    }

    private static void near(String what, double expected, double actual, double margin) {
        check(what + " (expected " + expected + ", got " + (float) actual + ")",
                Math.abs(expected - actual) <= margin);
    }

    // ---- Small worlds -----------------------------------------------------------------------

    private static Simulation world(long seed) {
        return new Simulation(new CellGrid(64, 64, 1), new Random(seed), 0, 0);
    }

    /** A genome with one chain for one stimulus; NONE turns once to the left. */
    private static Genome genome(String plants, String diet, Stimulus stimulus, Action... genes) {
        Chromosome[] chromosomes = new Chromosome[Stimulus.COUNT];
        Arrays.fill(chromosomes, Chromosome.EMPTY);
        chromosomes[Stimulus.NONE.ordinal()] = Chromosome.of(Action.TURN_LEFT);
        chromosomes[stimulus.ordinal()] = Chromosome.of(genes);
        return new Genome(chromosomes, chain(plants, "YGB"), chain(diet, "HC"));
    }

    private static byte[] chain(String text, String symbols) {
        byte[] chain = new byte[text.length()];
        for (int i = 0; i < chain.length; i++) {
            chain[i] = (byte) symbols.indexOf(text.charAt(i));
        }
        return chain;
    }

    private static Action[] times(Action action, int times) {
        Action[] actions = new Action[times];
        Arrays.fill(actions, action);
        return actions;
    }

    private static Organism put(Simulation world, Genome genome, int x, int y, float energy) {
        Organism organism = new Organism(1000 + world.getOrganisms().size(), 0, 0, genome, x, y, 2, energy);
        world.add(organism);
        return organism;
    }

    private static void turn(Simulation world) {
        for (int i = 0; i < Simulation.TURN_TICKS; i++) {
            world.tick();
        }
    }

    // ---- Rules ------------------------------------------------------------------------------

    private static void costs() {
        Simulation world = world(1);
        Organism plain = put(world, genome("Y", "H", Stimulus.NONE, times(Action.ADVANCE, 3)), 10, 10, 100);
        turn(world);
        near("three ADVANCE and one turn of life cost 8", 92, plain.energy, 1e-3);
        check("three ADVANCE move three cells", plain.x == 13 && plain.y == 10);

        world = world(1);
        Organism fast = put(world, genome("Y", "H", Stimulus.NONE, times(Action.ADVANCE, 15)), 10, 10, 100);
        turn(world);
        check("15 ADVANCE make a flagellum, 14 do not", fast.flagellated
                && !put(world(1), genome("Y", "H", Stimulus.NONE, times(Action.ADVANCE, 14)), 0, 0, 9).flagellated);
        near("the flagellum pays 1.6 to live and 1.6 per ADVANCE", 100 - 16 * 1.6, fast.energy, 1e-3);
        check("a chain longer than ten steps is finished in the turn", fast.x == 25);

        world = world(1);
        put(world, genome("Y", "H", Stimulus.NONE, Action.ADVANCE), 10, 10, 2);
        world.tick();
        check("no energy left is death, and leaves four cells of meat",
                world.getOrganisms().isEmpty() && world.getGrid().getMeatCells() == 4);
    }

    private static void eating() {
        Simulation world = world(1);
        CellGrid grid = world.getGrid();
        grid.putPlant(grid.index(12, 12), Genome.YELLOW_GENE, 100);
        grid.putPlant(grid.index(13, 12), Genome.YELLOW_GENE, 100);
        Organism eater = put(world, genome("Y", "H", Stimulus.YELLOW, Action.EAT), 10, 10, 50);
        world.tick();
        near("EAT gives life x 1.05 and reaches two cells", 50 - 2 - 15 + 105, eater.energy, 1e-3);
        check("the plant out of reach stays", grid.getPlantCells() == 1);

        world = world(1);
        grid = world.getGrid();
        grid.putPlant(grid.index(10, 10), Genome.YELLOW_GENE, 200);
        eater = put(world, genome("Y", "H", Stimulus.PLANT, Action.EAT), 10, 10, 250);
        world.tick();
        near("energy stops at 255 and then EAT is paid", 240, eater.energy, 0);

        world = world(1);
        grid = world.getGrid();
        grid.putPlant(grid.index(10, 10), Genome.YELLOW_GENE, 200);
        put(world, genome("Y", "H", Stimulus.PLANT, Action.EAT), 10, 10, 17);
        world.tick();
        check("EAT is paid afterwards: a meal saves who could not afford it",
                world.getOrganisms().size() == 1 && world.getOrganisms().get(0).energy == 210
                        && grid.getPlantCells() == 0);

        world = world(1);
        grid = world.getGrid();
        grid.putPlant(grid.index(10, 10), Genome.YELLOW_GENE, 200);
        put(world, genome("G", "H", Stimulus.PLANT, Action.EAT), 10, 10, 17);
        world.tick();
        check("a meal that comes to nothing kills it", world.getOrganisms().isEmpty());

        // One generator for all the trials: the first numbers of consecutive seeds look alike.
        Random dice = new Random(5);
        int eaten = 0;
        double gained = 0;
        int trials = 4000;
        world = world(5);
        grid = world.getGrid();
        for (int i = 0; i < trials; i++) {
            grid.clearFood();
            grid.putPlant(grid.index(10, 10), Genome.YELLOW_GENE, 100);
            eater = new Organism(1, 0, 0, genome("YG", "HHHC", Stimulus.PLANT, Action.EAT), 10, 10, 0, 100);
            Simulation once = new Simulation(grid, dice, 0, 0);
            once.add(eater);
            once.tick();
            grid.remove(eater);
            if (grid.getPlantCells() == 0) {
                eaten++;
                gained += eater.energy - 83;
            }
        }
        near("affinity 0.5 x 0.75 is the chance of eating", 0.375, eaten / (double) trials, 0.03);
        near("and also the factor of the gain", Math.round(0.375 * 105), gained / eaten, 1e-3);
    }

    private static void attacking() {
        Simulation world = world(1);
        Genome hunter = genome("Y", "C", Stimulus.HERBIVORE, Action.ATTACK);
        Organism attacker = put(world, hunter, 10, 10, 200);
        Organism carnivore = put(world, genome("Y", "C", Stimulus.NONE, Action.TURN_LEFT), 11, 10, 200);
        Organism near = put(world, genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT), 12, 12, 200);
        Organism far = put(world, genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT), 13, 10, 200);
        world.tick();
        near("ATTACK costs 10", 188, attacker.energy, 1e-3);
        near("a victim within two cells loses 120", 200 - 120 - 3, near.energy, 1e-3);
        near("a victim three cells away is safe", 197, far.energy, 1e-3);
        near("carnivores do not hurt each other", 197, carnivore.energy, 1e-3);

        world = world(1);
        attacker = put(world, hunter, 10, 10, 200);
        put(world, genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT), 14, 10, 200);
        world.tick();
        near("an attack with nobody in reach is free", 198, attacker.energy, 1e-3);

        world = world(1);
        attacker = put(world, genome("Y", "H", Stimulus.HERBIVORE, Action.ATTACK), 10, 10, 200);
        Organism other = put(world, genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT), 11, 10, 200);
        world.tick();
        check("a herbivore skips ATTACK, free and harmless", attacker.energy == 198 && other.energy == 197);
    }

    private static void splitting() {
        Simulation world = world(1);
        Organism father = put(world, genome("Y", "H", Stimulus.BACTERIUM, Action.SPLIT), 10, 10, 255);
        Organism mother = put(world, genome("G", "H", Stimulus.NONE, Action.TURN_LEFT), 14, 14, 100);
        world.tick();
        check("a mate four cells away gives a child", world.getOrganisms().size() == 3 && world.getBirths() == 1);
        Organism child = world.getOrganisms().get(2);
        near("the father pays 180", 255 - 2 - 180, father.energy, 1e-3);
        near("the child is born with those 180", 180, child.energy, 0);
        check("the child knows its parents", child.fatherId == father.id && child.motherId == mother.id);
        check("the child is born in a neighbouring cell with the heading of the father",
                Math.max(Math.abs(child.x - 10), Math.abs(child.y - 10)) == 1 && child.direction == 2);

        world = world(1);
        father = put(world, genome("Y", "H", Stimulus.ALONE, Action.SPLIT), 10, 10, 182);
        world.tick();
        near("180 is not enough to try, and trying is not charged", 180, father.energy, 1e-3);

        int births = 0;
        int trials = 20000;
        Genome lonely = genome("Y", "H", Stimulus.ALONE, Action.SPLIT);
        CellGrid grid = new CellGrid(64, 64, 1);
        Random random = new Random(3);
        for (int i = 0; i < trials; i++) {
            world = new Simulation(grid, random, 0, 0);
            father = put(world, lonely, 10, 10, 255);
            world.tick();
            births += world.getBirths();
            if (world.getBirths() == 0 && father.energy != 248) {
                check("a failed fission costs 5", false);
            }
            world.getOrganisms().forEach(grid::remove);
        }
        near("fission happens 2 % of the time", 0.02, births / (double) trials, 0.004);
    }

    private static void senses() {
        Genome loner = genome("Y", "C", Stimulus.ALONE, Action.TURN_RIGHT);
        Genome herbivore = genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT);
        Simulation world = world(1);
        Organism organism = put(world, loner, 10, 10, 200);
        put(world, herbivore, 11, 10, 200);
        world.tick();
        check("ALONE is silent among bacteria of the other type", organism.direction == 1);

        world = world(1);
        organism = put(world, loner, 10, 10, 200);
        put(world, genome("Y", "C", Stimulus.NONE, Action.TURN_LEFT), 14, 6, 200);
        world.tick();
        check("ALONE is silent with a possible mate four cells away", organism.direction == 1);

        world = world(1);
        organism = put(world, loner, 10, 10, 200);
        put(world, herbivore, 15, 10, 200);
        world.tick();
        check("ALONE fires with nobody within four cells", organism.direction == 3);

        for (int away = 0; away < 2; away++) {
            boolean right = true;
            for (int i = 0; i < Direction.COUNT; i++) {
                world = world(1);
                organism = put(world, genome("Y", "H", Stimulus.HERBIVORE,
                        away == 0 ? Action.TURN_TO : Action.TURN_AWAY), 1, 1, 200);
                put(world, herbivore, world.getGrid().wrapX(1 + 3 * Direction.DX[i]),
                        world.getGrid().wrapY(1 + 3 * Direction.DY[i]), 200);
                world.tick();
                right &= organism.direction == Direction.turn(i, 4 * away);
            }
            check((away == 0 ? "TURN_TO" : "TURN_AWAY") + " faces at once, over the edges too", right);
        }

        Genome hunter = genome("Y", "C", Stimulus.HERBIVORE, times(Action.ATTACK, 4));
        Genome scavenger = genome("Y", "C", Stimulus.HERBIVORE, times(Action.ATTACK, 3));
        Genome wary = genome("Y", "H", Stimulus.PREDATOR, Action.TURN_RIGHT);
        world = world(1);
        organism = put(world, wary, 10, 10, 200);
        put(world, scavenger, 13, 10, 200);
        world.tick();
        check("PREDATOR ignores a scavenger with three ATTACK", organism.direction == 1);
        world = world(1);
        organism = put(world, wary, 10, 10, 200);
        put(world, hunter, 13, 10, 200);
        world.tick();
        check("PREDATOR sees a carnivore with four ATTACK", organism.direction == 3);
    }

    private static void torus() {
        boolean right = true;
        for (int direction = 0; direction < Direction.COUNT; direction++) {
            Simulation world = world(1);
            Organism walker = put(world, genome("Y", "H", Stimulus.NONE, times(Action.ADVANCE, 8)), 3, 3, 255);
            walker.direction = direction;
            for (int i = 0; i < 8; i++) {
                turn(world);
            }
            right &= walker.x == 3 && walker.y == 3
                    && world.getGrid().getFirst(world.getGrid().index(3, 3)) == walker;
        }
        check("64 steps in any direction come back to the same cell of a 64 x 64 world", right);
    }

    private static void corpses() {
        CellGrid grid = new CellGrid(64, 64, 1);
        Genome half = genome("Y", "HC", Stimulus.NONE, Action.TURN_LEFT);
        grid.dropMeat(new Organism(1, 0, 0, genome("Y", "H", Stimulus.NONE, Action.TURN_LEFT), 63, 63, 0, 0));
        check("a herbivore leaves 2 x 2 cells of 127, over the edges too",
                grid.getMeatCells() == 4 && grid.getMeat(0) == 127);
        grid.dropMeat(new Organism(1, 0, 0, half, 0, 0, 0, 0));
        check("a corpse never lowers the meat of a cell", grid.getMeatCells() == 4 && grid.getMeat(0) == 127);
        grid.dropMeat(new Organism(1, 0, 0, half, 20, 20, 0, 0));
        check("half a carnivore leaves one cell of 64",
                grid.getMeatCells() == 5 && grid.getMeat(grid.index(20, 20)) == 64);
        grid.dropMeat(new Organism(1, 0, 0, genome("Y", "C", Stimulus.NONE, Action.TURN_LEFT), 30, 30, 0, 0));
        check("a pure carnivore leaves nothing", grid.getMeatCells() == 5);
        grid.grow(new Random(1));
        check("meat loses one per generation", grid.getMeat(0) == 126);
    }

    private static void plants() {
        CellGrid grid = new CellGrid(64, 64, 1);
        grid.putPlant(grid.index(10, 10), 0, 255);
        grid.putPlant(grid.index(11, 10), 0, 255);
        grid.grow(new Random(1));
        near("a plant with one neighbour loses 7", 248, grid.getPlantLife(grid.index(10, 10)), 0);

        for (int age : new int[] { 49, 50, 199, 200 }) {
            int born = 0;
            int trials = 4000;
            Random random = new Random(age);
            for (int i = 0; i < trials; i++) {
                grid.clearFood();
                grid.putPlant(grid.index(10, 10), 2, age);
                grid.grow(random);
                born += grid.getPlant(grid.index(11, 11)) == 2 ? 1 : 0;
            }
            double chance = age >= 50 && age < 200 ? 0.75 * age / 255 : 0;
            near("a parent of life " + age + " breeds", chance, born / (double) trials, 0.03);
        }

        grid.clearFood();
        for (int x = 9; x < 12; x++) {
            grid.putPlant(grid.index(x, 9), 1, 150);
        }
        Random crowd = new Random(9);
        boolean empty = true;
        for (int i = 0; i < 200; i++) {
            CellGrid crowded = new CellGrid(64, 64, 1);
            for (int x = 9; x < 12; x++) {
                crowded.putPlant(crowded.index(x, 9), 1, 150);
            }
            crowded.grow(crowd);
            empty &= crowded.getPlant(crowded.index(10, 10)) < 0;
        }
        check("nothing is born with three neighbours", empty);
    }

    /** The compulsory control of the notes: ten populations of 200, mating at random. */
    private static void inheritance() {
        int[] at = { 0, 100, 200, 400, 1200 };
        double[] blue = { 0.05, 0.08, 0.12, 0.18, 0.30 };
        double[] meat = { 0.09, 0.17, 0.22, 0.38, 0.47 };
        int runs = 10;
        double[][] sums = new double[at.length][2];
        java.util.stream.IntStream.range(0, runs).parallel().forEach(run -> {
            Random random = new Random(run);
            Genome[] population = new Genome[200];
            for (int i = 0; i < population.length; i++) {
                population[i] = Genome.random(random);
            }
            for (int generation = 0, next = 0; next < at.length; generation++) {
                if (generation == at[next]) {
                    synchronized (sums) {
                        for (Genome genome : population) {
                            sums[next][0] += genome.getPlantShare(Genome.BLUE_GENE) / population.length / runs;
                            sums[next][1] += genome.getCarnivore() / population.length / runs;
                        }
                    }
                    next++;
                }
                Genome[] children = new Genome[population.length];
                for (int i = 0; i < children.length; i++) {
                    children[i] = Genome.mixed(population[random.nextInt(population.length)],
                            population[random.nextInt(population.length)], random);
                }
                population = children;
            }
        });
        for (int i = 0; i < at.length; i++) {
            // Ten drifting populations scatter a lot: the margin is wide on purpose.
            near("neutral blue at generation " + at[i], blue[i], sums[i][0], i == 0 ? 0.001 : 0.12);
            near("neutral carnivore at generation " + at[i], meat[i], sums[i][1], i == 0 ? 0.002 : 0.20);
        }

        Random random = new Random(1);
        int filled = 0;
        int trials = 100000;
        double length = 0;
        Chromosome eight = Chromosome.of(times(Action.EAT, 8));
        for (int i = 0; i < trials; i++) {
            Action[] alphabet = Stimulus.PLANT.getActions();
            filled += Chromosome.mix(Chromosome.EMPTY, Chromosome.EMPTY, alphabet, random)
                    .born(alphabet, random).size();
            length += Chromosome.mix(eight, eight, alphabet, random).size();
        }
        near("an empty chromosome gets a gene 1 % of the time", 0.01, filled / (double) trials, 0.002);
        near("the expected length is kept", 8, length / trials, 0.03);
    }

    private static void traits() {
        Organism puny = new Organism(1, 0, 0, genome("Y", "HC", Stimulus.HERBIVORE, times(Action.ATTACK, 4)),
                0, 0, 0, 1);
        check("half a predator is half a red", puny.isPredator() && puny.color == 0xFF800000);
        Organism scavenger = new Organism(1, 0, 0, genome("Y", "C", Stimulus.NONE, Action.ADVANCE), 0, 0, 0, 1);
        check("a scavenger is saddle brown", scavenger.color == 0xFF8B4513 && !scavenger.isPredator());
        Organism green = new Organism(1, 0, 0, genome("G", "H", Stimulus.NONE, Action.ADVANCE), 0, 0, 0, 1);
        check("a green specialist is green", green.color == 0xFF00FF00);
        check("0.45 is already a carnivore", new Organism(1, 0, 0,
                genome("Y", "HHHHHHHHHHHCCCCCCCCC", Stimulus.NONE, Action.ADVANCE), 0, 0, 0, 1).isCarnivore());
        boolean inside = true;
        Random random = new Random(2);
        for (int i = 0; i < 2000; i++) {
            Genome genome = Genome.random(random);
            int full = 0;
            for (Stimulus stimulus : Stimulus.READING) {
                Chromosome chromosome = genome.get(stimulus);
                full += chromosome.size() > 0 ? 1 : 0;
                for (int j = 0; j < chromosome.size(); j++) {
                    inside &= Arrays.asList(stimulus.getActions()).contains(chromosome.get(j));
                }
            }
            inside &= full == 6 && genome.get(Stimulus.NONE).size() > 0;
        }
        check("a seeded genome has five senses plus NONE, within their alphabets", inside);
    }

    /** The running counters against a full recount, after a while of real life. */
    private static void bookkeeping() {
        Simulation world = new Simulation(new CellGrid(800, 800, 2), new Random(11));
        boolean energy = true;
        for (int i = 0; i < 3000; i++) {
            world.tick();
            for (Organism organism : world.getOrganisms()) {
                energy &= organism.energy <= 255;
            }
        }
        CellGrid grid = world.getGrid();
        int plants = 0;
        int meat = 0;
        int anchored = 0;
        for (int cell = 0; cell < grid.getWidth() * grid.getHeight(); cell++) {
            plants += grid.getPlant(cell) >= 0 ? 1 : 0;
            meat += grid.getMeat(cell) > 0 ? 1 : 0;
            for (Organism o = grid.getFirst(cell); o != null; o = o.next) {
                anchored += grid.index(o.x, o.y) == cell ? 1 : 1000000;
            }
        }
        int genes = 0;
        for (Organism organism : world.getOrganisms()) {
            for (Action action : Action.values()) {
                genes += organism.genome.count(action);
            }
        }
        for (Kind kind : Kind.values()) {
            for (Stimulus stimulus : Stimulus.READING) {
                for (Action action : Action.values()) {
                    genes -= world.getGeneSum(kind, stimulus, action);
                }
            }
        }
        int living = world.getOrganisms().size();
        check("the world of the recount is alive (" + living + " bacteria)", living > 0);
        check("no energy above 255", energy);
        check("plant and meat counters match a recount", plants == grid.getPlantCells() && meat == grid.getMeatCells());
        check("every bacterium is anchored in its cell", anchored == living);
        check("the census adds up", world.getCensus(Simulation.CARNIVORES) + world.getCensus(Simulation.HERBIVORES)
                == living && world.getCensus(0) + world.getCensus(1) + world.getCensus(2)
                        == world.getCensus(Simulation.HERBIVORES));
        check("the gene sums match a recount", genes == 0);
    }

    private static void repeatable() {
        long[] prints = new long[3];
        for (int i = 0; i < prints.length; i++) {
            Simulation world = new Simulation(new CellGrid(800, 800, 2), new Random(i == 2 ? 6 : 5));
            for (int t = 0; t < 1000; t++) {
                world.tick();
                if (i == 1 && t % 100 == 0) {
                    world.getGrid().paint(t);
                }
            }
            for (Organism o : world.getOrganisms()) {
                prints[i] = prints[i] * 31 + o.id * 7 + o.x * 401L + o.y + Float.floatToIntBits(o.energy);
            }
        }
        check("the same seed repeats the run, painted or not", prints[0] == prints[1]);
        check("another seed is another run", prints[0] != prints[2]);
    }
}
