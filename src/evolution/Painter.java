package evolution;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * Draws the world on an array of opaque ARGB pixels, at any zoom, with soft edges. It only reads
 * the simulation, and it needs no window: a picture can be taken from the command line too.
 */
final class Painter {
    /** What the colour of a bacterium tells. */
    enum Mode {
        DIET("Diet"), ENERGY("Energy");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    /** Share of the life of a plant or of meat that is painted, in percent, so that the ground stays behind the bacteria. */
    private static final int PAINT_PERCENT = 50;
    /** How much the picture of a bacterium turns in a tick, in radians: the bacterium itself turns at once. */
    private static final float SWING = 0.3f;
    private static final float RADIUS = 1.15f;
    private static final int SPIKE = 0xF4EFE0;
    private int width;
    private int height;
    private int[] pixels = {};
    private int[] ground = {};

    float cameraX = World.WIDTH / 2f;
    float cameraY = World.HEIGHT / 2f;
    /** Pixels per cell. */
    float zoom = 2;
    Mode mode = Mode.DIET;
    Organism selected;
    private long paintedTick;
    /** If there is one, who does not have it is dimmed. */
    Trait highlight;

    void resize(int width, int height) {
        this.width = width;
        this.height = height;
        pixels = new int[width * height];
    }

    int[] getPixels() {
        return pixels;
    }

    void paint(World world) {
        paintGround(world.cells);
        for (Organism o : world.getBacteria()) {
            swing(o, world.getTick() - paintedTick);
        }
        paintedTick = world.getTick();
        // Each band draws everybody, clipped to its own rows: same picture, all the cores.
        int bands = Math.min(16, height);
        IntStream.range(0, bands).parallel().forEach(band -> {
            int low = band * height / bands;
            int high = (band + 1) * height / bands;
            for (Organism o : world.getBacteria()) {
                stamp(world, o, low, high);
            }
        });
        if (selected != null && !selected.dead) {
            float x = screenX(selected.getX() + 0.5f);
            float y = screenY(selected.getY() + 0.5f);
            ring(x, y, (selected.getLength() / 2 + 3) * zoom, 1.4f, 0xFFFFFF, 0.9f);
        }
    }

    // ---- The ground -------------------------------------------------------------------------

    /** The colour of the empty grid mixed towards that of the meat of a cell, or of its plant if there is none. */
    private static int groundColor(CellGrid cells, int x, int y) {
        int meat = cells.meatAt(x, y);
        int life = meat != 0 ? meat : cells.lifeAt(x, y);
        if (life == 0) {
            return rgb(Palette.BACKGROUND.getBytes());
        }
        return mix(rgb(Palette.BACKGROUND.getBytes()),
                rgb(meat != 0 ? Palette.PINK.getBytes() : Palette.MATRIX[cells.plantAt(x, y)]),
                256 * life * PAINT_PERCENT / 100 / CellGrid.MAX_INTENSITY);
    }

    /** A colour in BGRA bytes as one number. */
    static int rgb(byte[] color) {
        return (color[2] & 0xFF) << 16 | (color[1] & 0xFF) << 8 | color[0] & 0xFF;
    }

    private void paintGround(CellGrid cells) {
        int columns = cells.columns();
        int rows = cells.rows();
        if (ground.length != columns * rows) {
            ground = new int[columns * rows];
        }
        IntStream.range(0, rows).parallel().forEach(y -> {
            for (int x = 0; x < columns; x++) {
                ground[y * columns + x] = groundColor(cells, x, y);
            }
        });
        // Every pixel is blended from the four cells around it, in 256ths.
        int[] left = new int[width];
        int[] right = new int[width];
        int[] across = new int[width];
        for (int x = 0; x < width; x++) {
            float u = cameraX + (x - width / 2f + 0.5f) / zoom - 0.5f;
            int cell = (int) Math.floor(u);
            across[x] = (int) ((u - cell) * 256);
            left[x] = Math.floorMod(cell, columns);
            right[x] = Math.floorMod(cell + 1, columns);
        }
        IntStream.range(0, height).parallel().forEach(y -> {
            float v = cameraY + (y - height / 2f + 0.5f) / zoom - 0.5f;
            int cell = (int) Math.floor(v);
            int down = (int) ((v - cell) * 256);
            int top = Math.floorMod(cell, rows) * columns;
            int bottom = Math.floorMod(cell + 1, rows) * columns;
            int pixel = y * width;
            for (int x = 0; x < width; x++) {
                pixels[pixel++] = 0xFF000000 | mix(mix(ground[top + left[x]], ground[top + right[x]], across[x]),
                        mix(ground[bottom + left[x]], ground[bottom + right[x]], across[x]), down);
            }
        });
    }

