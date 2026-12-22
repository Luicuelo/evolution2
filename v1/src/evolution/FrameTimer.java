package evolution;

/** Turns the pulses of the screen into 60 ticks per second. */
final class FrameTimer {
    private static final long TICK_NANOS = 1_000_000_000L / 60;
    /** A slow frame recovers this many ticks at most; the rest are dropped. */
    private static final int MAX_TICKS = 4;

    private long last;
    private long pending;
    private boolean running;

    void reset() {
        running = false;
    }

    /** The ticks due since the previous pulse. */
    int pulse(long now) {
        if (!running) {
            running = true;
            last = now;
            // Half a tick of slack, so the jitter of a 60 Hz screen does not give 0 and then 2.
            pending = TICK_NANOS / 2;
            return 1;
        }
        pending += now - last;
        last = now;
        long ticks = pending / TICK_NANOS;
        pending -= ticks * TICK_NANOS;
        return (int) Math.min(ticks, MAX_TICKS);
    }
}
