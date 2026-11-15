package com.example.mahila;

import com.example.mahila.utils.CycleCalculator;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class CycleCalculatorTest {
    private static final long DAY = 24L * 60 * 60 * 1000;
    private long day(int offsetFromToday) { return System.currentTimeMillis() + offsetFromToday * DAY; }

    @Test public void insufficientHistoryNeverUsesFallbackOrShowsPrediction() {
        CycleCalculator.CycleInfo empty = CycleCalculator.calculateCycleInfoFromHistory(null, 28);
        CycleCalculator.CycleInfo oneStart = CycleCalculator.calculateCycleInfoFromHistory(Arrays.asList(day(-10)), 28);
        assertEquals(0, empty.averageCycleLength, 0.001);
        assertEquals(0, oneStart.averageCycleLength, 0.001);
        assertFalse(oneStart.isEstimated);
        assertEquals("Not enough data to estimate", oneStart.nextPeriodDate);
        assertTrue(oneStart.statusMessage.contains("at least two"));
    }

    @Test public void userSpecificShortAndLongPatternsAreNotClampedToPopulationRange() {
        CycleCalculator.CycleInfo shortCycles = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-20), day(-40)), 28);
        CycleCalculator.CycleInfo longCycles = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-42), day(-84)), 28);
        assertEquals(20, shortCycles.averageCycleLength, 0.001);
        assertEquals(42, longCycles.averageCycleLength, 0.001);
        assertFalse(shortCycles.isIrregular); // consistent short pattern is not described as variable
        assertTrue(shortCycles.statusMessage.contains("general adult 21–35 day range"));
        assertTrue(longCycles.statusMessage.contains("not a calculation limit"));
    }

    @Test public void medianWindowCommunicatesUncertaintyAndNeverPredictsFertility() {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-30), day(-58)), 28);
        assertEquals(29, info.averageCycleLength, 0.001);
        assertTrue(info.nextPeriodDate.contains("–"));
        assertTrue(info.statusMessage.contains("uncertain"));
        assertEquals("Not predicted", info.ovulationWindow);
        assertEquals("Phase not predicted", info.currentPhase);
    }

    @Test public void medianResistsAnIsolatedOutlierAndFlagsVariableHistory() {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-120), day(-92), day(-64), day(-36)), 28);
        assertEquals(28, info.averageCycleLength, 0.001);
        assertTrue(info.isIrregular);
        assertTrue(info.statusMessage.contains("vary substantially"));
    }

    @Test public void unorderedDuplicateFutureAndHistoricalDatesAreNormalized() {
        long asOf = day(0);
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(-90), day(-30), day(-60), day(-60), day(4)), 28, asOf);
        assertEquals(30, info.averageCycleLength, 0.001);
        assertEquals(2, info.intervalCount);
        assertEquals(dayNumber(day(-30)), dayNumber(info.lastPeriodStartMillis));
    }

    @Test public void everyPositiveIntervalCanContributeWithoutTwentyOneToThirtyFiveClamp() {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-18), day(-36)), 28);
        assertEquals(18, info.averageCycleLength, 0.001);
    }

    @Test public void veryShortMedianRetainsHistoryButWithholdsQuestionablePrediction() {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-2), day(-4), day(-6), day(-9), day(-12), day(-15), day(-18), day(-20), day(-40)), 28);
        assertEquals(9, info.intervalCount);
        assertEquals(3, info.averageCycleLength, 0.001);
        assertEquals("Review recorded dates", info.nextPeriodDate);
        assertFalse(info.isEstimated);
        assertTrue(info.statusMessage.contains("may include days from one bleeding episode"));
    }

    @Test public void addingEditingAndDeletingHistoricalStartsRecalculatesEstimate() {
        CycleCalculator.CycleInfo before = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-28), day(-56)), 28);
        CycleCalculator.CycleInfo afterEdit = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-32), day(-60)), 28);
        CycleCalculator.CycleInfo afterDelete = CycleCalculator.calculateCycleInfoFromHistory(
                Arrays.asList(day(0), day(-32)), 28);
        assertEquals(28, before.averageCycleLength, 0.001);
        assertEquals(30, afterEdit.averageCycleLength, 0.001);
        assertEquals(0, afterDelete.averageCycleLength, 0.001);
        assertEquals("Not enough data to estimate", afterDelete.nextPeriodDate);
    }

    private long dayNumber(long millis) {
        java.util.Calendar c = java.util.Calendar.getInstance(); c.setTimeInMillis(millis);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis() / DAY;
    }
}
