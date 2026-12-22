package evolution;

/** What a gene of a chromosome can do, in legend order. Costs are in energy units. */
enum Action {
    EAT("EA", "eat", 15),
    ATTACK("AT", "attack", 10),
    /** The price of the division; the attempt is charged apart, see Simulation.ATTEMPT_COST. */
    SPLIT("SP", "split", 175),
    TURN_TO("TT", "turn to", 1),
    TURN_AWAY("TA", "turn away", 1),
    TURN_LEFT("TL", "turn left", 1),
    TURN_RIGHT("TR", "turn right", 1),
    ADVANCE("AD", "advance", 2);

    static final int COUNT = values().length;

    private final String code;
    private final String label;
    private final int cost;

    Action(String code, String label, int cost) {
        this.code = code;
        this.label = label;
        this.cost = cost;
    }

    String getCode() {
        return code;
    }

    String getLabel() {
        return label;
    }

    int getCost() {
        return cost;
    }
}
