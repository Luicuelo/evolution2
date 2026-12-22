package evolution;

/** A branch of the tree of life: whoever is close enough to the genome that founded it. */
final class Species {
    private static final String[] HEADS = { "Vi", "Lo", "Ne", "Ka", "Mi", "Ra", "Tho", "Ze", "Cy", "Pa", "Eu", "Sy" };
    private static final String[] MIDDLES = { "bri", "ra", "to", "lu", "me", "co", "ni", "phy", "da", "xo" };
    private static final String[] TAILS = { "bacter", "monas", "coccus", "spira", "philus", "thrix" };
    private static final String[][] EPITHETS = {
            { "flava", "aurea", "solaris", "crocea", "fulva" },
            { "viridis", "pratensis", "silvestris", "herbacea", "smaragdina" },
            { "caerulea", "azurea", "marina", "cyanea", "profunda" },
            { "rapax", "ferox", "vorax", "cruenta", "carnifex" } };

    final int id;
    final Species parent;
    final Genome founder;
    final long born;
    final String name;
    private final String plainName;
    final int rgb;
    /** Steps from the ancestor. */
    final int depth;
    int living;
    int peak;
    /** The tick the last one died, or -1. */
    long extinct = -1;

    Species(int id, Species parent, Genome founder, long born, java.util.List<Species> earlier) {
        this.id = id;
        this.parent = parent;
        this.founder = founder;
        this.born = born;
        depth = parent == null ? 0 : parent.depth + 1;
        int food = founder.getFavourite().ordinal();
        boolean sameLife = parent != null && parent.founder.getFavourite().ordinal() == food;
        // The genus is kept while the way of life is; names never touch the dice of the world.
        Dice words = new Dice(id * 31L + 7);
        String genus = sameLife ? parent.name.substring(0, parent.name.indexOf(' '))
                : HEADS[words.below(HEADS.length)] + MIDDLES[words.below(MIDDLES.length)]
                        + TAILS[words.below(TAILS.length)];
        plainName = parent == null ? "Protobacter primus"
                : genus + " " + EPITHETS[food][words.below(EPITHETS[food].length)];
        long namesakes = earlier.stream().filter(other -> other.plainName.equals(plainName)).count();
        name = namesakes == 0 ? plainName : plainName + " " + (namesakes + 1);
        rgb = parent == null ? 0xB9B4A6 : shade(Food.ALL[food].rgb, words);
    }

    /** A colour of its own around that of its food, so the tree can be read at a glance. */
    private static int shade(int rgb, Dice dice) {
        float light = 0.62f + 0.5f * dice.unit();
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float channel = (rgb >> shift & 0xFF) * light + 38 * dice.signed();
            result |= Math.max(30, Math.min(255, Math.round(channel))) << shift;
        }
        return result;
    }
}
