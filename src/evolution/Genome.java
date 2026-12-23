package evolution;

import java.util.Arrays;
import java.util.Locale;

/**
 * Chains of genes, of any length: one of orders for each stimulus, and one of foods. The orders of
 * the chains whose stimulus is felt are obeyed one after another. What a body digests of each food
 * comes from the share of its letter in the chain of foods.
 */
final class Genome {
    /** The longest a chain can get. */
    static final int LONGEST = 30;
    /** The part of meat in the diet from which a bacterium is a carnivore. */
    static final float CARNIVORE = 0.5f;
    /** Genes of smell it takes to find seeds. */
    static final int SEED_EATER = 2;
    /** Genes of ADVANCE it takes to grow a flagellum; the ancestor has fewer. */
    static final int FLAGELLUM = 12;
    /** Genes of attack that make a carnivore a killer from head to tail. */
    private static final int KILLER = 4;
    private static final String LETTERS = "YGBM";

    /** Chances per gene and birth: of being lost, of being doubled and of being drawn anew. */
    private static final float LOSS = 0.012f;
    private static final float DOUBLING = 0.012f;
    private static final float CHANGE = 0.012f;
    /** Chances per chain and birth: of a whole stretch being copied or lost, and of a gene out of nothing. */
    private static final float STRETCH = 0.012f;
    private static final float BIRTH = 0.06f;
    /** Chance per birth that a letter is written over several of the diet in a row: a sudden new life. */
    private static final float STUTTER = 0.02f;
    /** Above 1, the specialist gets more of its plant than the generalist of all of them. */
    private static final double SPECIALISM = 1.4;

    private final byte[][] chains;
    private final byte[] foods;
    private final float[] diet = new float[Food.COUNT];
    private final float[] digestion = new float[Food.COUNT];
    private final int[] counts = new int[Action.COUNT];
    private final int size;
    private final int thrust;

    private Genome(byte[][] chains, byte[] foods) {
        this.chains = chains;
        this.foods = foods;
        for (byte food : foods) {
            diet[food] += 1f / foods.length;
        }
        // A carnivore lives on meat alone: the letters of plants it carries are of no use to it.
        for (int i = 0; i < Food.PLANTS; i++) {
            digestion[i] = isCarnivore() ? 0 : (float) Math.pow(diet[i], SPECIALISM);
        }
        digestion[Food.PLANTS] = isCarnivore() ? (float) Math.sqrt(getMeat()) : getMeat();
        int genes = 0;
        for (byte[] chain : chains) {
            genes += chain.length;
            for (byte gene : chain) {
                counts[gene]++;
            }
        }
        size = genes;
        int advances = 0;
        for (Stimulus stimulus : Stimulus.ALL) {
            for (byte gene : chains[stimulus.ordinal()]) {
                advances += gene == Action.ADVANCE.ordinal() && stimulus.isFeltBy(isCarnivore()) ? 1 : 0;
            }
        }
        thrust = advances;
    }

    /** The ancestor of everything: eats a bit of any plant, one above all, goes on, and splits when it can. */
    static Genome ancestor(Food pasture) {
        char favourite = LETTERS.charAt(pasture.ordinal());
        return read("YYGGBBM".replace("" + favourite + favourite, ("" + favourite).repeat(5)) + " yellow:EA,EA,EA,EA,AD green:EA,EA,EA,EA,AD blue:EA,EA,EA,EA,AD meat:EA,EA,TT,AD mate:SP alone:SP nothing:AD,AD");
    }

    /** Reads a genome from its diet and its chains, like that of the ancestor. */
    static Genome read(String text) {
        String[] words = text.split(" ");
        byte[] foods = new byte[words[0].length()];
        for (int i = 0; i < foods.length; i++) {
            foods[i] = (byte) LETTERS.indexOf(words[0].charAt(i));
        }
        byte[][] chains = new byte[Stimulus.COUNT][0];
        for (int i = 1; i < words.length; i++) {
            String[] parts = words[i].split(":");
            Stimulus stimulus = Stimulus.valueOf(parts[0].toUpperCase(Locale.ROOT));
            String[] codes = parts[1].split(",");
            byte[] chain = new byte[codes.length];
            for (int j = 0; j < codes.length; j++) {
                String code = codes[j];
                chain[j] = (byte) Arrays.stream(Action.ALL).filter(a -> a.code.equals(code) && stimulus.allows(a))
                        .findFirst().orElseThrow().ordinal();
            }
            chains[stimulus.ordinal()] = chain;
        }
        return new Genome(chains, foods);
    }

    // ---- Inheritance ------------------------------------------------------------------------

    /** The start of each chain comes from one parent and the end from the other; then it may change. */
    static Genome child(Genome father, Genome mother, Dice dice) {
        byte[][] chains = new byte[Stimulus.COUNT][];
        for (Stimulus stimulus : Stimulus.ALL) {
            int i = stimulus.ordinal();
            chains[i] = mutate(cross(father.chains[i], mother.chains[i], dice), stimulus, dice);
        }
        byte[] foods = mutate(cross(father.foods, mother.foods, dice), null, dice);
        if (dice.unit() < STUTTER) {
            int from = dice.below(foods.length);
            int run = 3 + dice.below(6);
            byte food = (byte) dice.below(Food.COUNT);
            for (int i = from; i < Math.min(foods.length, from + run); i++) {
                foods[i] = food;
            }
        }
        return new Genome(chains, foods);
    }

