package evolution;

import java.util.List;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** The window. Parameters: --width, --height and --cell-size, in pixels. */
public final class Evolution extends Application {
    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        int cellSize = read("cell-size", 1);
        WorldRenderer renderer = new WorldRenderer(read("width", 800), read("height", 800), cellSize);
        stage.setTitle("Evolution 2 - Tres pastos");
        stage.setScene(new Scene(renderer));
        stage.setResizable(false);
        stage.show();
    }

    /** Reads "--name=value" or "--name value". */
    private int read(String name, int fallback) {
        List<String> raw = getParameters().getRaw();
        String option = "--" + name;
        for (int i = 0; i < raw.size(); i++) {
            if (raw.get(i).startsWith(option + "=")) {
                return Integer.parseInt(raw.get(i).substring(option.length() + 1));
            }
            if (raw.get(i).equals(option) && i + 1 < raw.size()) {
                return Integer.parseInt(raw.get(i + 1));
            }
        }
        return fallback;
    }
}
