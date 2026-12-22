package evolution;

import java.util.ArrayList;
import java.util.List;

/**
 * The cells of a square around an anchor, nearest first. Ties go to the cell closest to the
 * heading, so there is one order per heading and no compass point is favoured by the scan.
 */
final class Influence {
    final int size;
    final int[][] dx;
    final int[][] dy;

    Influence(int radius) {
        int side = 2 * radius + 1;
        size = side * side;
        dx = new int[Direction.COUNT][size];
        dy = new int[Direction.COUNT][size];
        for (int heading = 0; heading < Direction.COUNT; heading++) {
            List<int[]> cells = new ArrayList<>();
            for (int y = -radius; y <= radius; y++) {
                for (int x = -radius; x <= radius; x++) {
                    cells.add(new int[] { x, y });
                }
            }
            double facing = heading * Math.PI / 4;
            cells.sort((a, b) -> {
                int nearer = Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]);
                return nearer != 0 ? nearer : Integer.compare(deviation(a, facing), deviation(b, facing));
            });
            for (int i = 0; i < size; i++) {
                dx[heading][i] = cells.get(i)[0];
                dy[heading][i] = cells.get(i)[1];
            }
        }
    }

    /** Angle off the heading, in tenths of a degree doubled; right comes just before left. */
    private static int deviation(int[] cell, double facing) {
        double angle = Math.IEEEremainder(Math.atan2(cell[0], -cell[1]) - facing, 2 * Math.PI);
        return 2 * (int) Math.round(Math.abs(Math.toDegrees(angle)) * 10) + (angle < -1e-9 ? 1 : 0);
    }
}
