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

    /** With neither plants nor seeds the ground is black. */
    private static final int BARE = 0x050506;
    /** Of each plant: its seeds in bare ground, faint; short, pale; and grown up, in full colour. */
    private static final int[] SOWN = { 0x4A4430, 0x2E4634, 0x323B52 };
    private static final int[] SHORT = { 0xA89C78, 0x7C9C82, 0x8492B4 };
    private static final int[] PASTURE = { 0xD9A410, 0x1FAE3C, 0x2C68F0 };
    /** Old plants wither: they get dark, not pale. */
    private static final int STRAW = 0x46382A;
    private static final int MANURE = 0x24180F;
    private static final int CARRION = 0x7D3A5C;
    /** A carnivore that only looks for the dead, and one that has all it takes to kill. */
    private static final int SCAVENGER = 0xA9672F;
    private static final int KILLER = 0xFF2A2A;
    /** Herbivores of one plant, of the two others when one is missing (green and blue, yellow and blue, yellow and green), and of all. */
    private static final int[] PURE = { 0xFFC61A, 0x35D04A, 0x3F7BFF };
    private static final int[] BLEND = { 0x22DCDC, 0xD070F0, 0xB4F02A };
    private static final int WHITE = 0xF4F4F4;
    private static final float RADIUS = 1.15f;
    private static final int SPIKE = 0xF4EFE0;
    private int width;
    private int height;
    private int[] pixels = {};
    private int[] ground = {};

    float cameraX = Simulation.WIDTH / 2f;
    float cameraY = Simulation.HEIGHT / 2f;
    /** Pixels per cell. */
    float zoom = 2;
    Mode mode = Mode.DIET;
    Organism selected;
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

    void paint(Simulation simulation) {
        paintGround(simulation.world);
        // Each band draws everybody, clipped to its own rows: same picture, all the cores.
        int bands = Math.min(16, height);
        IntStream.range(0, bands).parallel().forEach(band -> {
            int low = band * height / bands;
            int high = (band + 1) * height / bands;
            for (Organism o : simulation.getOrganisms()) {
                stamp(simulation, o, low, high);
            }
        });
        if (selected != null && !selected.dead) {
            float x = screenX(simulation.world, selected.x);
            float y = screenY(simulation.world, selected.y);
            ring(x, y, (selected.getLength() / 2 + 3) * zoom, 1.4f, 0xFFFFFF, 0.9f);
        }
    }

    // ---- The ground -------------------------------------------------------------------------

    /** Pale while it is short, in full colour once it is grown: the same heights that matter to a fine nose. */
    static int getLeaf(int kind, int mass) {
        int height = 256 * (mass - Simulation.TENDER) / (Simulation.TOUGH - Simulation.TENDER);
        return mix(SHORT[kind], PASTURE[kind], Math.max(0, Math.min(256, height)));
    }

    private void paintGround(World world) {
        if (ground.length != world.width * world.height) {
            ground = new int[world.width * world.height];
        }
        IntStream.range(0, world.height).parallel().forEach(y -> {
            for (int cell = y * world.width; cell < (y + 1) * world.width; cell++) {
                int color = BARE;
                for (int kind = 0; kind < Food.PLANTS; kind++) {
                    color = mix(color, SOWN[kind], Math.min(256, 90 * world.getSeeds(cell, kind)));
                }
                color = mix(color, MANURE, Math.min(200, 2 * world.getManure(cell)));
                int mass = world.getPlant(cell);
                if (mass > 0) {
                    int kind = world.getSpecies(cell);
                    int leaf = getLeaf(kind, mass);
                    color = mix(color, world.isOld(cell) ? mix(leaf, STRAW, 160) : leaf, Math.min(256, 100 + 3 * mass));
                }
                ground[cell] = mix(color, CARRION, Math.min(200, world.getMeat(cell)));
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
            left[x] = Math.floorMod(cell, world.width);
            right[x] = Math.floorMod(cell + 1, world.width);
        }
        IntStream.range(0, height).parallel().forEach(y -> {
            float v = cameraY + (y - height / 2f + 0.5f) / zoom - 0.5f;
            int cell = (int) Math.floor(v);
            int down = (int) ((v - cell) * 256);
            int top = Math.floorMod(cell, world.height) * world.width;
            int bottom = Math.floorMod(cell + 1, world.height) * world.width;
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

    float screenX(World world, float x) {
        return width / 2f + world.deltaX(cameraX, x) * zoom;
    }

    float screenY(World world, float y) {
        return height / 2f + world.deltaY(cameraY, y) * zoom;
    }

    private void stamp(Simulation simulation, Organism o, int low, int high) {
        World world = simulation.world;
        float x = screenX(world, o.x);
        float y = screenY(world, o.y);
        float margin = 14 * zoom;
        // Near an edge of the torus it may show on both sides.
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                float px = x + i * world.width * zoom;
                float py = y + j * world.height * zoom;
                if (px > -margin && py > low - margin && px < width + margin && py < high + margin) {
                    float strength = highlight == null || highlight.isIn(o.genome) ? 1 : 0.15f;
                    draw(o, px, py, zoom, color(o), strength, simulation.getTick(), low, high);
                }
            }
        }
    }

    int color(Organism o) {
        return switch (mode) {
            case DIET -> dietColor(o.genome);
            case ENERGY -> {
                float full = o.getFullness();
                yield full < 0.5f ? mix(0x5A2A83, 0xF0524F, (int) (512 * full))
                        : mix(0xF0524F, 0xFFF1A8, (int) (512 * full - 256));
            }
        };
    }

    /**
     * The colour is the genome. A carnivore is brown, and turns red with its genes of attack: little with the first,
     * all with the fourth. A herbivore has the colour of its plant, or one halfway between those of two, and it is
     * white only when it eats all three alike.
     */
    static int dietColor(Genome genome) {
        if (genome.isCarnivore()) {
            float fierceness = genome.getFierceness();
            return mix(SCAVENGER, KILLER, (int) (256 * fierceness * fierceness));
        }
        int least = 0;
        for (int plant = 1; plant < Food.PLANTS; plant++) {
            least = genome.getDiet(plant) < genome.getDiet(least) ? plant : least;
        }
        // What is left of the other two once the part common to all three is taken away.
        float common = genome.getDiet(least);
        int one = (least + 1) % Food.PLANTS;
        int other = (least + 2) % Food.PLANTS;
        float first = genome.getDiet(one) - common;
        float second = genome.getDiet(other) - common;
        if (first + second < 1e-4f) {
            return WHITE;
        }
        int main = first > second ? one : other;
        int color = mix(PURE[main], BLEND[least], (int) (512 * Math.min(first, second) / (first + second)));
        float evenness = 3 * common / (1 - genome.getMeat());
        return mix(color, WHITE, (int) (256 * evenness * evenness * evenness));
    }

    /**
     * A capsule with a bright wall and an inside that empties with the reserve. Meat eaters have a
     * heavier head and a thin tail, the more so the fiercer, only those with enough ADVANCE genes have a flagellum, longer the more
     * they have, and genes of defence cover the wall with spikes, and those
     * of smell give it two antennae: the shape tells the life.
     */
    private void draw(Organism o, float x, float y, float scale, int color, float strength, long tick, int low,
            int high) {
        float meat = o.body.isCarnivore() ? 0.4f + 0.8f * o.body.getFierceness() : 0;
        float radius = RADIUS * scale;
        float half = o.getLength() * scale / 2 - radius;
        float full = o.getFullness();
        if (o.body.hasFlagellum()) {
            drawFlagellum(o, x - o.cos * half, y - o.sin * half, scale, color, strength * 0.75f, tick, low, high);
        }
        if (o.body.getSmell() > 0) {
            drawAntennae(o, x + o.cos * half, y + o.sin * half, scale, mix(color, 0xFFFFFF, 110), strength, tick, low, high);
        }
        int defence = o.body.getDefence();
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
        float length = (3 + Math.min(7, 0.7f * (o.body.getThrust() - Genome.FLAGELLUM))) * scale;
        float thickness = Math.max(0.7f, 0.17f * scale);
        float step = Math.max(0.7f, thickness * 0.8f);
        // The beat follows the clock and the pace, so it stops with the world.
        float beat = tick * (0.15f + 0.6f * o.speed) + o.id;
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
        float show = getShow(o.body.getSmell());
        float length = (0.5f + 2.9f * show) * scale;
        strength *= 0.2f + 0.8f * Math.min(1, 2 * show);
        float thickness = Math.max(0.6f, 0.13f * scale);
        float step = Math.max(0.6f, thickness * 0.8f);
        for (int side = -1; side <= 1; side += 2) {
            float angle = o.heading + side * (0.45f + 0.12f * (float) Math.sin(tick * 0.11f + o.id + side));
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
        Organism copy = new Organism(o.id, null, null, o.genome, o.body, o.born);
        copy.reserve = o.reserve;
        copy.speed = o.dead ? 0 : o.speed;
        copy.setHeading(0);
        float scale = height / 5.2f;
        draw(copy, width * 0.54f, height / 2f, scale, dietColor(o.genome), 1, o.dead ? 0 : tick, 0, height);
    }
}
