package com.example.mahila;

import org.osmdroid.util.GeoPoint;

public final class MedicalLocationHelper {

    private MedicalLocationHelper() {
    }

    public static boolean isValidLocation(GeoPoint location) {
        if (location == null) {
            return false;
        }

        if (!Double.isFinite(location.getLatitude()) || !Double.isFinite(location.getLongitude())) {
            return false;
        }

        return Math.abs(location.getLatitude()) <= 90.0 && Math.abs(location.getLongitude()) <= 180.0;
    }

    public static String buildUnavailableMessage(String category) {
        String cleanCategory = category == null || category.trim().isEmpty() ? "healthcare providers" : category.trim();
        return "Location unavailable. Use GPS or enter a city name above to search for " + cleanCategory + " nearby.";
    }

    public static String formatLocation(GeoPoint location) {
        if (!isValidLocation(location)) {
            return "Location unavailable";
        }
        return String.format(java.util.Locale.US, "%.4f, %.4f", location.getLatitude(), location.getLongitude());
    }
}
