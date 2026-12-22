package evolution;

import java.util.ArrayList;
import java.util.List;

/** The shapes of the bacteria, shared by all: cells relative to the anchor. */
final class Sprite {
    static final int FRAMES = 4;

    private static final String[] BODY = {
            " ### ",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            "#***#",
            " ### "
    };

    private static final String[] BODY_DIAGONAL = {
            "            ",
            "       ###  ",
            "      #***# ",
            "     #****# ",
            "    #*****# ",
            "   #*****#  ",
            "  #*****#   ",
            " #*****#    ",
            " #****#     ",
            " #***#      ",
            "  ###       ",
            "            "
    };

    /** Hangs from the tail of a body heading north; the diagonal ones are this one rotated. */
    private static final String[][] FLAGELLUM = {
            { " *** ", "  *  ", "  *  ", " *   ", "**   ", " *   ", "  *  ", "   * ", "  *  ", " *   " },
            { " *** ", "  *  ", "  *  ", " *   ", " **  ", " *   ", "  *  ", "   * ", "  *  ", "   * " },
            { " *** ", "  *  ", "  *  ", "  ** ", "  *  ", " **  ", "  *  ", "   * ", "  *  ", " *   " },
            { " *** ", "  *  ", "  *  ", "  *  ", " **  ", " **  ", "  *  ", "   * ", "  *  ", "  *  " }
    };

    private static final Sprite[] PLAIN = new Sprite[Direction.COUNT];
    private static final Sprite[][] FLAGELLATED = new Sprite[Direction.COUNT][FRAMES];

    static {
        for (int direction = 0; direction < Direction.COUNT; direction++) {
            PLAIN[direction] = build(direction, null);
            for (int frame = 0; frame < FRAMES; frame++) {
                FLAGELLATED[direction][frame] = build(direction, FLAGELLUM[frame]);
            }
        }
    }

    final int[] dx;
    final int[] dy;
    /** Contour cells, at full intensity while the bacterium has energy to spare. */
    final boolean[] solid;

    private Sprite(List<int[]> cells) {
        dx = new int[cells.size()];
        dy = new int[cells.size()];
        solid = new boolean[cells.size()];
        for (int i = 0; i < dx.length; i++) {
            dx[i] = cells.get(i)[0];
            dy[i] = cells.get(i)[1];
            solid[i] = cells.get(i)[2] != 0;
        }
    }

    static Sprite get(int direction, boolean flagellated, int frame) {
        return flagellated ? FLAGELLATED[direction][frame] : PLAIN[direction];
    }

    private static Sprite build(int direction, String[] flagellum) {
        boolean diagonal = (direction & 1) != 0;
        String[] body = diagonal ? BODY_DIAGONAL : BODY;
        List<int[]> cells = new ArrayList<>();
        for (int row = 0; row < body.length; row++) {
            for (int column = 0; column < body[row].length(); column++) {
                char cell = body[row].charAt(column);
                if (cell != ' ') {
                    cells.add(new int[] { column - body[row].length() / 2, row - 6, cell == '#' ? 1 : 0 });
                }
            }
        }
        if (flagellum != null) {
            addFlagellum(cells, flagellum, diagonal);
        }
        // Drawn heading north or north-east; the rest are quarter turns clockwise.
        for (int quarter = 0; quarter < direction / 2; quarter++) {
            for (int[] cell : cells) {
                int x = cell[0];
                cell[0] = -cell[1];
                cell[1] = x;
            }
        }
        return new Sprite(cells);
    }

    private static void addFlagellum(List<int[]> cells, String[] flagellum, boolean diagonal) {
        if (!diagonal) {
            for (int row = 0; row < flagellum.length; row++) {
                for (int column = 0; column < flagellum[row].length(); column++) {
                    if (flagellum[row].charAt(column) == '*') {
                        addCell(cells, column - 2, row + 6);
                    }
                }
            }
            return;
        }
        // A one-cell line breaks when rotated, so its bends are rotated and joined again.
        int fromX = -4;
        int fromY = 3;
        for (int row = 0; row < flagellum.length; row++) {
            double column = (flagellum[row].indexOf('*') + flagellum[row].lastIndexOf('*')) / 2.0 - 2;
            int x = (int) Math.round((column - row - 6) / Math.sqrt(2) - 0.5);
            int y = (int) Math.round((column + row + 6) / Math.sqrt(2) - 0.5);
            int steps = Math.max(1, Math.max(Math.abs(x - fromX), Math.abs(y - fromY)));
            for (int i = 1; i <= steps; i++) {
                addCell(cells, fromX + Math.round((x - fromX) * i / (float) steps),
                        fromY + Math.round((y - fromY) * i / (float) steps));
            }
            fromX = x;
            fromY = y;
        }
    }

    /** Adds a soft cell unless the body, or the flagellum itself, is already there. */
    private static void addCell(List<int[]> cells, int x, int y) {
        for (int[] cell : cells) {
            if (cell[0] == x && cell[1] == y) {
                return;
            }
        }
        cells.add(new int[] { x, y, 0 });
    }
}
