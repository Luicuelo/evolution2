package evolution;

import java.util.ArrayList;
import java.util.List;

/** The life on the ground. A seed always gives the same story. */
final class Simulation {
    static final int WIDTH = 400;
    static final int HEIGHT = 400;

    private static final int FOUNDERS = 150;
    private static final int FOUNDER_RESERVE = 1500;

    /** Units per tick of being alive, and of moving, by the square of the speed. */
    private static final int BASAL = 6;
    private static final float MOVING = 45;
    /** Age in ticks at which being alive costs twice as much; it keeps growing by the square. */
    private static final float OLD_AGE = 1500;
    private static final int GRAZE_BITE = 90;
    /** A mouthful of meat for a full carnivore; the rest tear off what they are fit to digest. */
    private static final int MEAT_BITE = 200;
    private static final float MEAT_KEPT = 0.85f;
    /** A bite giving less than this is not worth stopping for. */
    private static final float MIN_GAIN = 4;

    private static final int LOOK_TICKS = 6;
    private static final float SIGHT = 13;
    private static final int WAYS = 5;
    private static final float WAY_ANGLE = 0.7f;
    private static final float TURN = 0.16f;
    private static final float TURN_AROUND = (float) (2 * Math.PI);
    /** Relatedness: up to here two bacteria are kin, they may mate and never attack each other. */
    static final float KIN_DISTANCE = 0.22f;
    /** Distance to its founder from which a newborn is another species. */
    static final float SPECIES_DISTANCE = 0.30f;

    private static final float REACH = 3.5f;
    private static final int ATTACK_COST = 20;
    private static final int ATTACK_REST = 12;
    private static final int DAMAGE = 2200;
    private static final int SPLIT_REST = 60;

    private static final int BUCKET = 8;

    private static final float[] WAY_COS = new float[WAYS];
    private static final float[] WAY_SIN = new float[WAYS];

    static {
        for (int way = 0; way < WAYS; way++) {
            WAY_COS[way] = (float) Math.cos((way - WAYS / 2) * WAY_ANGLE);
            WAY_SIN[way] = (float) Math.sin((way - WAYS / 2) * WAY_ANGLE);
        }
    }

    final World world;
    private final Dice dice;
    private final boolean neutral;
    private final List<Organism> organisms = new ArrayList<>();
    private final List<Organism> newborn = new ArrayList<>();
    private final List<Species> species = new ArrayList<>();
    private final List<Species> livingSpecies = new ArrayList<>();
    /** The bacteria sorted by bucket: those of bucket b are from first[b] to first[b + 1]. */
    private Organism[] near = {};
    private float[] nearX = {};
    private float[] nearY = {};
    private final int[] first = new int[(WIDTH / BUCKET) * (HEIGHT / BUCKET) + 1];
    private final int[] filled = new int[first.length];

    private long tick;
    private long lastId;
    private long births;
    private long starved;
    private long killed;

    Simulation(long seed) {
        this(seed, false);
    }

    /** In a neutral world genes are inherited and mutate but do nothing: the measure of chance. */
    Simulation(long seed, boolean neutral) {
        this.neutral = neutral;
        dice = new Dice(seed);
        world = new World(WIDTH, HEIGHT, dice);
        Genome ancestor = Genome.ancestor();
        Species first = found(null, ancestor);
        for (int i = 0; i < FOUNDERS; i++) {
            Organism founder = new Organism(++lastId, null, null, ancestor, ancestor, first, 0);
            founder.x = dice.unit() * WIDTH;
            founder.y = dice.unit() * HEIGHT;
            founder.goal = dice.unit() * TURN_AROUND;
            founder.setHeading(founder.goal);
            founder.reserve = FOUNDER_RESERVE;
            organisms.add(founder);
            enter(first);
        }
        arrange();
    }

    // ---- The clock --------------------------------------------------------------------------

    void tick() {
        world.grow(tick, dice);
        // Looking only reads the world and only writes in who looks: the order does not matter.
        java.util.stream.IntStream.range(0, organisms.size()).parallel().mapToObj(organisms::get)
                .filter(o -> (tick + o.id) % LOOK_TICKS == 0).forEach(this::look);
        for (Organism organism : organisms) {
            if (!organism.dead) {
                live(organism);
            }
        }
        organisms.addAll(newborn);
        newborn.clear();
        organisms.removeIf(organism -> organism.dead);
        arrange();
        tick++;
    }

