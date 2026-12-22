package evolution;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;

/** The looks shared by all the panels. */
final class Theme {
    static final int PANEL_RGB = 0x12151D;
    static final int PANEL_WIDTH = 344;
    static final Color PANEL = color(PANEL_RGB);
    static final Color TRACK = Color.web("#242935");
    static final Color TEXT = Color.web("#E6E8EE");
    static final Color SOFT = Color.web("#8D94A5");
    static final Color ATTRACT = Color.web("#5ED0A8");
    static final Color REPEL = Color.web("#F0796B");
    static final Font SMALL = Font.font("Segoe UI", 11);
    static final Font BODY = Font.font("Segoe UI", 12.5);
    static final Font NAME = Font.font("Segoe UI", FontWeight.SEMI_BOLD, FontPosture.ITALIC, 12.5);
    static final Font HEAD = Font.font("Segoe UI", FontWeight.SEMI_BOLD, 12.5);
    static final Font BIG = Font.font("Segoe UI", FontWeight.BOLD, 20);

    private static final String CSS = """
            .root { -fx-background-color: #12151D; -fx-font-family: 'Segoe UI'; -fx-font-size: 12px; }
            .label { -fx-text-fill: #8D94A5; }
            .button, .toggle-button { -fx-background-color: #242935; -fx-text-fill: #E6E8EE;
                -fx-background-radius: 6; -fx-padding: 5 10 5 10; -fx-cursor: hand; }
            .button:hover, .toggle-button:hover { -fx-background-color: #323949; }
            .button:focused, .toggle-button:focused { -fx-border-color: #5A6480; -fx-border-radius: 6; }
            .toggle-button:selected { -fx-background-color: #E8B93A; -fx-text-fill: #12151D; }
            .button:disabled { -fx-opacity: 0.4; }
            """;

    private Theme() {
    }

    static String getStylesheet() {
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(CSS.getBytes(StandardCharsets.UTF_8));
    }

    static Color color(int rgb) {
        return Color.rgb(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
    }

    static void write(GraphicsContext pen, String text, double x, double y, Font font, Color color) {
        pen.setFont(font);
        pen.setFill(color);
        pen.fillText(text, x, y);
    }

    /** The four parts of a diet as one bar. */
    static void drawDiet(GraphicsContext pen, Genome genome, double x, double y, double width, double height) {
        for (Food food : Food.ALL) {
            double part = genome.getDiet(food.ordinal()) * width;
            pen.setFill(color(food.rgb));
            pen.fillRect(x, y, part, height);
            x += part;
        }
    }
}
