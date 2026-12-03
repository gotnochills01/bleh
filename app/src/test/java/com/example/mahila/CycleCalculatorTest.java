package com.example.mahila;

import com.example.mahila.utils.CycleCalculator;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class CycleCalculatorTest {

    @Test
    public void testEmptyHistoryReturnsInsufficientDataState() {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(null, 28);
        assertNotNull(info);
        assertEquals(0, info.cycleDay);
        assertEquals("More history needed", info.currentPhase);
        assertEquals("Not available yet", info.nextPeriodDate);
        assertTrue(info.isEstimated);
        assertFalse(info.isIrregular);
        assertFalse(info.hasSufficientHistory);
    }

    @Test
    public void testSinglePeriodDoesNotShowMisleadingPrediction() {
        long now = System.currentTimeMillis();
        long tenDaysAgo = now - (10L * 24 * 60 * 60 * 1000);
        List<Long> history = new ArrayList<>();
        history.add(tenDaysAgo);

        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        assertNotNull(info);
        assertEquals(0, info.cycleDay);
        assertEquals("More history needed", info.currentPhase);
        assertTrue(info.isEstimated);
        assertFalse(info.isIrregular);
        assertFalse(info.hasSufficientHistory);
        assertEquals("Not available yet", info.ovulationWindow);
    }

    @Test
    public void testIrregularCycleVarianceDetection() {
        long now = System.currentTimeMillis();
        List<Long> history = new ArrayList<>();
        history.add(now - (10L * 24 * 60 * 60 * 1000));
        history.add(now - (30L * 24 * 60 * 60 * 1000)); // gap 20
        history.add(now - (70L * 24 * 60 * 60 * 1000)); // gap 40 (high variance)

        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        assertNotNull(info);
        assertTrue(info.isIrregular);
        assertTrue(info.hasSufficientHistory);
    }

    @Test
    public void testDailyFlowEntriesDoNotCountAsEnoughCycleHistory() {
        long now = System.currentTimeMillis();
        List<Long> history = new ArrayList<>();
        history.add(now - 10L * 86400000L);
        history.add(now - 11L * 86400000L);
        history.add(now - 12L * 86400000L);
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        assertFalse(info.hasSufficientHistory);
        assertEquals("Not available yet", info.nextPeriodDate);
    }

    @Test
    public void testFutureDatesAndInvalidFirstEntryCannotCreatePrediction() {
        long now = System.currentTimeMillis();
        long day = 24L * 60 * 60 * 1000;
        List<Long> history = new ArrayList<>();
        history.add(0L);
        history.add(now + 10 * day);
        history.add(now - 10 * day);
        history.add(now - 38 * day);
        history.add(now - 66 * day);

        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);

        assertTrue(info.hasSufficientHistory);
        assertEquals(28.0, info.averageCycleLength, 0.1);
        assertNotEquals("Not available yet", info.nextPeriodDate);
    }
}
