package evolution;

import java.util.Set;
import java.util.function.Predicate;

/** The ways of life that are counted. One bacterium may be in several. */
enum Trait {
    HERBIVORE("Herbivores", 0xF4F4F4, o -> !isCarnivore(o)),
    SCAVENGER("Scavengers", 0xC98545, o -> isCarnivore(o) && !o.isPredator()),
    PREDATOR("Predators", 0xFF4040, Organism::isPredator),
    /** Herbivores, by the plant they are fittest for. */
    YELLOW("Yellow", 0xFFFF00, o -> !isCarnivore(o) && Simulation.fittest(o.getGenome()) == 0),
    GREEN("Green", 0x00E000, o -> !isCarnivore(o) && Simulation.fittest(o.getGenome()) == 1),
    BLUE("Blue", 0x6C8CFF, o -> !isCarnivore(o) && Simulation.fittest(o.getGenome()) == 2),
    FLAGELLATED("Flagellated", 0x4CC9F0, Organism::isFlagellated),
    DEFENDED("Defended", 0xE8DDB0, o -> o.getDefence() > 0),
    /** Those that can eat young plants. */
    SMELLER("Smellers", 0xC79BF2, o -> o.getSmell() >= Simulation.YOUNG_EATER);

    static final Trait[] ALL = values();
    static final int COUNT = ALL.length;

    final String label;
    final int rgb;
    private final Predicate<Organism> test;

    Trait(String label, int rgb, Predicate<Organism> test) {
        this.label = label;
        this.rgb = rgb;
        this.test = test;
    }

    private static boolean isCarnivore(Organism o) {
        return o.getGenome().getCarnivore() >= Simulation.CARNIVORE_SHARE;
    }

    boolean isIn(Organism o) {
        return test.test(o);
    }

    static boolean isInAny(Set<Trait> traits, Organism o) {
        for (Trait trait : traits) {
            if (trait.isIn(o)) {
                return true;
            }
        }
        return false;
    }

    /** How many of the living have each. */
    static int[] count(World world) {
        int[] counts = new int[COUNT];
        for (Organism o : world.getBacteria()) {
            for (Trait trait : ALL) {
                counts[trait.ordinal()] += trait.isIn(o) ? 1 : 0;
            }
        }
        return counts;
    }
}
