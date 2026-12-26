package evolution;

import java.util.ArrayList;
import java.util.List;

import evolution.Genome.Action;
import evolution.Genome.Stimulus;

/**
 * One bacterium: where it is, which way it faces, how much energy it has left, the genome it acts
 * with.
 */
final class Organism {

    /** Attack genes a carnivore needs to come out pure red: each gene of attack makes it redder. */
    static final int ATTACK_GENES_TO_RED = 4;
    /** Advance genes a genome needs to carry a flagellum: fewer than this and it has none. */
    static final int FLAGELLUM_ADVANCES = 15;

    /** The eight ways an organism can face, listed clockwise from north. */
    enum Direction {
        N(0, -1), NE(1, -1), E(1, 0), SE(1, 1), S(0, 1), SW(-1, 1), W(-1, 0), NW(-1, -1);

        /** The eight directions once, so that a turn never copies the array. */
        private static final Direction[] ALL = values();

        /** Cells one step along this direction moves, the horizontal one first. */
        private final int dx;
        private final int dy;

        Direction(int dx, int dy) {
            this.dx = dx;
            this.dy = dy;
        }

        /** The direction that points the other way. */
        Direction opposite() {
            return ALL[(ordinal() + ALL.length / 2) % ALL.length];
        }

        /** The direction one turn clockwise from this one. */
        Direction rotate() {
            return ALL[(ordinal() + 1) % ALL.length];
        }

        /** The direction one turn anticlockwise from this one. */
        Direction antiRotate() {
            return ALL[(ordinal() + ALL.length - 1) % ALL.length];
        }

        /** Cells one step along this direction moves, the horizontal one. */
        int dx() {
            return dx;
        }

        /** Cells one step along this direction moves, the vertical one. */
        int dy() {
            return dy;
        }
    }

    /** One action of the turn and the stimulus of the chromosome that queued it. */
    static final class Step {
        private final Action action;
        private final Stimulus stimulus;
        /** Place of the gene in its chromosome. */
        private final int place;

        Step(Action action, Stimulus stimulus, int place) {
            this.action = action;
            this.stimulus = stimulus;
            this.place = place;
        }

        Action getAction() {
            return action;
        }

        Stimulus getStimulus() {
            return stimulus;
        }
    }

    /** Genes of defence. */
    private final int defence;
    /** Genes of smell it can use: they are for plants, so in a carnivore they are silent. */
    private final int smell;
    /** Genes of attack of the whole genome. */
    private final int attacks;
    /** Genes of advance of the whole genome. */
    private final int advances;
    /** Whether its genome carries a flagellum, decided when it is born from its advance genes. */
    private final boolean flagellated;

    /** Number the world gave it when it was born: every bacterium has its own, from one up. */
    private final long id;

    /**
     * Numbers of the two parents its genome was mixed from: the bacterium that split and the
     * partner it split with. A bacterium born by fission is its own two parents; one the world was
     * seeded with has none and carries zero in both.
     */
    private final long father;
    private final long mother;

    /** What it is born with: the chromosomes it reads and the plants it can use. */
    private final Genome genome;

    /** Colour it paints itself with, mixed from the affinities of its genome, in BGRA. */
    private final byte[] color;

    /** Cell it is anchored to. */
    private int x;
    private int y;

    /** Direction it faces. */
    private Direction direction = Direction.N;
    /** Direction the turns of this turn end up in, known since its start. */
    private Direction aim = Direction.N;

    /** Energy left, from 0 to {@link CellGrid#MAX_INTENSITY}. */
    private float energy = CellGrid.MAX_INTENSITY;

    /** Actions the turn still has to run, in the order their chromosomes were read. */
    private final List<Step> steps = new ArrayList<>();
    /** Attacks run so far in this turn. */
    private int attacksRun;
    /** First action of the last tick: only to show which genes are at work. */
    private int last;
    /** First action of the turn that has not run yet. */
    private int next;
    /**
     * Actions of the queue that run in every tick. A genome that queues more actions than a tick
     * has room for runs several per tick, so the whole queue is run before the turn ends.
     */
    private int actionsPerTick = 1;

