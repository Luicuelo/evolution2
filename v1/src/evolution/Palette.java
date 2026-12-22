package evolution;

/** The 22 named colours of the program, as plain RGB so the engine never needs JavaFX. */
enum Palette {
    BLACK(0x000000), WHITE(0xFFFFFF), RED(0xFF0000), LIME(0x00FF00), BLUE(0x0000FF),
    YELLOW(0xFFFF00), CYAN(0x00FFFF), MAGENTA(0xFF00FF), ORANGE(0xFFA500), GREEN(0x008000),
    GRAY(0x808080), DIMGRAY(0x696969), LIGHTGRAY(0xD3D3D3), DARKRED(0x8B0000),
    DARKGOLDENROD(0xB8860B), DARKGREEN(0x006400), DARKBLUE(0x00008B), SADDLEBROWN(0x8B4513),
    LIGHTSKYBLUE(0x87CEFA), LIGHTGREEN(0x90EE90), PURPLE(0x800080), PINK(0xFFC0CB);

    static final int OPAQUE = 0xFF000000;

    private final int rgb;
    /** The colour at each of its 256 fades, opaque ARGB: 0 is black, 255 the full colour. */
    private final int[] fades = new int[256];

    Palette(int rgb) {
        this.rgb = rgb;
        for (int fade = 0; fade < fades.length; fade++) {
            fades[fade] = scale(rgb, fade / 255f);
        }
    }

    int getRgb() {
        return rgb;
    }

    int getFade(int fade) {
        return fades[fade];
    }

    /** Multiplies the three channels by a factor in [0, 1]; the result is opaque. */
    static int scale(int rgb, float factor) {
        return pack(((rgb >> 16) & 0xFF) * factor, ((rgb >> 8) & 0xFF) * factor, (rgb & 0xFF) * factor);
    }

    /** The colour at a given point of the straight line between two others. */
    static int mix(int from, int to, float t) {
        return pack(lerp(from >> 16, to >> 16, t), lerp(from >> 8, to >> 8, t), lerp(from, to, t));
    }

    static int pack(float red, float green, float blue) {
        return OPAQUE | Math.round(red) << 16 | Math.round(green) << 8 | Math.round(blue);
    }

    private static float lerp(int from, int to, float t) {
        int a = from & 0xFF;
        return a + ((to & 0xFF) - a) * t;
    }
}
