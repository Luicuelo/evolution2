package evolution;

/** The eight headings, clockwise from north, as plain ints 0..7. The y axis points down. */
final class Direction {
    static final int COUNT = 8;
    static final int[] DX = { 0, 1, 1, 1, 0, -1, -1, -1 };
    static final int[] DY = { -1, -1, 0, 1, 1, 1, 0, -1 };
    private static final String[] NAMES = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };

    private Direction() {
    }

    static int turn(int direction, int steps) {
        return (direction + steps) & 7;
    }

    /** The heading closest to a displacement, or -1 for no displacement at all. */
    static int toward(int dx, int dy) {
        if (dx == 0 && dy == 0) {
            return -1;
        }
        return (int) Math.round(Math.atan2(dx, -dy) / (Math.PI / 4)) & 7;
    }

    static String getName(int direction) {
        return NAMES[direction];
    }
}
