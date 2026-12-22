package evolution;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole story of a world, always from its first tick: when the samples no longer fit, every
 * other one is dropped and from then on they are taken half as often.
 */
final class History {
    private static final int FIRST_PERIOD = 30;
    private static final int MAX_SAMPLES = 700;
    /** Species that never reached this many are counted as part of the one they came from. */
    private static final int MIN_PEAK = 25;

    /** Pairs of species number and head count. */
    private final List<int[]> samples = new ArrayList<>();
    private int period = FIRST_PERIOD;

    void clear() {
        samples.clear();
        period = FIRST_PERIOD;

    }

    /** To be called after every tick. */
    boolean sample(Simulation simulation) {
        if (simulation.getTick() % period != 0) {
            return false;
        }
        if (samples.size() == MAX_SAMPLES) {
            for (int i = 0; i < MAX_SAMPLES / 2; i++) {
                samples.set(i, samples.get(2 * i));
            }
            samples.subList(MAX_SAMPLES / 2, MAX_SAMPLES).clear();
            period *= 2;
            if (simulation.getTick() % period != 0) {
                return false;
            }
        }
        List<Species> living = simulation.getLivingSpecies();
        int[] sample = new int[2 * living.size()];
        for (int i = 0; i < living.size(); i++) {
            sample[2 * i] = living.get(i).id;
            sample[2 * i + 1] = living.get(i).living;
        }
        samples.add(sample);
        return true;
    }

    /** The head count at the top of the picture. The burst at the start may be cut by it. */
    private int getTop() {
        int[] totals = samples.stream().mapToInt(sample -> {
            int total = 0;
            for (int i = 1; i < sample.length; i += 2) {
                total += sample[i];
            }
            return total;
        }).sorted().toArray();
        return totals.length == 0 ? 1 : Math.max(200, totals[(totals.length - 1) * 95 / 100] * 11 / 10);
    }

    /**
     * Paints the tree of life: time to the right, and at each moment as much height per species as
     * it has members. A species opens right under the one it came from, so branches hang together.
     * Answers which species each pixel belongs to, or -1.
     */
    int[] paint(int[] pixels, int width, int height, List<Species> species, Species highlight, int background) {
        int[] owner = new int[width * height];
        java.util.Arrays.fill(owner, -1);
        java.util.Arrays.fill(pixels, 0xFF000000 | background);
        int count = species.size();
        int[] shownAs = new int[count];
        List<List<Integer>> children = new ArrayList<>();
        for (Species s : species) {
            children.add(new ArrayList<>());
            boolean shown = s.parent == null || s.peak >= MIN_PEAK;
            shownAs[s.id] = shown ? s.id : shownAs[s.parent.id];
            if (shown && s.parent != null) {
                children.get(shownAs[s.parent.id]).add(s.id);
            }
        }
        int[] order = new int[count];
        int size = 0;
        java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
        open.push(0);
        while (!open.isEmpty()) {
            int id = open.pop();
            order[size++] = id;
            // The latest child comes out first: it is the closest to what its parent is now.
            for (int child : children.get(id)) {
                open.push(child);
            }
        }
        int[] heads = new int[count];
        float scale = height / (float) getTop();
        for (int x = 0; x < width && !samples.isEmpty(); x++) {
            java.util.Arrays.fill(heads, 0);
            int[] sample = samples.get((int) ((long) x * samples.size() / width));
            int total = 0;
            for (int i = 0; i < sample.length; i += 2) {
                heads[shownAs[sample[i]]] += sample[i + 1];
                total += sample[i + 1];
            }
            float top = height - total * scale;
            for (int i = 0; i < size; i++) {
                int id = order[i];
                if (heads[id] == 0) {
                    continue;
                }
                float bottom = top + heads[id] * scale;
                int rgb = species.get(id).rgb;
                if (highlight != null && shownAs[highlight.id] != id) {
                    rgb = Painter.mix(rgb, background, 190);
                }
                for (int y = Math.max(0, Math.round(top)); y < Math.min(height, Math.round(bottom)); y++) {
                    boolean seam = y == Math.round(top) && bottom - top > 3;
                    pixels[y * width + x] = 0xFF000000 | (seam ? Painter.mix(rgb, background, 110) : rgb);
                    owner[y * width + x] = id;
                }
                top = bottom;
            }
        }
        return owner;
    }
}
