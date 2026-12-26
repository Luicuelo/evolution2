package evolution;

import java.nio.IntBuffer;
import java.util.function.Consumer;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;

/** The window onto the world: zoom, drag, choose and follow. */
final class WorldView extends Pane {
    private static final float MAX_ZOOM = 24;
    private static final int FLASH_FRAMES = 45;

    final Painter painter = new Painter();
    private final ImageView view = new ImageView();
    private final Consumer<Organism> onPick;
    private PixelBuffer<IntBuffer> buffer;
    /** What is on the screen. The painter works on its own copy, so that nobody sees a picture half done. */
    private int[] shown;
    private World world;

    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;
    private boolean dragged;
    private boolean following;
    /** Whether the picture is still changing by itself, though the world may be stopped. */
    private boolean moving;

    private float flashX;
    private float flashY;
    private float flashRadius;
    private int flash;

    WorldView(double side, Consumer<Organism> onPick) {
        this.onPick = onPick;
        setPrefSize(side, side);
        setMinSize(400, 400);
        view.setManaged(false);
        getChildren().add(view);
        setOnMousePressed(event -> {
            pressX = lastX = event.getX();
            pressY = lastY = event.getY();
            dragged = false;
        });
        setOnMouseDragged(this::drag);
        setOnMouseReleased(this::release);
        setOnScroll(this::zoom);
    }

    @Override
    protected void layoutChildren() {
        int width = (int) getWidth();
        int height = (int) getHeight();
        if (width > 0 && height > 0 && (buffer == null || buffer.getWidth() != width || buffer.getHeight() != height)) {
            painter.resize(width, height);
            shown = new int[width * height];
            buffer = new PixelBuffer<>(width, height, IntBuffer.wrap(shown),
                    PixelFormat.getIntArgbPreInstance());
            view.setImage(new WritableImage(buffer));
            painter.zoom = Math.max(painter.zoom, getMinZoom());
            paint();
        }
    }

    void setWorld(World world) {
        this.world = world;
        flash = 0;
        choose(null);
    }

    /** The bacterium to ring and follow, or null. */
    void choose(Organism organism) {
        painter.selected = organism;
        following = organism != null;
    }

    void flash(float x, float y, float radius) {
        flashX = x;
        flashY = y;
        flashRadius = radius;
        flash = FLASH_FRAMES;
    }

    void paint() {
        if (buffer == null || world == null) {
            return;
        }
                Organism chosen = painter.selected;
        moving = flash > 0;
        if (following && chosen != null && !chosen.dead && painter.zoom > getMinZoom() * 1.05f) {
            float dx = CellGrid.delta(painter.cameraX, chosen.getX() + 0.5f, World.WIDTH);
            float dy = CellGrid.delta(painter.cameraY, chosen.getY() + 0.5f, World.HEIGHT);
            painter.cameraX = wrapX(painter.cameraX + 0.15f * dx);
            painter.cameraY = wrapY(painter.cameraY + 0.15f * dy);
            moving |= Math.hypot(dx, dy) * painter.zoom > 1;
        }
        painter.paint(world);
        if (flash > 0) {
            float age = 1 - flash / (float) FLASH_FRAMES;
            for (int i = 0; i < 3; i++) {
                painter.ring(painter.screenX(flashX), painter.screenY(flashY),
                        flashRadius * painter.zoom * age * (1 - 0.2f * i) + 1, 5, 0xFFD27A, (1 - age) * (1 - 0.3f * i));
            }
            flash--;
        }
        buffer.updateBuffer(pixels -> {
            System.arraycopy(painter.getPixels(), 0, shown, 0, shown.length);
            return null;
        });
    }

    private static float wrapX(float x) {
        return wrap(x, World.WIDTH);
    }

    private static float wrapY(float y) {
        return wrap(y, World.HEIGHT);
    }

    private static float wrap(float place, int size) {
        return ((place % size) + size) % size;
    }

    boolean isMoving() {
        return moving;
    }

    /** The zoom at which the world fills the view. */
    private float getMinZoom() {
        return (float) Math.max(getWidth() / World.WIDTH, getHeight() / World.HEIGHT);
    }

    private void drag(MouseEvent event) {
        if (!dragged && Math.hypot(event.getX() - pressX, event.getY() - pressY) < 4) {
            return;
        }
        dragged = true;
        following = false;
                painter.cameraX = wrapX(painter.cameraX - (float) (event.getX() - lastX) / painter.zoom);
        painter.cameraY = wrapY(painter.cameraY - (float) (event.getY() - lastY) / painter.zoom);
        lastX = event.getX();
        lastY = event.getY();
        paint();
    }

    private void release(MouseEvent event) {
        if (dragged || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (event.getClickCount() == 2) {
            painter.zoom = getMinZoom();
            painter.cameraX = World.WIDTH / 2f;
            painter.cameraY = World.HEIGHT / 2f;
        }
                float x = wrapX(painter.cameraX + (float) (event.getX() - getWidth() / 2) / painter.zoom);
        float y = wrapY(painter.cameraY + (float) (event.getY() - getHeight() / 2) / painter.zoom);
        Organism found = event.getClickCount() == 2 ? null : world.simulation.findNear(world.cells, x, y, Math.max(4, 10 / painter.zoom));
        choose(found);
        onPick.accept(found);
        paint();
    }

    /** Zooms on whatever is under the mouse. */
    private void zoom(ScrollEvent event) {
        if (event.getDeltaY() == 0) {
            return;
        }
        float before = painter.zoom;
        painter.zoom = Math.max(getMinZoom(), Math.min(MAX_ZOOM, before * (event.getDeltaY() > 0 ? 1.2f : 1 / 1.2f)));
        float shift = 1 / before - 1 / painter.zoom;
                painter.cameraX = wrapX(painter.cameraX + (float) (event.getX() - getWidth() / 2) * shift);
        painter.cameraY = wrapY(painter.cameraY + (float) (event.getY() - getHeight() / 2) * shift);
        paint();
    }
}
