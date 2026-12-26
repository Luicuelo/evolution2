package evolution;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import evolution.Genome.Action;
import evolution.Genome.Stimulus;

/** Checks of what this version changes of evolution: the turns and the defence. Without libraries. */
public final class Checks {
    private static int failures;

    public static void main(String[] args) {
        List.<Runnable>of(Checks::turns, Checks::defence, Checks::births, Checks::repeatable).parallelStream()
                .forEach(Runnable::run);
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECKS FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static synchronized void check(String what, boolean passed) {
        System.out.println((passed ? "ok    " : "FAIL  ") + what);
        failures += passed ? 0 : 1;
    }

    /** A genome with its chromosomes given as text, like "NONE:AD,TL BODY:DF", and a number of genes of carnivore of ten. */
    private static Genome genome(int carnivore, String text) {
        Chromosome[] chromosomes = new Chromosome[Stimulus.values().length];
        for (Stimulus stimulus : Stimulus.values()) {
            chromosomes[stimulus.ordinal()] = Chromosome.empty(stimulus);
        }
        for (String word : text.split(" ")) {
            String[] parts = word.split(":");
            Stimulus stimulus = Stimulus.valueOf(parts[0]);
            chromosomes[stimulus.ordinal()] = new Chromosome(stimulus, Arrays.stream(parts[1].split(","))
                    .map(code -> Arrays.stream(Action.values()).filter(a -> a.getCode().equals(code)).findFirst().orElseThrow())
                    .toArray(Action[]::new));
        }
        byte[] carnivores = new byte[10];
        Arrays.fill(carnivores, 0, carnivore, Genome.Alphabet.CARNIVORE);
        return Genome.of(new byte[] { Genome.Alphabet.YELLOW }, carnivores, chromosomes);
    }

    private static Organism put(CellGrid cells, Simulation simulation, Genome genome, int x, int y) {
        Organism o = new Organism(genome, x, 0, 0);
        o.setX(x);
        o.setY(y);
        cells.addOrganism(o);
        simulation.getBacteria().add(o);
        return o;
    }

    /** One whole turn, without the plants growing. */
    private static void turn(CellGrid cells, Simulation simulation) {
        for (int tick = 10; tick < 20; tick++) {
            simulation.step(cells, tick);
        }
    }

    private static void turns() {
        // From north: what is ordered, where it ends and how far it goes, in cells.
        Object[][] cases = {
            { "NONE:TR,TL,TR,AD", Organism.Direction.NE, 1, -1 },
            { "NONE:TR,AD,TL,AD", Organism.Direction.N, 0, -2 },
            { "NONE:TR,AD,TR,AD", Organism.Direction.E, 2, 0 },
            { "NONE:AD,TR,TR,AD", Organism.Direction.E, 1, -1 },
            { "NONE:TL,TL,TL,TL", Organism.Direction.S, 0, 0 } };
        boolean right = true;
        boolean once = true;
        for (Object[] one : cases) {
            CellGrid cells = new CellGrid(100, 100);
            Simulation simulation = new Simulation(new Random(1));
            Organism o = put(cells, simulation, genome(0, (String) one[0]), 50, 50);
            int changes = 0;
            for (int tick = 10; tick < 20; tick++) {
                Organism.Direction before = o.getDirection();
                simulation.step(cells, tick);
                changes += o.getDirection() == before ? 0 : 1;
            }
            right &= o.getDirection() == one[1] && o.getX() == 50 + (int) one[2] && o.getY() == 50 + (int) one[3];
            once &= changes <= 1;
        }
        check("the turns of a turn add up to one, and the way is known from the first", right);
        check("nobody changes direction twice in a turn", once);

        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        Organism o = put(cells, simulation, genome(0, "BACTERIUM:TL,TT,TR"), 50, 50);
        put(cells, simulation, genome(0, "NONE:AD"), 53, 50);
        turn(cells, simulation);
        check("turning towards something forgets the turns before it, not those after", o.getDirection() == Organism.Direction.SE);
    }

    private static void defence() {
        float[] victims = new float[4];
        float[] hunters = new float[4];
        for (int genes = 0; genes < 4; genes++) {
            CellGrid cells = new CellGrid(100, 100);
            Simulation simulation = new Simulation(new Random(1));
            Organism hunter = put(cells, simulation, genome(10, "HERBIVORE:AT"), 50, 50);
            Organism victim = put(cells, simulation, genome(0, "PREDATOR:AD" + (genes == 0 ? "" : " BODY:DF" + ",DF".repeat(genes - 1))), 51, 50);
            turn(cells, simulation);
            victims[genes] = 255 - 2 - 0.6f * genes - victim.getEnergy();
            hunters[genes] = 255 - 2 - 10 - hunter.getEnergy();
        }
        check("each gene of defence halves the wound " + Arrays.toString(victims),
                near(victims[0], 120) && near(victims[1], 60) && near(victims[2], 30) && near(victims[3], 15));
        check("and hurts who attacks " + Arrays.toString(hunters),
                near(hunters[0], 0) && near(hunters[1], 2.4f) && near(hunters[2], 4.8f) && near(hunters[3], 7.2f));

        float[] left = new float[3];
        String[] chains = { "NONE:AD,AD", "NONE:AD,AD BODY:DF,DF", "NONE:AD,AD BODY:DF,DF" };
        for (int i = 0; i < 3; i++) {
            CellGrid cells = new CellGrid(100, 100);
            Simulation simulation = new Simulation(new Random(1));
            Organism o = put(cells, simulation, genome(i == 2 ? 10 : 0, chains[i]), 50, 50);
            turn(cells, simulation);
            left[i] = 255 - o.getEnergy();
        }
        check("it is paid for by living and by moving, and is silent in a carnivore " + Arrays.toString(left),
                near(left[0], 6) && near(left[1], 6 + 2 * 0.6f + 2 * 2 * 0.7f) && near(left[2], 6));
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    private static void births() {
        Random random = new Random(3);
        boolean none = true;
        for (int i = 0; i < 200; i++) {
            none &= Genome.random(random).chromosomes()[Stimulus.BODY.ordinal()].size() == 0;
        }
        check("nobody is seeded with defence", none);
        boolean legal = true;
        int defended = 0;
        for (int i = 0; i < 5000; i++) {
            Genome parent = Genome.random(random);
            Genome child = parent.child(parent, random);
            for (Chromosome chromosome : child.chromosomes()) {
                for (int gene = 0; gene < chromosome.size(); gene++) {
                    legal &= (chromosome.get(gene) == Action.DEFENCE) == (chromosome.getStimulus() == Stimulus.BODY);
                }
            }
            defended += child.chromosomes()[Stimulus.BODY.ordinal()].size();
        }
        check("it is born with the chance of any gene in an empty chromosome (" + defended + " of 5000)",
                defended > 20 && defended < 90);
        check("and only in the body", legal);
    }

    private static void repeatable() {
        World one = new World(9, 200, 200);
        World two = new World(9, 200, 200);
        for (int t = 0; t < 2000; t++) {
            one.tick();
            two.tick();
        }
        check("a seed repeats its story", one.getBacteria().size() == two.getBacteria().size()
                && one.cells.meatCells() == two.cells.meatCells() && one.simulation.getBirths() == two.simulation.getBirths());
    }
}
