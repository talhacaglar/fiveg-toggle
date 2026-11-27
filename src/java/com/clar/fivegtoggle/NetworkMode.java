package com.clar.fivegtoggle;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public enum NetworkMode {
    AUTO("11001101001110000111", "Otomatik (2G–5G)", "Otomatik", "2G / 3G / 4.5G / 5G hepsi aktif"),
    NR_LTE("11000001000000000000", "5G + 4.5G", "5G + 4.5G", "5G NSA/SA + 4.5G aktif · 2G/3G kapalı"),
    NR_ONLY("10000000000000000000", "Yalnızca 5G (SA)", "Sadece 5G", "Saf 5G SA · NSA baz istasyonunda sinyal kesilir"),
    UNKNOWN("", "Bilinmiyor", "Bilinmiyor", "Şebeke durumu okunamadı");

    public final String bitmask;
    public final String title;
    public final String shortLabel;
    public final String description;

    NetworkMode(String bitmask, String title, String shortLabel, String description) {
        this.bitmask = bitmask;
        this.title = title;
        this.shortLabel = shortLabel;
        this.description = description;
    }

    public boolean isFiveGLocked() {
        return this == NR_LTE || this == NR_ONLY;
    }

    public static NetworkMode parseAllowedString(String raw) {
        if (raw == null) return UNKNOWN;
        String clean = raw.trim();
        if (clean.isEmpty() || clean.contains("No valid") || clean.contains("failed") || clean.startsWith("ERR:")) {
            return UNKNOWN;
        }
        Set<String> tokens = new HashSet<>(Arrays.asList(clean.split("\\|")));
        boolean hasLegacy = tokens.contains("GSM")
                || tokens.contains("GPRS")
                || tokens.contains("EDGE")
                || tokens.contains("UMTS")
                || tokens.contains("HSPA")
                || tokens.contains("HSPA+")
                || tokens.contains("HSDPA")
                || tokens.contains("HSUPA");
        boolean hasLte = tokens.contains("LTE") || tokens.contains("LTE-CA");
        boolean hasNr = tokens.contains("NR");

        if (hasLegacy) {
            return AUTO;
        }
        if (hasNr && hasLte) {
            return NR_LTE;
        }
        if (hasNr) {
            return NR_ONLY;
        }
        return UNKNOWN;
    }
}
