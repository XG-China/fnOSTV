package com.fnostv.android4.config;

public final class ServerProfileTest {
    public static void main(String[] args) {
        fullwidthPasswordNormalizedToHalfwidth();
        defaultHttpPortAddedWhenMissing();
        explicitPortAndHttpsKept();
    }

    private static void fullwidthPasswordNormalizedToHalfwidth() {
        ServerProfile profile = new ServerProfile("http://10.0.0.40:5666", " Admin ", "\uFF20920323xG", true, false);
        assertEquals("Admin", profile.username);
        assertEquals("@920323xG", profile.password);
    }

    private static void defaultHttpPortAddedWhenMissing() {
        ServerProfile profile = new ServerProfile("10.0.0.40", "Admin", "pass", true, false);
        assertEquals("http://10.0.0.40:5666", profile.baseUrl);
        ServerProfile fullwidth = new ServerProfile("\uFF11\uFF10.0.0.40\uFF1A5666", "Admin", "pass", true, false);
        assertEquals("http://10.0.0.40:5666", fullwidth.baseUrl);
    }

    private static void explicitPortAndHttpsKept() {
        ServerProfile explicit = new ServerProfile("http://10.0.0.40:8080", "Admin", "pass", true, false);
        assertEquals("http://10.0.0.40:8080", explicit.baseUrl);
        ServerProfile https = new ServerProfile("https://nas.example.com", "Admin", "pass", true, false);
        assertEquals("https://nas.example.com", https.baseUrl);
    }

    private static void assertEquals(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but was " + actual);
        }
    }
}
