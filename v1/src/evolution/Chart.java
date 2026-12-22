package evolution;

import java.util.Locale;
import java.util.function.ToIntFunction;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

/** Ten series, one column of the plot per sample; the tops never move, so points stay put. */
final class Chart extends VBox {
    private static final int SAMPLE_TICKS = 60;
    private static final int WIDTH = 324;
    private static final int PLOT_HEIGHT = 330;
    private static final int LINE = 14;
    private static final int BACTERIA_TOP = 2000;
    private static final int FOOD_TOP = 80000;
    private static final Font FONT = Font.font("Monospaced", 11);
    private static final Color OFF = color(Palette.DIMGRAY);

    private enum Series {
        YELLOWS("yellow", Palette.YELLOW, true, false, world -> world.getCensus(Genome.YELLOW_GENE)),
        GREENS("green", Palette.LIME, true, false, world -> world.getCensus(Genome.GREEN_GENE)),
        BLUES("blue", Palette.LIGHTSKYBLUE, true, false, world -> world.getCensus(Genome.BLUE_GENE)),
        SCAVENGERS("scavengers", Palette.SADDLEBROWN, true, true,
                world -> world.getCensus(Simulation.CARNIVORES) - world.getCensus(Simulation.PREDATORS)),
        HERBIVORES("herbivores", Palette.WHITE, true, true, world -> world.getCensus(Simulation.HERBIVORES)),
        PREDATORS("predators", Palette.RED, true, false, world -> world.getCensus(Simulation.PREDATORS)),
        YELLOW_PLANTS("yellow plants", Palette.DARKGOLDENROD, false, false,
                world -> world.getGrid().getPlantCells(Genome.YELLOW_GENE)),
        GREEN_PLANTS("green plants", Palette.LIGHTGREEN, false, false,
                world -> world.getGrid().getPlantCells(Genome.GREEN_GENE)),
        BLUE_PLANTS("blue plants", Palette.PURPLE, false, false,
                world -> world.getGrid().getPlantCells(Genome.BLUE_GENE)),
        MEAT("meat", Palette.PINK, false, true, world -> world.getGrid().getMeatCells());

        private final String label;
        private final Color color;
        private final boolean bacteria;
        private final boolean shown;
        private final ToIntFunction<Simulation> value;

        Series(String label, Palette color, boolean bacteria, boolean shown, ToIntFunction<Simulation> value) {
            this.label = label;
            this.color = color(color);
            this.bacteria = bacteria;
            this.shown = shown;
            this.value = value;
        }

        private int top() {
            return bacteria ? BACTERIA_TOP : FOOD_TOP;
        }
    }

    private static final Series[] ALL = Series.values();

    private final Canvas canvas = new Canvas(WIDTH, PLOT_HEIGHT + 6 + LINE * ALL.length);
    private final CheckBox[] checks = new CheckBox[ALL.length];
    /** A ring of samples, as many as columns; the next one goes at (samples % WIDTH). */
    private final int[][] ring = new int[ALL.length][WIDTH];
    private final int[] current = new int[ALL.length];
    private int bacteria;
    private int food;
    private int samples;

    Chart() {
        super(6);
        FlowPane switches = new FlowPane(8, 4);
        for (Series series : ALL) {
            CheckBox check = new CheckBox(series.label);
            check.setSelected(series.shown);
            check.setStyle("-fx-font-size: 10px;");
            check.setOnAction(event -> draw());
            checks[series.ordinal()] = check;
            switches.getChildren().add(check);
        }
        getChildren().addAll(canvas, switches);
    }

    private static Color color(Palette color) {
        int rgb = color.getRgb();
        return Color.rgb(rgb >> 16, rgb >> 8 & 0xFF, rgb & 0xFF);
    }

    /** Forgets the past and takes the first sample of a new world. */
    void clear(Simulation world) {
        samples = 0;
        take(world);
    }

    /** To be called after every tick; it only looks at the world once per second of it. */
    void sample(Simulation world) {
        if (world.getTick() % SAMPLE_TICKS == 0) {
            take(world);
        }
    }

    private void take(Simulation world) {
        for (Series series : ALL) {
            int value = series.value.applyAsInt(world);
            current[series.ordinal()] = value;
            ring[series.ordinal()][samples % WIDTH] = value;
        }
        samples++;
        bacteria = world.getOrganisms().size();
        food = world.getGrid().getPlantCells() + world.getGrid().getMeatCells();
        draw();
    }

    private void draw() {
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.setFill(Color.BLACK);
        pen.fillRect(0, 0, WIDTH, canvas.getHeight());
        pen.setStroke(OFF);
        pen.strokeLine(0, PLOT_HEIGHT + 2.5, WIDTH, PLOT_HEIGHT + 2.5);
        pen.setFont(FONT);
        for (Series series : ALL) {
            boolean on = checks[series.ordinal()].isSelected();
            if (on) {
                drawSeries(pen, series);
            }
            drawLegend(pen, series, on);
        }
    }

    private void drawSeries(GraphicsContext pen, Series series) {
        int[] values = ring[series.ordinal()];
        int columns = Math.min(samples, WIDTH);
        int oldest = samples - columns;
        pen.setStroke(series.color);
        pen.setFill(series.color);
        double before = 0;
        for (int column = 0; column < columns; column++) {
            double y = height(values[(oldest + column) % WIDTH], series.top());
            pen.fillRect(column, y - 0.5, 1, 1);
            if (column > 0) {
                pen.strokeLine(column - 0.5, before, column + 0.5, y);
            }
            before = y;
        }
    }

    /** The centre of a whole pixel, so that the line is not smeared over two. */
    private static double height(int value, int top) {
        long up = Math.round(Math.min(1.0, value / (double) top) * (PLOT_HEIGHT - 1));
        return PLOT_HEIGHT - 1 - up + 0.5;
    }

    private void drawLegend(GraphicsContext pen, Series series, boolean on) {
        int value = current[series.ordinal()];
        int family = series.bacteria ? bacteria : food;
        double y = PLOT_HEIGHT + 6 + LINE * series.ordinal();
        pen.setFill(on ? series.color : OFF);
        pen.fillRect(4, y + 3, 8, 8);
        pen.setFill(on ? Color.LIGHTGRAY : OFF);
        pen.fillText(String.format(Locale.ROOT, "%-13s %6d / %5d %3d%%", series.label, value, series.top(),
                family == 0 ? 0 : Math.round(100f * value / family)), 18, y + 11);
    }
}