    /** Sorts everybody by bucket into plain arrays: neighbours are read all the time. */
    private void arrange() {
        int size = organisms.size();
        if (near.length < size) {
            near = new Organism[2 * size];
            nearX = new float[2 * size];
            nearY = new float[2 * size];
        }
        java.util.Arrays.fill(first, 0);
        for (Organism o : organisms) {
            first[bucket((int) o.x / BUCKET, (int) o.y / BUCKET) + 1]++;
        }
        for (int i = 1; i < first.length; i++) {
            first[i] += first[i - 1];
        }
        // Filled from the end of each bucket, which leaves first[] at the start of every one.
        for (int i = 0; i < size; i++) {
            Organism o = organisms.get(i);
            int bucket = bucket((int) o.x / BUCKET, (int) o.y / BUCKET);
            int place = first[bucket + 1] - 1 - filled[bucket]++;
            near[place] = o;
            nearX[place] = o.x;
            nearY[place] = o.y;
        }
        java.util.Arrays.fill(filled, 0);
        java.util.Arrays.fill(near, size, near.length, null);
    }

    private static int bucket(int x, int y) {
        return Math.floorMod(y, HEIGHT / BUCKET) * (WIDTH / BUCKET) + Math.floorMod(x, WIDTH / BUCKET);
    }

    private void live(Organism o) {
        float pace = o.body.get(o.alarmed ? Genome.RUSH : o.eating ? Genome.GRAZE : Genome.ROAM);
        o.speed += (pace * Organism.SPEED - o.speed) * 0.2f;
        // The goal is never more than half a turn away from the heading.
        float off = o.goal - o.heading;
        if (off != 0) {
            o.setHeading(Math.abs(off) <= TURN ? o.goal : o.heading + Math.copySign(TURN, off));
        }
        o.x = world.wrapX(o.x + o.cos * o.speed);
        o.y = world.wrapY(o.y + o.sin * o.speed);
        float age = (tick - o.born) / OLD_AGE;
        burn(o, dice.round(BASAL * (1 + age * age) + MOVING * o.speed * o.speed));
        if (o.reserve <= 0) {
            starved++;
            die(o);
            return;
        }
        if (o.rest > 0) {
            o.rest--;
        }
        eat(o);
        if (o.stranger != null && o.rest == 0) {
            attack(o);
        }
        if (o.reserve >= o.getSplitReserve() && o.rest == 0) {
            split(o);
        }
    }

    /** Spends reserve, which goes back to the ground. */
    private void burn(Organism o, int amount) {
        int spent = Math.min(o.reserve, amount);
        o.reserve -= spent;
        world.addSoil(world.cell((int) o.x, (int) o.y), spent);
    }

    private void die(Organism o) {
        o.dead = true;
        world.dropMeat(o.x, o.y, Organism.BODY + o.reserve);
        o.reserve = 0;
        if (--o.species.living == 0) {
            o.species.extinct = tick;
            livingSpecies.remove(o.species);
        }
    }

    // ---- Instinct ---------------------------------------------------------------------------

    /** Adds up, for five ways ahead, how much all there is that way is wanted; and picks one. */
    private void look(Organism o) {
        Genome body = o.body;
        float[] ways = new float[WAYS];
        float[] wayX = new float[WAYS];
        float[] wayY = new float[WAYS];
        // Its own dice, not those of the world, so that nobody waits for a turn.
        Dice whim = new Dice(o.id * 1_000_003 + tick);
        float hunger = o.getHunger();
        for (int way = 0; way < WAYS; way++) {
            // The heading, turned by the angle of this way.
            float cos = o.cos * WAY_COS[way] - o.sin * WAY_SIN[way];
            float sin = o.sin * WAY_COS[way] + o.cos * WAY_SIN[way];
            wayX[way] = cos;
            wayY[way] = sin;
            // A little restlessness, and a liking for going straight on.
            float want = 0.03f * whim.unit() + (way == WAYS / 2 ? 0.02f : 0);
            for (int food = 0; food < Food.COUNT; food++) {
                want += body.getInstinct(food, hunger) * (world.getSmell(food, o.x + 5 * cos, o.y + 5 * sin)
                        + world.getSmell(food, o.x + 11 * cos, o.y + 11 * sin)) / 2;
            }
            ways[way] = want;
        }
        lookAtOthers(o, hunger, ways, wayX, wayY);
        int best = WAYS / 2;
        for (int way = 0; way < WAYS; way++) {
            if (ways[way] > ways[best]) {
                best = way;
            }
        }
        o.goal = o.heading + (best - WAYS / 2) * WAY_ANGLE;
    }

