package com.example.mahila;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.*;

public class HealthcareSearchRulesTest {

    @Test
    public void buildsIndependentCategoryQueriesAroundTheChosenLocation() {
        String gynecologists = HealthcareSearchRules.buildOverpassQuery("Gynecologists", 12.97, 77.59);
        String hospitals = HealthcareSearchRules.buildOverpassQuery("Hospitals", 12.97, 77.59);
        String clinics = HealthcareSearchRules.buildOverpassQuery("Clinics", 12.97, 77.59);
        String womenCenters = HealthcareSearchRules.buildOverpassQuery("Women Centers", 12.97, 77.59);

        assertTrue(gynecologists.contains("healthcare:speciality"));
        assertTrue(gynecologists.contains("doctor:specialty"));
        assertTrue(hospitals.contains("amenity\"=\"hospital"));
        assertTrue(clinics.contains("amenity\"=\"clinic"));
        assertTrue(womenCenters.contains("name\"~\"women"));
        for (String query : new String[]{gynecologists, hospitals, clinics, womenCenters}) {
            assertTrue(query.contains("around:10000,12.97,77.59"));
            assertTrue(query.contains("nwr"));
            assertTrue(query.endsWith("out center;"));
        }
        assertNotEquals(hospitals, clinics);
    }

    @Test
    public void onlyReturnsObjectsWhoseMappedTagsMatchTheSelectedCategory() {
        assertTrue(HealthcareSearchRules.isRelevant("Gynecologists",
                Map.of("healthcare", "doctor", "healthcare:speciality", "gynaecology")));
        assertFalse(HealthcareSearchRules.isRelevant("Gynecologists",
                Map.of("amenity", "clinic", "name", "General Medical Clinic")));
        assertFalse(HealthcareSearchRules.isRelevant("Gynecologists",
                Map.of("healthcare", "doctor", "name", "Dr. Gynaecologist")));
        assertTrue(HealthcareSearchRules.isRelevant("Gynecologists",
                Map.of("healthcare", "doctor", "doctor:specialty", "obstetrics and gynaecology")));
        assertTrue(HealthcareSearchRules.isRelevant("Hospitals", Map.of("amenity", "hospital")));
        assertFalse(HealthcareSearchRules.isRelevant("Hospitals", Map.of("amenity", "clinic")));
        assertTrue(HealthcareSearchRules.isRelevant("Clinics", Map.of("healthcare", "clinic")));
        assertTrue(HealthcareSearchRules.isRelevant("Women Centers",
                Map.of("healthcare", "centre", "name", "Women's Reproductive Health Centre")));
        assertFalse(HealthcareSearchRules.isRelevant("Women Centers",
                Map.of("amenity", "clinic", "name", "General Medical Clinic")));
    }

    @Test
    public void calculatesDistanceAndDoesNotInventMissingProviderDetails() {
        assertEquals(111.2, HealthcareSearchRules.distanceKm(0, 0, 0, 1), 0.5);
        assertEquals("", HealthcareSearchRules.firstNonBlank(Map.of(), "name", "operator"));
        assertEquals("Listed phone", HealthcareSearchRules.firstNonBlank(
                Map.of("contact:phone", "Listed phone"), "phone", "contact:phone"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidSearchCoordinates() {
        HealthcareSearchRules.buildOverpassQuery("Hospitals", 100, 0);
    }

}
