package com.example.mahila;

import java.util.Locale;
import java.util.Map;

/** Pure rules for translating Mahila care categories into OpenStreetMap healthcare tags. */
public final class HealthcareSearchRules {
    public static final String GYNECOLOGISTS = "Gynecologists";
    public static final String HOSPITALS = "Hospitals";
    public static final String CLINICS = "Clinics";
    public static final String WOMEN_CENTERS = "Women Centers";
    public static final int DEFAULT_RADIUS_METERS = 10_000;
    public static final int PAGE_SIZE = 20;

    private static final String GYNE_TERMS = "gynaecology|gynecology|obstetrics|gynaecologist|gynecologist|ob-gyn|obstetrician";
    private static final String WOMEN_TERMS = "women|woman|female|maternity|reproductive|gynaec|gynec|obstetric|midwife";

    private HealthcareSearchRules() { }

    public static String buildOverpassQuery(String category, double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("A valid search location is required.");
        }
        String around = "(around:" + DEFAULT_RADIUS_METERS + "," + latitude + "," + longitude + ")";
        StringBuilder query = new StringBuilder("[out:json][timeout:25];(");
        switch (normalizeCategory(category)) {
            case GYNECOLOGISTS:
                append(query, "nwr" + around + "[\"healthcare:speciality\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"healthcare:specialty\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"doctor:speciality\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"doctor:specialty\"~\"" + GYNE_TERMS + "\",i];");
                break;
            case HOSPITALS:
                append(query, "nwr" + around + "[\"amenity\"=\"hospital\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"hospital\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"birthing_centre\"];");
                break;
            case CLINICS:
                append(query, "nwr" + around + "[\"amenity\"=\"clinic\"];");
                append(query, "nwr" + around + "[\"amenity\"=\"doctors\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"clinic\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"doctor\"];");
                append(query, "nwr" + around + "[\"office\"=\"healthcare\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"centre\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"midwife\"];");
                append(query, "nwr" + around + "[\"healthcare\"=\"birthing_centre\"];");
                break;
            case WOMEN_CENTERS:
                append(query, "nwr" + around + "[\"healthcare:speciality\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"healthcare:specialty\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"doctor:specialty\"~\"" + GYNE_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"healthcare\"~\"hospital|clinic|doctor|centre|center|midwife|birthing_centre\"][\"name\"~\"" + WOMEN_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"amenity\"~\"hospital|clinic|doctors\"][\"name\"~\"" + WOMEN_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"social_facility\"][\"name\"~\"" + WOMEN_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"amenity\"~\"community_centre|social_centre\"][\"name\"~\"" + WOMEN_TERMS + "\",i];");
                append(query, "nwr" + around + "[\"office\"=\"association\"][\"name\"~\"" + WOMEN_TERMS + "\",i];");
                break;
            default:
                throw new IllegalArgumentException("Unsupported healthcare category.");
        }
        return query.append(");out center;").toString();
    }

    public static String normalizeCategory(String category) {
        if (category == null) return "";
        String value = category.trim().toLowerCase(Locale.ROOT);
        if (value.equals("gynecologists") || value.equals("gynaecologists")) return GYNECOLOGISTS;
        if (value.equals("hospitals") || value.equals("hospital")) return HOSPITALS;
        if (value.equals("clinics") || value.equals("clinic")) return CLINICS;
        if (value.equals("women centers") || value.equals("women centres") || value.equals("women's centers")) return WOMEN_CENTERS;
        return "";
    }

    public static boolean isRelevant(String category, Map<String, String> tags) {
        if (tags == null) return false;
        String kind = normalizeCategory(category);
        String amenity = value(tags, "amenity");
        String healthcare = value(tags, "healthcare");
        String speciality = value(tags, "healthcare:speciality") + " " + value(tags, "healthcare:specialty")
                + " " + value(tags, "doctor:speciality") + " " + value(tags, "doctor:specialty");
        String name = value(tags, "name");
        switch (kind) {
            case GYNECOLOGISTS:
                return containsWomenSpecialty(speciality);
            case HOSPITALS:
                return amenity.equals("hospital") || healthcare.equals("hospital") || healthcare.equals("birthing_centre");
            case CLINICS:
                return amenity.equals("clinic") || amenity.equals("doctors")
                        || healthcare.equals("clinic") || healthcare.equals("doctor")
                        || value(tags, "office").equals("healthcare") || healthcare.equals("centre")
                        || healthcare.equals("midwife") || healthcare.equals("birthing_centre");
            case WOMEN_CENTERS:
                boolean medical = amenity.equals("hospital") || amenity.equals("clinic") || amenity.equals("doctors")
                        || healthcare.equals("hospital") || healthcare.equals("clinic") || healthcare.equals("doctor")
                        || healthcare.equals("centre") || healthcare.equals("center")
                        || healthcare.equals("midwife") || healthcare.equals("birthing_centre");
                boolean supportOrganization = !value(tags, "social_facility").isEmpty()
                        || amenity.equals("community_centre") || amenity.equals("social_centre")
                        || value(tags, "office").equals("association");
                return (medical || supportOrganization)
                        && (containsWomenSpecialty(speciality) || containsWomenSpecialty(name));
            default:
                return false;
        }
    }

    public static String firstNonBlank(Map<String, String> tags, String... keys) {
        if (tags == null) return "";
        for (String key : keys) {
            String value = tags.get(key);
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return "";
    }

    public static double distanceKm(double latitude1, double longitude1, double latitude2, double longitude2) {
        double earthRadiusKm = 6371.0088;
        double dLat = Math.toRadians(latitude2 - latitude1);
        double dLon = Math.toRadians(longitude2 - longitude1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(latitude1)) * Math.cos(Math.toRadians(latitude2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * earthRadiusKm * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static boolean containsWomenSpecialty(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        for (String term : WOMEN_TERMS.split("\\|")) {
            if (normalized.contains(term)) return true;
        }
        return false;
    }

    private static String value(Map<String, String> tags, String key) {
        String value = tags.get(key);
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static void append(StringBuilder query, String clause) {
        query.append(clause);
    }
}
