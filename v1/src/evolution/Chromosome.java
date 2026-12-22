package evolution;

import java.util.Random;

/** The chain of actions answering one stimulus. It may be empty, but it always exists. */
final class Chromosome {
    /** Chance per gene and birth of being drawn again. */
    static final int MUTATION_PERCENT = 1;
    /** Chance per empty chromosome and birth of getting one gene. */
    static final int BIRTH_PERCENT = 1;
    private static final int MIN_SEED = 4;
    private static final int MAX_SEED = 8;
    private static final Action[] NO_GENES = {};

    static final Chromosome EMPTY = new Chromosome(NO_GENES);

    private final Action[] genes;

    private Chromosome(Action[] genes) {
        this.genes = genes;
    }

    static Chromosome of(Action... genes) {
        return new Chromosome(genes.clone());
    }

    static Chromosome random(Action[] alphabet, Random random) {
        Action[] genes = new Action[MIN_SEED + random.nextInt(MAX_SEED - MIN_SEED + 1)];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = draw(alphabet, random);
        }
        return new Chromosome(genes);
    }

    /** Recombines two chromosomes; both may be the same one, which is the fission. */
    static Chromosome mix(Chromosome father, Chromosome mother, Action[] alphabet, Random random) {
        boolean fatherLeads = random.nextBoolean();
        Action[] leading = fatherLeads ? father.genes : mother.genes;
        Action[] other = fatherLeads ? mother.genes : father.genes;
        int[] picks = Recombination.pick(leading.length, other.length, random);
        Action[] genes = new Action[picks.length];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = random.nextInt(100) < MUTATION_PERCENT ? draw(alphabet, random)
                    : picks[i] >= 0 ? leading[picks[i]] : other[~picks[i]];
        }
        return new Chromosome(genes);
    }

    /** An empty chromosome is the place where a new gene can be born. */
    Chromosome born(Action[] alphabet, Random random) {
        if (genes.length == 0 && random.nextInt(100) < BIRTH_PERCENT) {
            return new Chromosome(new Action[] { draw(alphabet, random) });
        }
        return this;
    }

    private static Action draw(Action[] alphabet, Random random) {
        return alphabet[random.nextInt(alphabet.length)];
    }

    int size() {
        return genes.length;
    }

    Action get(int index) {
        return genes[index];
    }

    int count(Action action) {
        int count = 0;
        for (Action gene : genes) {
            if (gene == action) {
                count++;
            }
        }
        return count;
    }
}
