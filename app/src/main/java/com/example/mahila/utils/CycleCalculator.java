package com.example.mahila.utils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Descriptive estimates from distinct logged period-start calendar dates.
 * The median of all positive consecutive intervals is used as a robust center;
 * no population cycle length or medically defined range is imposed on input.
 * General adult 21–35 day context is described by ACOG, NHS, and NICHD; it is
 * surfaced only as educational guidance and never used as a prediction bound.
 * References: acog.org/womens-health/faqs/amenorrhea-absence-of-periods,
 * nhs.uk/conditions/periods/fertility-in-the-menstrual-cycle/,
 * nichd.nih.gov/health/topics/factsheets/menstruation.
 */
public final class CycleCalculator {
    private static final long DAY_MS = 24L * 60L * 60L * 1000L;
    private static final int MIN_INTERVALS_FOR_ESTIMATE = 2;

    private CycleCalculator() {}

    public static class CycleInfo {
        public int cycleDay;
        public String currentPhase;
        public String nextPeriodDate;
        public String ovulationWindow;
        public boolean isEstimated;
        public boolean isIrregular;
        public double averageCycleLength;
        public String statusMessage;
        public String lastPeriodStartDate;
        public long lastPeriodStartMillis;
        public int intervalCount;
        public int windowStartOffsetDays;
        public int windowEndOffsetDays;
        public long estimatedNextPeriodStartMillis;

        CycleInfo(int day, String phase, String next, String fertility, boolean estimated,
                  boolean irregular, double median, String status) {
            cycleDay = day;
            currentPhase = phase;
            nextPeriodDate = next;
            ovulationWindow = fertility;
            isEstimated = estimated;
            isIrregular = irregular;
            averageCycleLength = median;
            statusMessage = status;
        }
    }

    /** Compatibility entry point; the former fallback argument is intentionally ignored. */
    public static CycleInfo calculateCycleInfo(long lastPeriodMillis, int ignoredFallback) {
        return calculateCycleInfoFromHistory(lastPeriodMillis <= 0 ? null : Collections.singletonList(lastPeriodMillis), ignoredFallback);
    }

    /** History may be unordered. Future, invalid and duplicate calendar dates are ignored. */
    public static CycleInfo calculateCycleInfoFromHistory(List<Long> history, int ignoredFallbackCycleLength) {
        return calculateCycleInfoFromHistory(history, ignoredFallbackCycleLength, System.currentTimeMillis());
    }

