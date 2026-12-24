package ajstrick81.morphe.extension.primevideo.live;

/**
 * Decides when a live break is over and the slate can lift (#381).
 *
 * WHY: some breaks end with one or two 15 s ads that already run at the game's
 * 60.00 fps, with the same flags, format and parameter sets, so frame spacing alone
 * takes them for the game. They were made at 24 or 30 fps and converted, so they
 * repeat pictures, and a repeated picture compresses to almost nothing. In the
 * capture of 2026-12-23 (Nuggets at Lakers) both trailing ads had such a frame at
 * least every 0.92 s from start to end, while 94% of the seconds of normal play had
 * none.
 *
 * RULE: once full rate has lasted {@link #FULL_RATE_US}, lift after {@link #CLEAN_US}
 * without a near-empty frame, or after {@link #MAX_WAIT_US} at most. Near-empty is
 * less than {@link #SHARE} of the average of the 60 frames before it. On the four
 * captured breaks every SHARE from 0.055 to 0.065 with 1.0 to 1.5 s gave the right
 * answer; that is one game, so the numbers may need to move. If the sizes aren't
 * coming in, lift on frame spacing alone, as before.
 *
 * Frames are queued in decode order, ahead of the picture. They are taken in
 * presentation order as the matching decoded frame comes out, so the decision keeps
 * step with the screen. Only sizes are kept.
 *
 * No Android dependency, so it runs on the host: see testing/LiveBreakEndTest.java.
 */
public final class LiveBreakEnd {

    /** What the last frame meant for a break that is on. */
    public enum Step {
        /** Nothing new. */
        NONE,
        /** The 30 fps ads are over; from here it is the game or a trailing ad. */
        FULL_RATE_BACK,
        /** 30 fps came back, so the break goes on. */
        SLOW_AGAIN,
        /** The break is over. */
        LIFT,
    }

    static final long FULL_RATE_US = 600_000L;
    static final long CLEAN_US = 1_250_000L;
    static final long MAX_WAIT_US = 35_000_000L;     // two 15 s ads and a bit
    static final long SLOW_AGAIN_US = 100_000L;      // 3 slow frames in a row; one lost frame is not an ad

    static final double SHARE = 0.06;
    static final int HISTORY = 60;               // frames in the average
    static final int MIN_HISTORY = 30;           // fewer than this says nothing
    static final int MAX_MISSING = 30;           // decoded frames with no size before giving up on sizes
    static final int CAPACITY = 512;             // queued to the decoder but not shown yet
    static final long JUMP_BACK_US = 400_000L;   // more than any picture reordering
    static final long JUMP_AHEAD_US = 1_000_000L;

    // Frames queued but not shown yet, sorted by presentation time.
    private final long[] pts = new long[CAPACITY];
    private final int[] size = new int[CAPACITY];
    private int held = 0;
    private long newest = Long.MIN_VALUE;

    // Sizes of the last shown frames.
    private final int[] past = new int[HISTORY];
    private int pastN = 0;
    private int pastAt = 0;
    private long pastSum = 0;
    private int missing = 0;

    private boolean repeat = false;              // the last shown frame repeats a picture
    private long cleanUs = 0;                    // full-rate video since the last repeated picture
    private boolean waiting = false;
    private long waitedUs = 0;
    private int waitRepeats = 0;
    private String why = "";

    /** A new playback session. */
    public synchronized void reset() {
        held = 0;
        newest = Long.MIN_VALUE;
        pastN = 0;
        pastAt = 0;
        pastSum = 0;
        missing = 0;
        repeat = false;
        cleanUs = 0;
        waiting = false;
    }

    /** One compressed frame, in decode order. */
    public synchronized void queued(long ptsUs, int bytes) {
        if (bytes <= 0) return;
        if (newest != Long.MIN_VALUE
                && (ptsUs < newest - JUMP_BACK_US || ptsUs > newest + JUMP_AHEAD_US)) {
            held = 0;                                // the stream clock jumped; old times mean nothing now
            newest = Long.MIN_VALUE;
        }
        if (held == CAPACITY) drop(1);
        int i = held++;
        while (i > 0 && pts[i - 1] > ptsUs) {
            pts[i] = pts[i - 1];
            size[i] = size[i - 1];
            i--;
        }
        pts[i] = ptsUs;
        size[i] = bytes;
        if (newest == Long.MIN_VALUE || ptsUs > newest) newest = ptsUs;
    }

    /**
     * The decoded frame at ptsUs came out, stepUs after the one before it. slowRunUs
     * is how long half-rate spacing has lasted. Call it for every frame, break or not.
     */
    public synchronized void shown(long ptsUs, long stepUs, long slowRunUs) {
        take(ptsUs);
        if (repeat || slowRunUs >= SLOW_AGAIN_US) cleanUs = 0;
        else cleanUs += stepUs;
    }

    /** The decoded frame at ptsUs came out after a jump in the stream clock. */
    public synchronized void jumped(long ptsUs) {
        take(ptsUs);
        cleanUs = 0;
    }

    /** Only while a break is on, after {@link #shown}. slowAgainUs is what raises the slate. */
    public synchronized Step step(long stepUs, long fastRunUs, long slowRunUs, long slowAgainUs) {
        if (!waiting) {
            if (fastRunUs < FULL_RATE_US) return Step.NONE;
            waiting = true;
            waitedUs = 0;
            waitRepeats = 0;
            return Step.FULL_RATE_BACK;
        }
        waitedUs += stepUs;
        if (repeat) waitRepeats++;
        if (slowRunUs >= slowAgainUs) {
            waiting = false;
            return Step.SLOW_AGAIN;
        }
        if (pastN < MIN_HISTORY || missing >= MAX_MISSING) why = "no frame sizes";
        else if (cleanUs >= CLEAN_US && fastRunUs >= FULL_RATE_US) why = "no repeated frames for " + cleanUs / 1000 + " ms";
        else if (waitedUs >= MAX_WAIT_US) why = "waited long enough";
        else return Step.NONE;
        waiting = false;
        return Step.LIFT;
    }

    /** For the log line of the last LIFT or SLOW_AGAIN. */
    public synchronized String summary() {
        return why + "; waited " + waitedUs / 1000 + " ms, repeated frames " + waitRepeats;
    }

    public synchronized long waitedMs() {
        return waitedUs / 1000;
    }

    private void take(long ptsUs) {
        repeat = false;
        int n = 0;
        while (n < held && pts[n] <= ptsUs) {
            int s = size[n++];
            if (pastN >= MIN_HISTORY && s < SHARE * pastSum / pastN) repeat = true;
            if (pastN == HISTORY) pastSum -= past[pastAt]; else pastN++;
            past[pastAt] = s;
            pastSum += s;
            pastAt = (pastAt + 1) % HISTORY;
        }
        if (n > 0) {
            drop(n);
            missing = 0;
        } else if (missing < MAX_MISSING) {
            missing++;
        }
    }

    private void drop(int n) {
        held -= n;
        System.arraycopy(pts, n, pts, 0, held);
        System.arraycopy(size, n, size, 0, held);
    }
}
