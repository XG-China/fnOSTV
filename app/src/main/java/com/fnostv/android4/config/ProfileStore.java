package com.fnostv.android4.config;

import android.content.Context;
import android.content.SharedPreferences;

import com.fnostv.android4.util.Constants;
import com.fnostv.android4.util.Logger;

import org.json.JSONException;

public final class ProfileStore {
    private final SharedPreferences preferences;

    public ProfileStore(Context context) {
        preferences = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
    }

    public ServerProfile load() {
        String raw = preferences.getString(Constants.PROFILE_KEY, "");
        ServerProfile profile = ServerProfile.fromJson(raw);
        // 老配置里可能有全角字符或缺少端口：读到后顺手写回规范化结果，设置页也显示修正后的地址。
        if (profile.baseUrl.length() > 0) {
            try {
                String normalized = profile.toJson().toString();
                if (!normalized.equals(raw)) {
                    preferences.edit().putString(Constants.PROFILE_KEY, normalized).commit();
                }
            } catch (JSONException ignored) {
            }
        }
        return profile;
    }

    public void save(ServerProfile profile) {
        try {
            boolean saved = preferences.edit().putString(Constants.PROFILE_KEY, profile.toJson().toString()).commit();
            if (!saved) {
                Logger.w("Server profile commit returned false");
            }
        } catch (JSONException exception) {
            Logger.w("Failed to serialize server profile", exception);
        }
    }
}
