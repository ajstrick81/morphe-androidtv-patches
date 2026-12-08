package androidx.media3.exoplayer.dash.manifest;

import java.util.List;

/** Host stand-in for media3's Representation (the fields the strip reads). */
public class Representation {
    public final List<BaseUrl> baseUrls;
    public Representation(List<BaseUrl> baseUrls) { this.baseUrls = baseUrls; }
}
