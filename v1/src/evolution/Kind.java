package evolution;

/** The three ways of life the statistics tell apart. */
enum Kind {
    HERBIVORE("Herbivores"),
    /** A carnivore without enough attack genes to be a predator. */
    SCAVENGER("Scavengers"),
    PREDATOR("Predators");

    static final int COUNT = values().length;

    private final String label;

    Kind(String label) {
        this.label = label;
    }

    String getLabel() {
        return label;
    }
}
