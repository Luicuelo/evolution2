package evolution;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

/** Checks of the rules. Needs no library: java evolution.Checks */
final class Checks {
    /** They do little more than what is being checked. */
    private static final Genome GRAZER = Genome.read("YYYY yellow:EA mate:SP alone:SP");
    private static final Genome HUNTER = Genome.read("MMMM meat:EA prey:TT,AT,AD alone:AD");
    /** Without a single gene: it obeys nothing. */
    private static final Genome STONE = Genome.read("YYYY");

    private static int failures;

    private Checks() {
    }

    public static void main(String[] args) {
        List.<Runnable>of(Checks::matter, Checks::repeatable, Checks::dice, Checks::genomes, Checks::inheritance,
                Checks::kinds, Checks::senses, Checks::turns, Checks::searches, Checks::meals, Checks::wounds, Checks::spikes, Checks::noses, Checks::islands, Checks::wind, Checks::colors, Checks::traits, Checks::flagella, Checks::refuges, Checks::births,
                Checks::torus, Checks::zones, Checks::meadows, Checks::plants, Checks::manure).parallelStream().forEach(Runnable::run);
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECKS FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static synchronized void check(String what, boolean passed) {
        System.out.println((passed ? "ok    " : "FAIL  ") + what);
        if (!passed) {
            failures++;
        }
    }

    /** A world of meadows with nobody in it, and no wind to bring anybody. */
    private static Simulation empty(long seed) {
        Simulation world = new Simulation(seed, false, 0);
        world.getOrganisms().clear();
        world.world.windy = false;
        return world;
    }

    private static Organism put(Simulation world, long id, Genome genome, float x, float y, int reserve) {
        Organism o = new Organism(id, null, null, genome, genome, world.getTick());
        o.x = x;
        o.y = y;
        o.setHeading(0);
        o.reserve = reserve;
        world.getOrganisms().add(o);
        // A meteorite that hits nobody: it makes the world notice the newcomer.
        world.meteorite(0, 0, 0);
        return o;
    }

    private static Organism last(Simulation world) {
        return world.getOrganisms().get(world.getOrganisms().size() - 1);
    }

    private static void run(Simulation world, int ticks) {
        for (int i = 0; i < ticks; i++) {
            world.tick();
        }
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
        Genome genome = Genome.ancestor(Food.YELLOW);
        boolean legal = true;
        boolean whole = true;
        boolean written = true;
        int longest = 0;
        int empties = 0;
        for (int i = 0; i < 20000; i++) {
            genome = Genome.child(genome, genome, dice);
            for (Stimulus stimulus : Stimulus.ALL) {
                int length = genome.getLength(stimulus);
                longest = Math.max(longest, length);
                empties += length == 0 ? 1 : 0;
                for (int gene = 0; gene < length; gene++) {
                    legal &= stimulus.allows(genome.get(stimulus, gene));
                }
            }
            float sum = 0;
            for (int food = 0; food < Food.COUNT; food++) {
                sum += genome.getDiet(food);
            }
            whole &= genome.getFoods() > 0 && Math.abs(sum - 1) < 1e-3;
            written &= Genome.read(genome.toString()).toString().equals(genome.toString());
        }
        check("20000 generations hold only genes their chains may have", legal);
        check("the diet is never empty and adds up to one", whole);
        check("chains empty and fill again, up to " + longest + " genes",
                empties > 0 && longest > 10 && longest <= Genome.LONGEST);
        check("a genome can be written and read back", written);
    }

    private static void inheritance() {
        Dice dice = new Dice(3);
        Genome father = Genome.read("YYYYYYYY yellow:EA,EA,EA,EA,EA,EA,EA,EA");
        Genome mother = Genome.read("GGGGGGGG yellow:AD,AD,AD,AD");
        int mixed = 0;
        int strange = 0;
        double length = 0;
        int births = 5000;
        for (int i = 0; i < births; i++) {
            Genome child = Genome.child(father, mother, dice);
            mixed += child.count(Action.EAT) > 0 && child.count(Action.ADVANCE) > 0 ? 1 : 0;
            strange += child.count(Action.TURN_LEFT);
            length += child.getLength(Stimulus.YELLOW) / (double) births;
        }
        check("a child has genes of both parents", mixed > births / 2);
        check("mutations happen, and are few", strange > 0 && strange < births / 5);
        check("its chains are as long as the mean of theirs", Math.abs(length - 6) < 0.3);
    }

    private static void kinds() {
        Genome yellow = Genome.read("YYYY");
        Genome mixed = Genome.read("YGB");
        Genome half = Genome.read("YYMM prey:AT,AT,AT,AT");
        Genome less = Genome.read("YYYMM prey:AT,AT,AT,AT");
        check("a specialist digests its plant whole, a generalist less of all than its share",
                Math.abs(yellow.getDigestion(0) - 1) < 1e-4
                        && mixed.getDigestion(0) + mixed.getDigestion(1) + mixed.getDigestion(2) < 0.7f);
        check("with half its diet of meat it is a carnivore, and plants are nothing to it",
                half.isCarnivore() && half.getDigestion(0) == 0 && half.isHunter() && !Stimulus.GREEN.isFeltBy(true));
        check("a herbivore can carry the genes of a hunter, silent",
                !less.isCarnivore() && !less.isHunter() && !Stimulus.PREY.isFeltBy(false));
    }

    /** With a hunter six cells ahead, who turns to it gets closer and who turns away gets far. */
    private static void senses() {
        double[] end = new double[2];
        String[] answers = { "TT,AD", "TA,AD" };
        for (int i = 0; i < 2; i++) {
            Simulation world = empty(1);
            Organism o = put(world, 1, Genome.read("YYYY hunter:" + answers[i]), 100, 100, 1500);
            Organism hunter = put(world, 2, Genome.read("MMMM"), 106, 100, 1500);
            run(world, 96);
            end[i] = Math.hypot(world.world.deltaX(o.x, hunter.x), world.world.deltaY(o.y, hunter.y));
        }
        check("TURN_TO comes closer to a hunter and TURN_AWAY gets away", end[0] < 5 && end[1] > 8);

        Simulation world = empty(1);
        Genome lonely = Genome.read("YYYY mate:TL alone:TR");
        Organism o = put(world, 1, lonely, 300, 100, 1500);
        put(world, 3, Genome.read("MMMM"), 306, 100, 1500);
        run(world, Simulation.TURN_TICKS);
        check("alone is having no mate in sight, whoever else is there",
                o.feels(Stimulus.ALONE) && !o.feels(Stimulus.MATE) && o.stranger != null);
        put(world, 4, STONE, 300, 104, 1500);
        run(world, Simulation.TURN_TICKS);
        check("and with one it is not", o.feels(Stimulus.MATE) && !o.feels(Stimulus.ALONE));
    }

    /** With company but no food at hand, it obeys the chain that takes it elsewhere, and goes. */
    private static void searches() {
        boolean[] felt = new boolean[2];
        double[] gone = new double[2];
        for (int bare = 0; bare < 2; bare++) {
            Simulation world = empty(13);
            for (int cell = 0; bare == 1 && cell < world.world.width * world.world.height; cell++) {
                world.world.addSoil(cell, world.world.graze(cell, World.PLANT_MAX));
            }
            Food food = Food.ALL[world.world.getSpecies(world.world.cell(200, 200))];
            String diet = food.name().substring(0, 1).repeat(4);
            Organism o = put(world, 1, Genome.read(diet + " nothing:AD,AD"), 200, 200, 2000);
            put(world, 2, STONE, 203, 200, 2000);
            run(world, 60);
            felt[bare] = o.feels(Stimulus.NOTHING);
            gone[bare] = Math.abs(world.world.deltaX(200, o.x));
        }
        check(String.format("without food at hand it goes elsewhere, and with it it does not (%.0f cells, %.0f)", gone[1],
                gone[0]), felt[1] && !felt[0] && gone[1] > 10 && gone[0] < 1);
    }

    /** The panel lights the genes with this. */
    private static void turns() {
        Simulation world = empty(3);
        // It can eat what grows there, so it does not feel that there is nothing.
        String diet = Food.ALL[world.world.getSpecies(world.world.cell(100, 100))].name().substring(0, 1).repeat(4);
        Organism o = put(world, 1, Genome.read(diet + " alone:AD,TL,TR nothing:TL,TL"), 100, 100, 1500);
        while ((world.getTick() + o.id) % Simulation.TURN_TICKS != 0) {
            world.tick();
        }
        StringBuilder story = new StringBuilder();
        for (int t = 0; t < Simulation.TURN_TICKS; t++) {
            world.tick();
            for (int gene = 0; gene < 3; gene++) {
                if (o.isObeying(Stimulus.ALONE, gene)) {
                    story.append(gene);
                }
            }
        }
        check("a turn obeys its chain once, in order", story.toString().equals("012"));
        check("only what is felt is obeyed", o.feels(Stimulus.ALONE) && !o.feels(Stimulus.NOTHING));
        check("left and right cancel out", Math.abs(o.goal) < 1e-5 && o.speed > 0);
    }

    /** Next to living grass, bare ground with meat on it is taken much sooner than without. */
    private static void manure() {
        int[] taken = new int[2];
        for (int meat = 0; meat < 2; meat++) {
            Simulation world = empty(13);
            World ground = world.world;
            clear(ground);
            for (int i = 0; meat == 1 && i < 400; i++) {
                ground.dropMeat(171.5f + i % 20 * 3, 171.5f + i / 20 * 3, 900);
            }
            long matter = world.getMatter();
            run(world, 150);
            for (int i = 0; i < 3600; i++) {
                taken[meat] += ground.getPlant(ground.cell(170 + i % 60, 170 + i / 60)) >= 200 ? 1 : 0;
            }
            check("manure makes no matter", world.getMatter() == matter);
        }
        check("grass runs over dead bodies as they rot (" + taken[1] + " cells against " + taken[0] + ")",
                taken[1] > 2 * taken[0]);

        // In a desert nobody uses it: it goes from meat to manure, and from manure to nothing.
        Simulation world = empty(13);
        World ground = world.world;
        clear(ground);
        clearSeeds(ground, 170, 60);
        ground.dropMeat(200, 200, 900);
        int spot = ground.cell(200, 200);
        int fresh = ground.getManure(spot);
        run(world, 600);
        int rotten = ground.getManure(spot);
        run(world, 6000);
        check("meat turns into manure, and manure is lost if nobody uses it (" + fresh + ", " + rotten + ", "
                + ground.getManure(spot) + ")", fresh == 0 && rotten > 10 && ground.getManure(spot) < 5
                && ground.getMeat(spot) == 0);
    }

    /** Eats bare a square of 60 cells from 170, 170. */
    private static void clear(World ground) {
        for (int i = 0; i < 3600; i++) {
            int cell = ground.cell(170 + i % 60, 170 + i / 60);
            ground.addSoil(cell, ground.graze(cell, World.PLANT_MAX));
        }
    }

    /** Ground eaten bare greens again little by little from its seeds; without them, far later and from outside. */
    private static void meadows() {
        long[] back = new long[2];
        for (int sterile = 0; sterile < 2; sterile++) {
            Simulation world = empty(13);
            World ground = world.world;
            clear(ground);
            if (sterile == 1) {
                clearSeeds(ground, 170, 60);
            }
            long[] grown = new long[4];
            long fastest = 0;
            long before = plants(ground);
            for (int t = 1; t <= 1200; t++) {
                world.tick();
                long now = plants(ground);
                fastest = Math.max(fastest, now - before);
                before = now;
                if (t % 300 == 0) {
                    grown[t / 300 - 1] = now;
                }
            }
            back[sterile] = grown[2];
            if (sterile == 0) {
                check("a meadow grows back little by little (" + Arrays.toString(grown) + ")",
                        grown[0] > 0 && grown[1] > grown[0] && fastest < grown[3] / 50);
            }
        }
        check("and far later if its seeds are gone (" + back[1] + " against " + back[0] + ")", 2 * back[1] < back[0]);
    }

    private static void clearSeeds(World ground, int from, int side) {
        for (int i = 0; i < side * side; i++) {
            int cell = ground.cell(from + i % side, from + i / side);
            for (int kind = 0; kind < Food.PLANTS; kind++) {
                ground.addSoil(cell, World.SEED * ground.takeSeeds(cell, kind, World.SEEDS_MAX));
            }
        }
    }

    /** A plant grows, leaves seeds once grown up, dries and dies. */
    private static void plants() {
        Simulation world = empty(13);
        World ground = world.world;
        clear(ground);
        int[] top = new int[3600];
        int[] before = new int[3600];
        boolean[] old = new boolean[3600];
        boolean grew = false;
        int dead = 0;
        double peak = 0;
        for (int t = 0; t < 4500; t++) {
            world.tick();
            for (int i = 0; i < 3600; i++) {
                int cell = ground.cell(170 + i % 60, 170 + i / 60);
                int now = ground.getPlant(cell);
                grew |= old[i] && now > before[i] && before[i] > 0;
                if (now == 0 && before[i] > 0) {
                    dead++;
                    peak += top[i];
                    top[i] = 0;
                }
                top[i] = Math.max(top[i], now);
                before[i] = now;
                old[i] = now > 0 && ground.isOld(cell);
            }
        }
        check(String.format("plants grow, dry and die by themselves (%d, that got to %.0f)", dead, peak / dead),
                dead > 1000 && peak / dead > World.MATURE);
        check("and never grow again once old", !grew);

        // Seeds in four hundred places of a desert, far from each other, half of them on manure.
        world = empty(13);
        ground = world.world;
        for (int cell = 0; cell < ground.width * ground.height; cell++) {
            ground.addSoil(cell, ground.graze(cell, World.PLANT_MAX));
            if (cell % ground.width % 40 != 20 || cell / ground.width % 40 != 20) {
                clearSeeds(ground, cell);
            }
        }
        for (int i = 0; i < 200; i++) {
            ground.dropManure(20 + i % 20 * 40, 20 + i / 20 * 40, 3600);
        }
        boolean[] up = new boolean[400];
        boolean[] sown = new boolean[400];
        for (int t = 0; t < 1500; t++) {
            world.tick();
            for (int i = 0; i < 400; i++) {
                int x = 20 + i % 20 * 40;
                int y = 20 + i / 20 * 40;
                up[i] |= ground.getPlant(ground.cell(x, y)) > 0;
                for (int j = 0; j < 25; j++) {
                    sown[i] |= j != 12 && most(ground, ground.cell(x - 2 + j % 5, y - 2 + j / 5)) > 0;
                }
            }
        }
        int[] risen = new int[2];
        int mothers = 0;
        for (int i = 0; i < 400; i++) {
            risen[i / 200] += up[i] ? 1 : 0;
            mothers += sown[i] ? 1 : 0;
        }
        check("a seed alone in the void waits, and on manure it comes up (" + risen[1] + ", " + risen[0] + ")",
                risen[1] == 0 && risen[0] > 100);
        check("and the plant leaves seeds around (" + mothers + ")", mothers > 80);
    }

    /** How many seeds there are of the most common kind of a cell. */
    private static int most(World ground, int cell) {
        return Math.max(ground.getSeeds(cell, 0), Math.max(ground.getSeeds(cell, 1), ground.getSeeds(cell, 2)));
    }

    /** All the plant of the square that meadows() clears. */
    private static long plants(World ground) {
        long total = 0;
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 60; x++) {
                total += ground.getPlant(ground.cell(170 + x, 170 + y));
            }
        }
        return total;
    }

    /** With nobody eating, each keeps its ground; the one that is eaten bare loses it to the seeds of the others. */
    private static void zones() {
        for (int eaten = 0; eaten < 2; eaten++) {
            Simulation world = empty(11);
            World ground = world.world;
            long matter = world.getMatter();
            int before = count(ground, 0);
            int others = count(ground, 1) + count(ground, 2);
            for (int t = 0; t < 2000; t++) {
                world.tick();
                for (int cell = 0; eaten == 1 && t % 10 == 0 && cell < ground.width * ground.height; cell++) {
                    if (ground.getSpecies(cell) == 0) {
                        ground.addSoil(cell, ground.graze(cell, World.PLANT_MAX));
                    }
                }
            }
            int after = count(ground, 0);
            if (eaten == 0) {
                check("with nobody eating, the zones hardly move (from " + before + " to " + after + " cells)",
                        Math.abs(after - before) < 0.1 * before);
            } else {
                check("a zone eaten bare runs out of seeds (from " + before + " to " + after + " cells)",
                        after < 0.6 * before);
                check("and its neighbours sow it", count(ground, 1) + count(ground, 2) > others);
            }
            check("and no matter is made or lost", world.getMatter() == matter);
        }
    }

    /** Cells where a plant has more seeds than any other. */
    private static int count(World ground, int kind) {
        int cells = 0;
        for (int cell = 0; cell < ground.width * ground.height; cell++) {
            cells += ground.getSeeds(cell, kind) > 0 && ground.getSeeds(cell, kind) == most(ground, cell) ? 1 : 0;
        }
        return cells;
    }

    private static void meals() {
        Simulation world = empty(4);
        long before = world.getMatter();
        World ground = world.world;
        int cell = ground.cell(50, 50);
        int plant = ground.getPlant(cell);
        int taken = ground.graze(cell, 100000);
        check("grazing can take the whole plant", ground.getPlant(cell) == 0 && taken == plant);
        ground.addSoil(cell, taken);
        check("and loses nothing", world.getMatter() == before);

        int[] gains = new int[2];
        String[] genomes = { "YYYY meat:EA", "MMMM meat:EA" };
        for (int i = 0; i < 2; i++) {
            world = empty(4);
            Organism o = put(world, 1, Genome.read(genomes[i]), 50, 50, 1000);
            world.world.dropMeat(50, 50, 9000);
            // Without grass or seeds, so that only the meat counts.
            clearSeeds(world.world, 40, 20);
            for (int j = 0; j < 400; j++) {
                int near = world.world.cell(40 + j % 20, 40 + j / 20);
                world.world.addSoil(near, world.world.graze(near, 100000));
            }
            run(world, 2 * Simulation.TURN_TICKS);
            gains[i] = o.reserve - 1000;
        }
        check("meat is nothing to a pure herbivore and a feast to a carnivore", gains[0] < 150 && gains[1] > 1000);

        world = empty(4);
        Organism full = put(world, 1, HUNTER, 50, 50, Organism.RESERVE_MAX - 10);
        world.world.dropMeat(50, 50, 9000);
        boolean fits = true;
        for (int t = 0; t < 50; t++) {
            world.tick();
            fits &= full.reserve <= Organism.RESERVE_MAX;
        }
        check("nobody holds more than it can", fits);
    }

    private static void wounds() {
        Simulation world = empty(5);
        Organism hunter = put(world, 1, HUNTER, 100, 100, 1000);
        Organism prey = put(world, 2, STONE, 105, 100, 700);
        long before = world.getMatter();
        int hungriest = hunter.reserve;
        for (int i = 0; i < 100 && !prey.dead; i++) {
            hungriest = Math.min(hungriest, hunter.reserve);
            world.tick();
        }
        check("a hunter kills a grazer at hand and feeds on it", prey.dead && world.getKilled() == 1
                && hunter.reserve > hungriest + 100);
        check("a hunt neither makes nor loses matter", world.getMatter() == before);

        world = empty(5);
        put(world, 1, HUNTER, 100, 100, 1000);
        put(world, 2, HUNTER, 101, 100, 1000);
        run(world, 60);
        check("carnivores do not attack each other", world.getKilled() == 0 && world.getOrganisms().size() == 2);
    }

    /** What a gene of defence saves its owner, what it costs, and what it does to who bites. */
    private static void spikes() {
        String[] bodies = { "YYYY", "YYYY body:DF", "YYYY body:DF,DF" };
        double[] lost = new double[3];
        for (int i = 0; i < 3; i++) {
            Simulation world = empty(5);
            Organism[] prey = new Organism[100];
            for (int j = 0; j < 100; j++) {
                float x = 20 + j % 10 * 40;
                float y = 20 + j / 10 * 40;
                put(world, 2 * j + 1, Genome.read("MMMM prey:AT"), x, y, 3000);
                prey[j] = put(world, 2 * j + 2, Genome.read(bodies[i]), x + 3, y, 4000);
            }
            run(world, Simulation.TURN_TICKS);
            for (Organism o : prey) {
                lost[i] += (4000 - o.reserve - Simulation.TURN_TICKS * (10 + 3 * i)) / 100.0;
            }
        }
        check(String.format("each gene of defence halves the wounds (%.0f, %.0f, %.0f)", lost[0], lost[1], lost[2]),
                Math.abs(lost[1] / lost[0] - 0.5) < 0.08 && Math.abs(lost[2] / lost[1] - 0.5) < 0.08);

        int[] left = new int[4];
        String[] lives = { "YYYY", "YYYY body:DF,DF", "YYYY alone:AD,AD", "YYYY body:DF,DF alone:AD,AD" };
        for (int i = 0; i < 4; i++) {
            Simulation world = empty(5);
            Organism o = put(world, 1, Genome.read(lives[i]), 100, 100, 3000);
            run(world, 60);
            left[i] = o.reserve;
        }
        check("defence makes living dearer, and moving too",
                left[1] < left[0] && left[2] - left[3] > left[0] - left[1]);

        Simulation world = empty(5);
        put(world, 1, Genome.read("MMMM prey:AT"), 100, 100, 300);
        Organism prey = put(world, 2, Genome.read("YYYY body:DF,DF,DF,DF,DF,DF,DF,DF"), 103, 100, 3000);
        long matter = world.getMatter();
        run(world, Simulation.TURN_TICKS);
        check("a weak hunter dies on the spikes of its prey, once and without losing matter",
                world.getImpaled() == 1 && world.getStarved() == 0 && world.getOrganisms().size() == 1 && !prey.dead
                        && world.getMatter() == matter);
        check("only the ADVANCE genes that can be felt move the body",
                Genome.read("YYYY prey:AD,AD hunter:AD").getThrust() == 1
                        && Genome.ancestor(Food.YELLOW).getThrust() < Genome.FLAGELLUM);
    }

    private static double getSaturation(int color) {
        int[] parts = { color >> 16 & 255, color >> 8 & 255, color & 255 };
        Arrays.sort(parts);
        return (parts[2] - parts[0]) / (double) parts[2];
    }

    /** Who smells better finds the last leaves, and the seeds, and gets less of the grown stalks. */
    private static void noses() {
        String[] bodies = { "YYYY yellow:EA", "YYYY body:SM yellow:EA", "YYYY body:SM,SM yellow:EA" };
        // Plants left per cell: hardly any, some, all, none but with seeds, and short grass.
        int[] levels = { 30, 60, World.PLANT_MAX, 0, 150 };
        int[][] left = new int[levels.length][3];
        for (int level = 0; level < levels.length; level++) {
            for (int i = 0; i < 3; i++) {
                Simulation world = empty(5);
                World ground = world.world;
                int spot = 0;
                while (!isYellow(ground, spot)) {
                    spot++;
                }
                int x = spot % ground.width;
                int y = spot / ground.width;
                for (int block = 0; block < 64; block++) {
                    int room = 16 * levels[level];
                    for (int j = 0; j < 16; j++) {
                        int cell = ground.cell(x + block % 8 * 4 + j % 4, y + block / 8 * 4 + j / 4);
                        int kept = Math.min(ground.getPlant(cell), room / (16 - j));
                        room -= kept;
                        ground.addSoil(cell, ground.graze(cell, ground.getPlant(cell) - kept));
                        for (int kind = 0; levels[level] > 0 && kind < Food.PLANTS; kind++) {
                            ground.addSoil(cell, World.SEED * ground.takeSeeds(cell, kind, World.SEEDS_MAX));
                        }
                    }
                }
                Organism o = put(world, 1, Genome.read(bodies[i]), x + 16, y + 16, 1000);
                long matter = world.getMatter();
                run(world, Simulation.TURN_TICKS);
                left[level][i] = o.reserve;
                if (level == 3 && i == 2) {
                    check("eating seeds neither makes nor loses matter", world.getMatter() == matter);
                }
            }
        }
        check("the last leaves are for who can smell them " + Arrays.deepToString(left),
                left[0][0] == left[0][1] && left[0][2] > left[0][0] && left[1][1] > left[1][0]);
        check("and grown stalks for who cannot", left[2][0] > left[2][1] && left[2][1] > left[2][2]);
        check("short grass feeds the three alike", left[4][0] > 1000 && Math.abs(left[4][0] - left[4][2]) < 0.1 * (left[4][0] - 1000));
        boolean pale = true;
        for (int kind = 0; kind < Food.PLANTS; kind++) {
            pale &= getSaturation(Painter.getLeaf(kind, 100)) < 0.5 * getSaturation(Painter.getLeaf(kind, 600));
        }
        check("short plants are pale and grown ones in full colour", pale);
        check("two genes of smell find and eat seeds, one does not", left[3][2] > left[3][1] + 20);
        check("smell is silent in a carnivore", Genome.read("MMMM body:SM").getSmell() == 0);
    }

    /** An island of grass a dozen cells away in a desert: only antennae tell of it. */
    private static void islands() {
        double[] left = new double[2];
        String[] bodies = { "", " body:SM,SM" };
        for (int i = 0; i < 2; i++) {
            Simulation world = empty(5);
            World ground = world.world;
            int spot = 0;
            while (!isYellow(ground, spot)) {
                spot++;
            }
            int x = spot % ground.width + 16;
            int y = spot / ground.width + 16;
            for (int cell = 0; cell < ground.width * ground.height; cell++) {
                float dx = ground.deltaX(x, cell % ground.width);
                float dy = ground.deltaY(y, cell / ground.width);
                if (dx * dx + dy * dy > 64) {
                    ground.addSoil(cell, ground.graze(cell, World.PLANT_MAX));
                    clearSeeds(ground, cell);
                }
            }
            Organism o = put(world, 1, Genome.read("YYYY" + bodies[i] + " yellow:TT,AD"),
                    ground.wrapX(x - 20), y, 2500);
            run(world, 96);
            left[i] = Math.hypot(ground.deltaX(o.x, x), ground.deltaY(o.y, y));
        }
        check(String.format("antennae find an island from afar (it ends %.0f cells away, %.0f without)", left[1], left[0]),
                left[1] < 10 && left[0] > 15);
    }

    private static void clearSeeds(World ground, int cell) {
        for (int kind = 0; kind < Food.PLANTS; kind++) {
            ground.addSoil(cell, World.SEED * ground.takeSeeds(cell, kind, World.SEEDS_MAX));
        }
    }

    /** Whether the 32 cells right and down from one are yellow. */
    private static boolean isYellow(World ground, int cell) {
        int x = cell % ground.width;
        int y = cell / ground.width;
        if (x % World.BLOCK != 0 || y % World.BLOCK != 0 || x > ground.width - 32 || y > ground.height - 32) {
            return false;
        }
        for (int i = 0; i < 1024; i++) {
            if (ground.getSpecies(ground.cell(x + i % 32, y + i / 32)) != 0) {
                return false;
            }
        }
        return true;
    }

    /** In an empty world the wind starts islands, and brings somebody to live on them. */
    private static void wind() {
        Simulation world = new Simulation(13);
        world.getOrganisms().clear();
        long matter = world.getMatter();
        long before = plant(world.world);
        run(world, 690);
        long after = plant(world.world);
        check("the wind starts islands (" + before + ", " + after + ")", after > 1.5 * before);
        run(world, 1500);
        check("and the wind brings life to an empty one (" + world.getOrganisms().size() + ")", !world.getOrganisms().isEmpty());
        check("out of the matter there is", world.getMatter() == matter);
    }

    private static long plant(World ground) {
        return ground.getTotal(Food.YELLOW) + ground.getTotal(Food.GREEN) + ground.getTotal(Food.BLUE);
    }

    /** What a body cannot digest it does not bite; and the flesh of a carnivore feeds only the grass. */
    private static void refuges() {
        Simulation world = empty(5);
        World ground = world.world;
        int spot = 0;
        while (!isYellow(ground, spot)) {
            spot++;
        }
        int x = spot % ground.width + 16;
        int y = spot / ground.width + 16;
        Organism other = put(world, 1, Genome.read("GGGG yellow:EA,EA,EA,EA"), x, y, 2000);
        run(world, Simulation.TURN_TICKS);
        check("nobody bites a plant it cannot digest", ground.getPlant(ground.cell(x, y)) > 0
                && other.reserve == 2000 - Simulation.TURN_TICKS * 10);
        // A hundred bacteria far from each other take one bite each of a yellow meadow.
        double[] gains = new double[3];
        String[] diets = { "YYYY", "YYGG", "YGGG" };
        for (int i = 0; i < 3; i++) {
            Simulation meadow = empty(5);
            int eaters = 0;
            for (int cell = 0; cell < ground.width * ground.height && eaters < 100; cell += 8) {
                if (cell / ground.width % 32 == 0 && isYellow(meadow.world, cell)) {
                    put(meadow, ++eaters, Genome.read(diets[i] + " yellow:EA"), cell % ground.width + 16, cell / ground.width + 16, 500);
                }
            }
            run(meadow, Simulation.TURN_TICKS);
            for (Organism o : meadow.getOrganisms()) {
                gains[i] += (o.reserve - 500.0) / eaters;
            }
        }
        check(String.format("a plant it is less made for it eats too, but less (%.0f, %.0f, %.0f)", gains[0], gains[1], gains[2]),
                gains[0] > 2 * gains[1] && gains[1] > 2 * gains[2] && gains[2] > -140);
        world.getOrganisms().clear();
        long meat = ground.getTotal(Food.MEAT);
        put(world, 2, Genome.read("MMMM"), x, y, 1000);
        world.meteorite(x, y, 5);
        check("a dead carnivore leaves manure and no meat",
                ground.getTotal(Food.MEAT) == meat && ground.getManure(ground.cell(x, y)) > 200);
        put(world, 3, STONE, x, y, 1000);
        world.meteorite(x, y, 5);
        check("and a dead grazer leaves all its meat", ground.getTotal(Food.MEAT) == meat + Organism.BODY + 1000);
    }

    /** Everybody is of one of the three first traits, and of the others if it shows. */
    private static void traits() {
        Simulation world = empty(5);
        String[] lives = { "YYYY", "YYYY body:SM,SM,DF,DF", "YYYY body:SM,DF", "MMMM prey:AT,AT,AT,AT body:SM", "MMMM prey:AT", "YYYY nothing:" + "AD,".repeat(11) + "AD",
                "MMMM yellow:" + "AD,".repeat(11) + "AD", "MMMM body:DF,DF" };
        for (int i = 0; i < lives.length; i++) {
            put(world, i + 1, Genome.read(lives[i]), 100 + 20 * i, 100, 2000);
        }
        check("each way of life is counted, but not by silent genes " + Arrays.toString(Trait.count(world)),
                Arrays.equals(Trait.count(world), new int[] { 4, 3, 1, 1, 1, 1 }));
        long some = world.getOrganisms().stream()
                .filter(o -> Trait.isInAny(EnumSet.of(Trait.HUNTER, Trait.SMELLER), o.genome)).count();
        check("with several chosen, whoever is in any of them counts once", some == 2
                && !Trait.isInAny(EnumSet.noneOf(Trait.class), GRAZER));
    }

    /** A flagellum makes living and moving cheaper, and meals poorer. */
    private static void flagella() {
        int[] idle = new int[2];
        int[] fed = new int[2];
        for (int i = 0; i < 2; i++) {
            // Eleven genes of ADVANCE or twelve, but only two are ever obeyed.
            String body = " hunter:" + "AD,".repeat(8 + i) + "AD";
            Simulation world = empty(5);
            Organism o = put(world, 1, Genome.read("YYYY alone:AD,AD nothing:TL" + body.replace("hunter:", "green:")), 100, 100, 3000);
            bare(world.world, 60, 80);
            run(world, 36);
            idle[i] = o.reserve;
            world = empty(5);
            bare(world.world, 60, 80);
            o = put(world, 1, Genome.read("MMMM meat:EA alone:AD,AD" + body.replace("hunter:", "prey:")), 100, 100, 500);
            world.world.dropMeat(100, 100, 2700);
            run(world, Simulation.TURN_TICKS);
            fed[i] = o.reserve;
        }
        check("a flagellum makes living and moving cheaper (" + idle[1] + " left against " + idle[0] + ")", idle[1] > idle[0] + 50);
        check("and meals poorer (" + fed[1] + " against " + fed[0] + ")", fed[1] < fed[0] - 100);
        check("one gene of the body hardly shows, and two begin to",
                Painter.getShow(1) < 0.1 && Painter.getShow(2) > 0.2 && Painter.getShow(5) > 2 * Painter.getShow(2));
        check("spikes are silent in a carnivore", Genome.read("MMMM body:DF,DF").getDefence() == 0);
    }

    /** Takes all there is to eat from a square. */
    private static void bare(World ground, int from, int side) {
        for (int i = 0; i < side * side; i++) {
            int cell = ground.cell(from + i % side, from + i / side);
            ground.addSoil(cell, ground.graze(cell, World.PLANT_MAX));
            clearSeeds(ground, cell);
        }
    }

    /** The colour tells the diet, and who hunts from who waits. */
    private static void colors() {
        int both = Painter.dietColor(Genome.read("YYBB"));
        int all = Painter.dietColor(Genome.read("YYGGBB"));
        check("two plants make a colour of their own, and only three alike make white", (both >> 8 & 0xFF) < 130
                && (both >> 16) > 190 && (both & 0xFF) > 220 && (all >> 16) > 230 && (all >> 8 & 0xFF) > 230 && (all & 0xFF) > 230);
        int waits = Painter.dietColor(Genome.read("MMMM meat:EA"));
        int hunts = Painter.dietColor(Genome.read("MMMM prey:AT,AT,AT,AT"));
        int[] reds = new int[5];
        for (int i = 0; i < 5; i++) {
            reds[i] = Painter.dietColor(Genome.read("MMMM meat:EA" + (i == 0 ? "" : " prey:AT" + ",AT".repeat(i - 1)))) >> 8 & 0xFF;
        }
        check("each gene of attack makes it redder", reds[0] > reds[1] && reds[1] > reds[2] && reds[2] > reds[3]
                && reds[3] > reds[4] && reds[0] - reds[1] < 12);
        check("a scavenger is brown and a killer red", (waits >> 8 & 0xFF) > 90 && (hunts >> 8 & 0xFF) < 60
                && (hunts >> 16) > 240);
    }

    private static void births() {
        Simulation world = empty(6);
        Organism father = put(world, 1, Genome.read("YYYY mate:SP"), 100, 100, 3500);
        Organism mother = put(world, 2, STONE, 104, 100, 1800);
        long before = world.getMatter();
        for (int i = 0; i < 24 && world.getBirths() == 0; i++) {
            world.tick();
        }
        Organism child = last(world);
        check("with a mate at hand a child has two parents", child.fatherId == father.id
                && child.motherId == mother.id && child.generation == 1 && father.children == 1);
        check("and both pay for it", mother.reserve < 1200 && father.reserve < 2600);
        check("a birth neither makes nor loses matter", world.getMatter() == before);

        world = empty(6);
        put(world, 1, GRAZER, 100, 100, 3500);
        put(world, 2, Genome.read("MMMM"), 104, 100, 1800);
        for (int i = 0; i < 24 && world.getBirths() == 0; i++) {
            world.tick();
        }
        check("with nobody of its kind it has one", world.getBirths() == 1 && last(world).fatherId == 1
                && last(world).motherId == 1);
    }

    /** A living world, looked at in full every so often. */
    private static void matter() {
        Simulation world = new Simulation(8);
        long matter = world.getMatter();
        boolean kept = true;
        boolean sane = true;
        boolean counted = true;
        for (int t = 1; t <= 4000; t++) {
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
                sane &= most(ground, cell) >= 0 && most(ground, cell) <= World.SEEDS_MAX;
                sane &= plant >= 0 && plant <= World.PLANT_MAX && ground.getSoil(cell) >= 0 && ground.getMeat(cell) >= 0
                        && ground.getManure(cell) >= 0;
                food[ground.getSpecies(cell)] += plant;
                food[Food.MEAT.ordinal()] += ground.getMeat(cell);
            }
            for (Food kind : Food.ALL) {
                counted &= food[kind.ordinal()] == ground.getTotal(kind);
            }
            for (Organism o : world.getOrganisms()) {
                sane &= !o.dead && o.reserve > 0 && o.reserve <= Organism.RESERVE_MAX && o.x >= 0 && o.x < Simulation.WIDTH
                        && o.y >= 0 && o.y < Simulation.HEIGHT;
            }
        }
        check("matter is the same to the last unit after 4000 ticks and a meteorite", kept);
        check("nothing is negative, too full or out of the world", sane);
        check("smells match a recount", counted);
        double genes = world.getOrganisms().stream().mapToInt(o -> o.genome.getSize()).average().orElse(0);
        check(String.format("the chains of the ancestor have grown (%.1f genes)", genes), genes > 1.1 * Genome.ancestor(Food.YELLOW).getSize());
    }

    private static void torus() {
        World world = new Simulation(7).world;
        check("the short way round crosses the edge", world.deltaX(Simulation.WIDTH - 2, 3) == 5 && world.deltaY(3, Simulation.HEIGHT - 2) == -5);
        boolean inside = true;
        for (float x : new float[] { -1e-9f, -0.3f, 0, Simulation.WIDTH - 0.01f, Simulation.WIDTH, Simulation.WIDTH + 0.4f }) {
            float wrapped = world.wrapX(x);
            inside &= wrapped >= 0 && wrapped < Simulation.WIDTH;
        }
        check("every place wraps inside the world", inside);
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
}
