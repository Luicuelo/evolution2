package evolution;

import java.nio.IntBuffer;
import java.util.List;
import java.util.Locale;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;

/** Everything about one bacterium, or the mean of a species: portrait, diet, instincts and temper. */
final class Inspector extends Pane {
    private static final int WIDTH = Theme.PANEL_WIDTH;
    private static final int HEIGHT = 338;
    private static final int FACE_WIDTH = 128;
    private static final int FACE_HEIGHT = 56;
    private static final String[] SENSES = { "yellow", "green", "blue", "meat", "kin", "prey", "threat" };

    private final Canvas canvas = new Canvas(WIDTH, HEIGHT);
    private final Painter painter = new Painter();
    private final PixelBuffer<IntBuffer> buffer;
    private final WritableImage face;

    Inspector() {
        painter.resize(FACE_WIDTH, FACE_HEIGHT);
        buffer = new PixelBuffer<>(FACE_WIDTH, FACE_HEIGHT, IntBuffer.wrap(painter.getPixels()),
                PixelFormat.getIntArgbPreInstance());
        face = new WritableImage(buffer);
        getChildren().add(canvas);
    }

    /** One bacterium if there is one chosen; if not, the mean of a species; if not, some help. */
    void show(Organism chosen, Species species, Simulation simulation) {
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.setFill(Theme.PANEL);
        pen.fillRect(0, 0, WIDTH, HEIGHT);
        if (chosen != null) {
            showOne(pen, chosen, simulation.getTick());
        } else if (species != null) {
            showSpecies(pen, species, simulation);
        } else {
            showHelp(pen);
        }
    }

    private void showOne(GraphicsContext pen, Organism o, long tick) {
        showHead(pen, o, tick, String.format(Locale.ROOT, "#%d, generation %d", o.id, o.generation),
                o.dead ? "dead, left " + children(o)
                        : String.format(Locale.ROOT, "%,d ticks old, %s", tick - o.born, children(o)));
        showBody(pen, o);
    }

    /** The mean of all its living members, or its founder once there are none. */
    private void showSpecies(GraphicsContext pen, Species species, Simulation simulation) {
        List<Organism> members = simulation.getOrganisms().stream().filter(o -> o.species == species).toList();
        long tick = simulation.getTick();
        Genome genome = members.isEmpty() ? species.founder
                : Genome.average(members.stream().map(o -> o.genome).toList());
        Organism mean = new Organism(species.id, null, null, genome, genome, species, species.born);
        mean.dead = members.isEmpty();
        mean.reserve = (int) members.stream().mapToInt(o -> o.reserve).average().orElse(0);
        mean.speed = (float) members.stream().mapToDouble(o -> o.speed).average().orElse(0);
        double age = members.stream().mapToLong(o -> tick - o.born).average().orElse(0);
        double generation = members.stream().mapToInt(o -> o.generation).average().orElse(0);
        showHead(pen, mean, tick, members.isEmpty()
                ? String.format(Locale.ROOT, "extinct at tick %,d, had %,d", species.extinct, species.peak)
                : String.format(Locale.ROOT, "average of %,d alive", members.size()),
                members.isEmpty() ? "this is its founder"
                        : String.format(Locale.ROOT, "generation %.0f, %,.0f ticks old", generation, age));
        showBody(pen, mean);
    }

    private void showHead(GraphicsContext pen, Organism o, long tick, String first, String second) {
        painter.portrait(o, Theme.PANEL_RGB, tick);
        buffer.updateBuffer(pixels -> null);
        pen.drawImage(face, 0, 0);
        double x = FACE_WIDTH + 12;
        Theme.write(pen, o.species.name, x, 14, Theme.NAME, Theme.color(o.species.rgb));
        Theme.write(pen, first, x, 30, Theme.SMALL, Theme.SOFT);
        Theme.write(pen, second, x, 45, Theme.SMALL, o.dead ? Theme.REPEL : Theme.SOFT);
    }