    private void lookAtOthers(Organism o, float hunger, float[] ways, float[] wayX, float[] wayY) {
        float toKin = o.body.getInstinct(Genome.Sense.KIN.ordinal(), hunger);
        float toPrey = o.body.getInstinct(Genome.Sense.PREY.ordinal(), hunger);
        float toThreat = o.body.getInstinct(Genome.Sense.THREAT.ordinal(), hunger);
        o.mate = null;
        o.stranger = null;
        float nearestMate = SIGHT;
        float nearestStranger = SIGHT;
        float alarm = 0;
        int bucketX = (int) o.x / BUCKET;
        int bucketY = (int) o.y / BUCKET;
        for (int i = 0; i < 25; i++) {
            int bucket = bucket(bucketX + i % 5 - 2, bucketY + i / 5 - 2);
            for (int place = first[bucket]; place < first[bucket + 1]; place++) {
                // Places are those of the start of the tick, which is near enough.
                float dx = world.deltaX(o.x, nearX[place]);
                float dy = world.deltaY(o.y, nearY[place]);
                float square = dx * dx + dy * dy;
                if (square >= SIGHT * SIGHT) {
                    continue;
                }
                Organism other = near[place];
                if (other == o || other.dead) {
                    continue;
                }
                float distance = (float) Math.sqrt(square);
                float want;
                if (o.genome.isWithin(other.genome, KIN_DISTANCE)) {
                    want = toKin;
                    if (distance < nearestMate) {
                        nearestMate = distance;
                        o.mate = other;
                    }
                } else {
                    float meat = other.body.getDiet(Food.MEAT.ordinal());
                    want = toPrey * (1 - meat) + toThreat * meat;
                    alarm = Math.max(alarm, Math.abs(want) * (1 - distance / SIGHT));
                    if (distance < nearestStranger) {
                        nearestStranger = distance;
                        o.stranger = other;
                    }
                }
                want *= (1 - distance / SIGHT) / Math.max(distance, 0.5f);
                for (int way = 0; way < WAYS; way++) {
                    float ahead = dx * wayX[way] + dy * wayY[way];
                    if (ahead > 0) {
                        ways[way] += want * ahead;
                    }
                }
            }
        }
        o.alarmed = alarm > 0.12f;
    }

    // ---- Deeds ------------------------------------------------------------------------------

    /** Takes one bite of the best there is within a cell; what it cannot digest is manure. */
    private void eat(Organism o) {
        o.eating = false;
        if (o.reserve > Organism.RESERVE_MAX - MEAT_BITE) {
            return;
        }
        int tear = Math.round(MEAT_BITE * o.body.getDigestion(Food.MEAT.ordinal()));
        float best = MIN_GAIN;
        int bestCell = -1;
        int bestFood = 0;
        for (int i = 0; i < 9; i++) {
            int cell = world.cell((int) o.x + i % 3 - 1, (int) o.y + i / 3 - 1);
            int plant = world.getSpecies(cell);
            float gain = Math.min(GRAZE_BITE, world.getPlant(cell) - World.ROOTS) * o.body.getDigestion(plant);
            if (gain > best) {
                best = gain;
                bestCell = cell;
                bestFood = plant;
            }
            gain = Math.min(tear, world.getMeat(cell)) * MEAT_KEPT;
            if (gain > best) {
                best = gain;
                bestCell = cell;
                bestFood = Food.MEAT.ordinal();
            }
        }
        if (bestCell < 0) {
            return;
        }
        boolean meat = bestFood == Food.MEAT.ordinal();
        int bite = meat ? world.takeMeat(bestCell, tear)
                : world.graze(bestCell, GRAZE_BITE);
        int kept = dice.round(bite * (meat ? MEAT_KEPT : o.body.getDigestion(bestFood)));
        o.reserve += kept;
        world.addSoil(bestCell, bite - kept);
        o.eating = true;
    }

