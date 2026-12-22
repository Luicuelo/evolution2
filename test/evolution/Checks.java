package evolution;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks of the rules. Needs no library: java evolution.Checks */
final class Checks {
    private static int failures;

    private Checks() {
    }

    public static void main(String[] args) {
        List.<Runnable>of(Checks::matterAndCounters, Checks::repeatable, Checks::senses, Checks::dice, Checks::genomes,
                Checks::kinship, Checks::meals, Checks::wounds, Checks::births, Checks::torus, Checks::history)
                .parallelStream().forEach(Runnable::run);
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECKS FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static synchronized void check(String what, boolean passed) {
        System.out.println((passed ? "ok    " : "FAIL  ") + what);
        if (!passed) {
            failures++;
        }
    }

    /** A genome like the ancestor with some genes changed: gene, value, gene, value... */
    private static Genome genome(double... changes) {
        float[] genes = new float[Genome.COUNT];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = Genome.ancestor().get(i);
        }
        for (int i = 0; i < changes.length; i += 2) {
            genes[(int) changes[i]] = (float) changes[i + 1];
        }
        return new Genome(genes);
    }

    private static Genome hunter() {
        return genome(0, 0, 1, 0, 2, 0, 3, 1, Genome.AGGRESSION, 1,
                Genome.HUNGRY + Genome.Sense.PREY.ordinal(), 1);
    }

    /** A world with nobody in it. */
    private static Simulation empty(long seed) {
        Simulation world = new Simulation(seed);
        world.getOrganisms().clear();
        return world;
    }

    private static Organism put(Simulation world, long id, Genome genome, float x, float y, int reserve) {
        Species species = new Species(500 + (int) id, world.getSpecies().get(0), genome, 0, world.getSpecies());
        species.living = 1;
        Organism o = new Organism(id, null, null, genome, genome, species, world.getTick());
        o.x = x;
        o.y = y;
        o.setHeading(0);
        o.reserve = reserve;
        world.getOrganisms().add(o);
        // A meteorite that hits nobody: it makes the world notice the newcomer.
        world.meteorite(0, 0, 0);
        return o;
    }

    private static void dice() {
        Dice dice = new Dice(1);
        double mean = 0;
        double square = 0;
        double rounded = 0;
        int[] faces = new int[6];
        int throwsOfDice = 200000;
        for (int i = 0; i < throwsOfDice; i++) {
            double bell = dice.bell();
            mean += bell / throwsOfDice;
            square += bell * bell / throwsOfDice;
            rounded += dice.round(2.3f) / (double) throwsOfDice;
            faces[dice.below(6)]++;
        }
        check("the bell has mean 0 and deviation 1", Math.abs(mean) < 0.02 && Math.abs(square - 1) < 0.03);
        check("rounding keeps the mean", Math.abs(rounded - 2.3) < 0.01);
        check("the die is fair", Arrays.stream(faces).allMatch(n -> Math.abs(n * 6.0 / throwsOfDice - 1) < 0.03));
    }

    private static void genomes() {
        Dice dice = new Dice(2);
        Genome genome = Genome.ancestor();
        boolean inside = true;
        boolean whole = true;
        for (int i = 0; i < 20000; i++) {
            genome = Genome.child(genome, genome, dice);
            float sum = 0;
            for (int gene = 0; gene < Genome.COUNT; gene++) {
                inside &= genome.get(gene) >= 0 && genome.get(gene) <= 1;
            }
            for (int food = 0; food < Food.COUNT; food++) {
                sum += genome.getDiet(food);
            }
            whole &= Math.abs(sum - 1) < 1e-3;
        }
        check("20000 generations of mutation stay between 0 and 1", inside);
        check("the diet always adds up to one", whole);
        Genome yellow = genome(0, 1, 1, 0, 2, 0, 3, 0);
        Genome mixed = genome(0, 1, 1, 1, 2, 1, 3, 0);
        float all = mixed.getDigestion(0) + mixed.getDigestion(1) + mixed.getDigestion(2);
        Genome mean = Genome.average(List.of(yellow, genome(0, 0, 1, 0.2, 2, 0, 3, 0, Genome.ROAM, 0.9)));
        check("the mean of two diets is half of each, whatever the size of the genes",
                Math.abs(mean.getDiet(0) - 0.5) < 1e-4 && Math.abs(mean.getDiet(1) - 0.5) < 1e-4
                        && Math.abs(mean.get(Genome.ROAM) - 0.7) < 1e-4);
        check("a specialist digests its plant whole, a generalist less of each than its share",
                Math.abs(yellow.getDigestion(0) - 1) < 1e-4 && all < 0.7f);
    }

