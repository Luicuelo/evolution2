package evolution;

/** What there is to eat: the three pastures and the meat of the dead. */
enum Food {
    YELLOW(0xE8B93A), GREEN(0x4FC35A), BLUE(0x4C8DFF), MEAT(0xF0524F);

    static final Food[] ALL = values();
    static final int PLANTS = 3;
    static final int COUNT = 4;

    /** The colour of whoever lives on it. */
    final int rgb;

    Food(int rgb) {
        this.rgb = rgb;
    }
}
