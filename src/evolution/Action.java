package evolution;

/** What a gene can order. The cost, in matter, is paid every time it is obeyed. */
enum Action {
    EAT("EA", "eat", 24, 0xF2C14E),
    ATTACK("AT", "attack", 20, 0xF0524F),
    SPLIT("SP", "split", 4, 0xE58AC8),
    TURN_TO("TT", "turn to", 2, 0x5ED0A8),
    TURN_AWAY("TA", "turn away", 2, 0xF0957B),
    TURN_LEFT("TL", "turn left", 2, 0x8093C4),
    TURN_RIGHT("TR", "turn right", 2, 0xA9B6DA),
    ADVANCE("AD", "advance", 14, 0x58B4E8),
    /** Not orders: these two work by being there. This one is paid for by living and by moving. */
    DEFENCE("DF", "defence", 0, 0xE8E4D8),
    /** And this one with a mouth too fine for grown stalks. */
    SMELL("SM", "smell", 0, 0xC79BF2);

    static final Action[] ALL = values();
    static final int COUNT = ALL.length;

    final String code;
    final String label;
    final int cost;
    final int rgb;

    Action(String code, String label, int cost, int rgb) {
        this.code = code;
        this.label = label;
        this.cost = cost;
        this.rgb = rgb;
    }
}