    /** A wound turns reserve into meat on the ground, for whoever gets there first. */
    private void attack(Organism o) {
        Organism victim = o.stranger;
        if (victim.dead || dice.unit() > o.body.get(Genome.AGGRESSION) * o.body.getDiet(Food.MEAT.ordinal())
                * (0.1f + 0.9f * o.getHunger())) {
            return;
        }
        float dx = world.deltaX(o.x, victim.x);
        float dy = world.deltaY(o.y, victim.y);
        if (dx * dx + dy * dy > REACH * REACH) {
            return;
        }
        o.rest = ATTACK_REST;
        burn(o, ATTACK_COST);
        int wound = Math.min(victim.reserve,
                Math.round(DAMAGE * o.body.getDiet(Food.MEAT.ordinal()) * (0.5f + dice.unit())));
        victim.reserve -= wound;
        world.dropMeat(victim.x, victim.y, wound);
        if (victim.reserve == 0) {
            killed++;
            die(victim);
        }
    }

    /** With kin at hand the child is of both; alone, it is a copy, mutations aside. */
    private void split(Organism father) {
        Organism mother = father.mate == null || father.mate.dead ? father : father.mate;
        Genome genome = Genome.child(father.genome, mother.genome, dice);
        Organism child = new Organism(++lastId, father, mother, genome, neutral ? father.body : genome,
                classify(genome, father.species), tick);
        int gift = Math.round((father.reserve - Organism.BODY) * (0.2f + 0.4f * father.body.get(Genome.GIFT)));
        father.reserve -= Organism.BODY + gift;
        child.reserve = gift;
        child.x = world.wrapX(father.x - 2 * father.cos);
        child.y = world.wrapY(father.y - 2 * father.sin);
        child.goal = father.heading + TURN_AROUND / 2 + 0.5f * dice.signed();
        child.setHeading(child.goal);
        father.rest = SPLIT_REST;
        child.rest = SPLIT_REST;
        father.children++;
        births++;
        newborn.add(child);
        enter(child.species);
    }

    // ---- The tree of life -------------------------------------------------------------------

    /** Its father's species, or the closest living one, or a new one that starts with it. */
    private Species classify(Genome genome, Species home) {
        if (genome.isWithin(home.founder, SPECIES_DISTANCE)) {
            return home;
        }
        Species closest = null;
        float distance = SPECIES_DISTANCE;
        for (Species candidate : livingSpecies) {
            float d = genome.distance(candidate.founder);
            if (d < distance) {
                distance = d;
                closest = candidate;
            }
        }
        return closest != null ? closest : found(home, genome);
    }

    private Species found(Species parent, Genome founder) {
        Species born = new Species(species.size(), parent, founder, tick, species);
        species.add(born);
        return born;
    }

    private void enter(Species kind) {
        if (kind.living++ == 0) {
            kind.extinct = -1;
            livingSpecies.add(kind);
        }
        kind.peak = Math.max(kind.peak, kind.living);
    }

    // ---- Interference -----------------------------------------------------------------------

    /** Kills everything within a radius. Not part of the story a seed tells. */
    void meteorite(float x, float y, float radius) {
        for (Organism o : organisms) {
            float dx = world.deltaX(x, o.x);
            float dy = world.deltaY(y, o.y);
            if (!o.dead && dx * dx + dy * dy < radius * radius) {
                die(o);
            }
        }
        organisms.removeIf(o -> o.dead);
        arrange();
    }

    // ---- Reading ----------------------------------------------------------------------------

    long getTick() {
        return tick;
    }

    long getBirths() {
        return births;
    }

    long getStarved() {
        return starved;
    }

    long getKilled() {
        return killed;
    }

    List<Organism> getOrganisms() {
        return organisms;
    }

    /** Every species there has ever been, by number. */
    List<Species> getSpecies() {
        return species;
    }

    List<Species> getLivingSpecies() {
        return livingSpecies;
    }

    /** The bacterium nearest to a place, or null if none is within the radius. */
    Organism findNear(float x, float y, float radius) {
        Organism nearest = null;
        float best = radius * radius;
        for (Organism o : organisms) {
            float dx = world.deltaX(x, o.x);
            float dy = world.deltaY(y, o.y);
            if (dx * dx + dy * dy < best) {
                best = dx * dx + dy * dy;
                nearest = o;
            }
        }
        return nearest;
    }

    /** Matter held by the living. */
    long getLivingMatter() {
        long total = 0;
        for (Organism o : organisms) {
            total += Organism.BODY + o.reserve;
        }
        return total;
    }

    /** Everything there is. It never changes. */
    long getMatter() {
        long total = world.getTotalSoil() + getLivingMatter();
        for (Food food : Food.ALL) {
            total += world.getTotal(food);
        }
        return total;
    }
}
