package com.fnostv.android4.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;

import com.fnostv.android4.util.Constants;
import com.fnostv.android4.util.Logger;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 运行时探测电视芯片能不能硬解某个编码/分辨率。
 *
 * <p>不维护机型表，直接向系统要一个硬件解码器，用真实宽高试 configure：
 * 成功才认为能硬解。结果缓存，换电视只需探测一次。
 *
 * <p>注意：探测只能证明"能配置"，不能发现花屏/绿边这类画质问题；
 * 那类问题交给按片记忆和手动解码方式兜底。
 */
public final class HardwareDecodeProbe {
    /** 探测成功的缓存（跨进程保留）。 */
    private static final Map<String, Boolean> OK_CACHE = new HashMap<String, Boolean>();
    /** 探测失败的短期缓存：避免同一部片反复创建解码器，但资源冲突造成的误判会很快过期。 */
    private static final Map<String, Long> FAIL_CACHE = new HashMap<String, Long>();
    private static final long FAIL_TTL_MS = 2L * 60L * 1000L;
    private static SharedPreferences preferences;

    private HardwareDecodeProbe() {
    }

    public static synchronized void init(Context context) {
        if (preferences != null || context == null) {
            return;
        }
        preferences = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * @param codec 服务端 codec_name：h264 / hevc / h265…
     * @return true 表示系统里有可用的硬件解码器；拿不到宽高或未知编码时返回 true（交给播放器自己试）
     */
    public static synchronized boolean canDecode(String codec, int width, int height) {
        String mime = mimeOf(codec);
        if (mime.length() == 0) {
            return true;
        }
        // Android 4.4 的 MTK OMX 在"试配置"4K 解码器时可能把整机拖重启（实测 4K HEVC），
        // 老系统只做安全的"有没有硬件解码器"查询，不做真实 configure。
        if (android.os.Build.VERSION.SDK_INT < 21) {
            return findHardwareDecoder(mime).length() > 0;
        }
        if (width <= 0 || height <= 0) {
            return true;
        }
        String key = mime + "_" + width + "x" + height;
        if (OK_CACHE.containsKey(key)) {
            return true;
        }
        if (preferences != null && preferences.getBoolean("dec_probe_" + key, false)) {
            OK_CACHE.put(key, true);
            return true;
        }
        Long failedAt = FAIL_CACHE.get(key);
        if (failedAt != null && System.currentTimeMillis() - failedAt < FAIL_TTL_MS) {
            return false;
        }

        boolean ok = probe(mime, width, height);
        if (ok) {
            OK_CACHE.put(key, true);
            if (preferences != null) {
                preferences.edit().putBoolean("dec_probe_" + key, true).apply();
            }
        } else {
            FAIL_CACHE.put(key, System.currentTimeMillis());
        }
        return ok;
    }

    private static String mimeOf(String codec) {
        String value = codec == null ? "" : codec.trim().toLowerCase(Locale.US);
        if (value.equals("h264") || value.equals("avc") || value.equals("h.264")) {
            return "video/avc";
        }
        if (value.equals("hevc") || value.equals("h265") || value.equals("h.265")
                || value.equals("hevc_main")) {
            return "video/hevc";
        }
        return "";
    }

    private static boolean probe(String mime, int width, int height) {
        String name = findHardwareDecoder(mime);
        if (name.length() == 0) {
            Logger.w("decode probe: no hardware decoder for " + mime + " " + width + "x" + height);
            return false;
        }
        MediaCodec codec = null;
        try {
            codec = MediaCodec.createByCodecName(name);
            MediaFormat format = MediaFormat.createVideoFormat(mime, width, height);
            codec.configure(format, null, null, 0);
            return true;
        } catch (Throwable ex) {
            Logger.w("decode probe failed " + mime + " " + width + "x" + height + " @" + name
                    + ": " + ex.getMessage());
            return false;
        } finally {
            if (codec != null) {
                try {
                    codec.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 找一个厂商硬件解码器（排除 Google/软件实现）。 */
    private static String findHardwareDecoder(String mime) {
        try {
            int count = MediaCodecList.getCodecCount();
            for (int i = 0; i < count; i++) {
                MediaCodecInfo info = MediaCodecList.getCodecInfoAt(i);
                if (info == null || info.isEncoder()) {
                    continue;
                }
                String name = info.getName();
                if (name == null) {
                    continue;
                }
                String lower = name.toLowerCase(Locale.US);
                if (lower.indexOf("google") >= 0 || lower.indexOf(".android.") >= 0
                        || lower.indexOf("software") >= 0 || lower.indexOf(".sw.") >= 0) {
                    continue;
                }
                String[] types = info.getSupportedTypes();
                if (types == null) {
                    continue;
                }
                for (int t = 0; t < types.length; t++) {
                    if (mime.equalsIgnoreCase(types[t])) {
                        return name;
                    }
                }
            }
        } catch (Throwable ex) {
            Logger.w("decode probe enumerate failed: " + ex.getMessage());
        }
        return "";
    }
}