    /** From one colour to another in 256 steps, two channels at a time. */
    static int mix(int from, int to, int amount) {
        int rest = 256 - amount;
        int redBlue = (from & 0xFF00FF) * rest + (to & 0xFF00FF) * amount >>> 8 & 0xFF00FF;
        int green = (from & 0x00FF00) * rest + (to & 0x00FF00) * amount >>> 8 & 0x00FF00;
        return redBlue | green;
    }

    // ---- The bacteria -----------------------------------------------------------------------

    float screenX(float x) {
        return width / 2f + CellGrid.delta(cameraX, x, World.WIDTH) * zoom;
    }

    float screenY(float y) {
        return height / 2f + CellGrid.delta(cameraY, y, World.HEIGHT) * zoom;
    }

    /** Turns the picture of a bacterium towards where it faces. */
    private static void swing(Organism o, long ticks) {
        Organism.Direction way = o.getDirection();
        float goal = (float) Math.atan2(way.dy(), way.dx());
        float off = Float.isNaN(o.heading) ? 0 : (float) Math.IEEEremainder(goal - o.heading, 2 * Math.PI);
        float swing = SWING * ticks;
        o.setHeading(Math.abs(off) <= swing || off == 0 ? goal : o.heading + Math.copySign(swing, off));
    }

