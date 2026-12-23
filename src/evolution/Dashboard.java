package evolution;

import java.util.Locale;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/** The state of the world: head counts, the story of the two populations, and the matter. */
final class Dashboard extends Canvas {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int HEIGHT = 246;

    Dashboard() {
        super(WIDTH, HEIGHT);
    }

    void show(Simulation simulation, History history) {
        GraphicsContext pen = getGraphicsContext2D();
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, WIDTH, HEIGHT);
        int carnivores = 0;
        int hunters = 0;
        long genes = 0;
        for (Organism o : simulation.getOrganisms()) {
            carnivores += o.genome.isCarnivore() ? 1 : 0;
            hunters += o.genome.isHunter() ? 1 : 0;
            genes += o.genome.getSize();
        }
        int living = simulation.getOrganisms().size();
        number(pen, String.format(Locale.ROOT, "%,d", simulation.getTick()), "ticks", 0);
        number(pen, String.format(Locale.ROOT, "%,d", living), living == 0 ? "all dead" : "bacteria", 122);
        number(pen, String.format(Locale.ROOT, "%.1f", living == 0 ? 0 : genes / (double) living),
                "genes in each", 232);

        population(pen, history, 0, "Herbivores", living - carnivores, "", 46, 66, Food.GREEN.rgb);
        population(pen, history, 1, "Carnivores", carnivores,
                carnivores == 0 ? "" : hunters + " of them hunt", 132, 50, Food.MEAT.rgb);
        matter(pen, simulation, 212);
    }

    private static void number(GraphicsContext pen, String value, String label, double x) {
        Theme.write(pen, value, x, 20, Theme.BIG, Theme.TEXT);
        Theme.write(pen, label, x, 35, Theme.SMALL, Theme.SOFT);
    }

    private static void population(GraphicsContext pen, History history, int kind, String name, int now, String note,
            double y, double height, int rgb) {
        history.draw(pen, kind, 0, y + 18, WIDTH, height, Theme.color(rgb));
        Theme.write(pen, String.format(Locale.ROOT, "%s %,d", name, now), 0, y + 12, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, note, 122, y + 12, Theme.SMALL, Theme.SOFT);
        Theme.write(pen, String.format(Locale.ROOT, "peak %,d", history.getPeak(kind)), 276, y + 12, Theme.SMALL,
                Theme.SOFT);
    }

    /** Where all the matter of the world is; the whole never changes. */
    private static void matter(GraphicsContext pen, Simulation simulation, double y) {
        double soil = simulation.world.getTotalSoil();
        double plants = 0;
        for (int i = 0; i < Food.PLANTS; i++) {
            plants += simulation.world.getTotal(Food.ALL[i]);
        }
        double seeds = simulation.world.getTotalSeeds();
        double meat = simulation.world.getTotal(Food.MEAT);
        double living = simulation.getLivingMatter();
        double total = soil + seeds + plants + meat + living;
        double[] parts = { soil, seeds, plants, living, meat };
        String[] names = { "soil", "seeds", "plants", "living", "dead" };
        int[] colors = { 0x6B5848, 0xB08D57, 0x4F9E58, 0xE6E8EE, 0xA8323E };
        double x = 0;
        for (int i = 0; i < parts.length; i++) {
            double share = parts[i] / total;
            pen.setFill(Theme.color(colors[i]));
            pen.fillRect(x, y, share * WIDTH, 8);
            x += share * WIDTH;
            double column = i * WIDTH / 5.0;
            pen.fillOval(column, y + 17, 7, 7);
            Theme.write(pen, String.format(Locale.ROOT, "%s %.0f%%", names[i], 100 * share), column + 11, y + 25,
                    Theme.SMALL, Theme.SOFT);
        }
    }
}
