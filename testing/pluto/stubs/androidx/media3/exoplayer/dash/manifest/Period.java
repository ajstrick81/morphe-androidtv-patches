package androidx.media3.exoplayer.dash.manifest;

import java.util.List;

/** Host stand-in with media3 1.4.1's Period fields and constructor. */
public class Period {
    public final String id;
    public final long startMs;
    public final List<AdaptationSet> adaptationSets;
    public final List<EventStream> eventStreams;
    public final Descriptor assetIdentifier;

    public Period(String id, long startMs, List<AdaptationSet> adaptationSets,
                  List<EventStream> eventStreams, Descriptor assetIdentifier) {
        this.id = id;
        this.startMs = startMs;
        this.adaptationSets = adaptationSets;
        this.eventStreams = eventStreams;
        this.assetIdentifier = assetIdentifier;
    }
}