    Organism(Genome genome, long id, long father, long mother) {
        this.defence = genes(genome, Action.DEFENCE);
        this.smell = genome.getCarnivore() >= Simulation.CARNIVORE_SHARE ? 0 : genes(genome, Action.SMELL);
        this.attacks = genes(genome, Action.ATTACK);
        this.advances = genes(genome, Action.ADVANCE);
        this.flagellated = advances >= FLAGELLUM_ADVANCES;
        this.genome = genome;
        this.id = id;
        this.father = father;
        this.mother = mother;
        this.color = color(genome);
    }

    /**
     * Colour of the bacterium. A carnivore is painted by what it carries: saddle brown, a reddish
     * brown, with no gene of attack, redder with every gene of attack until four or more make it
     * pure red, and every channel dimmed by its share of carnivore, so one at the threshold is
     * painted dimmer than a full one. A herbivore is painted channel by channel from the plants
     * it can use: the yellow plant paints the red channel and the green one as well, because that
     * is what yellow is made of, the green plant paints green and the blue plant blue, and the
     * share of carnivore it has left paints red.
     */
    private static byte[] color(Genome genome) {
        if (genome.getCarnivore() >= Simulation.CARNIVORE_SHARE) {
            int attacks = genes(genome, Action.ATTACK);
            float redness = Math.min(1f, attacks / (float) ATTACK_GENES_TO_RED);
            float brightness = genome.getCarnivore();
            byte[] brown = Palette.SADDLEBROWN.getBytes();
            byte[] pure = Palette.RED.getBytes();
            byte[] color = new byte[CellGrid.BYTES_PER_PIXEL];
            for (int channel = 0; channel < 3; channel++) {
                float from = brown[channel] & 0xFF;
                float to = pure[channel] & 0xFF;
                color[channel] = (byte) Math.round((from + (to - from) * redness) * brightness);
            }
            color[3] = (byte) 0xFF;
            return color;
        }
        byte[] color = new byte[CellGrid.BYTES_PER_PIXEL];
        float yellow = genome.tint(CellGrid.YELLOW);
        color[0] = (byte) Math.round(CellGrid.MAX_INTENSITY * genome.tint(CellGrid.BLUE));
        color[1] = (byte) Math.round(CellGrid.MAX_INTENSITY
                * (yellow + genome.tint(CellGrid.GREEN)));
        color[2] = (byte) Math.round(CellGrid.MAX_INTENSITY * (yellow + genome.getCarnivore()));
        color[3] = (byte) 0xFF;
        return color;
    }

    /** Answers whether an action belongs to the alphabet of a chromosome of one stimulus. */
    private static boolean allowed(Stimulus stimulus, Action action) {
        for (Action candidate : stimulus.getActions()) {
            if (candidate == action) {
                return true;
            }
        }
        return false;
    }

    /** Number of genes of one action the genome carries, only in the chromosomes that allow it. */
    private static int genes(Genome genome, Action action) {
        int count = 0;
        for (Chromosome chromosome : genome.chromosomes()) {
            if (!allowed(chromosome.getStimulus(), action)) {
                continue;               // that chromosome cannot carry a gene of this action
            }
            for (int gene = 0; gene < chromosome.size(); gene++) {
                if (chromosome.get(gene) == action) {
                    count++;
                }
            }
        }
        return count;
    }

    /** Number of genes of defence. */
    int getDefence() {
        return defence;
    }

    /** Number of genes of smell it can use. */
    int getSmell() {
        return smell;
    }

    /** Counts one more attack of this turn, and says how many there have been. */
    int countAttack() {
        return ++attacksRun;
    }

    /** Number of genes of advance of its genome. */
    int getAdvances() {
        return advances;
    }

    /** Number of genes of attack of its genome. */
    int getAttacks() {
        return attacks;
    }

    /** Whether the bacterium was born with a flagellum. */
    boolean isFlagellated() {
        return flagellated;
    }

