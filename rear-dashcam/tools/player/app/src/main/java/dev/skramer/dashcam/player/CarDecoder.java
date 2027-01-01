package dev.skramer.dashcam.player;

import android.media.MediaCodecList;
import android.util.Log;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import java.util.Collections;
import java.util.List;

/**
 * Names the head unit's hardware H.264 decoder to Media3, all these recordings need. Media3's own
 * search asks about every decoder in the firmware's list, which names some that can't be created,
 * and gives up. The original dashcam needs the Video Codec Fix package for that, which changes
 * /system/etc/media_codecs.xml; this way nothing in /system changes.
 */
final class CarDecoder implements MediaCodecSelector {
    private static final String NAME = "OMX.TCC.avcdec", AVC = "video/avc";

    @Override
    public List<MediaCodecInfo> getDecoderInfos(String mimeType, boolean secure, boolean tunneling) {
        if (!AVC.equals(mimeType) || secure || tunneling) return Collections.emptyList();
        return Collections.singletonList(MediaCodecInfo.newInstance(NAME, AVC, AVC, capabilities(),
                true, false, true, true, false));
    }

    /** What the firmware says about this one decoder; null (unknown) if it won't say. */
    @SuppressWarnings("deprecation")
    private static android.media.MediaCodecInfo.CodecCapabilities capabilities() {
        try {
            for (int i = 0, n = MediaCodecList.getCodecCount(); i < n; i++) {
                android.media.MediaCodecInfo c = MediaCodecList.getCodecInfoAt(i);
                if (NAME.equals(c.getName())) return c.getCapabilitiesForType(AVC);
            }
        } catch (RuntimeException e) {
            Log.w("DashcamPlayer", "can't ask about " + NAME, e);
        }
        return null;
    }
}