    /** Explicit as-of date keeps date behavior deterministic in unit tests. */
    public static CycleInfo calculateCycleInfoFromHistory(List<Long> history, int ignoredFallbackCycleLength, long asOfMillis) {
        List<Long> dates = normalize(history, dayNumber(asOfMillis));
        if (dates.isEmpty()) return unavailable("No period start dates are recorded. Log period starts to build a personal estimate.");

        long today = dayNumber(asOfMillis);
        long latest = dates.get(dates.size() - 1);
        int elapsed = (int) Math.max(0, today - latest) + 1;
        String lastDate = formatDate(latest);
        List<Integer> intervals = new ArrayList<>();
        for (int i = 1; i < dates.size(); i++) {
            long gap = dates.get(i) - dates.get(i - 1);
            // Distinct chronological starts are valid intervals; no 21–35 day clamp.
            if (gap > 0 && gap <= Integer.MAX_VALUE) intervals.add((int) gap);
        }
        Collections.sort(intervals);

        if (intervals.size() < MIN_INTERVALS_FOR_ESTIMATE) {
            CycleInfo info = new CycleInfo(elapsed, "Phase not predicted", "Not enough data to estimate", "Not predicted", false, false, 0,
                    "More period-start entries are needed: a personal estimate requires at least two valid historical cycle intervals. Cycle length is calculated from consecutive logged start dates.");
            info.lastPeriodStartDate = lastDate;
            info.lastPeriodStartMillis = localMillisForDayNumber(latest);
            info.intervalCount = intervals.size();
            return info;
        }

        double median = median(intervals);
        List<Double> deviations = new ArrayList<>();
        for (int interval : intervals) deviations.add(Math.abs(interval - median));
        Collections.sort(deviations);
        double mad = medianDouble(deviations);
        int spread = intervals.get(intervals.size() - 1) - intervals.get(0);
        boolean variable = spread > 7;

        // When most adjacent records are only a few days apart, these rows may
        // represent daily bleeding logs rather than distinct period starts. The
        // current schema cannot tell those meanings apart, so retain the data
        // and descriptive statistics but withhold a next-period prediction.
        // This is a data-quality safeguard, not a medical cycle-length limit.
        if (median < 7) {
            CycleInfo info = new CycleInfo(elapsed, "Phase not predicted", "Review recorded dates", "Not predicted",
                    false, variable, median,
                    "Your recorded dates produce a median gap of " + formatNumber(median)
                            + " days. These entries may include days from one bleeding episode rather than distinct period starts. "
                            + "The app stores dates only and cannot identify that distinction, so no next-period estimate is shown. "
                            + "Review the saved dates if needed; no records were changed.");
            info.lastPeriodStartDate = lastDate;
            info.lastPeriodStartMillis = localMillisForDayNumber(latest);
            info.intervalCount = intervals.size();
            return info;
        }

        int center = (int) Math.round(median);
        // Median absolute deviation (MAD) resists isolated unusual intervals;
        // keep a two-day minimum window so a stable small sample is not presented as exact.
        int uncertainty = Math.max(2, (int) Math.ceil(1.5 * mad));
        int low = Math.max(1, center - uncertainty);
        int high = center + uncertainty;

        long predictedCenter = latest + center;
        long predictedLow = latest + low;
        long predictedHigh = latest + high;
        while (predictedHigh < today) {
            predictedCenter += center;
            predictedLow += center;
            predictedHigh += center;
        }
        String window = formatDate(predictedLow) + " – " + formatDate(predictedHigh);
        String status = "Personal estimate uses the median of " + intervals.size() + " recorded intervals (" + formatNumber(median)
                + " days); expected window " + window + ". This calendar estimate is uncertain and is not a confirmed date.";
        boolean outsideGeneralRange = median < 21 || median > 35;
        if (variable) status += " Recorded intervals vary substantially (" + intervals.get(0) + "–" + intervals.get(intervals.size() - 1)
                + " days); the estimate may be less reliable.";
        if (outsideGeneralRange) status += " This pattern is outside the general adult 21–35 day range described by NHS and NICHD guidance. That range is educational context, not a calculation limit or diagnosis; consider optional health guidance if you have concerns.";

        CycleInfo info = new CycleInfo(elapsed, "Phase not predicted", window, "Not predicted", true, variable,
                median, status);
        info.lastPeriodStartDate = lastDate;
        info.lastPeriodStartMillis = localMillisForDayNumber(latest);
        info.intervalCount = intervals.size();
        info.windowStartOffsetDays = low;
        info.windowEndOffsetDays = high;
        info.estimatedNextPeriodStartMillis = localMillisForDayNumber(predictedCenter);
        return info;
    }

    private static double median(List<Integer> sorted) {
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private static double medianDouble(List<Double> sorted) {
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private static String formatNumber(double value) {
        return value == Math.rint(value) ? String.format(Locale.getDefault(), "%.0f", value)
                : String.format(Locale.getDefault(), "%.1f", value);
    }

    private static String formatDate(long epochDay) {
        return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new java.util.Date(localMillisForDayNumber(epochDay)));
    }

    private static CycleInfo unavailable(String message) {
        return new CycleInfo(0, "Phase not predicted", "Not enough data to estimate", "Not predicted", false, false, 0, message);
    }

    private static List<Long> normalize(List<Long> history, long today) {
        List<Long> dates = new ArrayList<>();
        if (history == null) return dates;
        for (Long value : history) {
            if (value == null || value <= 0) continue;
            long day = dayNumber(value);
            if (day <= today && !dates.contains(day)) dates.add(day);
        }
        Collections.sort(dates);
        return dates;
    }

    /** Local calendar dates become epoch-day numbers without DST-sized day errors. */
    static long dayNumber(long millis) {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(millis);
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return Math.floorDiv(utc.getTimeInMillis(), DAY_MS);
    }

    private static long localMillisForDayNumber(long dayNumber) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.setTimeInMillis(dayNumber * DAY_MS);
        Calendar local = Calendar.getInstance();
        local.clear();
        local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH));
        return local.getTimeInMillis();
    }
}