    private static byte[] cross(byte[] a, byte[] b, Dice dice) {
        if (a == b) {
            return a;
        }
        if (dice.below(2) == 0) {
            byte[] swap = a;
            a = b;
            b = swap;
        }
        // The cut is at the same height of both, so the length stays between those of the parents.
        float cut = dice.unit();
        int head = Math.round(cut * a.length);
        int tail = Math.round(cut * b.length);
        byte[] child = Arrays.copyOf(a, head + b.length - tail);
        System.arraycopy(b, tail, child, head, b.length - tail);
        return child;
    }

    /** Always a new chain. That of the foods has no stimulus, and is never left empty. */
    private static byte[] mutate(byte[] chain, Stimulus stimulus, Dice dice) {
        byte[] result = new byte[2 * chain.length + LONGEST];
        int size = 0;
        for (byte gene : chain) {
            float die = dice.unit();
            if (die < LOSS) {
                continue;
            }
            if (die < LOSS + DOUBLING) {
                result[size++] = gene;
            } else if (die < LOSS + DOUBLING + CHANGE) {
                gene = stimulus == null ? (byte) dice.below(Food.COUNT) : stimulus.draw(dice);
            }
            result[size++] = gene;
        }
        float die = dice.unit();
        if (size > 1 && die < STRETCH) {
            int from = dice.below(size - 1);
            int run = Math.min(size - from, 2 + dice.below(4));
            boolean copied = die < STRETCH / 2;
            int to = copied ? from + run : from;
            int next = copied ? from : from + run;
            System.arraycopy(result.clone(), next, result, to, size - next);
            size += copied ? run : -run;
        }
        if (size == 0) {
            if (stimulus == null) {
                return chain.clone();
            }
            if (dice.unit() < BIRTH) {
                result[size++] = stimulus.draw(dice);
            }
        }
        return Arrays.copyOf(result, Math.min(size, LONGEST));
    }

    // ---- Reading ----------------------------------------------------------------------------

    int getLength(Stimulus stimulus) {
        return chains[stimulus.ordinal()].length;
    }

    Action get(Stimulus stimulus, int index) {
        return Action.ALL[chains[stimulus.ordinal()][index]];
    }

    /** Genes of an action in all the chains. */
    int count(Action action) {
        return counts[action.ordinal()];
    }

    /** Genes of ADVANCE in the chains it can feel: the silent ones move nobody. */
    int getThrust() {
        return thrust;
    }

    boolean hasFlagellum() {
        return thrust >= FLAGELLUM;
    }

    /** Genes that cover the body with spikes. Nobody bites a carnivore, so in it they are silent. */
    int getDefence() {
        return isCarnivore() ? 0 : count(Action.DEFENCE);
    }

    /** Genes that smell the last leaves. They are for plants, so in a carnivore they are silent. */
    int getSmell() {
        return isCarnivore() ? 0 : count(Action.SMELL);
    }

    /** Whether its smell is so fine that it finds the seeds in the ground, and eats them. */
    boolean eatsSeeds() {
        return getSmell() >= SEED_EATER;
    }

    /** Genes in all the chains but that of the foods. */
    int getSize() {
        return size;
    }

    int getFoods() {
        return foods.length;
    }

    Food getFood(int index) {
        return Food.ALL[foods[index]];
    }

    /** The share of the body given to a food; they add up to one. */
    float getDiet(int food) {
        return diet[food];
    }

    float getMeat() {
        return diet[Food.MEAT.ordinal()];
    }

    /** What it takes of a mouthful of a food, from 0 to 1. */
    float getDigestion(int food) {
        return digestion[food];
    }

    boolean isCarnivore() {
        return getMeat() >= CARNIVORE - 1e-4f;
    }

    /** A carnivore with all the genes of attack of a killer, rather than one that lives above all on the dead. */
    boolean isHunter() {
        return isCarnivore() && count(Action.ATTACK) >= KILLER;
    }

    /** From 0 for a scavenger to 1 for who has all the genes of attack of a killer; they are silent in a herbivore. */
    float getFierceness() {
        return isCarnivore() ? Math.min(1, count(Action.ATTACK) / (float) KILLER) : 0;
    }

    /** The plant it is best at. */
    Food getPasture() {
        int best = 0;
        for (int i = 1; i < Food.PLANTS; i++) {
            if (diet[i] > diet[best]) {
                best = i;
            }
        }
        return Food.ALL[best];
    }

    /** The whole genome as text, the way read() takes it. */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        for (byte food : foods) {
            text.append(LETTERS.charAt(food));
        }
        for (Stimulus stimulus : Stimulus.ALL) {
            byte[] chain = chains[stimulus.ordinal()];
            for (int i = 0; i < chain.length; i++) {
                text.append(i == 0 ? " " + stimulus.label + ":" : ",").append(Action.ALL[chain[i]].code);
            }
        }
        return text.toString();
    }
}
