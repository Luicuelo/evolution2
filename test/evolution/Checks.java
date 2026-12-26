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
        List.<Runnable>of(Checks::turns, Checks::defence, Checks::rivals, Checks::grass, Checks::noses, Checks::births, Checks::repeatable).parallelStream()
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
        return genome(carnivore, text, 0);
    }

    /** The same with some genes of the green plant for each one of the yellow. */
    private static Genome genome(int carnivore, String text, int greens) {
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
        byte[] plants = new byte[1 + greens];
        Arrays.fill(plants, Genome.Alphabet.GREEN);
        plants[0] = Genome.Alphabet.YELLOW;
        return Genome.of(plants, carnivores, chromosomes);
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
            victims[genes] = 255 - 2 - 0.48f * genes - victim.getEnergy();
            hunters[genes] = 255 - 2 - 14 - hunter.getEnergy();
        }
        check("each gene of defence leaves 40 in a hundred of the wound " + Arrays.toString(victims),
                near(victims[0], 120) && near(victims[1], 48) && near(victims[2], 19.2f) && near(victims[3], 7.68f));
        check("and hurts who attacks " + Arrays.toString(hunters),
                near(hunters[0], 0) && near(hunters[1], 3) && near(hunters[2], 6) && near(hunters[3], 9));

        float[] left = new float[3];
        String[] chains = { "NONE:AD,AD", "NONE:AD,AD BODY:DF,DF", "NONE:AD,AD BODY:DF,DF" };
        for (int i = 0; i < 3; i++) {
            CellGrid cells = new CellGrid(100, 100);
            Simulation simulation = new Simulation(new Random(1));
            Organism o = put(cells, simulation, genome(i == 2 ? 10 : 0, chains[i]), 50, 50);
            turn(cells, simulation);
            left[i] = 255 - o.getEnergy();
        }
        check("it is paid for by living and by moving, also in a carnivore " + Arrays.toString(left),
                near(left[0], 6) && near(left[1], 6 + 2 * 0.48f + 2 * 2 * 0.56f) && near(left[2], left[1]));
    }

    /** The use of the plants by the genes of carnivore, of ten: one and a half times their share is lost. */
    private static void grass() {
        float[] uses = new float[4];
        int[] carnivores = {0, 4, 5, 8};
        for (int i = 0; i < uses.length; i++) {
            uses[i] = genome(carnivores[i], "NONE:AD").affinity(CellGrid.YELLOW);
        }
        check("being a carnivore takes one and a half times its share from the plants " + Arrays.toString(uses),
                Math.abs(uses[0] - 1) < 1e-4 && Math.abs(uses[1] - 0.4) < 1e-4 && Math.abs(uses[2] - 0.25) < 1e-4 && uses[3] == 0);
    }

    /** What a turn of one carnivore takes away from another, by the genes of attack of each and the defence of the other. */
    private static float wound(int mine, int others, int defence) {
        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        put(cells, simulation, genome(10, "HERBIVORE:AT" + ",AT".repeat(mine - 1)), 50, 50);
        String armed = (others == 0 ? "" : " HERBIVORE:AT" + ",AT".repeat(others - 1))
                + (defence == 0 ? "" : " BODY:DF" + ",DF".repeat(defence - 1));
        Organism rival = put(cells, simulation, genome(10, "NONE:TL" + armed), 48, 50);
        turn(cells, simulation);
        // What it does itself is known: living a turn, and turning once.
        return 255 - rival.getEnergy() - 2 - 1 - 0.48f * defence;
    }

    /** What four attacks cost with another bacterium at a distance. */
    private static float cost(int carnivore, int distance, int attacks) {
        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        Organism hunter = put(cells, simulation, genome(10, "HERBIVORE:AT,AT,AT,AT"), 50, 50);
        put(cells, simulation, genome(carnivore, "BODY:SM" + (attacks == 0 ? "" : " HERBIVORE:AT" + ",AT".repeat(attacks - 1))), 50 + distance, 50);
        turn(cells, simulation);
        return 255 - 2 - hunter.getEnergy();
    }

    private static void rivals() {
        float[] wounds = { wound(1, 0, 0), wound(2, 0, 0), wound(3, 0, 0), wound(6, 5, 0), wound(7, 5, 0), wound(4, 4, 0) };
        check("a carnivore hurts another with the genes of attack it has beyond one over it " + Arrays.toString(wounds),
                near(wounds[0], 0) && near(wounds[1], 120) && near(wounds[2], 240) && near(wounds[3], 0) && near(wounds[4], 120)
                        && near(wounds[5], 0));
        float[] defended = { wound(3, 0, 1), wound(3, 0, 2), wound(4, 1, 2) };
        check("and defence works among carnivores too " + Arrays.toString(defended),
                near(defended[0], 96) && near(defended[1], 38.4f) && near(defended[2], 38.4f));

        // Four attacks, on: a herbivore in reach, which dies of the third, one only in sight, a carnivore it can hurt, one it cannot.
        float[] costs = { cost(0, 2, 0), cost(0, 4, 0), cost(10, 2, 0), cost(10, 2, 3) };
        check("an attack is paid for if there is anybody to hurt in reach " + Arrays.toString(costs),
                near(costs[0], 42) && near(costs[1], 0) && near(costs[2], 56) && near(costs[3], 0));

        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        Organism strong = put(cells, simulation, genome(10, "BACTERIUM:TR HERBIVORE:AT,AT,AT,AT"), 50, 50);
        Organism weak = put(cells, simulation, genome(10, "BACTERIUM:TR"), 53, 50);
        turn(cells, simulation);
        Organism hunter = put(cells, simulation, genome(10, "HERBIVORE:TR,AT,AT"), 20, 20);
        put(cells, simulation, genome(10, "MEAT:EA HERBIVORE:AT"), 23, 20);
        Organism even = put(cells, simulation, genome(10, "HERBIVORE:TR,AT"), 80, 80);
        put(cells, simulation, genome(10, "MEAT:EA HERBIVORE:AT"), 83, 80);
        turn(cells, simulation);
        check("a carnivore with one gene of attack less is a herbivore, with the same it is not",
                hunter.getDirection() == Organism.Direction.NE && even.getDirection() == Organism.Direction.N);
        check("the strong one does not take it for a mate, though the weak one does",
                strong.getDirection() == Organism.Direction.N && weak.getDirection() == Organism.Direction.E);
    }

    /** Eats a square of plants of one age and says how much energy it leaves of a hundred. */
    private static float meal(int smell, int generations, int greens) {
        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        Random random = new Random(5);
        // Islands fall anywhere: the bacterium goes where one has.
        cells.grow(random);
        int x = 0;
        int y = 0;
        while (cells.plantAt(x, y) != CellGrid.YELLOW) {
            x = (x + 1) % 100;
            y += x == 0 ? 1 : 0;
            if (y == 100) {
                y = 0;
                cells.grow(random);
            }
        }
        for (int i = 0; i < generations; i++) {
            cells.grow(random);
        }
        Organism o = put(cells, simulation, genome(0, "PLANT:EA" + (smell == 0 ? "" : " BODY:SM" + ",SM".repeat(smell - 1)), greens), x, y);
        o.setEnergy(20);
        turn(cells, simulation);
        return o.getEnergy() - 20 + 2 + 15;
    }

    private static void noses() {
        float[] young = { meal(0, 3, 0), meal(1, 3, 0), meal(2, 3, 0) };
        // The 15 are the bite that the others do not even try, which meal counts as spent.
        check("only who has two genes of smell eats young plants, and little of them " + Arrays.toString(young),
                near(young[0], 15) && near(young[1], 15) && young[2] > 10 && young[2] < 200);
        // With two genes it would eat the young ones among them too.
        float[] grown = { meal(0, 16, 2), meal(1, 16, 2) };
        check("and each gene wastes 10 in a hundred of the grown ones " + Arrays.toString(grown),
                grown[0] > 20 && Math.abs(grown[1] / grown[0] - 0.90f) < 0.03f);
        int[] plain = mown(0);
        int[] smeller = mown(2);
        check("everybody eats straw and the grown " + Arrays.toString(plain) + " " + Arrays.toString(smeller),
                plain[0] > 5 && plain[1] > 20 && smeller[0] > 5 && smeller[1] > 20);
        float[] two = single(2, 45);
        float[] five = single(5, 45);
        float[] none = single(0, 45);
        check("who does not smell gets an eighth of what a smeller gets of straw " + Arrays.toString(none), Math.abs(none[0] - two[0] / 8) < 1);
        check("and nothing of it is wasted, whatever the genes of smell " + Arrays.toString(two) + " " + Arrays.toString(five),
                two[0] > 5 && Math.abs(two[0] - 2 * 0.8925f * two[1]) < 1 && near(two[0], five[0]));
        float[] young2 = single(2, 200);
        float[] grown0 = single(0, 80);
        float[] grown2 = single(2, 80);
        check("young plants feed 1.5 times the life they have spent, and the grown ones by what is left " + Arrays.toString(young2) + " " + Arrays.toString(grown0) + " " + Arrays.toString(grown2),
                Math.abs(young2[0] - 1.5f * 0.8925f * (255 - young2[1])) < 1 && Math.abs(grown0[0] - 0.8925f * grown0[1]) < 1
                        && Math.abs(grown2[0] - 0.8f * 0.8925f * grown2[1]) < 1);
        boolean[] blind = feels(0);
        boolean[] nose = feels(2);
        check("and only who smells feels young plants, and everybody straw and the grown " + Arrays.toString(blind) + " " + Arrays.toString(nose),
                blind[0] && !blind[1] && blind[2] && nose[0] && nose[1] && nose[2]);
    }

    /** Cells of straw and of grown grass that bacteria with some genes of smell eat in an old world. */
    private static int[] mown(int smell) {
        CellGrid cells = new CellGrid(100, 100);
        Simulation simulation = new Simulation(new Random(1));
        Random random = new Random(5);
        for (int i = 0; i < 250; i++) {
            cells.grow(random);
        }
        for (int i = 0; i < 100; i++) {
            put(cells, simulation, genome(0, "NONE:EA PLANT:EA ALONE:EA" + (smell == 0 ? "" : " BODY:SM" + ",SM".repeat(smell - 1))), i % 10 * 10, i / 10 * 10);
        }
        int[][] lives = new int[100][100];
        for (int i = 0; i < 10000; i++) {
            lives[i / 100][i % 100] = cells.lifeAt(i % 100, i / 100);
        }
        turn(cells, simulation);
        int[] eaten = new int[2];
        for (int i = 0; i < 10000; i++) {
            int life = lives[i / 100][i % 100];
            if (life > 0 && life < 170 && cells.lifeAt(i % 100, i / 100) == 0) {
                eaten[life < 50 ? 0 : 1]++;
            }
        }
        return eaten;
    }

    /** What a bacterium with some genes of smell gets from one yellow plant alone, the one nearest to a life, and that life. */
    private static float[] single(int smell, int wanted) {
        CellGrid cells = new CellGrid(100, 100);
        Random random = new Random(5);
        for (int i = 0; i < 100; i++) {
            cells.grow(random);
        }
        int place = -1;
        int life = 10000;
        for (int i = 0; i < 10000; i++) {
            int here = cells.lifeAt(i % 100, i / 100);
            if (cells.plantAt(i % 100, i / 100) == CellGrid.YELLOW && Math.abs(here - wanted) < Math.abs(life - wanted)) {
                place = i;
                life = here;
            }
        }
        for (int i = 0; i < 10000; i++) {
            if (i != place) {
                cells.eat(i % 100, i / 100);
            }
        }
        Simulation simulation = new Simulation(new Random(1));
        Organism o = put(cells, simulation, genome(0, "PLANT:EA" + (smell == 0 ? "" : " BODY:SM" + ",SM".repeat(smell - 1))), place % 100, place / 100);
        o.setEnergy(20);
        turn(cells, simulation);
        return new float[] { o.getEnergy() - 20 + 2 + 15, life };
    }

    /** Whether a bacterium feels the plants around, with nothing left but straw, but young plants, or but grown grass. */
    private static boolean[] feels(int smell) {
        boolean[] felt = new boolean[3];
        for (int kind = 0; kind < 3; kind++) {
            CellGrid cells = new CellGrid(100, 100);
            Random random = new Random(5);
            for (int i = 0; i < 100; i++) {
                cells.grow(random);
            }
            int place = -1;
            for (int i = 0; i < 10000; i++) {
                int x = i % 100;
                int y = i / 100;
                if (cells.lifeAt(x, y) > 0 && kind == (cells.isStraw(x, y) ? 0 : cells.isYoung(x, y) ? 1 : 2)) {
                    place = i;
                } else {
                    cells.eat(x, y);
                }
            }
            Simulation simulation = new Simulation(new Random(1));
            Organism o = put(cells, simulation, genome(0, "PLANT:TL" + (smell == 0 ? "" : " BODY:SM" + ",SM".repeat(smell - 1))), place % 100, place / 100);
            turn(cells, simulation);
            felt[kind] = o.getDirection() != Organism.Direction.N;
        }
        return felt;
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
        check("nobody is seeded with defence nor smell", none);
        boolean legal = true;
        int defended = 0;
        for (int i = 0; i < 5000; i++) {
            Genome parent = Genome.random(random);
            Genome child = parent.child(parent, random);
            for (Chromosome chromosome : child.chromosomes()) {
                for (int gene = 0; gene < chromosome.size(); gene++) {
                    legal &= (chromosome.get(gene) == Action.DEFENCE || chromosome.get(gene) == Action.SMELL) == (chromosome.getStimulus() == Stimulus.BODY);
                }
            }
            defended += child.chromosomes()[Stimulus.BODY.ordinal()].size();
        }
        check("they are born with the chance of any gene in an empty chromosome (" + defended + " of 5000)",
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
