package evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javafx.scene.canvas.GraphicsContext;

/**
 * The whole story of a world, always from its first tick: when the samples no longer fit, every
 * other one is dropped and from then on they are taken half as often.
 */
final class History {
    private static final int FIRST_PERIOD = 30;
    private static final int MAX_SAMPLES = 700;

    /** How many there were with each trait. */
    private final List<int[]> samples = new ArrayList<>();
    private int period = FIRST_PERIOD;

    void clear() {
        samples.clear();
        period = FIRST_PERIOD;
    }

    /** To be called after every tick. Answers whether there is something new to draw. */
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
        samples.add(Trait.count(simulation));
        return true;
    }

    int size() {
        return samples.size();
    }

    /** The most there have ever been, among the samples. */
    int getPeak(Trait trait) {
        return samples.stream().mapToInt(sample -> sample[trait.ordinal()]).max().orElse(0);
    }

    /** Draws the curves of some traits, from the start until now and all on one scale, so that they can be compared. */
    void draw(GraphicsContext pen, Set<Trait> traits, double x, double y, double width, double height) {
        pen.setFill(Theme.WELL);
        pen.fillRect(x, y, width, height);
        if (samples.size() < 2) {
            return;
        }
        // Room at the top for a line of text.
        double scale = (height - 17) / Math.max(20, traits.stream().mapToInt(this::getPeak).max().orElse(0));
        int count = samples.size();
        double[] xs = new double[count];
        double[] ys = new double[count];
        pen.setLineWidth(1.5);
        for (Trait trait : traits) {
            for (int i = 0; i < count; i++) {
                xs[i] = x + width * i / (count - 1);
                ys[i] = y + height - 1 - samples.get(i)[trait.ordinal()] * scale;
            }
            pen.setStroke(Theme.color(trait.rgb));
            pen.strokePolyline(xs, ys, count);
        }
    }
}
