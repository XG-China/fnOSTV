package com.fnostv.android4.config;

import org.json.JSONException;
import org.json.JSONObject;

public final class ServerProfile {
    /** fnOS 网页/影视服务默认 HTTP 端口；用户只填 IP 时自动补全。 */
    private static final String DEFAULT_HTTP_PORT = "5666";

    public final int schemaVersion;
    public final String baseUrl;
    public final String username;
    public final String password;
    public final boolean autoLogin;
    public final boolean trustSslErrors;

    public ServerProfile(String baseUrl, String username, String password, boolean autoLogin, boolean trustSslErrors) {
        this(1, baseUrl, username, password, autoLogin, trustSslErrors);
    }

    private ServerProfile(int schemaVersion, String baseUrl, String username, String password, boolean autoLogin, boolean trustSslErrors) {
        this.schemaVersion = schemaVersion;
        this.baseUrl = normalizeBaseUrl(baseUrl);
        this.username = normalizeText(username).trim();
        this.password = normalizeText(password);
        this.autoLogin = autoLogin;
        this.trustSslErrors = trustSslErrors;
    }

    public boolean isReady() {
        return ProfileValidator.validate(this).isValid();
    }

    /** 服务器地址去掉协议前缀，供设置页展示（例如 192.168.1.100:5666）。 */
    public String hostPort() {
        int index = baseUrl.indexOf("://");
        return index < 0 ? baseUrl : baseUrl.substring(index + 3);
    }

    /** 当前地址是否使用 HTTPS。 */
    public boolean useHttps() {
        return baseUrl.startsWith("https://");
    }

    public JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("schemaVersion", schemaVersion);
        object.put("baseUrl", baseUrl);
        object.put("username", username);
        object.put("password", password);
        object.put("autoLogin", autoLogin);
        object.put("trustSslErrors", trustSslErrors);
        return object;
    }

    public static ServerProfile fromJson(String value) {
        if (value == null || value.length() == 0) {
            return empty();
        }
        try {
            JSONObject object = new JSONObject(value);
            return new ServerProfile(
                    object.optInt("schemaVersion", 1),
                    object.optString("baseUrl"),
                    object.optString("username"),
                    object.optString("password"),
                    object.optBoolean("autoLogin", true),
                    object.optBoolean("trustSslErrors", false));
        } catch (JSONException ignored) {
            return empty();
        }
    }

    public static ServerProfile empty() {
        return new ServerProfile("", "", "", true, false);
    }

    /**
     * 电视端中文输入法容易打出全角字符（例如全角 ＠、全角冒号），
     * 服务端会把全角符号当成不同密码/地址而拒绝，这里统一转成半角。
     */
    public static String normalizeText(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\u3000') {
                builder.append(' ');
            } else if (c >= '\uFF01' && c <= '\uFF5E') {
                builder.append((char) (c - 0xFEE0));
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private static String normalizeBaseUrl(String raw) {
        String url = normalizeText(raw).trim();
        if (url.length() == 0) {
            return "";
        }
        // 允许只输入 "IP:端口" 或 "域名:端口"：默认补 http://，显式写了 https:// 则保留。
        if (url.startsWith("https://")) {
            url = "https://" + stripSlashes(url.substring(8));
        } else if (url.startsWith("http://")) {
            url = "http://" + stripSlashes(url.substring(7));
        } else {
            url = "http://" + stripSlashes(url);
        }
        // 只填了 IP/域名 没写端口时补 fnOS 默认 5666，避免连到 80 端口返回 501。
        if (url.startsWith("http://")) {
            url = applyDefaultHttpPort(url);
        }
        return url;
    }

    private static String applyDefaultHttpPort(String url) {
        String rest = url.substring("http://".length());
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String authority = rest.substring(0, end);
        if (authority.length() == 0 || hasPort(authority)) {
            return url;
        }
        return "http://" + authority + ":" + DEFAULT_HTTP_PORT + rest.substring(end);
    }

    private static boolean hasPort(String authority) {
        if (authority.startsWith("[")) {
            int close = authority.indexOf(']');
            return close >= 0 && close + 1 < authority.length() && authority.charAt(close + 1) == ':';
        }
        return authority.indexOf(':') >= 0;
    }

    private static String stripSlashes(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
