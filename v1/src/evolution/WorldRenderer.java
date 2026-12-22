package evolution;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/** The world on screen, its toolbar and the column of tools; it owns the clock and the seed. */
final class WorldRenderer extends BorderPane {
    static final int COLUMN_WIDTH = 340;
    /** Side of the inspection square, in cells. */
    private static final int SQUARE_CELLS = 10;
    private static final int FLAGELLUM_TICKS = 6;

    private final int worldWidth;
    private final int worldHeight;
    private final int cellSize;

    private long seed;
    private Simulation simulation;
    private PixelBuffer<ByteBuffer> buffer;

    private final FrameTimer frames = new FrameTimer();
    private final AnimationTimer clock = new AnimationTimer() {
        @Override
        public void handle(long now) {
            int ticks = frames.pulse(now);
            if (running && ticks > 0) {
                run(ticks);
            }
        }
    };
    private boolean running;

    private final ImageView view = new ImageView();
    private final Rectangle square = new Rectangle();
    private int squareX;
    private int squareY;

    private final Button start = new Button("Start");
    private final Button iterate = new Button("Iterate");
    private final Label seedLabel = new Label();
    private final Label tickLabel = new Label();

    private final Chart chart = new Chart();
    private final Inspector inspector = new Inspector();
    private final Averages averages = new Averages();

    WorldRenderer(int width, int height, int cellSize) {
        worldWidth = width;
        worldHeight = height;
        this.cellSize = cellSize;

        square.setFill(Color.TRANSPARENT);
        square.setStroke(Color.WHITE);
        square.setMouseTransparent(true);
        square.setVisible(false);
        square.setWidth(SQUARE_CELLS * cellSize);
        square.setHeight(SQUARE_CELLS * cellSize);
        Pane world = new Pane(view, square);
        world.setMinSize(width, height);
        world.setMaxSize(width, height);
        world.setOnMousePressed(this::mark);
        world.setOnMouseDragged(this::mark);

        inspector.setVisible(false);
        StackPane tool = new StackPane(chart, inspector);
        VBox.setVgrow(tool, Priority.ALWAYS);
        VBox column = new VBox(8, tool, averages);
        column.setPadding(new Insets(8));
        column.setMinWidth(COLUMN_WIDTH);
        column.setMaxWidth(COLUMN_WIDTH);

        setTop(createToolbar());
        setCenter(world);
        setRight(column);
        averages.setOnChange(() -> averages.show(simulation));

        restart(new Random().nextLong());
        setRunning(true);
        clock.start();
    }

    private HBox createToolbar() {
        Button restart = new Button("Restart");
        Button copy = new Button("Copy");
        Button paste = new Button("Paste");
        start.setMinWidth(60);
        start.setOnAction(event -> setRunning(!running));
        iterate.setOnAction(event -> run(1));
        restart.setOnAction(event -> restart(new Random().nextLong()));
        copy.setOnAction(event -> copySeed());
        paste.setOnAction(event -> pasteSeed());
        HBox toolbar = new HBox(8, start, iterate, restart, copy, paste, seedLabel, tickLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(6, 8, 6, 8));
        return toolbar;
    }

    // ---- The clock --------------------------------------------------------------------------

    private void setRunning(boolean running) {
        this.running = running;
        start.setText(running ? "Pause" : "Start");
        iterate.setDisable(running);
        if (running) {
            hideSquare();
        }
        frames.reset();
    }

    private void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            simulation.tick();
            chart.sample(simulation);
        }
        refresh();
    }

    private void restart(long seed) {
        this.seed = seed;
        CellGrid grid = new CellGrid(worldWidth, worldHeight, cellSize);
        simulation = new Simulation(grid, new Random(seed));
        int width = grid.getWidth() * cellSize;
        int height = grid.getHeight() * cellSize;
        buffer = new PixelBuffer<>(width, height, ByteBuffer.wrap(grid.getPixels()),
                PixelFormat.getByteBgraPreInstance());
        view.setImage(new WritableImage(buffer));
        seedLabel.setText("Seed " + seed);
        hideSquare();
        chart.clear(simulation);
        refresh();
    }

    private void refresh() {
        simulation.getGrid().paint((int) (simulation.getTick() / FLAGELLUM_TICKS));
        buffer.updateBuffer(pixels -> null);
        tickLabel.setText("Tick " + simulation.getTick());
        averages.show(simulation);
        if (square.isVisible()) {
            inspect();
        }
    }

    // ---- The seed ---------------------------------------------------------------------------

    private void copySeed() {
        ClipboardContent content = new ClipboardContent();
        content.putString(Long.toString(seed));
        Clipboard.getSystemClipboard().setContent(content);
    }

    private void pasteSeed() {
        String text = Clipboard.getSystemClipboard().getString();
        try {
            restart(Long.parseLong(text == null ? "" : text.trim()));
        } catch (NumberFormatException notANumber) {
            System.err.println("The clipboard does not hold a seed");
        }
    }

    // ---- The inspection square --------------------------------------------------------------

    private void mark(MouseEvent event) {
        if (event.getButton() == MouseButton.SECONDARY) {
            hideSquare();
        } else if (event.getButton() == MouseButton.PRIMARY && !running) {
            CellGrid grid = simulation.getGrid();
            squareX = corner(event.getX(), grid.getWidth());
            squareY = corner(event.getY(), grid.getHeight());
            square.setX(squareX * cellSize);
            square.setY(squareY * cellSize);
            square.setVisible(true);
            chart.setVisible(false);
            inspector.setVisible(true);
            inspect();
        }
    }

    /** The first cell of a square centred on the mouse and kept inside the world. */
    private int corner(double mouse, int cells) {
        int first = (int) Math.floor(mouse / cellSize) - SQUARE_CELLS / 2;
        return Math.max(0, Math.min(cells - SQUARE_CELLS, first));
    }

    private void hideSquare() {
        square.setVisible(false);
        inspector.setVisible(false);
        chart.setVisible(true);
    }

    private void inspect() {
        CellGrid grid = simulation.getGrid();
        List<Organism> inside = new ArrayList<>();
        for (int y = squareY; y < squareY + SQUARE_CELLS; y++) {
            for (int x = squareX; x < squareX + SQUARE_CELLS; x++) {
                for (Organism o = grid.getFirst(grid.index(x, y)); o != null; o = o.next) {
                    inside.add(o);
                }
            }
        }
        inspector.show(inside);
    }
}