    private static void kinship() {
        Dice dice = new Dice(3);
        Genome a = Genome.ancestor();
        boolean agree = true;
        boolean mirror = true;
        for (int i = 0; i < 20000; i++) {
            Genome b = Genome.child(i % 500 == 0 ? Genome.ancestor() : a, a, dice);
            float d = a.distance(b);
            float limit = dice.unit() * 0.4f;
            agree &= Math.abs(d - limit) < 1e-4 || a.isWithin(b, limit) == d < limit;
            mirror &= Math.abs(d - b.distance(a)) < 1e-6;
            a = b;
        }
        check("the quick test of kinship agrees with the distance", agree);
        check("distance is the same both ways", mirror);
        check("grazers of different pastures are not kin", genome(0, 1, 1, 0, 2, 0)
                .distance(genome(0, 0, 1, 1, 2, 0)) > Simulation.KIN_DISTANCE);
    }

    /** Alone with one stranger ahead: who seeks turns less away than who flees. */
    private static void senses() {
        int neutral = Genome.HUNGRY;
        double[] blind = new double[4 * Genome.Sense.COUNT];
        for (int i = 0; i < 2 * Genome.Sense.COUNT; i++) {
            blind[2 * i] = neutral + i;
            blind[2 * i + 1] = 0.5;
        }
        for (int fear = 0; fear < 2; fear++) {
            double[] genes = Arrays.copyOf(blind, blind.length + 4);
            genes[blind.length] = Genome.HUNGRY + Genome.Sense.THREAT.ordinal();
            genes[blind.length + 1] = fear == 1 ? 0 : 1;
            genes[blind.length + 2] = Genome.SATED + Genome.Sense.THREAT.ordinal();
            genes[blind.length + 3] = fear == 1 ? 0 : 1;
            double end = 0;
            for (int i = 0; i < 6; i++) {
                Simulation world = empty(1);
                Organism o = put(world, 6 + i, genome(genes), 100, 100, 1500);
                Organism other = put(world, 60 + i, genome(0, 0, 1, 0, 2, 0, 3, 1, Genome.AGGRESSION, 0,
                        Genome.GRAZE, 0, Genome.ROAM, 0, Genome.RUSH, 0), 108, 100, 1500);
                for (int t = 0; t < 30; t++) {
                    world.tick();
                }
                end += Math.hypot(world.world.deltaX(o.x, other.x), world.world.deltaY(o.y, other.y)) / 6;
            }
            check((fear == 1 ? "who fears meat eaters gets away from one" : "who likes them gets closer")
                    + " (from 8 to " + Math.round(end * 10) / 10.0 + " cells)", fear == 1 ? end > 10 : end < 6);
        }
    }

    private static void meals() {
        Simulation world = empty(4);
        long before = world.getMatter();
        World ground = world.world;
        int cell = ground.cell(50, 50);
        int plant = ground.getPlant(cell);
        int taken = ground.graze(cell, 100000);
        check("grazing leaves the roots", ground.getPlant(cell) == Math.min(plant, World.ROOTS)
                && taken == Math.max(0, plant - World.ROOTS));
        ground.addSoil(cell, taken);
        check("and loses nothing", world.getMatter() == before);

        world.world.dropMeat(50, 50, 9000);
        Organism grazer = put(world, 1, genome(3, 0), 50, 50, 1000);
        int meat = ground.getMeat(cell);
        for (int i = 0; i < 5; i++) {
            world.tick();
        }
        check("who has no talent for meat leaves it alone", grazer.reserve > 0 && ground.getMeat(cell) > meat * 0.9);
        Organism scavenger = put(world, 2, hunter(), 50, 50, 1000);
        world.tick();
        world.tick();
        check("who has it fills up fast", scavenger.reserve > 1250);
    }

    private static void wounds() {
        Simulation world = empty(5);
        Organism hunter = put(world, 1, hunter(), 100, 100, 200);
        Organism prey = put(world, 2, genome(3, 0), 102, 100, 1200);
        long before = world.getMatter();
        for (int i = 0; i < 60 && !prey.dead; i++) {
            world.tick();
        }
        for (int i = 0; i < 20; i++) {
            world.tick();
        }
        check("a hungry hunter kills a grazer at hand and eats it", prey.dead && world.getKilled() == 1
                && hunter.reserve > 200);
        check("a hunt neither makes nor loses matter", world.getMatter() == before);

        world = empty(5);
        put(world, 1, genome(Genome.AGGRESSION, 1, 3, 0), 100, 100, 200);
        Organism other = put(world, 2, genome(0, 1, 1, 0, 2, 0, 3, 0), 101, 100, 1200);
        for (int i = 0; i < 60; i++) {
            world.tick();
        }
        check("aggression without teeth does nothing", world.getKilled() == 0 && other.reserve > 500);
    }

