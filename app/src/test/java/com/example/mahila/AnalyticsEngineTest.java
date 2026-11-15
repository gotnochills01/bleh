package com.example.mahila;

import com.example.mahila.utils.AnalyticsEngine;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class AnalyticsEngineTest {
    private static final long DAY = 24L * 60 * 60 * 1000;

    @Test public void emptyHistoryHasNoInventedAverages() {
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(null, null, null, null);
        assertEquals(0, result.totalCycles); assertEquals(0, result.averageCycleLength, 0.001);
        assertEquals(0, result.averagePeriodDuration, 0.001); assertEquals("INSUFFICIENT", result.completenessStatus);
        assertTrue(result.completenessExplanation.contains("end dates are not stored"));
    }
    @Test public void oneIntervalIsDescriptiveButNotEnoughToAssessVariation() {
        long now = System.currentTimeMillis();
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(Arrays.asList(now, now - 28 * DAY), null, null, null);
        assertEquals(1, result.totalCycles); assertEquals(28, result.averageCycleLength, 0.1);
        assertEquals("LIMITED", result.completenessStatus); assertFalse(result.isIrregular);
    }
    @Test public void duplicateStartsAreIgnoredAndCycleVariationIsMeasured() {
        long now = System.currentTimeMillis();
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(Arrays.asList(now, now - 21 * DAY, now - 21 * DAY, now - 56 * DAY), null, null, null);
        assertEquals(2, result.totalCycles); assertEquals(28, result.averageCycleLength, 0.1);
        assertEquals(14, result.cycleVariationDays, 0.1); assertTrue(result.isIrregular);
    }
    @Test public void invalidAndFutureEntriesDoNotBecomeCycles() {
        long now = System.currentTimeMillis();
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(Arrays.asList(now + DAY, 0L, now), null, null, null);
        assertEquals(0, result.totalCycles); assertEquals(0, result.averageCycleLength, 0.001);
    }
    @Test public void symptomCountsUseRecordedLogsAndMealsHaveNoFabricatedAssociation() {
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(null, Arrays.asList(
                new AnalyticsEngine.SymptomRecord("Cramps", "SEVERE", "2026-10-10"),
                new AnalyticsEngine.SymptomRecord("Cramps", "MODERATE", ""),
                new AnalyticsEngine.SymptomRecord("", "", "")), null, null);
        assertEquals(Integer.valueOf(2), result.symptomFrequencies.get("Cramps"));
        assertEquals(2, result.symptomLogCount);
        assertTrue(result.foodAssociationObservations.get(0).contains("not recorded"));
    }
    @Test public void noDefaultDurationEvenWithCycles() {
        long now = System.currentTimeMillis();
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(Arrays.asList(now, now - 28 * DAY, now - 56 * DAY), null, null, null);
        assertEquals(0, result.averagePeriodDuration, 0.001);
    }

    @Test public void chartIntervalsAreActualChronologicalGapsAndIgnoreDuplicatesAndFutureDates() {
        long asOf = date(2026, 10, 28);
        java.util.List<AnalyticsEngine.CycleInterval> values = AnalyticsEngine.getCycleIntervals(Arrays.asList(
                date(2026, 9, 30), date(2026, 8, 30), date(2026, 9, 30), date(2026, 11, 1)), asOf);
        assertEquals(1, values.size());
        assertEquals(31, values.get(0).lengthDays);
    }

    @Test public void cycleVariabilityUsesObservedRangeAndSevenDayThreshold() {
        long anchor = date(2026, 10, 28);
        AnalyticsEngine.AnalyticsResult consistent = AnalyticsEngine.processAnalytics(Arrays.asList(
                anchor, anchor - 28 * DAY, anchor - 56 * DAY), null, null, null);
        AnalyticsEngine.AnalyticsResult variable = AnalyticsEngine.processAnalytics(Arrays.asList(
                anchor, anchor - 36 * DAY, anchor - 64 * DAY), null, null, null);
        assertEquals(0, consistent.cycleVariationDays, 0.01);
        assertFalse(consistent.isIrregular);
        assertEquals(8, variable.cycleVariationDays, 0.01);
        assertTrue(variable.isIrregular);
    }

    private static long date(int year, int month, int day) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear(); c.set(year, month - 1, day);
        return c.getTimeInMillis();
    }
}
