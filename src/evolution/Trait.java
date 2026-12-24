package evolution;

import java.util.Set;
import java.util.function.Predicate;

/** The ways of life that are counted, by what is seen of them. One bacterium may be in several. */
enum Trait {
    HERBIVORE("Herbivores", 0x4FC35A, genome -> !genome.isCarnivore()),
    SCAVENGER("Scavengers", 0xC98545, genome -> genome.isCarnivore() && !genome.isHunter()),
    HUNTER("Hunters", 0xFF4040, Genome::isHunter),
    FLAGELLATED("Flagellated", 0x4CC9F0, Genome::hasFlagellum),
    DEFENDED("Defended", 0xF4EFE0, genome -> genome.getDefence() >= Trait.TELLING),
    SMELLER("Smellers", 0xC79BF2, genome -> genome.getSmell() >= Trait.TELLING);

    /** Genes of the body it takes to be counted: a single one is as common where genes do nothing. */
    static final int TELLING = 2;
    static final Trait[] ALL = values();
    static final int COUNT = ALL.length;

    final String label;
    final int rgb;
    private final Predicate<Genome> test;

    Trait(String label, int rgb, Predicate<Genome> test) {
        this.label = label;
        this.rgb = rgb;
        this.test = test;
    }

    boolean isIn(Genome genome) {
        return test.test(genome);
    }

    static boolean isInAny(Set<Trait> traits, Genome genome) {
        for (Trait trait : traits) {
            if (trait.isIn(genome)) {
                return true;
            }
        }
        return false;
    }

    /** How many of the living have each. */
    static int[] count(Simulation simulation) {
        int[] counts = new int[COUNT];
        for (Organism o : simulation.getOrganisms()) {
            for (Trait trait : ALL) {
                counts[trait.ordinal()] += trait.isIn(o.genome) ? 1 : 0;
            }
        }
        return counts;
    }
}
