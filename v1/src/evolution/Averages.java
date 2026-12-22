package evolution;

import evolution.Genome.Stimulus;

import java.util.Locale;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

/** The mean genome of a kind: the share of each action in the chromosomes of each stimulus. */
final class Averages extends VBox {
    private static final int LINE = 13;
    private static final int CODES_PER_LINE = 4;
    private static final Font FONT = Font.font("Monospaced", 10);
    private static final int LABEL_WIDTH = 60;
    private static final int ENTRY_WIDTH = 44;

    private final Canvas canvas = new Canvas(324, 138);
    private final ToggleGroup kinds = new ToggleGroup();
    private Runnable onChange = () -> { };

    Averages() {
        super(6);
        HBox buttons = new HBox(6);
        for (Kind kind : Kind.values()) {
            ToggleButton button = new ToggleButton(kind.getLabel());
            button.setUserData(kind);
            button.setToggleGroup(kinds);
            button.setSelected(kind == Kind.HERBIVORE);
            buttons.getChildren().add(button);
        }
        kinds.selectedToggleProperty().addListener((property, old, selected) -> {
            if (selected == null) {
                // There is always one pressed.
                kinds.selectToggle(old);
            } else {
                onChange.run();
            }
        });
        Label legend = new Label(writeCodes());
        legend.setFont(FONT);
        getChildren().addAll(legend, buttons, canvas);
    }

    /** The two-letter codes, which the inspector uses too. */
    private static String writeCodes() {
        StringBuilder text = new StringBuilder();
        for (Action action : Action.values()) {
            text.append(String.format("%s %-10s ", action.getCode(), action.getLabel()));
            if (action.ordinal() % CODES_PER_LINE == CODES_PER_LINE - 1 && action.ordinal() < Action.COUNT - 1) {
                text.append('\n');
            }
        }
        return text.toString();
    }

    void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    void show(Simulation world) {
        Kind kind = (Kind) kinds.getSelectedToggle().getUserData();
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        pen.setFont(FONT);
        for (Stimulus stimulus : Stimulus.READING) {
            Action[] actions = stimulus.getActions();
            int total = 0;
            for (Action action : actions) {
                total += world.getGeneSum(kind, stimulus, action);
            }
            double y = LINE * stimulus.ordinal() + 10;
            pen.setFill(Color.BLACK);
            pen.fillText(stimulus.name(), 0, y);
            if (total == 0) {
                pen.fillText("-", LABEL_WIDTH, y);
                continue;
            }
            for (int i = 0; i < actions.length; i++) {
                float share = world.getGeneSum(kind, stimulus, actions[i]) / (float) total;
                pen.setFill(color(share, 1f / actions.length));
                pen.fillText(String.format(Locale.ROOT, "%s %02d%%", actions[i].getCode(), Math.round(100 * share)),
                        LABEL_WIDTH + i * ENTRY_WIDTH, y);
            }
        }
    }

    /** Red at zero, ochre at the even share, green when it is the only action. */
    private static Color color(float share, float even) {
        int rgb = share < even
                ? Palette.mix(Palette.RED.getRgb(), Palette.DARKGOLDENROD.getRgb(), share / even)
                : Palette.mix(Palette.DARKGOLDENROD.getRgb(), Palette.DARKGREEN.getRgb(),
                        (share - even) / (1 - even));
        return Color.rgb(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
    }
}
