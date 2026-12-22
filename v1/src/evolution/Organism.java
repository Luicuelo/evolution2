package evolution;

import evolution.Genome.Stimulus;

/** One bacterium: its genome, the traits read from it at birth and its state in the world. */
final class Organism {
    static final float MAX_ENERGY = 255;
    static final float CARNIVORE_SHARE = 0.45f;
    static final int PREDATOR_ATTACKS = 4;
    static final int FLAGELLUM_ADVANCES = 15;

    final long id;
    /** Zero for the bacteria seeded at the start. */
    final long fatherId;
    final long motherId;
    final Genome genome;
    /** Chance of eating each plant and factor of what it gives: share x (1 - carnivore). */
    final float[] affinity = new float[3];
    final float carnivore;
    final boolean flagellated;
    final Kind kind;
    /** Opaque ARGB at full energy. */
    final int color;

    int x;
    int y;
    int direction;
    float energy;

    /** The other bacteria anchored in the same cell; CellGrid keeps these links. */
    Organism next;
    Organism previous;

    /** The steps of the turn: each action with the stimulus that asked for it. */
    private Action[] actions = new Action[32];
    private Stimulus[] causes = new Stimulus[32];
    private int queued;
    private int done;

    Organism(long id, long fatherId, long motherId, Genome genome, int x, int y, int direction, float energy) {
        this.id = id;
        this.fatherId = fatherId;
        this.motherId = motherId;
        this.genome = genome;
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.energy = energy;
        carnivore = genome.getCarnivore();
        for (int plant = 0; plant < affinity.length; plant++) {
            affinity[plant] = genome.getPlantShare(plant) * (1 - carnivore);
        }
        flagellated = genome.count(Action.ADVANCE) >= FLAGELLUM_ADVANCES;
        int attacks = genome.count(Action.ATTACK);
        kind = carnivore < CARNIVORE_SHARE ? Kind.HERBIVORE
                : attacks < PREDATOR_ATTACKS ? Kind.SCAVENGER : Kind.PREDATOR;
        color = isCarnivore() ? carnivoreColor(attacks) : herbivoreColor();
    }

    private int herbivoreColor() {
        return Palette.pack(255 * (affinity[Genome.YELLOW_GENE] + carnivore),
                255 * (affinity[Genome.YELLOW_GENE] + affinity[Genome.GREEN_GENE]),
                255 * affinity[Genome.BLUE_GENE]);
    }

    private int carnivoreColor(int attacks) {
        float t = Math.min(1f, attacks / (float) PREDATOR_ATTACKS);
        return Palette.scale(Palette.mix(Palette.SADDLEBROWN.getRgb(), Palette.RED.getRgb(), t), carnivore);
    }

    boolean isCarnivore() {
        return kind != Kind.HERBIVORE;
    }

    boolean isPredator() {
        return kind == Kind.PREDATOR;
    }

    boolean isAlive() {
        return energy > 0;
    }

    /** The plant with the largest share; on a tie, the first of yellow, green and blue. */
    int getFavouritePlant() {
        int best = 0;
        for (int plant = 1; plant < affinity.length; plant++) {
            if (genome.getPlantShare(plant) > genome.getPlantShare(best)) {
                best = plant;
            }
        }
        return best;
    }

    void clearQueue() {
        queued = 0;
        done = 0;
    }

    void enqueue(Stimulus stimulus) {
        Chromosome chromosome = genome.get(stimulus);
        int size = queued + chromosome.size();
        if (size > actions.length) {
            actions = java.util.Arrays.copyOf(actions, 2 * size);
            causes = java.util.Arrays.copyOf(causes, 2 * size);
        }
        for (int i = 0; i < chromosome.size(); i++) {
            actions[queued] = chromosome.get(i);
            causes[queued++] = stimulus;
        }
    }

    int getQueued() {
        return queued;
    }

    boolean hasStep() {
        return done < queued;
    }

    Action nextAction() {
        return actions[done];
    }

    /** The stimulus behind the next action; consumes the step. */
    Stimulus takeCause() {
        return causes[done++];
    }
}
