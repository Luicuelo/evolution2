package evolution;

import java.nio.IntBuffer;
import java.util.Locale;
import java.util.Set;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;

/** The chains of genes: those of one bacterium, lit as they are obeyed, or the average of everybody. */
final class Inspector extends Pane {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int HEIGHT = 566;
    private static final int FACE_WIDTH = 128;
    private static final int FACE_HEIGHT = 56;
    private static final int LABELS = 50;
    private static final int PER_LINE = 15;
    private static final double TILE = (WIDTH - LABELS) / (double) PER_LINE;
    private static final int LINE = 18;
    private static final int LEGEND = HEIGHT - 50;

    private final Canvas canvas = new Canvas(WIDTH, HEIGHT);
    private final Painter painter = new Painter();
    private final PixelBuffer<IntBuffer> buffer;
    private final WritableImage face;
    private final int[] shown = new int[FACE_WIDTH * FACE_HEIGHT];

    Inspector() {
        painter.resize(FACE_WIDTH, FACE_HEIGHT);
        buffer = new PixelBuffer<>(FACE_WIDTH, FACE_HEIGHT, IntBuffer.wrap(shown),
                PixelFormat.getIntArgbPreInstance());
        face = new WritableImage(buffer);
        getChildren().add(canvas);
    }

    /** One bacterium if there is one chosen; if not, the average of those with any of some traits. */
    void show(Organism chosen, Simulation simulation, Set<Trait> traits) {
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, WIDTH, HEIGHT);
        if (chosen != null) {
            showOne(pen, chosen, simulation.getTick());
        } else {
            showAverages(pen, simulation, traits);
        }
        for (Action action : Action.ALL) {
            double x = action.ordinal() % 4 * 88;
            double y = LEGEND + action.ordinal() / 4 * LINE;
            tile(pen, action.code, Theme.color(action.rgb), x, y, 1);
            Theme.write(pen, action.label, x + TILE + 4, y + 11.5, Theme.SMALL, Theme.SOFT);
        }
    }

    // ---- One bacterium ----------------------------------------------------------------------

    private void showOne(GraphicsContext pen, Organism o, long tick) {
        painter.portrait(o, Theme.PANEL_RGB, tick);
        buffer.updateBuffer(pixels -> {
            System.arraycopy(painter.getPixels(), 0, shown, 0, shown.length);
            return null;
        });
        pen.drawImage(face, 0, 0);
        double x = FACE_WIDTH + 12;
        Theme.write(pen, describe(o.genome), x, 14, Theme.HEAD, Theme.color(Painter.dietColor(o.genome)));
        Theme.write(pen, String.format(Locale.ROOT, "#%d, generation %d, %d genes", o.id, o.generation,
                o.genome.getSize()), x, 30, Theme.SMALL, Theme.SOFT);
        String children = o.children + (o.children == 1 ? " child" : " children");
        Theme.write(pen, o.dead ? "dead, left " + children
                : String.format(Locale.ROOT, "%,d ticks old, %s", tick - o.born, children), x, 45, Theme.SMALL,
                o.dead ? Theme.REPEL : Theme.SOFT);

        Theme.write(pen, "reserve", 0, 73, Theme.SMALL, Theme.SOFT);
        pen.setFill(Theme.TRACK);
        pen.fillRect(LABELS, 66, WIDTH - LABELS, 7);
        pen.setFill(Theme.TEXT);
        pen.fillRect(LABELS, 66, (WIDTH - LABELS) * o.getFullness(), 7);

        double y = 84;
        Theme.write(pen, "diet", 0, y + 12, Theme.SMALL, Theme.SOFT);
        for (int i = 0; i < o.genome.getFoods(); i++) {
            Food food = o.genome.getFood(i);
            tile(pen, food.name().substring(0, 1), Theme.color(food.rgb), tileX(i), tileY(y, i), 1);
        }
        y += lines(o.genome.getFoods()) * LINE + 12;
        Theme.write(pen, "When it feels...", 0, y + 4, Theme.HEAD, Theme.TEXT);
        y += 12;
        for (Stimulus stimulus : Stimulus.ALL) {
            // The chains of what it feels now are lit; the gene it is obeying, brighter still.
            // Spikes and antennae are of no use to a carnivore.
            boolean silent = stimulus == Stimulus.BODY ? o.genome.isCarnivore() : !stimulus.isFeltBy(o.genome.isCarnivore());
            boolean felt = !o.dead && (o.feels(stimulus) || stimulus == Stimulus.BODY && o.genome.getLength(stimulus) > 0);
            int length = o.genome.getLength(stimulus);
            Theme.write(pen, stimulus.label, 0, y + 12, felt ? Theme.HEAD : Theme.SMALL,
                    felt ? Theme.TEXT : Theme.SOFT);
            if (length == 0) {
                Theme.write(pen, "-", LABELS + 2, y + 12, Theme.SMALL, Theme.SOFT);
            }
            for (int i = 0; i < length; i++) {
                Action action = o.genome.get(stimulus, i);
                boolean obeyed = !o.dead && o.isObeying(stimulus, i);
                tile(pen, action.code, Theme.color(action.rgb), tileX(i), tileY(y, i),
                        obeyed ? 1 : felt ? 0.7 : silent ? 0.2 : 0.4);
                if (obeyed) {
                    pen.setStroke(javafx.scene.paint.Color.WHITE);
                    pen.setLineWidth(2);
                    pen.strokeRoundRect(tileX(i), tileY(y, i), TILE - 1.5, LINE - 3, 5, 5);
                }
            }
            y += lines(length) * LINE + 4;
        }
    }

    private static double tileX(int index) {
        return LABELS + index % PER_LINE * TILE;
    }

    private static double tileY(double y, int index) {
        return y + index / PER_LINE * LINE;
    }

    private static int lines(int length) {
        return Math.max(1, (length + PER_LINE - 1) / PER_LINE);
    }

    private static void tile(GraphicsContext pen, String text, javafx.scene.paint.Color color, double x, double y,
            double strength) {
        // Dark letters on a lit tile, lit letters on a dark one.
        boolean lit = strength > 0.5;
        pen.setGlobalAlpha(lit ? strength : strength / 2);
        pen.setFill(color);
        pen.fillRoundRect(x, y, TILE - 1.5, LINE - 3, 5, 5);
        pen.setGlobalAlpha(lit ? 1 : 2 * strength);
        Theme.write(pen, text, x + (text.length() == 1 ? 6 : 2.5), y + 11.5, Theme.CODE, lit ? Theme.PANEL : color);
        pen.setGlobalAlpha(1);
    }

    /** What it is, in words. */
    static String describe(Genome genome) {
        if (genome.isCarnivore()) {
            return genome.isHunter() ? "Hunter" : genome.count(Action.ATTACK) > 0 ? "Scavenger that attacks" : "Scavenger";
        }
        Food pasture = genome.getPasture();
        return genome.getDiet(pasture.ordinal()) < 0.6f * (1 - genome.getMeat()) ? "Herbivore of any plant"
                : "Herbivore of " + pasture.name().toLowerCase(Locale.ROOT);
    }

    // ---- Everybody --------------------------------------------------------------------------

    /** The average chain of each stimulus, herbivores above and carnivores below. */
    private static void showAverages(GraphicsContext pen, Simulation simulation, Set<Trait> traits) {
        double[][][] genes = new double[2][Stimulus.COUNT][Action.COUNT];
        double[][] diet = new double[2][Food.COUNT];
        int[] heads = new int[2];
        for (Organism o : simulation.getOrganisms()) {
            if (!Trait.isInAny(traits, o.genome)) {
                continue;
            }
            int kind = o.genome.isCarnivore() ? 1 : 0;
            heads[kind]++;
            for (Food food : Food.ALL) {
                diet[kind][food.ordinal()] += o.genome.getDiet(food.ordinal());
            }
            for (Stimulus stimulus : Stimulus.ALL) {
                double[] sums = genes[kind][stimulus.ordinal()];
                for (int i = 0; i < o.genome.getLength(stimulus); i++) {
                    sums[o.genome.get(stimulus, i).ordinal()]++;
                }
            }
        }
        double longest = 1;
        for (int kind = 0; kind < 2; kind++) {
            for (double[] sums : genes[kind]) {
                longest = Math.max(longest, java.util.Arrays.stream(sums).sum() / Math.max(1, heads[kind]));
            }
        }
        Theme.write(pen, "Average genome", 0, 14, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, String.format(Locale.ROOT, "the longest bar is %.1f genes", longest), 188, 14, Theme.SMALL, Theme.SOFT);
        mark(pen, 0, 4, 22);
        Theme.write(pen, "herbivores", 10, 31, Theme.SMALL, Theme.SOFT);
        mark(pen, 1, 84, 22);
        Theme.write(pen, "carnivores", 90, 31, Theme.SMALL, Theme.SOFT);

        String who = traits.size() == 1 ? traits.iterator().next().label.toLowerCase(Locale.ROOT) : "chosen bacteria";
        Theme.write(pen, traits.isEmpty() ? "choose a box above" : String.format(Locale.ROOT, "of %,d %s", heads[0] + heads[1], who),
                188, 31, Theme.SMALL, Theme.TEXT);

        double y = 42;
        Theme.write(pen, "diet", 0, y + 15, Theme.SMALL, Theme.SOFT);
        for (int kind = 0; kind < 2; kind++) {
            stack(pen, diet[kind], heads[kind], WIDTH - LABELS, y + 11 * kind, kind, Food.ALL.length);
        }
        y += 40;
        double unit = (WIDTH - LABELS) / longest;
        for (Stimulus stimulus : Stimulus.ALL) {
            Theme.write(pen, stimulus.label, 0, y + 15, Theme.SMALL, Theme.SOFT);
            for (int kind = 0; kind < 2; kind++) {
                pen.setGlobalAlpha((stimulus == Stimulus.BODY ? kind == 0 : stimulus.isFeltBy(kind == 1)) ? 1 : 0.35);
                stack(pen, genes[kind][stimulus.ordinal()], heads[kind], unit, y + 11 * kind, kind, 0);
                pen.setGlobalAlpha(1);
            }
            y += 34;
        }
        String[] lines = { "Click a bacterium to follow it and see its genes at work; x1/8 helps.",
                "Wheel: zoom.  Drag: move.  Double click: the whole world.",
                "Boxes above: click for curve and genes, point to see only those.",
                "Space: pause.  Right arrow: one tick.  1 2: colours.  M: meteorite." };
        for (int i = 0; i < lines.length; i++) {
            Theme.write(pen, lines[i], 0, y + 24 + 17 * i, Theme.SMALL, Theme.SOFT);
        }
    }

    private static void mark(GraphicsContext pen, int kind, double x, double y) {
        pen.setFill(Theme.color(kind == 0 ? Food.GREEN.rgb : Food.MEAT.rgb));
        pen.fillRect(x - 4, y, 3, 10);
    }

    /** A bar of averages one after another, coloured as foods or, if there are none, as actions. */
    private static void stack(GraphicsContext pen, double[] sums, int heads, double unit, double y, int kind,
            int foods) {
        if (heads == 0) {
            return;
        }
        mark(pen, kind, LABELS, y);
        double x = LABELS;
        for (int i = 0; i < sums.length; i++) {
            double part = sums[i] / heads * unit;
            pen.setFill(Theme.color(foods > 0 ? Food.ALL[i].rgb : Action.ALL[i].rgb));
            pen.fillRect(x, y, Math.max(0, part - 0.5), 10);
            x += part;
        }
    }
}