    private static void showBody(GraphicsContext pen, Organism o) {
        Theme.write(pen, describe(o.genome), 0, 74, Theme.BODY, Theme.TEXT);

        Theme.write(pen, "reserve", 0, 95, Theme.SMALL, Theme.SOFT);
        bar(pen, 62, 88, WIDTH - 62, o.reserve / (float) o.getSplitReserve(), Theme.TEXT);
        Theme.write(pen, "diet", 0, 112, Theme.SMALL, Theme.SOFT);
        Theme.drawDiet(pen, o.genome, 62, 105, WIDTH - 62, 7);

        Theme.write(pen, "Instincts", 0, 138, Theme.HEAD, Theme.TEXT);
        Theme.write(pen, "when hungry", 102, 138, Theme.SMALL, Theme.SOFT);
        Theme.write(pen, "when sated", 242, 138, Theme.SMALL, Theme.SOFT);
        for (int sense = 0; sense < SENSES.length; sense++) {
            double y = 146 + 16 * sense;
            Theme.write(pen, SENSES[sense], 0, y + 9, Theme.SMALL, Theme.SOFT);
            wish(pen, 62, y + 2, o.genome.getInstinct(sense, 1));
            wish(pen, 206, y + 2, o.genome.getInstinct(sense, 0));
        }

        Theme.write(pen, "Temper", 0, 278, Theme.HEAD, Theme.TEXT);
        gene(pen, o, "grazing pace", Genome.GRAZE, 0, 288);
        gene(pen, o, "roaming pace", Genome.ROAM, 0, 305);
        gene(pen, o, "rushing pace", Genome.RUSH, 0, 322);
        gene(pen, o, "aggression", Genome.AGGRESSION, 178, 288);
        gene(pen, o, "splits late", Genome.SPLIT, 178, 305);
        gene(pen, o, "gift to child", Genome.GIFT, 178, 322);
    }

    private static void showHelp(GraphicsContext pen) {
        Theme.write(pen, "Nobody chosen", 0, 16, Theme.HEAD, Theme.TEXT);
        String[] lines = { "Click a bacterium to read its genome and follow it.",
                "Click the tree or a species to pick it out and see its average.",
                "Wheel: zoom.  Drag: move.  Double click: whole world.", "",
                "Space: pause.  Right arrow: one tick.",
                "1 2 3: colour by diet, species or energy.  M: meteorite." };
        for (int i = 0; i < lines.length; i++) {
            Theme.write(pen, lines[i], 0, 38 + 18 * i, Theme.BODY, Theme.SOFT);
        }
    }

    private static String children(Organism o) {
        return o.children + (o.children == 1 ? " child" : " children");
    }

    private static void bar(GraphicsContext pen, double x, double y, double width, float share,
            javafx.scene.paint.Color color) {
        pen.setFill(Theme.TRACK);
        pen.fillRect(x, y, width, 7);
        pen.setFill(color);
        pen.fillRect(x, y, width * Math.min(1, share), 7);
    }

    private static void gene(GraphicsContext pen, Organism o, String name, int gene, double x, double y) {
        Theme.write(pen, name, x, y + 7, Theme.SMALL, Theme.SOFT);
        bar(pen, x + 76, y, 82, o.genome.get(gene), Theme.color(Food.YELLOW.rgb));
    }

    /** From the middle to the right what it seeks, to the left what it flees. */
    private static void wish(GraphicsContext pen, double x, double y, float want) {
        double half = 66;
        pen.setFill(Theme.TRACK);
        pen.fillRect(x, y, 2 * half, 7);
        pen.setFill(want > 0 ? Theme.ATTRACT : Theme.REPEL);
        pen.fillRect(want > 0 ? x + half : x + half * (1 + want), y, half * Math.abs(want), 7);
        pen.setFill(Theme.SOFT);
        pen.fillRect(x + half - 0.5, y - 1, 1, 9);
    }

    /** What its genes say, in words. */
    static String describe(Genome genome) {
        float meat = genome.getDiet(Food.MEAT.ordinal());
        Food favourite = genome.getFavourite();
        String life;
        if (meat > 0.5f) {
            life = genome.getInstinct(Genome.Sense.PREY.ordinal(), 1) > 0.15f && genome.get(Genome.AGGRESSION) > 0.3f
                    ? "Hunter" : "Scavenger";
        } else if (genome.getDiet(favourite.ordinal()) > 0.6f) {
            life = favourite.name().charAt(0) + favourite.name().substring(1).toLowerCase(Locale.ROOT) + " grazer";
        } else {
            life = meat > 0.2f ? "Omnivore" : "Mixed grazer";
        }
        String mood = genome.getInstinct(Genome.Sense.THREAT.ordinal(), 0.5f) < -0.2f ? ", wary" : "";
        float kin = genome.getInstinct(Genome.Sense.KIN.ordinal(), 0.5f);
        String company = kin > 0.2f ? ", keeps to its kin" : kin < -0.2f ? ", keeps its distance" : "";
        return life + mood + company + (genome.get(Genome.ROAM) > 0.65f ? ", restless" : "");
    }
}
