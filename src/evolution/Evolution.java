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
    private static final int[] SPEEDS = { 1, 2, 4, 16 };
    private static final float METEORITE = 60;

    private final WorldView view = new WorldView(800, this::picked);
    private final Dashboard dashboard = new Dashboard(this::pickSpecies);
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
            toolbar.getChildren().add(toggle(speed == 16 ? "Max" : "x" + speed, speed, speeds, speed == 1));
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
            case DIGIT1, DIGIT2, DIGIT3 -> modes.selectToggle(modes.getToggles().get(event.getCode().ordinal()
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
            boolean sampled = false;
            while (owed >= TICK_NANOS) {
                owed -= TICK_NANOS;
                simulation.tick();
                sampled |= history.sample(simulation);
                if (System.nanoTime() > stop) {
                    // It cannot keep up with the speed asked for: time is lost, not piled up.
                    owed = 0;
                }
            }
            if (sampled) {
                dashboard.showTree(simulation, history, view.painter.highlight);
            }
        }
        view.paint();
        if (frame++ % 6 == 0) {
            showPanels();
        }
        if (now - rateSince > 1_000_000_000L) {
            rate.setText(running ? Math.round((simulation.getTick() - rateTick) * 1e9 / (now - rateSince))
                    + " ticks/s" : "paused");
            rateSince = now;
            rateTick = simulation.getTick();
        }
    }

    private void showPanels() {
        dashboard.show(simulation, view.painter.highlight);
        inspector.show(view.painter.selected, view.painter.highlight, simulation);
    }

    private void setRunning(boolean running) {
        this.running = running;
        play.setText(running ? "Pause" : "Play");
        step.setDisable(running);
        owed = 0;
    }

    private void step() {
        simulation.tick();
        if (history.sample(simulation)) {
            dashboard.showTree(simulation, history, view.painter.highlight);
        }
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
        dashboard.showTree(simulation, history, null);
        seedLabel.setText("seed " + seed);
        rateTick = 0;
        owed = 0;
        showPanels();
    }

    /** Falls anywhere. The world is no longer the one of its seed, and the label says so. */
    private void meteorite() {
        float x = (float) Math.random() * Simulation.WIDTH;
        float y = (float) Math.random() * Simulation.HEIGHT;
        simulation.meteorite(x, y, METEORITE);
        view.flash(x, y, METEORITE);
        seedLabel.setText("seed " + seed + " (altered)");
    }

    // ---- Choosing ---------------------------------------------------------------------------

    private void picked(Organism organism) {
        if (organism == null) {
            pickSpecies(null);
        }
        showPanels();
    }

    /** Picks a species out, or lets it go if it was the one. */
    private void pickSpecies(Species species) {
        Painter painter = view.painter;
        // With a bacterium on the panel, the click asks to see its species, not to let it go.
        boolean again = species == painter.highlight && painter.selected == null;
        painter.highlight = again ? null : species;
        view.choose(null);
        dashboard.showTree(simulation, history, painter.highlight);
        view.paint();
        showPanels();
    }
}
