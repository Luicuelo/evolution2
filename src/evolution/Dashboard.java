package evolution;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/**
 * The state of the world: how many there are of each way of life, the story of those chosen, and what covers the ground.
 * A click on one puts or takes its curve and its genes; the mouse over it shows its genes alone, and lights up its
 * bacteria in the world.
 */
final class Dashboard extends Canvas {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int HEIGHT = 284;

    private static final int COLUMNS = 3;
    private static final int BOXES = 46;
    private static final int BOX_WIDTH = 112;
    private static final int BOX_HEIGHT = 34;
    private static final int GAP = 4;
    private static final int CURVES = BOXES + 3 * (BOX_HEIGHT + GAP);

    private final Consumer<Trait> onChange;
    /** Those whose curve is drawn. */
    private final Set<Trait> chosen = EnumSet.of(Trait.HERBIVORE, Trait.SCAVENGER, Trait.PREDATOR);
    private Trait pointed;

    Dashboard(Consumer<Trait> onChange) {
        super(WIDTH, HEIGHT);
        this.onChange = onChange;
        setOnMouseMoved(event -> point(find(event.getX(), event.getY())));
        setOnMouseExited(event -> point(null));
        setOnMouseClicked(event -> {
            Trait trait = find(event.getX(), event.getY());
            if (trait != null) {
                if (!chosen.remove(trait)) {
                    chosen.add(trait);
                }
                onChange.accept(pointed);
            }
        });
    }

    /** Whose genes are to be shown: the one under the mouse or, with none, all those chosen. */
    Set<Trait> getShown() {
        return pointed == null ? chosen : EnumSet.of(pointed);
    }

    /** The trait whose box is at a place, or null. */
    private static Trait find(double x, double y) {
        int column = (int) (x / (BOX_WIDTH + GAP));
        int row = (int) Math.floor((y - BOXES) / (BOX_HEIGHT + GAP));
        int index = row * COLUMNS + column;
        return x < 0 || column >= COLUMNS || row < 0 || index >= Trait.COUNT ? null : Trait.ALL[index];
    }

    private void point(Trait trait) {
        if (trait != pointed) {
            pointed = trait;
            setCursor(trait == null ? Cursor.DEFAULT : Cursor.HAND);
            onChange.accept(trait);
        }
    }

    void show(World world, History history) {
        GraphicsContext pen = getGraphicsContext2D();
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, WIDTH, HEIGHT);
        long genes = 0;
        for (Organism o : world.getBacteria()) {
            genes += o.getGenome().size();
        }
        int living = world.getBacteria().size();
        number(pen, String.format(Locale.ROOT, "%,d", world.getTick()), "ticks", 0);
        number(pen, String.format(Locale.ROOT, "%,d", living), living == 0 ? "all dead" : "bacteria", 122);
        number(pen, String.format(Locale.ROOT, "%.1f", living == 0 ? 0 : genes / (double) living),
                "genes in each", 232);

        int[] counts = Trait.count(world);
        for (Trait trait : Trait.ALL) {
            box(pen, trait, counts[trait.ordinal()], living);
        }
        history.draw(pen, chosen, 0, CURVES, WIDTH, 242 - CURVES);
        int peak = chosen.stream().mapToInt(history::getPeak).max().orElse(0);
        Theme.write(pen, chosen.isEmpty() ? "click a box to see its story" : String.format(Locale.ROOT, "peak %,d", peak),
                5, CURVES + 13, Theme.SMALL, Theme.SOFT);
        ground(pen, world.cells, 250);
    }

    private static void number(GraphicsContext pen, String value, String label, double x) {
        Theme.write(pen, value, x, 20, Theme.BIG, Theme.TEXT);
        Theme.write(pen, label, x, 35, Theme.SMALL, Theme.SOFT);
    }

    private void box(GraphicsContext pen, Trait trait, int count, int living) {
        double x = trait.ordinal() % COLUMNS * (BOX_WIDTH + GAP);
        double y = BOXES + trait.ordinal() / COLUMNS * (BOX_HEIGHT + GAP);
        boolean on = chosen.contains(trait);
        pen.setFill(on || trait == pointed ? Theme.TRACK : Theme.WELL);
        pen.fillRoundRect(x, y, BOX_WIDTH, BOX_HEIGHT, 6, 6);
        pen.setGlobalAlpha(on ? 1 : 0.35);
        pen.setFill(Theme.color(trait.rgb));
        pen.fillRoundRect(x, y, 4, BOX_HEIGHT, 4, 4);
        pen.setGlobalAlpha(1);
        Theme.write(pen, trait.label, x + 10, y + 13, Theme.SMALL, on ? Theme.TEXT : Theme.SOFT);
        Theme.write(pen, String.format(Locale.ROOT, "%,d", count), x + 10, y + 28, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, String.format(Locale.ROOT, "%.0f%%", 100.0 * count / Math.max(1, living)), x + 78, y + 28,
                Theme.SMALL, Theme.SOFT);
    }

    /** The part of the cells that holds each plant or meat. A cell may hold a plant and meat. */
    private static void ground(GraphicsContext pen, CellGrid cells, double y) {
        double total = (double) cells.columns() * cells.rows();
        double[] parts = { cells.plants(CellGrid.YELLOW), cells.plants(CellGrid.GREEN), cells.plants(CellGrid.BLUE),
                cells.meatCells() };
        String[] names = { "yellow", "green", "blue", "meat" };
        int[] colors = new int[] { 0xB8860B, 0x1E8C1E, 0x3A3AD0, 0xFFC0CB };
        pen.setFill(Theme.TRACK);
        pen.fillRect(0, y, WIDTH, 8);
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
}
