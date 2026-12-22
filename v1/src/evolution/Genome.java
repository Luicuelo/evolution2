package evolution;

import static evolution.Action.*;

import java.util.Random;

/** Ten chromosomes of actions, one per stimulus, plus the plant chain and the H/C chain. */
final class Genome {
    /** Weight, in the die of a chain mutation, of the share each symbol already has. */
    static final int AFFINITY_PERCENT = 80;
    private static final int SEEDED_SENSES = 5;

    /** What a chromosome answers to, in reading order; NONE is the default sequence. */
    enum Stimulus {
        YELLOW(EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        GREEN(EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        BLUE(EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        PLANT(EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        MEAT(EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        /** Another bacterium of the same type: a possible mate. */
        BACTERIUM(SPLIT, TURN_TO, TURN_LEFT, TURN_RIGHT, ADVANCE),
        HERBIVORE(ATTACK, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        PREDATOR(TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
        /** No other bacterium of any type within reach. */
        ALONE(SPLIT, TURN_LEFT, TURN_RIGHT, ADVANCE),
        NONE(TURN_LEFT, TURN_RIGHT, ADVANCE);

        static final Stimulus[] READING = values();
        static final int COUNT = READING.length;

        private final Action[] actions;

        Stimulus(Action... actions) {
            this.actions = actions;
        }

        Action[] getActions() {
            return actions;
        }
    }

    /** The symbols of a trait chain. The value of a trait is the share of its symbol. */
    static final class Alphabet {
        static final Alphabet PLANTS = new Alphabet("YGB");
        static final Alphabet DIET = new Alphabet("HC");

        private final String symbols;

        private Alphabet(String symbols) {
            this.symbols = symbols;
        }

        int size() {
            return symbols.length();
        }

        String write(byte[] chain) {
            StringBuilder text = new StringBuilder(chain.length);
            for (byte gene : chain) {
                text.append(symbols.charAt(gene));
            }
            return text.toString();
        }
    }

    static final int YELLOW_GENE = 0;
    static final int GREEN_GENE = 1;
    static final int BLUE_GENE = 2;
    static final int HERBIVORE_GENE = 0;
    static final int CARNIVORE_GENE = 1;

    private final Chromosome[] chromosomes;
    private final byte[] plants;
    private final byte[] diet;
    private final float[] plantShares;
    private final float carnivore;

    Genome(Chromosome[] chromosomes, byte[] plants, byte[] diet) {
        this.chromosomes = chromosomes;
        this.plants = plants;
        this.diet = diet;
        this.plantShares = shares(plants, Alphabet.PLANTS);
        this.carnivore = shares(diet, Alphabet.DIET)[CARNIVORE_GENE];
    }

    static Genome random(Random random) {
        Chromosome[] chromosomes = new Chromosome[Stimulus.COUNT];
        int none = Stimulus.NONE.ordinal();
        int left = SEEDED_SENSES;
        // Selection sampling: every set of five senses is equally likely.
        for (int i = 0; i < none; i++) {
            chromosomes[i] = Chromosome.EMPTY;
            if (random.nextInt(none - i) < left) {
                chromosomes[i] = Chromosome.random(Stimulus.READING[i].actions, random);
                left--;
            }
        }
        chromosomes[none] = Chromosome.random(Stimulus.NONE.actions, random);

        byte[] plants = new byte[20];
        for (int i = 0; i < plants.length - 1; i++) {
            plants[i] = (byte) (random.nextBoolean() ? YELLOW_GENE : GREEN_GENE);
        }
        plants[plants.length - 1] = BLUE_GENE;
        byte[] diet = new byte[11];
        diet[diet.length - 1] = CARNIVORE_GENE;
        // The crossover is positional: without this the B and the C would keep a fixed locus.
        shuffle(plants, random);
        shuffle(diet, random);
        return new Genome(chromosomes, plants, diet);
    }

    /** The genome of a child. In a fission the father and the mother are the same. */
    static Genome mixed(Genome father, Genome mother, Random random) {
        Chromosome[] chromosomes = new Chromosome[Stimulus.COUNT];
        for (Stimulus stimulus : Stimulus.READING) {
            int i = stimulus.ordinal();
            Chromosome mixed = Chromosome.mix(father.chromosomes[i], mother.chromosomes[i],
                    stimulus.actions, random);
            if (stimulus == Stimulus.NONE) {
                chromosomes[i] = mixed.size() > 0 ? mixed : father.chromosomes[i];
            } else {
                chromosomes[i] = mixed.born(stimulus.actions, random);
            }
        }
        return new Genome(chromosomes,
                mixChain(father.plants, mother.plants, Alphabet.PLANTS, random),
                mixChain(father.diet, mother.diet, Alphabet.DIET, random));
    }

    private static byte[] mixChain(byte[] father, byte[] mother, Alphabet alphabet, Random random) {
        boolean fatherLeads = random.nextBoolean();
        byte[] leading = fatherLeads ? father : mother;
        byte[] other = fatherLeads ? mother : father;
        int[] picks = Recombination.pick(leading.length, other.length, random);
        byte[] chain = new byte[picks.length];
        for (int i = 0; i < chain.length; i++) {
            chain[i] = picks[i] >= 0 ? leading[picks[i]] : other[~picks[i]];
        }
        mutate(chain, alphabet, random);
        return chain;
    }

    /** Four fifths of the die follow the shares of the chain; the rest is even. */
    private static void mutate(byte[] chain, Alphabet alphabet, Random random) {
        byte[] before = null;
        for (int i = 0; i < chain.length; i++) {
            if (random.nextInt(100) >= Chromosome.MUTATION_PERCENT) {
                continue;
            }
            if (before == null) {
                before = chain.clone();
            }
            // Drawing a random gene of the chain is drawing a symbol by its share.
            chain[i] = random.nextInt(100) < AFFINITY_PERCENT
                    ? before[random.nextInt(before.length)]
                    : (byte) random.nextInt(alphabet.size());
        }
    }

    private static void shuffle(byte[] chain, Random random) {
        for (int i = chain.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            byte gene = chain[i];
            chain[i] = chain[j];
            chain[j] = gene;
        }
    }

    private static float[] shares(byte[] chain, Alphabet alphabet) {
        float[] shares = new float[alphabet.size()];
        for (byte gene : chain) {
            shares[gene]++;
        }
        for (int i = 0; i < shares.length && chain.length > 0; i++) {
            shares[i] /= chain.length;
        }
        return shares;
    }

    Chromosome get(Stimulus stimulus) {
        return chromosomes[stimulus.ordinal()];
    }

    int count(Action action) {
        int count = 0;
        for (Chromosome chromosome : chromosomes) {
            count += chromosome.count(action);
        }
        return count;
    }

    /** The raw share of a plant in its chain, before the carnivore cut. */
    float getPlantShare(int plant) {
        return plantShares[plant];
    }

    /** The share of C genes: chance of eating meat and of landing an attack. */
    float getCarnivore() {
        return carnivore;
    }

    String writePlants() {
        return Alphabet.PLANTS.write(plants);
    }

    String writeDiet() {
        return Alphabet.DIET.write(diet);
    }
}
