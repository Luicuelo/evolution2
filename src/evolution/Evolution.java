package evolution;

import java.util.Random;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** The window and its clock. An optional parameter gives the seed of the first world. */
public class Evolution extends Application {
    private static final long TICK_NANOS = 1_000_000_000L / 60;
    /** What a frame may spend living, so that the picture never stops to wait for it. */
    private static final long LIFE_NANOS = 11_000_000;
    /** In eighths of a tick per frame. */
    private static final int[] SPEEDS = { 1, 8, 16, 32, 128 };
    private static final float METEORITE = 60;

    private final WorldView view = new WorldView(824, organism -> showPanels());
    private final Dashboard dashboard = new Dashboard(this::highlight);
    private final Inspector inspector = new Inspector();
    private final History history = new History();

    private final Button play = new Button("Pause");
    private final Button step = new Button("Step");
    private final ToggleGroup speeds = new ToggleGroup();
    private final ToggleGroup modes = new ToggleGroup();
    private final Label seedLabel = new Label();
    private final Label rate = new Label();

    private Simulation simulation;
    private long seed;
    private boolean running = true;
    private long last;
    private long owed;
    private int frame;
    /** The tick on the screen, or -1 if what is there no longer holds. */
    private long shownTick = -1;
    private long rateSince;
    private long rateTick;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        VBox side = new VBox(8, dashboard, inspector);
        side.setPadding(new Insets(4, 12, 8, 12));
        BorderPane root = new BorderPane(view, createToolbar(), side, null, null);
        Scene scene = new Scene(root);
        scene.getStylesheets().add(Theme.getStylesheet());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        String wanted = getParameters().getRaw().isEmpty() ? "" : getParameters().getRaw().get(0);
        if (!restart(wanted)) {
            restart(new Random().nextLong());
        }
        stage.setTitle("Evolution 2");
        stage.setScene(scene);
        stage.show();
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                pulse(now);
            }
        }.start();
    }

    private Node createToolbar() {
        Button restart = new Button("New world");
        Button copy = new Button("Copy seed");
        Button paste = new Button("Paste seed");
        Button meteorite = new Button("Meteorite");
        play.setMinWidth(62);
        play.setOnAction(event -> setRunning(!running));
        step.setDisable(true);
        step.setOnAction(event -> step());
        restart.setOnAction(event -> restart(new Random().nextLong()));
        meteorite.setOnAction(event -> meteorite());
        copy.setOnAction(event -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(Long.toString(seed));
            Clipboard.getSystemClipboard().setContent(content);
        });
        paste.setOnAction(event -> {
            String text = Clipboard.getSystemClipboard().getString();
            if (!restart(text == null ? "" : text.trim())) {
                rate.setText("The clipboard does not hold a seed");
            }
        });
        HBox toolbar = new HBox(6, play, step, gap());
        for (int speed : SPEEDS) {
            toolbar.getChildren().add(toggle(speed == 128 ? "Max" : speed < 8 ? "x1/" + 8 / speed : "x" + speed / 8, speed, speeds, speed == 8));
        }
        toolbar.getChildren().add(gap());
        for (Painter.Mode mode : Painter.Mode.values()) {
            toolbar.getChildren().add(toggle(mode.label, mode, modes, mode == Painter.Mode.DIET));
        }
        modes.selectedToggleProperty().addListener((property, old, chosen) -> {
            if (chosen != null) {
                view.painter.mode = (Painter.Mode) chosen.getUserData();
                view.paint();
            }
        });
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        toolbar.getChildren().addAll(gap(), meteorite, gap(), restart, copy, paste, space, rate, seedLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(8, 12, 8, 8));
        return toolbar;
    }

    private static Region gap() {
        Region gap = new Region();
        gap.setMinWidth(8);
        return gap;
    }

    private static ToggleButton toggle(String text, Object value, ToggleGroup group, boolean selected) {
        ToggleButton button = new ToggleButton(text);
        button.setUserData(value);
        button.setToggleGroup(group);
        button.setSelected(selected);
        // Pressing the chosen one does not leave the group with none.
        button.addEventFilter(javafx.event.ActionEvent.ACTION, event -> button.setSelected(true));
        return button;
    }

    private void key(KeyEvent event) {
        switch (event.getCode()) {
            case SPACE -> setRunning(!running);
            case RIGHT -> {
                if (!running) {
                    step();
                }
            }
            case DIGIT1, DIGIT2 -> modes.selectToggle(modes.getToggles().get(event.getCode().ordinal()
                    - javafx.scene.input.KeyCode.DIGIT1.ordinal()));
            case M -> meteorite();
            default -> {
                return;
            }
        }
        event.consume();
    }

    // ---- The clock --------------------------------------------------------------------------

    private void pulse(long now) {
        long passed = Math.min(now - last, 4 * TICK_NANOS);
        last = now;
        if (running) {
            owed += passed * (int) speeds.getSelectedToggle().getUserData();
            long stop = System.nanoTime() + LIFE_NANOS;
            while (owed >= 8 * TICK_NANOS) {
                owed -= 8 * TICK_NANOS;
                simulation.tick();
                history.sample(simulation);
                if (System.nanoTime() > stop) {
                    // It cannot keep up with the speed asked for: time is lost, not piled up.
                    owed = 0;
                }
            }
        }
        // With the world stopped there is nothing to paint, but what the user asks for.
        boolean lived = simulation.getTick() != shownTick;
        if (lived || view.isMoving()) {
            shownTick = simulation.getTick();
            view.paint();
        }
        if (lived && (!running || frame++ % 6 == 0)) {
            showPanels();
        } else if (lived && view.painter.selected != null) {
            // Its genes light up tick by tick.
            inspector.show(view.painter.selected, simulation, dashboard.getShown());
        }
        if (now - rateSince > 1_000_000_000L) {
            rate.setText(running ? Math.round((simulation.getTick() - rateTick) * 1e9 / (now - rateSince))
                    + " ticks/s" : "paused");
            rateSince = now;
            rateTick = simulation.getTick();
        }
    }

    private void showPanels() {
        dashboard.show(simulation, history);
        inspector.show(view.painter.selected, simulation, dashboard.getShown());
    }

    private void highlight(Trait trait) {
        view.painter.highlight = trait;
        view.paint();
        showPanels();
    }

    private void setRunning(boolean running) {
        this.running = running;
        play.setText(running ? "Pause" : "Play");
        step.setDisable(running);
        owed = 0;
        showPanels();
    }

    private void step() {
        simulation.tick();
        history.sample(simulation);
    }

    // ---- Worlds -----------------------------------------------------------------------------

    private boolean restart(String text) {
        try {
            restart(Long.parseLong(text));
            return true;
        } catch (NumberFormatException notANumber) {
            return false;
        }
    }

    private void restart(long seed) {
        this.seed = seed;
        simulation = new Simulation(seed);
        history.clear();
        history.sample(simulation);
        view.setSimulation(simulation);
        seedLabel.setText("seed " + seed);
        rateTick = 0;
        owed = 0;
        shownTick = -1;
        showPanels();
    }

    /** Falls anywhere. The world is no longer the one of its seed, and the label says so. */
    private void meteorite() {
        float x = (float) Math.random() * Simulation.WIDTH;
        float y = (float) Math.random() * Simulation.HEIGHT;
        simulation.meteorite(x, y, METEORITE);
        view.flash(x, y, METEORITE);
        shownTick = -1;
        seedLabel.setText("seed " + seed + " (altered)");
    }
}
