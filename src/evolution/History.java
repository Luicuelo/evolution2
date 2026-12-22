package evolution;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The whole story of a world, always from its first tick: when the samples no longer fit, every
 * other one is dropped and from then on they are taken half as often.
 */
final class History {
    private static final int FIRST_PERIOD = 30;
    private static final int MAX_SAMPLES = 700;

    /** Herbivores and carnivores. */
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
        int carnivores = (int) simulation.getOrganisms().stream().filter(o -> o.genome.isCarnivore()).count();
        samples.add(new int[] { simulation.getOrganisms().size() - carnivores, carnivores });
        return true;
    }

    int size() {
        return samples.size();
    }

    /** The most there have ever been, among the samples. */
    int getPeak(int kind) {
        return samples.stream().mapToInt(sample -> sample[kind]).max().orElse(0);
    }

    /** Fills the area under one of the two curves, on a scale of its own: from the start until now. */
    void draw(GraphicsContext pen, int kind, double x, double y, double width, double height, Color color) {
        pen.setFill(Theme.WELL);
        pen.fillRect(x, y, width, height);
        if (samples.size() < 2) {
            return;
        }
        double scale = (height - 3) / Math.max(20, getPeak(kind));
        int count = samples.size();
        double[] xs = new double[count + 2];
        double[] ys = new double[count + 2];
        for (int i = 0; i < count; i++) {
            xs[i] = x + width * i / (count - 1);
            ys[i] = y + height - samples.get(i)[kind] * scale;
        }
        xs[count] = x + width;
        xs[count + 1] = x;
        ys[count] = ys[count + 1] = y + height;
        pen.setFill(color.deriveColor(0, 1, 1, 0.35));
        pen.fillPolygon(xs, ys, count + 2);
        pen.setStroke(color);
        pen.setLineWidth(1.5);
        pen.strokePolyline(xs, ys, count);
    }
}
