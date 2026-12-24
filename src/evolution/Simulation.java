package evolution;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** The life on the ground. A seed always gives the same story. */
final class Simulation {
    static final int WIDTH = 800;
    static final int HEIGHT = 800;
    /** Every bacterium looks around and reads its genes once in this many ticks. */
    static final int TURN_TICKS = 12;

    private static final int FOUNDERS = 150;
    private static final int FOUNDER_RESERVE = 1500;
    /** Every how many ticks the wind brings a bacterium with its handful of seeds, and the least it can come with. */
    private static final int COLONIST = 700;
    private static final int COLONIST_RESERVE = 1000;

    /** Units per tick of being alive. */
    private static final int BASAL = 10;
    /** The same for a carnivore, which idles between meals: without it hunters starve where prey is scarce. */
    private static final int CARNIVORE_BASAL = 4;
    /** Age in ticks at which being alive costs twice as much; it keeps growing by the square. */
    private static final float OLD_AGE = 1500;

    /** What EAT takes from each of the cells around, for who eats nothing else. */
    private static final int GRAZE_BITE = 400;
    private static final int MEAT_BITE = 500;
    /** Side of the square of cells a mouth covers: one bite clears it, and two or three make a child. */
    private static final int MOUTH = 5;
    /** Seeds in each of those bites. */
    private static final float SEED_BITE = 8;
    /** The part of what is eaten that stays in the body; the rest is manure. */
    private static final float PLANT_KEPT = 0.5f;
    private static final float MEAT_KEPT = 0.75f;

    /** Speed given by one ADVANCE, and the part of it left after a tick. */
    private static final float PUSH = 0.60f;
    private static final float GLIDE = 0.88f;
    private static final float SPEED_MAX = 2.2f;
    /** How much the body can turn in a tick, and how much TURN_LEFT and TURN_RIGHT ask for. */
    private static final float SWING = 0.30f;
    private static final float QUARTER = (float) (Math.PI / 4);
    private static final float TURN_AROUND = (float) (2 * Math.PI);

    /** How far bacteria are seen, and how far food is smelled. */
    static final float SIGHT = 11;
    private static final float NOSE = 7;
    /** Each gene of smell reaches as far again, up to this many. */
    private static final int MAX_RINGS = 3;
    /** How strong a food must smell to be felt. What is not felt is not eaten: grass is grazed down to this. */
    private static final float PLANT_SCENT = 0.08f;
    /** Each gene of smell halves that for plants, and wastes this part of what is eaten of fully grown ones. */
    private static final float FINE_GUT = 0.15f;
    /** Plant from which a stalk starts to be tough, and at which it is fully grown. */
    static final int TENDER = 200;
    static final int TOUGH = 600;
    private static final float MEAT_SCENT = 0.10f;

    /** What a body must digest of a food to count on it: with none of those at hand, there is nothing here. */
    private static final float EDIBLE = 0.25f;

    private static final float REACH = 6;
    private static final int DAMAGE = 2000;

    /** Each gene of defence halves the wounds, hurts who bites, and makes living and moving dearer. */
    private static final int SPIKE_DAMAGE = 40;
    private static final float SPIKE_LIVING = 3;
    private static final int SPIKE_MOVING = 5;

    /** What living and moving cost with a flagellum, and what stays of a meal: it goes far, and eats worse. */
    private static final float FLAGELLUM_COST = 0.8f;
    private static final float FLAGELLUM_KEPT = 0.8f;

    private static final int BUCKET = 8;

    final World world;
    private final Dice dice;
    private final boolean neutral;
    private final List<Organism> organisms = new ArrayList<>();
    private final List<Organism> newborn = new ArrayList<>();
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
    private long impaled;

    Simulation(long seed) {
        this(seed, false);
    }

    /** In a neutral world genes are inherited and mutate but do nothing: the measure of chance. */
    Simulation(long seed, boolean neutral) {
        this(seed, neutral, World.LAND);
    }