    private void stamp(World world, Organism o, int low, int high) {
        float x = screenX(o.getX() + 0.5f);
        float y = screenY(o.getY() + 0.5f);
        float margin = 14 * zoom;
        // Near an edge of the torus it may show on both sides.
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                float px = x + i * World.WIDTH * zoom;
                float py = y + j * World.HEIGHT * zoom;
                if (px > -margin && py > low - margin && px < width + margin && py < high + margin) {
                    float strength = highlight == null || highlight.isIn(o) ? 1 : 0.15f;
                    draw(o, px, py, zoom, color(o), strength, world.getTick(), low, high);
                }
            }
        }
    }

    int color(Organism o) {
        return switch (mode) {
            case DIET -> rgb(o.getColor());
            case ENERGY -> {
                float full = o.getFullness();
                yield full < 0.5f ? mix(0x5A2A83, 0xF0524F, (int) (512 * full))
                        : mix(0xF0524F, 0xFFF1A8, (int) (512 * full - 256));
            }
        };
    }

    /**
     * A capsule with a bright wall and an inside that empties with the energy. Meat eaters have a
     * heavier head and a thin tail, the more so the fiercer, only those with enough ADVANCE genes have a flagellum, longer the more
     * they have, and genes of defence cover the wall with spikes, and those of smell give it
     * two antennae: the shape tells the life.
     */
    private void draw(Organism o, float x, float y, float scale, int color, float strength, long tick, int low,
            int high) {
        float meat = Trait.HERBIVORE.isIn(o) ? 0
                : 0.4f + 0.8f * Math.min(1, o.getAttacks() / (float) Organism.ATTACK_GENES_TO_RED);
        float radius = RADIUS * scale;
        float half = o.getLength() * scale / 2 - radius;
        float full = o.getFullness();
        if (o.isFlagellated()) {
            drawFlagellum(o, x - o.cos * half, y - o.sin * half, scale, color, strength * 0.75f, tick, low, high);
        }
        if (o.getSmell() > 0) {
            drawAntennae(o, x + o.cos * half, y + o.sin * half, scale, mix(color, 0xFFFFFF, 110), strength, tick, low, high);
        }
        int defence = o.getDefence();
        float spike = 1.1f * radius * getShow(defence);

        int inside = mix(0x0A0C12, color, (int) (60 + 150 * full));
        int bright = mix(color, 0xFFFFFF, 60);
        float wall = Math.max(1, 0.32f * scale);
        float reach = radius * 1.55f + spike + 1;
        int fromX = Math.max(0, (int) (x - Math.abs(o.cos) * half - reach));
        int toX = Math.min(width - 1, (int) (x + Math.abs(o.cos) * half + reach));
        int fromY = Math.max(low, (int) (y - Math.abs(o.sin) * half - reach));
        int toY = Math.min(high - 1, (int) (y + Math.abs(o.sin) * half + reach));
        for (int py = fromY; py <= toY; py++) {
            for (int px = fromX; px <= toX; px++) {
                float dx = px + 0.5f - x;
                float dy = py + 0.5f - y;
                float along = Math.max(-half, Math.min(half, dx * o.cos + dy * o.sin));
                float offX = dx - along * o.cos;
                float offY = dy - along * o.sin;
                float distance = (float) Math.sqrt(offX * offX + offY * offY);
                float edge = radius * (1 + 0.45f * meat * along / half);
                float tip = edge;
                if (spike > 0 && distance > edge - 1) {
                    tip += spike * spikes(dx * o.cos + dy * o.sin, dy * o.cos - dx * o.sin, radius, half);
                }
                float cover = Math.min(1, tip - distance + 0.5f);
                if (cover <= 0) {
                    continue;
                }
                float depth = Math.max(0, Math.min(1, edge - distance - wall + 0.5f));
                int shade = mix(bright, inside, (int) (256 * depth));
                if (scale > 5) {
                    shade = detail(shade, color, dx * o.cos + dy * o.sin, dy * o.cos - dx * o.sin, radius, half);
                }
                if (spike > 0) {
                    shade = mix(shade, SPIKE, (int) ((defence == 1 ? 60 : 220) * Math.max(0, Math.min(1, distance - edge + 0.5f))));
                }
                int pixel = py * width + px;
                pixels[pixel] = 0xFF000000 | mix(pixels[pixel], shade, (int) (256 * cover * strength));
            }
        }
    }

    /** How much some genes of the body show, up to 1: one may be there by chance, so it hardly does; two begin to. */
    static float getShow(int genes) {
        return genes == 0 ? 0 : genes == 1 ? 0.04f : Math.min(1, 0.24f + 0.2f * (genes - 2));
    }

    /** How far out of the wall a spike reaches at a place, from 0 between two of them to 1 at the point of one. */
    private static float spikes(float along, float across, float radius, float half) {
        // The way along the wall from the tip of the head, the same on both sides.
        float quarter = radius * (float) (Math.PI / 2);
        float side = Math.abs(across);
        float way;
        if (along > half) {
            way = radius * (float) Math.atan2(side, along - half);
        } else if (along > -half) {
            way = quarter + half - along;
        } else {
            way = quarter + 2 * half + radius * (float) Math.atan2(-half - along, side);
        }
        float whole = 2 * quarter + 2 * half;
        float at = way / whole * Math.round(whole / (radius * 1.25f));
        float off = 2 * Math.abs(at - Math.round(at));
        return (1 - off) * (1 - off);
    }

    /** Seen from close by: the nucleoid, and a gleam along one side. */
    private static int detail(int shade, int color, float along, float across, float radius, float half) {
        float u = along / (half * 0.75f);
        float v = (across + 0.25f * radius * (float) Math.sin(3.5f * u)) / (radius * 0.42f);
        float core = Math.max(0, Math.min(1, 3 * (1 - u * u - v * v)));
        int result = mix(shade, mix(color, 0x05060A, 170), (int) (190 * core));
        float w = (across + radius * 0.55f) / (radius * 0.14f);
        float gleam = Math.max(0, 1 - w * w) * Math.max(0, 1 - along * along / (half * half));
        return mix(result, 0xFFFFFF, (int) (120 * gleam));
    }

    private void drawFlagellum(Organism o, float x, float y, float scale, int color, float strength, long tick,
            int low, int high) {
        float length = (3 + Math.min(7, 0.7f * (o.getAdvances() - Organism.FLAGELLUM_ADVANCES))) * scale;
        float thickness = Math.max(0.7f, 0.17f * scale);
        float step = Math.max(0.7f, thickness * 0.8f);
        // The beat follows the clock, so it stops with the world.
        float beat = tick * 0.35f + o.getId();
        for (float at = 0; at < length; at += step) {
            float away = at / scale;
            float wave = (float) Math.sin(away * 1.7f - beat) * Math.min(1, away * 0.5f) * 0.75f * scale;
            float px = x - o.cos * (at + RADIUS * scale * 0.8f) - o.sin * wave;
            float py = y - o.sin * (at + RADIUS * scale * 0.8f) + o.cos * wave;
            dot(px, py, thickness, color, strength * (1 - 0.6f * at / length), low, high);
        }
    }

    /** Two curved feelers with a knob, on both sides of the head: the finer the smell, the longer. */
    private void drawAntennae(Organism o, float x, float y, float scale, int color, float strength, long tick,
            int low, int high) {
        float show = getShow(o.getSmell());
        float length = (0.5f + 2.9f * show) * scale;
        strength *= 0.2f + 0.8f * Math.min(1, 2 * show);
        float thickness = Math.max(0.6f, 0.13f * scale);
        float step = Math.max(0.6f, thickness * 0.8f);
        for (int side = -1; side <= 1; side += 2) {
            float angle = o.heading + side * (0.45f + 0.12f * (float) Math.sin(tick * 0.11f + o.getId() + side));
            float px = x + RADIUS * scale * 0.8f * (float) Math.cos(angle);
            float py = y + RADIUS * scale * 0.8f * (float) Math.sin(angle);
            for (float at = 0; at < length; at += step) {
                dot(px, py, thickness, color, strength, low, high);
                // They bend outwards.
                float bend = angle + side * 0.8f * at / length;
                px += step * (float) Math.cos(bend);
                py += step * (float) Math.sin(bend);
            }
            dot(px, py, Math.max(0.9f, 0.3f * scale) * Math.min(1, 0.4f + show), color, strength, low, high);
        }
    }

    private void dot(float x, float y, float radius, int color, float strength, int low, int high) {
        for (int py = Math.max(low, (int) (y - radius - 0.5f)); py <= Math.min(high - 1, (int) (y + radius + 0.5f)); py++) {
            for (int px = Math.max(0, (int) (x - radius - 0.5f)); px <= Math.min(width - 1, (int) (x + radius + 0.5f)); px++) {
                float dx = px + 0.5f - x;
                float dy = py + 0.5f - y;
                float cover = Math.min(1, radius - (float) Math.sqrt(dx * dx + dy * dy) + 0.5f);
                if (cover > 0) {
                    int pixel = py * width + px;
                    pixels[pixel] = 0xFF000000 | mix(pixels[pixel], color, (int) (256 * cover * strength));
                }
            }
        }
    }

    void ring(float x, float y, float radius, float thickness, int color, float strength) {
        float reach = radius + thickness + 1;
        for (int py = Math.max(0, (int) (y - reach)); py <= Math.min(height - 1, (int) (y + reach)); py++) {
            for (int px = Math.max(0, (int) (x - reach)); px <= Math.min(width - 1, (int) (x + reach)); px++) {
                float dx = px + 0.5f - x;
                float dy = py + 0.5f - y;
                float off = Math.abs((float) Math.sqrt(dx * dx + dy * dy) - radius);
                float cover = Math.min(1, thickness / 2 - off + 0.5f);
                if (cover > 0) {
                    int pixel = py * width + px;
                    pixels[pixel] = 0xFF000000 | mix(pixels[pixel], color, (int) (256 * cover * strength));
                }
            }
        }
    }

    /** Just one bacterium on a plain background, heading right. */
    void portrait(Organism o, int background, long tick) {
        Arrays.fill(pixels, 0xFF000000 | background);
        Organism copy = new Organism(o.getGenome(), o.getId(), 0, 0);
        copy.setEnergy(o.getEnergy());
        copy.setHeading(0);
        float scale = height / 5.2f;
        draw(copy, width * 0.54f, height / 2f, scale, rgb(o.getColor()), 1, o.dead ? 0 : tick, 0, height);
    }
}
