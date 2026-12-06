package androidx.media3.exoplayer.dash.manifest;

import android.net.Uri;
import java.util.List;

/** Host stand-in with media3 1.4.1's DashManifest constructor, fields and period maths. */
public class DashManifest {
    public final long availabilityStartTimeMs, durationMs, minBufferTimeMs;
    public final boolean dynamic;
    public final long minUpdatePeriodMs, timeShiftBufferDepthMs, suggestedPresentationDelayMs, publishTimeMs;
    public final ProgramInformation programInformation;
    public final UtcTimingElement utcTiming;
    public final ServiceDescriptionElement serviceDescription;
    public final Uri location;
    private final List<Period> periods;

    public DashManifest(long availabilityStartTimeMs, long durationMs, long minBufferTimeMs, boolean dynamic,
                        long minUpdatePeriodMs, long timeShiftBufferDepthMs, long suggestedPresentationDelayMs,
                        long publishTimeMs, ProgramInformation programInformation, UtcTimingElement utcTiming,
                        ServiceDescriptionElement serviceDescription, Uri location, List<Period> periods) {
        this.availabilityStartTimeMs = availabilityStartTimeMs;
        this.durationMs = durationMs;
        this.minBufferTimeMs = minBufferTimeMs;
        this.dynamic = dynamic;
        this.minUpdatePeriodMs = minUpdatePeriodMs;
        this.timeShiftBufferDepthMs = timeShiftBufferDepthMs;
        this.suggestedPresentationDelayMs = suggestedPresentationDelayMs;
        this.publishTimeMs = publishTimeMs;
        this.programInformation = programInformation;
        this.utcTiming = utcTiming;
        this.serviceDescription = serviceDescription;
        this.location = location;
        this.periods = periods;
    }

    public final int getPeriodCount() { return periods.size(); }

    public final Period getPeriod(int index) { return periods.get(index); }

    // Same as media3: the gap to the next period's start, or to the end for the last one.
    public final long getPeriodDurationMs(int index) {
        return index == periods.size() - 1
                ? durationMs - periods.get(index).startMs
                : periods.get(index + 1).startMs - periods.get(index).startMs;
    }
}
