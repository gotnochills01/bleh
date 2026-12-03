package com.example.mahila;

import com.example.mahila.utils.AnalyticsEngine;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.Calendar;
import static org.junit.Assert.*;

public class AnalyticsEngineCycleTest {
    private long daysAgo(int days) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, -days);
        return c.getTimeInMillis();
    }

    @Test public void groupsDailyFlowAndDuplicateDatesBeforeCalculatingCycles() {
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(
                Arrays.asList(daysAgo(0), daysAgo(1), daysAgo(2), daysAgo(28), daysAgo(29), daysAgo(30), daysAgo(56), daysAgo(57), daysAgo(58)),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        assertTrue(result.hasReliableCycleEstimate);
        assertEquals(3, result.totalCycles);
        assertEquals(28.0, result.averageCycleLength, 0.1);
    }

    @Test public void shortLoggedIntervalsNeverBecomeCycleEstimate() {
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(
                Arrays.asList(daysAgo(0), daysAgo(1), daysAgo(2), daysAgo(3)),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        assertFalse(result.hasReliableCycleEstimate);
        assertEquals(0.0, result.averageCycleLength, 0.0);
        assertEquals("INSUFFICIENT", result.completenessStatus);
        assertTrue(result.completenessExplanation.contains("estimate is shown"));
    }

    @Test public void twoValidIntervalsReportEarlyAverageWithoutCallingPatternRegular() {
        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(
                Arrays.asList(daysAgo(0), daysAgo(17), daysAgo(40)),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        assertEquals(20.0, result.averageCycleLength, 0.1);
        assertEquals("MODERATE", result.completenessStatus);
        assertEquals(Arrays.asList(17, 23), result.cycleLengthHistory);
        assertTrue(result.completenessExplanation.contains("record at least one more valid interval"));
    }
}