    /** Whether it is a carnivore that carries enough genes of attack to come out pure red. */
    boolean isPredator() {
        return genome.getCarnivore() >= Simulation.CARNIVORE_SHARE
                && attacks >= ATTACK_GENES_TO_RED;
    }

    /** Number the world gave it when it was born: the one the inspector shows and follows. */
    long getId() {
        return id;
    }

    /** Number of the bacterium that split to make it, or zero if the world was seeded with it. */
    long getFather() {
        return father;
    }

    /** Number of the partner its other half came from, or zero if it had no parents. */
    long getMother() {
        return mother;
    }

    Genome getGenome() {
        return genome;
    }

    /** Colour of the bacterium in BGRA. */
    byte[] getColor() {
        return color;
    }

    int getX() {
        return x;
    }

    int getY() {
        return y;
    }

    void setX(int x) {
        this.x = x;
    }

    void setY(int y) {
        this.y = y;
    }

    Direction getDirection() {
        return direction;
    }

    void setDirection(Direction direction) {
        this.direction = direction;
    }

    Direction getAim() {
        return aim;
    }

    void setAim(Direction aim) {
        this.aim = aim;
    }

    /** The actions of the turn, in order. */
    List<Step> getSteps() {
        return steps;
    }

    /** Energy left, from 0 to {@link CellGrid#MAX_INTENSITY}. */
    float getEnergy() {
        return energy;
    }

    /** Sets the energy, kept between nothing and {@link CellGrid#MAX_INTENSITY}. */
    void setEnergy(float energy) {
        this.energy = Math.max(0, Math.min(CellGrid.MAX_INTENSITY, energy));
    }

    /** Forgets the actions of the turn: the chromosomes are read again at its start. */
    void startTurn() {
        steps.clear();
        next = 0;
        attacksRun = 0;
        last = 0;
        actionsPerTick = 1;
    }

    /**
     * Shares the queue of the turn among its ticks: as many actions per tick as needed for the
     * whole queue to run before the turn ends.
     *
     * @param ticks ticks one turn has
     */
    void shareTurn(int ticks) {
        actionsPerTick = Math.max(1, (steps.size() + ticks - 1) / ticks);
    }

    /** Actions of the queue that run in every tick of the turn. */
    int getActionsPerTick() {
        return actionsPerTick;
    }

    /** Queues every action of one chromosome whose stimulus holds. */
    void queue(Chromosome chromosome) {
        for (int gene = 0; gene < chromosome.size(); gene++) {
            steps.add(new Step(chromosome.get(gene), chromosome.getStimulus(), gene));
        }
    }

    /** Next action of the turn, or null when the turn has none left. */
    Step nextStep() {
        return next < steps.size() ? steps.get(next++) : null;
    }

    // ---- Only to be shown: nothing below changes what the bacterium does ------------------------

    /** Generations since the seed of the world, along the line of the one that split. */
    int generation;
    int children;
    long born;
    boolean dead;
    /** The way the picture points, in radians clockwise from east; NaN until it is painted. */
    float heading = Float.NaN;
    float cos;
    float sin;

    /** To be called before the actions of a tick. */
    void startTick() {
        last = next;
    }

    /** Whether the chromosome of a stimulus is among those of this turn. */
    boolean feels(Stimulus stimulus) {
        for (Step step : steps) {
            if (step.stimulus == stimulus) {
                return true;
            }
        }
        return false;
    }

    /** Whether a gene is one of those run in the last tick. */
    boolean isObeying(Stimulus stimulus, int place) {
        for (int i = last; i < next; i++) {
            if (steps.get(i).stimulus == stimulus && steps.get(i).place == place) {
                return true;
            }
        }
        return false;
    }

    void setHeading(float angle) {
        heading = angle;
        cos = (float) Math.cos(angle);
        sin = (float) Math.sin(angle);
    }

    /** From 0 to 1. */
    float getFullness() {
        return energy / CellGrid.MAX_INTENSITY;
    }

    /** Cells from end to end of the picture: the well fed are longer. */
    float getLength() {
        return 4.5f + 3.5f * getFullness();
    }
}