    Simulation(long seed, boolean neutral, float land) {
        this.neutral = neutral;
        dice = new Dice(seed);
        world = new World(WIDTH, HEIGHT, land, dice);
        Genome ancestor = Genome.ancestor(world.getWidest());
        for (int i = 0; i < FOUNDERS; i++) {
            Organism founder = new Organism(++lastId, null, null, ancestor, ancestor, 0);
            do {
                founder.x = dice.unit() * WIDTH;
                founder.y = dice.unit() * HEIGHT;
            } while (!isPasture(founder, world.getWidest()));
            founder.goal = dice.unit() * TURN_AROUND;
            founder.setHeading(founder.goal);
            founder.reserve = FOUNDER_RESERVE;
            organisms.add(founder);
        }
        arrange();
    }

    private boolean isPasture(Organism o, Food food) {
        int cell = world.cell((int) o.x, (int) o.y);
        return world.getPlant(cell) > 0 && world.getSpecies(cell) == food.ordinal();
    }

    // ---- The clock --------------------------------------------------------------------------

    void tick() {
        world.grow(tick, dice);
        if (world.windy && tick % COLONIST == COLONIST - 1) {
            land();
        }
        // Looking only reads the world and only writes in who looks: the order does not matter.
        IntStream.range(0, organisms.size()).parallel().mapToObj(organisms::get)
                .filter(o -> (tick + o.id) % TURN_TICKS == 0).forEach(this::startTurn);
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

    /** So that no world is dead for good, now and then one like the founders comes with the wind, on what it eats. */
    private void land() {
        int cell = world.blow(dice);
        int matter = world.dig(cell, Organism.BODY + COLONIST_RESERVE);
        if (matter < Organism.BODY + COLONIST_RESERVE) {
            world.addSoil(cell, matter);
            return;
        }
        Genome genome = Genome.ancestor(Food.ALL[world.getSpecies(cell)]);
        Organism colonist = new Organism(++lastId, null, null, genome, genome, tick);
        colonist.x = cell % WIDTH;
        colonist.y = cell / WIDTH;
        colonist.goal = dice.unit() * TURN_AROUND;
        colonist.setHeading(colonist.goal);
        colonist.reserve = COLONIST_RESERVE;
        organisms.add(colonist);
    }

    /** Sorts everybody by bucket into plain arrays: neighbours are read all the time. */
    private void arrange() {
        int size = organisms.size();
        if (near.length < size) {
            near = new Organism[2 * size];
            nearX = new float[2 * size];
            nearY = new float[2 * size];
        }
        Arrays.fill(first, 0);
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
        Arrays.fill(filled, 0);
        Arrays.fill(near, size, near.length, null);
    }

    private static int bucket(int x, int y) {
        return Math.floorMod(y, HEIGHT / BUCKET) * (WIDTH / BUCKET) + Math.floorMod(x, WIDTH / BUCKET);
    }

    private void live(Organism o) {
        // The genes of a turn are spread over its ticks: the longer the chains, the busier the life.
        o.startTick();
        for (int i = (o.getOrders() + TURN_TICKS - 1) / TURN_TICKS; i > 0 && o.reserve > 0; i--) {
            int order = o.takeOrder();
            if (order >= 0) {
                obey(o, Organism.getStimulus(order), o.body.get(Organism.getStimulus(order), Organism.getPlace(order)));
            }
        }
        if (o.dead) {
            // On the spikes of its prey.
            return;
        }
        float off = o.goal - o.heading;
        if (off != 0) {
            o.setHeading(Math.abs(off) <= SWING ? o.goal : o.heading + Math.copySign(SWING, off));
        }
        o.x = world.wrapX(o.x + o.cos * o.speed);
        o.y = world.wrapY(o.y + o.sin * o.speed);
        o.speed *= GLIDE;
        float age = (tick - o.born) / OLD_AGE;
        int basal = o.body.isCarnivore() ? CARNIVORE_BASAL : BASAL;
        burn(o, dice.round((basal + SPIKE_LIVING * o.body.getDefence()) * (1 + age * age) * getThrift(o)));
        if (o.reserve <= 0) {
            starved++;
            die(o);
        }
    }

    private static float getThrift(Organism o) {
        return o.body.hasFlagellum() ? FLAGELLUM_COST : 1;
    }

    /** Spends reserve, which goes back to the ground. */
    private void burn(Organism o, int amount) {
        int spent = Math.min(o.reserve, amount);
        o.reserve -= spent;
        world.addSoil(world.cell((int) o.x, (int) o.y), spent);
    }

    /** The flesh of a carnivore is no good but for the grass: they cannot live on their own dead. */
    private void die(Organism o) {
        o.dead = true;
        if (o.body.isCarnivore()) {
            world.dropManure(o.x, o.y, Organism.BODY + o.reserve);
        } else {
            world.dropMeat(o.x, o.y, Organism.BODY + o.reserve);
        }
        o.reserve = 0;
    }

    // ---- Senses -----------------------------------------------------------------------------

    /** Finds out what there is around, and lines up the chains that answer to it. */
    private void startTurn(Organism o) {
        o.forget();
        boolean fed = false;
        for (Food food : Food.ALL) {
            Stimulus stimulus = Stimulus.ALL[food.ordinal()];
            if (stimulus.isFeltBy(o.body.isCarnivore()) && smell(o, food.ordinal())) {
                o.obey(stimulus);
                fed |= o.body.getDigestion(food.ordinal()) >= EDIBLE;
            }
        }
        seeOthers(o);
        if (o.mate != null) {
            o.obey(Stimulus.MATE);
        } else {
            o.obey(Stimulus.ALONE);
        }
        if (o.stranger != null) {
            o.obey(o.body.isCarnivore() ? Stimulus.PREY : Stimulus.HUNTER);
        }
        if (!fed && !(o.body.isCarnivore() && o.stranger != null)) {
            o.obey(Stimulus.NOTHING);
        }
    }

    /** Smells a food here and at eight places around, or more and farther with antennae; it keeps the strongest. */
    private boolean smell(Organism o, int food) {
        boolean seeds = food < Food.PLANTS && o.body.eatsSeeds();
        float best = world.getSmell(food, o.x, o.y, seeds);
        o.foodX[food] = o.x;
        o.foodY[food] = o.y;
        int rings = food < Food.PLANTS ? 1 + Math.min(MAX_RINGS, o.body.getSmell()) : 1;
        for (int i = 0; i < 8 * rings; i++) {
            // Straight ahead first, and then to both sides: on a tie, the least turn. The nearest places come first.
            float angle = o.heading + (i % 8 + 1) / 2 * QUARTER * (i % 2 == 0 ? 1 : -1);
            float away = NOSE * (1 + i / 8);
            float x = o.x + away * (float) Math.cos(angle);
            float y = o.y + away * (float) Math.sin(angle);
            float scent = world.getSmell(food, x, y, seeds);
            if (scent > best) {
                best = scent;
                o.foodX[food] = x;
                o.foodY[food] = y;
            }
        }
        return best > (food == Food.MEAT.ordinal() ? MEAT_SCENT : PLANT_SCENT / (1 << o.body.getSmell()));
    }

    private void seeOthers(Organism o) {
        o.mate = null;
        o.stranger = null;
        float nearestMate = SIGHT * SIGHT;
        float nearestStranger = SIGHT * SIGHT;
        boolean carnivore = o.body.isCarnivore();
        int bucketX = (int) o.x / BUCKET;
        int bucketY = (int) o.y / BUCKET;
        for (int i = 0; i < 25; i++) {
            int bucket = bucket(bucketX + i % 5 - 2, bucketY + i / 5 - 2);
            for (int place = first[bucket]; place < first[bucket + 1]; place++) {
                // Places are those of the start of the tick, which is near enough.
                float dx = world.deltaX(o.x, nearX[place]);
                float dy = world.deltaY(o.y, nearY[place]);
                float square = dx * dx + dy * dy;
                if (square >= nearestMate && square >= nearestStranger) {
                    continue;
                }
                Organism other = near[place];
                if (other == o) {
                    continue;
                }
                if (other.body.isCarnivore() == carnivore) {
                    if (square < nearestMate) {
                        nearestMate = square;
                        o.mate = other;
                    }
                } else if (square < nearestStranger) {
                    nearestStranger = square;
                    o.stranger = other;
                }
            }
        }
    }

    // ---- Actions ----------------------------------------------------------------------------

    private void obey(Organism o, Stimulus cause, Action action) {
        if (action == Action.ATTACK && !isInReach(o, o.stranger)) {
            return;
        }
        if (action == Action.EAT && !hasBite(o)) {
            return;
        }
        burn(o, action != Action.ADVANCE ? action.cost
                : dice.round((action.cost + SPIKE_MOVING * o.body.getDefence()) * getThrift(o)));
        if (o.reserve <= 0) {
            return;
        }
        switch (action) {
            case EAT -> eat(o);
            case ATTACK -> attack(o, o.stranger);
            case SPLIT -> {
                if (o.reserve >= Organism.SPLIT_RESERVE) {
                    split(o);
                }
            }
            case TURN_TO -> face(o, cause, 0);
            case TURN_AWAY -> face(o, cause, TURN_AROUND / 2);
            case TURN_LEFT -> o.goal -= QUARTER;
            case TURN_RIGHT -> o.goal += QUARTER;
            case ADVANCE -> o.speed = Math.min(SPEED_MAX, o.speed + PUSH);
            case DEFENCE, SMELL -> throw new IllegalStateException(action.label + " is not an order");
        }
    }

    /** Heads for what woke the chain up, where it is now, or for the opposite side. */
    private void face(Organism o, Stimulus cause, float turn) {
        float x;
        float y;
        if (cause.ordinal() < Food.COUNT) {
            x = o.foodX[cause.ordinal()];
            y = o.foodY[cause.ordinal()];
        } else {
            Organism other = cause == Stimulus.MATE ? o.mate : o.stranger;
            x = other.x;
            y = other.y;
        }
        float dx = world.deltaX(o.x, x);
        float dy = world.deltaY(o.y, y);
        // Already there: any way is as good as the one it goes.
        if (dx * dx + dy * dy > 1) {
            float angle = (float) Math.atan2(dy, dx) + turn;
            o.goal = o.heading + (float) Math.IEEEremainder(angle - o.heading, TURN_AROUND);
        }
    }

    /** Whether there is anything at all for it in reach of its mouth: nobody chews on air. */
    private boolean hasBite(Organism o) {
        for (int i = 0; i < MOUTH * MOUTH; i++) {
            int cell = world.cell((int) o.x + i % MOUTH - MOUTH / 2, (int) o.y + i / MOUTH - MOUTH / 2);
            if (world.getPlant(cell) > 0 && o.body.getDigestion(world.getSpecies(cell)) > 0
                    || world.getMeat(cell) > 0 && o.body.getDigestion(Food.MEAT.ordinal()) >= EDIBLE) {
                return true;
            }
            for (int kind = 0; o.body.eatsSeeds() && kind < Food.PLANTS; kind++) {
                if (world.getSeeds(cell, kind) > 0 && o.body.getDigestion(kind) >= EDIBLE) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Takes from each of the cells in reach as much of each food as its diet is made for. That is also the chance of
     * biting each plant, so those it is hardly made for are left almost alone, and grow.
     */
    private void eat(Organism o) {
        float share = o.body.hasFlagellum() ? FLAGELLUM_KEPT : 1;
        for (int i = 0; i < MOUTH * MOUTH; i++) {
            int cell = world.cell((int) o.x + i % MOUTH - MOUTH / 2, (int) o.y + i / MOUTH - MOUTH / 2);
            int room = Organism.RESERVE_MAX - o.reserve;
            float tough = Math.max(0, Math.min(1, (world.getPlant(cell) - TENDER) / (float) (TOUGH - TENDER)));
            float gut = Math.max(0, 1 - FINE_GUT * o.body.getSmell() * tough);
            float fit = o.body.getDigestion(world.getSpecies(cell));
            int bite = dice.unit() >= fit ? 0 : Math.round(GRAZE_BITE * fit);
            int grass = world.graze(cell, Math.min(room, bite));
            bite = Math.round(MEAT_BITE * o.body.getDigestion(Food.MEAT.ordinal()));
            int flesh = world.takeMeat(cell, Math.min(room - grass, bite));
            int kept = dice.round(share * (PLANT_KEPT * gut * grass + MEAT_KEPT * flesh));
            o.reserve += kept;
            world.addSoil(cell, grass + flesh - kept);
            for (int kind = 0; o.body.eatsSeeds() && kind < Food.PLANTS; kind++) {
                bite = Math.min((Organism.RESERVE_MAX - o.reserve) / World.SEED,
                        dice.round(SEED_BITE * o.body.getDigestion(kind)));
                int seeds = World.SEED * world.takeSeeds(cell, kind, bite);
                kept = dice.round(share * PLANT_KEPT * seeds);
                o.reserve += kept;
                world.addSoil(cell, seeds - kept);
            }
        }
    }

    private boolean isInReach(Organism o, Organism victim) {
        if (victim == null || victim.dead || !o.body.isCarnivore()) {
            return false;
        }
        float dx = world.deltaX(o.x, victim.x);
        float dy = world.deltaY(o.y, victim.y);
        return dx * dx + dy * dy <= REACH * REACH;
    }

    /**
     * A wound tears off reserve: two thirds feed the attacker and the rest falls as meat, for anybody.
     * The spikes of the victim make it smaller, and tear reserve off the attacker too.
     */
    private void attack(Organism o, Organism victim) {
        int defence = victim.body.getDefence();
        float damage = DAMAGE * o.body.getMeat() * (0.5f + dice.unit()) / (1 << defence);
        int wound = Math.min(victim.reserve, Math.round(damage));
        float share = o.body.hasFlagellum() ? FLAGELLUM_KEPT : 1;
        int swallowed = Math.min(Math.round(share * 2 * wound / 3), Organism.RESERVE_MAX - o.reserve);
        victim.reserve -= wound;
        o.reserve += swallowed;
        world.dropMeat(victim.x, victim.y, wound - swallowed);
        if (victim.reserve == 0) {
            killed++;
            die(victim);
        }
        int sting = Math.min(o.reserve, SPIKE_DAMAGE * defence);
        o.reserve -= sting;
        world.dropMeat(o.x, o.y, sting);
        if (o.reserve == 0) {
            impaled++;
            die(o);
        }
    }

    /** With a mate that can afford it the child is of both, who pay half each; alone, it is a copy, mutations aside. */
    private void split(Organism father) {
        int gift = (father.reserve - Organism.BODY) / 2;
        int share = (Organism.BODY + gift) / 2;
        Organism mate = father.mate;
        Organism mother = mate == null || mate.dead || mate.reserve <= share ? father : mate;
        Genome genome = Genome.child(father.genome, mother.genome, dice);
        Organism child = new Organism(++lastId, father, mother, genome, neutral ? father.body : genome, tick);
        mother.reserve -= share;
        father.reserve -= Organism.BODY + gift - share;
        child.reserve = gift;
        child.x = world.wrapX(father.x - 2 * father.cos);
        child.y = world.wrapY(father.y - 2 * father.sin);
        // Any way: a colony that eats well bursts in all directions.
        child.goal = dice.unit() * TURN_AROUND;
        child.setHeading(child.goal);
        father.children++;
        births++;
        newborn.add(child);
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

    /** Carnivores that died on the spikes of their prey. */
    long getImpaled() {
        return impaled;
    }

    List<Organism> getOrganisms() {
        return organisms;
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
        long total = world.getTotalSoil() + world.getTotalSeeds() + getLivingMatter();
        for (Food food : Food.ALL) {
            total += world.getTotal(food);
        }
        return total;
    }
}
