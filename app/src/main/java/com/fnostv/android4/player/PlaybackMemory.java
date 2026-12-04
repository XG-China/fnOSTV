package com.fnostv.android4.player;

import android.content.Context;
import android.content.SharedPreferences;

import com.fnostv.android4.util.Constants;
import com.fnostv.android4.util.Logger;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 按片记住"哪种解码方式能正常播"。
 *
 * <p>Android 电视的硬解能力差异很大：同一部片在这台机器上硬解正常，换台机器可能花屏/黑屏。
 * 这里只做两件事：
 * <ul>
 *   <li>首帧出来后记录当前成功方式；</li>
 *   <li>最终失败时记录降级后的方式。</li>
 * </ul>
 * 下次播放同一部片（guid 相同）直接走记录的方式，避免每次都在黑屏里重试。
 */
public final class PlaybackMemory {
    public static final int MODE_AUTO = 0;
    /** 原画直连 + 系统播放器（厂商硬解）。 */
    public static final int MODE_SYSTEM = 1;
    /** 原画直连 + VLC 硬解。 */
    public static final int MODE_VLC_HW = 2;
    /** 原画直连 + VLC 软解。 */
    public static final int MODE_VLC_SW = 3;
    /** 服务器转码 HLS + 硬解。 */
    public static final int MODE_TC_HW = 4;
    /** 服务器转码 HLS + 软解。 */
    public static final int MODE_TC_SW = 5;

    private static final String KEY = "playback_modes";
    private static final String KEY_VERSION = "playback_modes_v";
    /** 解码决策逻辑变更时递增：旧记录可能基于旧规则（例如全部记成软解），升级后清空重学。 */
    private static final int MODE_STORE_VERSION = 4;
    private static final int MAX_ENTRIES = 240;

    private static SharedPreferences preferences;
    private static JSONObject modes;
    private static final Map<String, Integer> cache = new LinkedHashMap<String, Integer>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    private PlaybackMemory() {
    }

    public static synchronized void init(Context context) {
        if (preferences != null || context == null) {
            return;
        }
        preferences = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
        if (preferences.getInt(KEY_VERSION, 0) != MODE_STORE_VERSION) {
            // 旧版本的解码记忆可能来自旧规则（比如全被记成软解），升级后清空重学
            preferences.edit().remove(KEY).putInt(KEY_VERSION, MODE_STORE_VERSION).apply();
            cache.clear();
        }
        reload();
    }

    private static void reload() {
        modes = new JSONObject();
        if (preferences == null) {
            return;
        }
        try {
            String raw = preferences.getString(KEY, "");
            if (raw != null && raw.length() > 0) {
                modes = new JSONObject(raw);
            }
        } catch (Exception ex) {
            Logger.w("PlaybackMemory parse failed: " + ex.getMessage());
            modes = new JSONObject();
        }
    }

    public static synchronized int modeFor(String guid) {
        if (guid == null || guid.length() == 0) {
            return MODE_AUTO;
        }
        Integer value = cache.get(guid);
        if (value != null) {
            return value;
        }
        if (modes == null) {
            reload();
        }
        int mode = modes == null ? MODE_AUTO : modes.optInt(guid, MODE_AUTO);
        cache.put(guid, mode);
        return mode;
    }

    public static synchronized void remember(String guid, int mode) {
        if (guid == null || guid.length() == 0 || mode == MODE_AUTO) {
            return;
        }
        if (modes == null) {
            reload();
        }
        try {
            cache.put(guid, mode);
            if (modes != null) {
                modes.put(guid, mode);
                trim(modes);
                if (preferences != null) {
                    preferences.edit().putString(KEY, modes.toString()).apply();
                }
            }
        } catch (Exception ex) {
            Logger.w("PlaybackMemory save failed: " + ex.getMessage());
        }
    }

    private static void trim(JSONObject object) {
        try {
            while (object.length() > MAX_ENTRIES) {
                Iterator<String> keys = object.keys();
                if (!keys.hasNext()) {
                    return;
                }
                object.remove(keys.next());
            }
        } catch (Exception ignored) {
        }
    }

    /** 失败后往哪一级降：系统 → VLC硬解 → VLC软解 → 转码硬解 → 转码软解。 */
    public static int downgrade(int mode) {
        switch (mode) {
            case MODE_SYSTEM:
                return MODE_VLC_HW;
            case MODE_VLC_HW:
                return MODE_VLC_SW;
            case MODE_VLC_SW:
                return MODE_TC_HW;
            case MODE_TC_HW:
                return MODE_TC_SW;
            default:
                return MODE_TC_SW;
        }
    }

    public static boolean isDirect(int mode) {
        return mode == MODE_SYSTEM || mode == MODE_VLC_HW || mode == MODE_VLC_SW;
    }

    public static boolean isTranscode(int mode) {
        return mode == MODE_TC_HW || mode == MODE_TC_SW;
    }

    public static String label(int mode) {
        switch (mode) {
            case MODE_SYSTEM:
                return "系统硬解";
            case MODE_VLC_HW:
                return "VLC 硬解";
            case MODE_VLC_SW:
                return "VLC 软解";
            case MODE_TC_HW:
                return "转码硬解";
            case MODE_TC_SW:
                return "转码软解";
            default:
                return "自动";
        }
    }
}

