package androidx.media3.exoplayer.dash.manifest;

import java.util.List;

/** Host stand-in for media3's AdaptationSet (the fields the strip reads). */
public class AdaptationSet {
    public final List<Representation> representations;
    public AdaptationSet(List<Representation> representations) { this.representations = representations; }
}
