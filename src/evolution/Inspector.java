package evolution;

import java.nio.IntBuffer;
import java.util.Locale;
import java.util.Set;
import evolution.Genome.Action;
import evolution.Genome.Stimulus;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;

/** The chains of genes: those of one bacterium, lit as they are run, or the average of everybody. */
final class Inspector extends Pane {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int HEIGHT = 540;
    private static final int FACE_WIDTH = 128;
    private static final int FACE_HEIGHT = 56;
    private static final int LABELS = 50;
    private static final int PER_LINE = 15;
    private static final double TILE = (WIDTH - LABELS) / (double) PER_LINE;
    private static final int LINE = 18;
    private static final int LEGEND = HEIGHT - 50;

    private static final Action[] ACTIONS = Action.values();
    private static final Stimulus[] STIMULI = Stimulus.values();
    /** In the order of the actions. */
    private static final int[] ACTION_COLORS = { 0x5ED0A8, 0xF0957B, 0x58B4E8, 0xA9B6DA, 0x8093C4, 0xF2C14E, 0xF0524F,
            0xE58AC8, 0xE8E4D8 };
    private static final int HERBIVORE_COLOR = 0x4FC35A;
    private static final int CARNIVORE_COLOR = 0xF0524F;
    private static final byte[] PLANTS = Genome.Alphabet.PLANTS;
    private static final int[] PLANT_COLORS = { 0xE8B93A, 0x4FC35A, 0x4C8DFF };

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
    void show(Organism chosen, World world, Set<Trait> traits) {
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, WIDTH, HEIGHT);
        if (chosen != null) {
            showOne(pen, chosen, world.getTick());
        } else {
            showAverages(pen, world, traits);
        }
        for (Action action : ACTIONS) {
            double x = action.ordinal() % 4 * 88;
            double y = LEGEND + action.ordinal() / 4 * LINE;
            tile(pen, action.getCode(), Theme.color(ACTION_COLORS[action.ordinal()]), x, y, 1);
            Theme.write(pen, name(action), x + TILE + 4, y + 11.5, Theme.SMALL, Theme.SOFT);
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
        Theme.write(pen, describe(o), x, 14, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, String.format(Locale.ROOT, "#%d, generation %d, %d genes", o.getId(), o.generation,
                o.getGenome().size()), x, 30, Theme.SMALL, Theme.SOFT);
        String children = o.children + (o.children == 1 ? " child" : " children");
        Theme.write(pen, o.dead ? "dead, left " + children
                : String.format(Locale.ROOT, "%,d ticks old, %s", tick - o.born, children), x, 45, Theme.SMALL,
                o.dead ? Theme.REPEL : Theme.SOFT);

        Theme.write(pen, "energy", 0, 73, Theme.SMALL, Theme.SOFT);
        pen.setFill(Theme.TRACK);
        pen.fillRect(LABELS, 66, WIDTH - LABELS, 7);
        pen.setFill(Theme.TEXT);
        pen.fillRect(LABELS, 66, (WIDTH - LABELS) * o.getFullness(), 7);

        double y = 84;
        y = foods(pen, "plants", o.getGenome().plants(), y);
        y = foods(pen, "meat", o.getGenome().carnivores(), y) + 6;
        Theme.write(pen, "When it feels...", 0, y + 4, Theme.HEAD, Theme.TEXT);
        y += 12;
        for (Stimulus stimulus : STIMULI) {
            // The chains of what it feels now are lit; the gene it is running, brighter still.
            // Spikes are of no use to a carnivore, nor an attack to a herbivore.
            Chromosome chain = o.getGenome().chromosomes()[stimulus.ordinal()];
            int length = chain.size();
            boolean silent = stimulus == Stimulus.BODY && isCarnivore(o);
            boolean felt = !o.dead && (o.feels(stimulus) || stimulus == Stimulus.BODY && length > 0 && !silent);
            if (y > LEGEND - LINE) {
                break;
            }
            Theme.write(pen, name(stimulus), 0, y + 12, felt ? Theme.HEAD : Theme.SMALL,
                    felt ? Theme.TEXT : Theme.SOFT);
            if (length == 0) {
                Theme.write(pen, "-", LABELS + 2, y + 12, Theme.SMALL, Theme.SOFT);
            }
            // A chain has no longest: what does not fit above the legend is not drawn.
            for (int i = 0; i < length && tileY(y, i) < LEGEND - LINE + 4; i++) {
                Action action = chain.get(i);
                boolean obeyed = !o.dead && o.isObeying(stimulus, i);
                tile(pen, action.getCode(), Theme.color(ACTION_COLORS[action.ordinal()]), tileX(i), tileY(y, i),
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

    /** A chain of foods, one tile for each gene; says where the next one goes. */
    private static double foods(GraphicsContext pen, String label, byte[] genes, double y) {
        Theme.write(pen, label, 0, y + 12, Theme.SMALL, Theme.SOFT);
        for (int i = 0; i < genes.length; i++) {
            // No plant has the number of the genes of the other chain.
            int plant = placeOf(genes[i]);
            String letter = plant >= 0 ? "YGB".substring(plant, plant + 1) : genes[i] == Genome.Alphabet.CARNIVORE ? "C" : "H";
            int color = plant >= 0 ? PLANT_COLORS[plant] : genes[i] == Genome.Alphabet.CARNIVORE ? CARNIVORE_COLOR : 0x6B7386;
            tile(pen, letter, Theme.color(color), tileX(i), tileY(y, i), 1);
        }
        return y + lines(genes.length) * LINE + 2;
    }

    private static int placeOf(byte gene) {
        for (int i = 0; i < PLANTS.length; i++) {
            if (PLANTS[i] == gene) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isCarnivore(Organism o) {
        return o.getGenome().getCarnivore() >= Simulation.CARNIVORE_SHARE;
    }

    /** Short enough to fit beside its genes. */
    private static String name(Stimulus stimulus) {
        return switch (stimulus) {
            case PLANT -> "any plant";
            case BACTERIUM -> "mate";
            case HERBIVORE -> "herbiv.";
            case NONE -> "nothing";
            default -> stimulus.name().toLowerCase(Locale.ROOT);
        };
    }

    private static String name(Action action) {
        return action.name().toLowerCase(Locale.ROOT).replace('_', ' ');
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
    private static String describe(Organism o) {
        if (isCarnivore(o)) {
            return String.format(Locale.ROOT, "%s, %.0f%% carnivore", o.isPredator() ? "Predator" : "Scavenger",
                    100 * o.getGenome().getCarnivore());
        }
        return "Herbivore, mostly " + new String[] { "yellow", "green", "blue" }[Simulation.fittest(o.getGenome())];
    }

    // ---- Everybody --------------------------------------------------------------------------

    /** The average chain of each stimulus, herbivores above and carnivores below. */
    private static void showAverages(GraphicsContext pen, World world, Set<Trait> traits) {
        double[][][] genes = new double[2][STIMULI.length][ACTIONS.length];
        double[][] diet = new double[2][4];
        int[] heads = new int[2];
        for (Organism o : world.getBacteria()) {
            if (!Trait.isInAny(traits, o)) {
                continue;
            }
            Genome genome = o.getGenome();
            int kind = isCarnivore(o) ? 1 : 0;
            heads[kind]++;
            for (int i = 0; i < PLANTS.length; i++) {
                diet[kind][i] += genome.affinity(PLANTS[i]);
            }
            diet[kind][3] += genome.getCarnivore();
            for (Stimulus stimulus : STIMULI) {
                Chromosome chain = genome.chromosomes()[stimulus.ordinal()];
                for (int i = 0; i < chain.size(); i++) {
                    genes[kind][stimulus.ordinal()][chain.get(i).ordinal()]++;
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
            stack(pen, diet[kind], heads[kind], WIDTH - LABELS, y + 11 * kind, kind, true);
        }
        y += 34;
        double unit = (WIDTH - LABELS) / longest;
        for (Stimulus stimulus : STIMULI) {
            Theme.write(pen, name(stimulus), 0, y + 15, Theme.SMALL, Theme.SOFT);
            for (int kind = 0; kind < 2; kind++) {
                pen.setGlobalAlpha(stimulus == Stimulus.BODY && kind == 1 ? 0.35 : 1);
                stack(pen, genes[kind][stimulus.ordinal()], heads[kind], unit, y + 11 * kind, kind, false);
                pen.setGlobalAlpha(1);
            }
            y += 30;
        }
        String[] lines = { "Click a bacterium to follow it and see its genes at work; x1/8 helps.",
                "Wheel: zoom.  Drag: move.  Double click: the whole world.",
                "Boxes above: click for curve and genes, point to see only those.",
                "Space: pause.  Right arrow: one tick.  1 2: colours.  M: meteorite." };
        for (int i = 0; i < lines.length; i++) {
            Theme.write(pen, lines[i], 0, y + 18 + 16 * i, Theme.SMALL, Theme.SOFT);
        }
    }

    private static void mark(GraphicsContext pen, int kind, double x, double y) {
        pen.setFill(Theme.color(kind == 0 ? HERBIVORE_COLOR : CARNIVORE_COLOR));
        pen.fillRect(x - 4, y, 3, 10);
    }

    /** A bar of averages one after another, coloured as foods or as actions. */
    private static void stack(GraphicsContext pen, double[] sums, int heads, double unit, double y, int kind,
            boolean foods) {
        if (heads == 0) {
            return;
        }
        mark(pen, kind, LABELS, y);
        double x = LABELS;
        for (int i = 0; i < sums.length; i++) {
            double part = sums[i] / heads * unit;
            pen.setFill(Theme.color(!foods ? ACTION_COLORS[i] : i < PLANTS.length ? PLANT_COLORS[i] : CARNIVORE_COLOR));
            pen.fillRect(x, y, Math.max(0, part - 0.5), 10);
            x += part;
        }
    }
}
