package evolution;

/**
 * Twenty-four genes from 0 to 1. Four say what the body digests, fourteen are instincts - how much
 * each thing around attracts or repels, hungry and sated - and the rest are the pace of its life.
 */
final class Genome {
    /** What an instinct is about: the four foods and the three ways to see another bacterium. */
    enum Sense {
        YELLOW, GREEN, BLUE, MEAT,
        /** One it could mate with. */
        KIN,
        /** A stranger, as far as it lives on plants. */
        PREY,
        /** A stranger, as far as it lives on meat. */
        THREAT;

        static final int COUNT = values().length;
    }

    static final int DIET = 0;
    static final int HUNGRY = DIET + Food.COUNT;
    static final int SATED = HUNGRY + Sense.COUNT;
    static final int GRAZE = SATED + Sense.COUNT;
    static final int ROAM = GRAZE + 1;
    static final int RUSH = ROAM + 1;
    static final int AGGRESSION = RUSH + 1;
    static final int SPLIT = AGGRESSION + 1;
    static final int GIFT = SPLIT + 1;
    static final int COUNT = GIFT + 1;

    private static final float MUTATION_CHANCE = 0.12f;
    private static final float MUTATION_SIZE = 0.1f;
    /** Once in a while a gene is drawn anew: the leaps small steps cannot make. */
    private static final float LEAP_CHANCE = 0.002f;
    /** Chance per birth that two diet genes change places: a new way of life in one go. */
    private static final float SWAP_CHANCE = 0.004f;
    /** Above 1, the specialist gets more of its food than the generalist of all of them. */
    private static final double SPECIALISM = 1.4;
    /** Meat is easy to digest, so a little talent for it is already worth something. */
    private static final double MEAT_SPECIALISM = 1;

    private final float[] genes;
    /** The share of the body given to each food: more of one is less of the others. */
    private final float[] diet = new float[Food.COUNT];
    private final float[] digestion = new float[Food.COUNT];

    Genome(float[] genes) {
        this.genes = genes;
        float sum = 1e-6f;
        for (int i = 0; i < diet.length; i++) {
            sum += genes[DIET + i];
        }
        for (int i = 0; i < diet.length; i++) {
            diet[i] = genes[DIET + i] / sum;
            digestion[i] = (float) Math.pow(diet[i], i == Food.MEAT.ordinal() ? MEAT_SPECIALISM : SPECIALISM);
        }
    }

    /** The ancestor of everything: eats any plant, badly, and hardly knows what it wants. */
    static Genome ancestor() {
        float[] genes = new float[COUNT];
        java.util.Arrays.fill(genes, 0.5f);
        genes[DIET + Food.MEAT.ordinal()] = 0.1f;
        for (int plant = 0; plant < Food.PLANTS; plant++) {
            genes[HUNGRY + plant] = 0.65f;
        }
        genes[GRAZE] = 0.15f;
        genes[HUNGRY + Sense.PREY.ordinal()] = 0.55f;
        return new Genome(genes);
    }

    /** Each gene comes from either parent, and then may change. */
    static Genome child(Genome father, Genome mother, Dice dice) {
        float[] genes = new float[COUNT];
        for (int i = 0; i < COUNT; i++) {
            float gene = father == mother || dice.below(2) == 0 ? father.genes[i] : mother.genes[i];
            float die = dice.unit();
            if (die < LEAP_CHANCE) {
                gene = dice.unit();
            } else if (die < LEAP_CHANCE + MUTATION_CHANCE) {
                gene += MUTATION_SIZE * dice.bell();
                // Bounces off the ends instead of piling up on them.
                gene = gene < 0 ? -gene : gene > 1 ? 2 - gene : gene;
            }
            genes[i] = gene;
        }
        if (dice.unit() < SWAP_CHANCE) {
            int a = DIET + dice.below(Food.COUNT);
            int b = DIET + dice.below(Food.COUNT);
            float gene = genes[a];
            genes[a] = genes[b];
            genes[b] = gene;
        }
        return new Genome(genes);
    }

    /** Whether two genomes are closer than a limit; the same as the distance, but cheaper. */
    boolean isWithin(Genome other, float limit) {
        if (this == other) {
            return true;
        }
        float apart = 0;
        for (int i = 0; i < diet.length; i++) {
            apart += Math.abs(diet[i] - other.diet[i]);
        }
        float left = 2 * limit - apart;
        if (left <= 0) {
            return false;
        }
        float squares = 0;
        for (int i = HUNGRY; i < COUNT; i++) {
            float d = genes[i] - other.genes[i];
            squares += d * d;
        }
        return squares < left * left * (COUNT - HUNGRY);
    }

    /** The mean of several genomes; its diet is the mean of their diets. */
    static Genome average(java.util.List<Genome> genomes) {
        float[] genes = new float[COUNT];
        for (Genome genome : genomes) {
            for (int i = 0; i < COUNT; i++) {
                genes[i] += (i < HUNGRY ? genome.diet[i - DIET] : genome.genes[i]) / genomes.size();
            }
        }
        return new Genome(genes);
    }

    /** How far apart two genomes are. Diet weighs most: it is what makes different lives. */
    float distance(Genome other) {
        float apart = 0;
        for (int i = 0; i < diet.length; i++) {
            apart += Math.abs(diet[i] - other.diet[i]);
        }
        float squares = 0;
        for (int i = HUNGRY; i < COUNT; i++) {
            float d = genes[i] - other.genes[i];
            squares += d * d;
        }
        return apart / 2 + (float) Math.sqrt(squares / (COUNT - HUNGRY)) / 2;
    }

    float get(int gene) {
        return genes[gene];
    }

    /** From -1, flees it, to 1, seeks it. The closer to starving, the more the hungry gene rules. */
    float getInstinct(int sense, float hunger) {
        float hungry = genes[HUNGRY + sense];
        float sated = genes[SATED + sense];
        return 2 * (sated + (hungry - sated) * hunger) - 1;
    }

    float getDiet(int food) {
        return diet[food];
    }

    /** The part of a bite that stays in the body; the rest goes through it. */
    float getDigestion(int food) {
        return digestion[food];
    }

    /** The food it is best at. */
    Food getFavourite() {
        int best = 0;
        for (int i = 1; i < diet.length; i++) {
            if (diet[i] > diet[best]) {
                best = i;
            }
        }
        return Food.ALL[best];
    }
}
