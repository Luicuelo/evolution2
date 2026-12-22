package evolution;

import java.nio.IntBuffer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.VBox;

/** The state of the world: head counts, the tree of life, the main species and the matter. */
final class Dashboard extends VBox {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int TREE_HEIGHT = 170;
    private static final int ROWS = 7;
    private static final int ROW = 21;
    private static final int LIST_TOP = 22;

    private final Canvas header = new Canvas(WIDTH, 78);
    private final Canvas list = new Canvas(WIDTH, LIST_TOP + ROWS * ROW + 44);
    private final int[] tree = new int[WIDTH * TREE_HEIGHT];
    private final PixelBuffer<IntBuffer> buffer = new PixelBuffer<>(WIDTH, TREE_HEIGHT, IntBuffer.wrap(tree),
            PixelFormat.getIntArgbPreInstance());
    private int[] owners = {};
    private List<Species> shown = List.of();
    private Simulation simulation;

    Dashboard(Consumer<Species> onPick) {
        super(4);
        ImageView picture = new ImageView(new WritableImage(buffer));
        picture.setOnMousePressed(event -> {
            int pixel = (int) event.getY() * WIDTH + (int) event.getX();
            int id = pixel >= 0 && pixel < owners.length ? owners[pixel] : -1;
            onPick.accept(id < 0 ? null : simulation.getSpecies().get(id));
        });
        list.setOnMousePressed(event -> {
            int row = (int) Math.floor((event.getY() - LIST_TOP) / ROW);
            onPick.accept(row >= 0 && row < shown.size() ? shown.get(row) : null);
        });
        getChildren().addAll(header, picture, list);
    }

    void showTree(Simulation simulation, History history, Species highlight) {
        owners = history.paint(tree, WIDTH, TREE_HEIGHT, simulation.getSpecies(), highlight, 0x0B0D13);
        buffer.updateBuffer(pixels -> null);
    }

    void show(Simulation simulation, Species highlight) {
        this.simulation = simulation;
        drawHeader(simulation);
        drawList(simulation, highlight);
    }

    private void drawHeader(Simulation simulation) {
        int[] census = new int[Food.COUNT];
        for (Organism o : simulation.getOrganisms()) {
            census[o.genome.getFavourite().ordinal()]++;
        }
        GraphicsContext pen = header.getGraphicsContext2D();
        clear(pen, header);
        int living = simulation.getOrganisms().size();
        Theme.write(pen, String.format(Locale.ROOT, "%,d", living), 0, 20, Theme.BIG, Theme.TEXT);
        Theme.write(pen, "bacteria", 0, 35, Theme.SMALL, Theme.SOFT);
        long common = simulation.getLivingSpecies().stream().filter(s -> s.living >= 10).count();
        Theme.write(pen, Long.toString(common), 92, 20, Theme.BIG, Theme.TEXT);
        Theme.write(pen, "species of 10 or more", 92, 35, Theme.SMALL, Theme.SOFT);
        Theme.write(pen, String.format(Locale.ROOT, "%,d", simulation.getTick()), 236, 20, Theme.BIG, Theme.TEXT);
        Theme.write(pen, "ticks", 236, 35, Theme.SMALL, Theme.SOFT);
        double x = 0;
        String[] names = { "yellow", "green", "blue", "meat" };
        for (Food food : Food.ALL) {
            double part = living == 0 ? 0 : (double) census[food.ordinal()] / living * WIDTH;
            pen.setFill(Theme.color(food.rgb));
            pen.fillRect(x, 45, part, 8);
            x += part;
            double column = food.ordinal() * WIDTH / 4.0;
            pen.fillOval(column, 62, 7, 7);
            Theme.write(pen, names[food.ordinal()] + " " + census[food.ordinal()], column + 11, 70, Theme.SMALL,
                    Theme.SOFT);
        }
    }

    private void drawList(Simulation simulation, Species highlight) {
        shown = simulation.getLivingSpecies().stream()
                .sorted(Comparator.comparingInt((Species s) -> -s.living).thenComparingInt(s -> s.id))
                .limit(ROWS).toList();
        GraphicsContext pen = list.getGraphicsContext2D();
        clear(pen, list);
        pen.setTextBaseline(VPos.BASELINE);
        Theme.write(pen, "Main species", 0, 14, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, "diet", 212, 14, Theme.SMALL, Theme.SOFT);
        Theme.write(pen, "alive", 306, 14, Theme.SMALL, Theme.SOFT);
        for (int i = 0; i < shown.size(); i++) {
            Species s = shown.get(i);
            double y = LIST_TOP + i * ROW;
            if (s == highlight) {
                pen.setFill(Theme.TRACK);
                pen.fillRoundRect(0, y, WIDTH, ROW - 1, 6, 6);
            }
            pen.setFill(Theme.color(s.rgb));
            pen.fillRoundRect(4, y + 5, 10, 10, 4, 4);
            Theme.write(pen, s.name, 21, y + 14, Theme.NAME, Theme.TEXT);
            Theme.drawDiet(pen, s.founder, 212, y + 7, 84, 6);
            Theme.write(pen, Integer.toString(s.living), 308, y + 14, Theme.BODY, Theme.TEXT);
        }
        drawMatter(pen, simulation, LIST_TOP + ROWS * ROW + 8);
    }

    /** Where all the matter of the world is; the whole never changes. */
    private void drawMatter(GraphicsContext pen, Simulation simulation, double y) {
        double soil = simulation.world.getTotalSoil();
        double plants = 0;
        for (int i = 0; i < Food.PLANTS; i++) {
            plants += simulation.world.getTotal(Food.ALL[i]);
        }
        double meat = simulation.world.getTotal(Food.MEAT);
        double living = simulation.getLivingMatter();
        double total = soil + plants + meat + living;
        double[] parts = { soil, plants, living, meat };
        String[] names = { "soil", "plants", "living", "dead" };
        int[] colors = { 0x6B5848, 0x4F9E58, 0xE6E8EE, 0xA8323E };
        double x = 0;
        for (int i = 0; i < parts.length; i++) {
            double share = parts[i] / total;
            pen.setFill(Theme.color(colors[i]));
            pen.fillRect(x, y, share * WIDTH, 8);
            x += share * WIDTH;
            double column = i * WIDTH / 4.0;
            pen.fillOval(column, y + 17, 7, 7);
            Theme.write(pen, String.format(Locale.ROOT, "%s %.1f%%", names[i], 100 * share), column + 11, y + 25,
                    Theme.SMALL, Theme.SOFT);
        }
    }

    private static void clear(GraphicsContext pen, Canvas canvas) {
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
    }
}
