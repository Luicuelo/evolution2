package evolution;

import static evolution.Action.*;

/** What a chain of genes answers to, in the order in which they are read, and the genes it may hold. */
enum Stimulus {
    YELLOW("yellow", EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    GREEN("green", EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    BLUE("blue", EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    MEAT("meat", EAT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** One of its own kind, with whom it may have a child. */
    MATE("mate", SPLIT, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** A herbivore, for a carnivore. In a herbivore this chain is silent, but it is inherited. */
    PREY("prey", ATTACK, TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** A carnivore, for a herbivore; silent in a carnivore. */
    HUNTER("hunter", TURN_TO, TURN_AWAY, TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** Nobody of its kind in sight. */
    ALONE("alone", SPLIT, TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** No food it can live on, nor prey: time to go somewhere else. */
    NOTHING("nothing", TURN_LEFT, TURN_RIGHT, ADVANCE),
    /** Not something felt but what the body is made of: its genes are never obeyed. */
    BODY("body", DEFENCE, SMELL);

    static final Stimulus[] ALL = values();
    static final int COUNT = ALL.length;

    final String label;
    private final Action[] alphabet;

    Stimulus(String label, Action... alphabet) {
        this.label = label;
        this.alphabet = alphabet;
    }

    boolean allows(Action action) {
        return java.util.Arrays.asList(alphabet).contains(action);
    }

    byte draw(Dice dice) {
        return (byte) alphabet[dice.below(alphabet.length)].ordinal();
    }

    /** Whether a bacterium of this kind can ever feel it: plants are nothing to a carnivore. */
    boolean isFeltBy(boolean carnivore) {
        return this != BODY && (carnivore ? ordinal() >= Food.PLANTS && this != HUNTER : this != PREY);
    }
}
