package com.example.mahila.utils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CycleCalculator {
    public static class CycleInfo {
        public int cycleDay;
        public String currentPhase;
        public String nextPeriodDate;
        public String ovulationWindow;
        public boolean isEstimated;
        public boolean isIrregular;
        public boolean hasSufficientHistory;
        public double averageCycleLength;
        public String statusMessage;

        public CycleInfo(int cycleDay, String currentPhase, String nextPeriodDate, String ovulationWindow,
                         boolean isEstimated, boolean isIrregular, boolean hasSufficientHistory,
                         double averageCycleLength, String statusMessage) {
            this.cycleDay = cycleDay;
            this.currentPhase = currentPhase;
            this.nextPeriodDate = nextPeriodDate;
            this.ovulationWindow = ovulationWindow;
            this.isEstimated = isEstimated;
            this.isIrregular = isIrregular;
            this.hasSufficientHistory = hasSufficientHistory;
            this.averageCycleLength = averageCycleLength;
            this.statusMessage = statusMessage;
        }
    }

    public static CycleInfo calculateCycleInfo(long lastPeriodMillis, int defaultCycleLength) {
        return calculateCycleInfoFromHistory(lastPeriodMillis <= 0 ? null : java.util.Collections.singletonList(lastPeriodMillis), defaultCycleLength);
    }

    public static CycleInfo calculateCycleInfoFromHistory(List<Long> periodHistoryMillis, int fallbackCycleLength) {
        if (periodHistoryMillis == null || periodHistoryMillis.isEmpty()) {
            return insufficient("Log period start dates to begin building your cycle history. Predictions will appear after enough dates are recorded.");
        }

        List<Long> starts = extractPeriodStarts(periodHistoryMillis);
        if (starts.isEmpty()) return insufficient("Log period start dates to begin building your cycle history.");

        long latestMillis = starts.get(0);
        long totalGaps = 0;
        int validGapCount = 0;
        for (int i = 0; i < starts.size() - 1; i++) {
            long gap = (starts.get(i) - starts.get(i + 1)) / (24L * 60 * 60 * 1000);
            if (gap >= 15 && gap <= 60) {
                totalGaps += gap;
                validGapCount++;
            }
        }
        // Require two usable intervals (three period starts). Daily flow entries do not count as cycles.
        if (validGapCount < 2) {
            return insufficient("Record three period start dates across at least two cycles. Cycle estimates will become more useful after Mahila can compare your dates.");
        }

        double avgLength = (double) totalGaps / validGapCount;
        long maxVariance = 0;
        for (int i = 0; i < starts.size() - 1; i++) {
            long gap = (starts.get(i) - starts.get(i + 1)) / (24L * 60 * 60 * 1000);
            if (gap >= 15 && gap <= 60) maxVariance = Math.max(maxVariance, Math.abs(gap - (long) avgLength));
        }
        boolean irregular = maxVariance > 4;
        long diffDays = Math.max(0, (System.currentTimeMillis() - latestMillis) / (24L * 60 * 60 * 1000));
        int cycleDay = (int) (diffDays % Math.max(1, Math.round(avgLength))) + 1;
        String phase = cycleDay <= 5 ? "Menstrual Phase" : cycleDay <= 11 ? "Follicular Phase" : cycleDay <= 16 ? "Ovulatory Phase" : "Luteal Phase";

        SimpleDateFormat full = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(latestMillis);
        next.add(Calendar.DAY_OF_YEAR, (int) Math.round(avgLength));
        Calendar ovStart = Calendar.getInstance();
        ovStart.setTimeInMillis(latestMillis);
        ovStart.add(Calendar.DAY_OF_YEAR, (int) Math.round(avgLength) - 16);
        Calendar ovEnd = Calendar.getInstance();
        ovEnd.setTimeInMillis(latestMillis);
        ovEnd.add(Calendar.DAY_OF_YEAR, (int) Math.round(avgLength) - 10);
        SimpleDateFormat shortDate = new SimpleDateFormat("MMM dd", Locale.getDefault());
        String window = shortDate.format(ovStart.getTime()) + " – " + shortDate.format(ovEnd.getTime());
        String status = irregular
                ? "Your logged cycles vary. Dates shown are estimates and may not match your next cycle."
                : "Based on your logged cycle history. Dates are estimates and may vary.";
        return new CycleInfo(cycleDay, phase, full.format(new Date(next.getTimeInMillis())), window,
                true, irregular, true, avgLength, status);
    }

    private static CycleInfo insufficient(String message) {
        return new CycleInfo(0, "More history needed", "Not available yet", "Not available yet",
                true, false, false, 0, message);
    }

    private static List<Long> extractPeriodStarts(List<Long> loggedDaysNewestFirst) {
        List<Long> days = new ArrayList<>();
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        long todayMillis = today.getTimeInMillis();
        for (Long timestamp : loggedDaysNewestFirst) {
            if (timestamp == null || timestamp <= 0) continue;
            Calendar day = Calendar.getInstance();
            day.setTimeInMillis(timestamp);
            day.set(Calendar.HOUR_OF_DAY, 0); day.set(Calendar.MINUTE, 0); day.set(Calendar.SECOND, 0); day.set(Calendar.MILLISECOND, 0);
            long normalized = day.getTimeInMillis();
            if (normalized <= todayMillis && !days.contains(normalized)) days.add(normalized);
        }
        days.sort(Collections.reverseOrder());
        if (days.isEmpty()) return days;
        List<Long> starts = new ArrayList<>();
        long currentGroupEarliest = days.get(0);
        for (int i = 1; i < days.size(); i++) {
            long day = days.get(i);
            long gap = (currentGroupEarliest - day) / (24L * 60 * 60 * 1000);
            // Group consecutive daily flow entries into one bleeding episode; retain its first day.
            if (gap <= 7) currentGroupEarliest = day;
            else {
                starts.add(currentGroupEarliest);
                currentGroupEarliest = day;
            }
        }
        starts.add(currentGroupEarliest);
        return starts;
    }
}
