package com.example.mahila.utils;

/** Normalizes optional profile text from SQLite, preferences, and API payloads. */
public final class ProfileFieldValues {
    private ProfileFieldValues() {}

    /** Missing sentinels are represented by an empty string so EditText hints remain visible. */
    public static String forDisplay(String value) {
        if (value == null) return "";
        String clean = value.trim();
        if (clean.isEmpty() || clean.equalsIgnoreCase("null") || clean.equalsIgnoreCase("undefined")) return "";
        return clean;
    }

    /** Merge remote input without erasing a real saved local value with a missing sentinel. */
    public static String merge(String candidate, String existing) {
        String cleanCandidate = forDisplay(candidate);
        return cleanCandidate.isEmpty() ? forDisplay(existing) : cleanCandidate;
    }

    /** SQLite update helpers treat null as "leave the existing optional field unchanged". */
    public static String forUpdate(String value) {
        String clean = forDisplay(value);
        return clean.isEmpty() ? null : clean;
    }
}