    private static void births() {
        Simulation world = empty(6);
        Genome early = genome(Genome.SPLIT, 0);
        Organism father = put(world, 1, early, 100, 100, 1400);
        Organism mother = put(world, 2, early, 104, 100, 600);
        // Time to look around before splitting, as every newborn has.
        father.rest = 7;
        long before = world.getMatter();
        for (int i = 0; i < 12 && world.getBirths() == 0; i++) {
            world.tick();
        }
        Organism child = world.getOrganisms().get(world.getOrganisms().size() - 1);
        check("with kin near, a child has two parents", child.fatherId == father.id && child.motherId == mother.id
                && child.generation == 1 && father.children == 1);
        check("a birth neither makes nor loses matter", world.getMatter() == before);

        world = empty(6);
        put(world, 1, early, 100, 100, 1400);
        put(world, 2, genome(0, 1, 1, 0, 2, 0, 3, 0), 104, 100, 600);
        for (int i = 0; i < 12 && world.getBirths() == 0; i++) {
            world.tick();
        }
        child = world.getOrganisms().get(world.getOrganisms().size() - 1);
        check("with only strangers near, it has one", child.fatherId == 1 && child.motherId == 1);
    }

    private static void torus() {
        World world = new Simulation(7).world;
        check("the short way round crosses the edge", world.deltaX(398, 3) == 5 && world.deltaY(3, 398) == -5);
        boolean inside = true;
        for (float x : new float[] { -1e-9f, -0.3f, 0, 399.99f, 400, 400.4f }) {
            float wrapped = world.wrapX(x);
            inside &= wrapped >= 0 && wrapped < 400;
        }
        check("every place wraps inside the world", inside);
    }

    /** A living world, looked at in full every so often. */
    private static void matterAndCounters() {
        Simulation world = new Simulation(8);
        long matter = world.getMatter();
        boolean kept = true;
        boolean sane = true;
        boolean counted = true;
        for (int t = 1; t <= 5000; t++) {
            world.tick();
            if (t == 2500) {
                world.meteorite(200, 200, 50);
            }
            if (t % 250 != 0) {
                continue;
            }
            kept &= world.getMatter() == matter;
            World ground = world.world;
            long[] food = new long[Food.COUNT];
            for (int cell = 0; cell < ground.width * ground.height; cell++) {
                int plant = ground.getPlant(cell);
                sane &= plant >= 0 && plant <= World.PLANT_MAX && ground.getSoil(cell) >= 0 && ground.getMeat(cell) >= 0;
                food[ground.getSpecies(cell)] += plant;
                food[Food.MEAT.ordinal()] += ground.getMeat(cell);
            }
            for (Food kind : Food.ALL) {
                counted &= food[kind.ordinal()] == ground.getTotal(kind);
            }
            Set<Species> present = new HashSet<>();
            int[] heads = new int[world.getSpecies().size()];
            for (Organism o : world.getOrganisms()) {
                present.add(o.species);
                heads[o.species.id]++;
                sane &= !o.dead && o.reserve > 0 && o.reserve <= Organism.RESERVE_MAX && o.x >= 0 && o.x < 400
                        && o.y >= 0 && o.y < 400;
            }
            counted &= present.equals(new HashSet<>(world.getLivingSpecies()));
            for (Species s : world.getSpecies()) {
                counted &= s.living == heads[s.id];
            }
        }
        check("matter is the same to the last unit after 5000 ticks and a meteorite", kept);
        check("nothing is negative, too full or out of the world", sane);
        check("smells and head counts match a recount", counted);
        check("one ancestor has become several species (" + world.getLivingSpecies().size() + ")",
                world.getLivingSpecies().size() > 3);
    }

    private static long print(Simulation world) {
        long print = 0;
        for (Organism o : world.getOrganisms()) {
            print = print * 31 + o.id + Float.floatToIntBits(o.x) * 7L + Float.floatToIntBits(o.heading) + o.reserve;
        }
        return print;
    }

    private static void repeatable() {
        Simulation one = new Simulation(9);
        Simulation two = new Simulation(9);
        Simulation other = new Simulation(10);
        Painter painter = new Painter();
        painter.resize(200, 200);
        for (int t = 0; t < 1500; t++) {
            one.tick();
            two.tick();
            other.tick();
            if (t % 100 == 0) {
                painter.paint(two);
            }
        }
        check("a seed repeats its story, watched or not and with all the cores", print(one) == print(two));
        check("another seed tells another", print(one) != print(other));
    }

    private static void history() {
        Simulation world = new Simulation(12);
        History history = new History();
        history.sample(world);
        for (int t = 0; t < 600; t++) {
            world.tick();
            history.sample(world);
        }
        int[] pixels = new int[100 * 50];
        int[] owner = history.paint(pixels, 100, 50, world.getSpecies(), null, 0);
        while (world.getTick() < 5000) {
            world.tick();
        }
        Set<String> names = new HashSet<>();
        world.getSpecies().forEach(s -> names.add(s.name));
        check("no two species share a name", names.size() == world.getSpecies().size());
        check("the tree of life starts with the ancestor", owner[49 * 100] == 0);
    }
}
