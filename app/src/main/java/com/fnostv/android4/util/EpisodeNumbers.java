package com.fnostv.android4.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从剧集/季标题里解析集号、季号。
 *
 * <p>飞牛部分媒体库（例如混合了多集文件的少儿动画）不会填 season_number/episode_number，
 * 标题里却带「第 12 集」「Season 2」「S01E12」等信息。用它兜底排序，避免按字符串排成
 * 第 1、10、11、2 集。</p>
 */
public final class EpisodeNumbers {
    private static final Pattern EP_CN = Pattern.compile("第\\s*(\\d{1,4})\\s*[集话話回]");
    private static final Pattern EP_EN = Pattern.compile("(?i)\\b(?:episode|ep|e)\\s*[._\\- ]?\\s*(\\d{1,4})\\b");
    private static final Pattern EP_S = Pattern.compile("(?i)\\bS\\d{1,2}\\s*E(\\d{1,4})\\b");
    private static final Pattern EP_CN_NUM = Pattern.compile("第\\s*([零一二两三四五六七八九十百]+)\\s*[集话話回]");
    private static final Pattern EP_LEADING = Pattern.compile("^\\s*(\\d{1,4})\\s*[.、)_\\- ]");
    private static final Pattern SEASON_CN = Pattern.compile("第\\s*(\\d{1,2})\\s*季");
    private static final Pattern SEASON_EN = Pattern.compile("(?i)season\\s*[._\\- ]?\\s*(\\d{1,2})\\b");
    private static final Pattern SEASON_S = Pattern.compile("(?i)\\bS(\\d{1,2})\\s*E\\d+");
    private static final Pattern SEASON_CN_NUM = Pattern.compile("第\\s*([零一二两三四五六七八九十]+)\\s*季");

    private EpisodeNumbers() {
    }

    /** 解析集号，失败返回 -1。 */
    public static int parseEpisode(String text) {
        if (text == null || text.length() == 0) {
            return -1;
        }
        int value = firstInt(EP_CN, text);
        if (value > 0) {
            return value;
        }
        value = firstInt(EP_S, text);
        if (value > 0) {
            return value;
        }
        value = firstInt(EP_EN, text);
        if (value > 0) {
            return value;
        }
        Matcher cn = EP_CN_NUM.matcher(text);
        if (cn.find()) {
            value = chineseNumber(cn.group(1));
            if (value > 0) {
                return value;
            }
        }
        return firstInt(EP_LEADING, text);
    }

    /** 解析季号，失败返回 -1。 */
    public static int parseSeason(String text) {
        if (text == null || text.length() == 0) {
            return -1;
        }
        int value = firstInt(SEASON_CN, text);
        if (value > 0) {
            return value;
        }
        value = firstInt(SEASON_EN, text);
        if (value > 0) {
            return value;
        }
        value = firstInt(SEASON_S, text);
        if (value > 0) {
            return value;
        }
        Matcher cn = SEASON_CN_NUM.matcher(text);
        if (cn.find()) {
            value = chineseNumber(cn.group(1));
            if (value > 0) {
                return value;
            }
        }
        return -1;
    }

    private static int firstInt(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            try {
                int value = Integer.parseInt(matcher.group(1));
                if (value > 0) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    /** 简单中文数字：一 ~ 九百九十九。 */
    private static int chineseNumber(String text) {
        if (text == null || text.length() == 0) {
            return -1;
        }
        int total = 0;
        int current = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int digit = chineseDigit(c);
            if (digit >= 0) {
                current = digit;
                continue;
            }
            if (c == '十') {
                total += (current == 0 ? 1 : current) * 10;
                current = 0;
            } else if (c == '百') {
                total += (current == 0 ? 1 : current) * 100;
                current = 0;
            } else {
                return -1;
            }
        }
        return total + current;
    }

    private static int chineseDigit(char c) {
        switch (c) {
            case '零':
                return 0;
            case '一':
                return 1;
            case '二':
            case '两':
                return 2;
            case '三':
                return 3;
            case '四':
                return 4;
            case '五':
                return 5;
            case '六':
                return 6;
            case '七':
                return 7;
            case '八':
                return 8;
            case '九':
                return 9;
            default:
                return -1;
        }
    }
}
