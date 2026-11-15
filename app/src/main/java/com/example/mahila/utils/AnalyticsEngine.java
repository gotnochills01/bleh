package com.example.mahila.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Descriptive summaries of recorded local user data; no clinical interpretation. */
public class AnalyticsEngine {
    /** One observed gap between consecutive, normalized period-start dates. */
    public static class CycleInterval {
        public final long startDay;
        public final long endDay;
        public final int lengthDays;
        CycleInterval(long startDay, long endDay) {
            this.startDay = startDay;
            this.endDay = endDay;
            this.lengthDays = (int) (endDay - startDay);
        }
    }
    public static class AnalyticsResult {
        public int totalCycles; // number of usable consecutive start-date intervals
        public int uniquePeriodStarts;
        public int symptomLogCount;
        public double averageCycleLength;
        public double averagePeriodDuration; // zero means unavailable: no end dates are stored
        public double cycleVariationDays;
        public boolean isIrregular; // legacy field: true only when observed interval spread is large
        public String completenessStatus;
        public String completenessExplanation;
        public Map<String, Integer> symptomFrequencies = new LinkedHashMap<>();
        public Map<String, Integer> moodFrequencies = new LinkedHashMap<>();
        public double averagePainScale;
        public List<String> neutralSymptomSummaries = new ArrayList<>();
        public List<String> foodAssociationObservations = new ArrayList<>();
        public List<String> personalizedRecommendations = new ArrayList<>();
    }
    public static class SymptomRecord {
        public String name, severity, date;
        public SymptomRecord(String name, String severity, String date) { this.name = name; this.severity = severity; this.date = date; }
    }
    public static class MoodRecord {
        public String type; public int intensity; public String date;
        public MoodRecord(String type, int intensity, String date) { this.type = type; this.intensity = intensity; this.date = date; }
    }

    public static AnalyticsResult processAnalytics(List<Long> periods, List<SymptomRecord> symptoms, List<MoodRecord> moods, List<Integer> pain) {
        return processAnalytics(periods, symptoms, moods, pain, null, null);
    }
    public static AnalyticsResult processAnalytics(List<Long> periods, List<SymptomRecord> symptoms, List<MoodRecord> moods,
                                                   List<Integer> pain, String ignoredPreferences, String ignoredConditions) {
        AnalyticsResult out = new AnalyticsResult();
        List<Long> starts = normalize(periods, CycleCalculator.dayNumber(System.currentTimeMillis()));
        out.uniquePeriodStarts = starts.size();
        List<Integer> gaps = new ArrayList<>();
        for (CycleInterval interval : getCycleIntervals(periods, System.currentTimeMillis())) gaps.add(interval.lengthDays);
        out.totalCycles = gaps.size();
        if (!gaps.isEmpty()) {
            Collections.sort(gaps);
            int min = Collections.min(gaps), max = Collections.max(gaps);
            int count = gaps.size();
            out.averageCycleLength = count % 2 == 1 ? gaps.get(count / 2)
                    : (gaps.get(count / 2 - 1) + gaps.get(count / 2)) / 2.0;
            out.cycleVariationDays = max - min;
            out.isIrregular = out.cycleVariationDays > 7;
        }
        if (gaps.size() >= 2) {
            out.completenessStatus = "PARTIAL";
            out.completenessExplanation = gaps.size() + " usable recorded cycle interval(s). This describes your logged dates; it does not establish a clinical pattern. Period length is unavailable because this app currently stores start dates only.";
        } else if (gaps.size() == 1) {
            out.completenessStatus = "LIMITED";
            out.completenessExplanation = "One usable interval is shown as history only; more start dates are needed to assess variation. Period length is unavailable because end dates are not stored.";
        } else {
            out.completenessStatus = "INSUFFICIENT";
            out.completenessExplanation = starts.isEmpty()
                    ? "No valid period start dates are recorded. Log a start date to begin tracking. Period length cannot be calculated because end dates are not stored."
                    : "A cycle interval needs two distinct valid period-start dates. Period length is unavailable because end dates are not stored.";
        }

        if (symptoms != null) for (SymptomRecord symptom : symptoms) {
            if (symptom == null || symptom.name == null || symptom.name.trim().isEmpty()) continue;
            String name = capitalizeWords(symptom.name.trim());
            out.symptomFrequencies.put(name, out.symptomFrequencies.getOrDefault(name, 0) + 1);
            out.symptomLogCount++;
        }
        for (Map.Entry<String, Integer> entry : out.symptomFrequencies.entrySet()) {
            out.neutralSymptomSummaries.add("You recorded " + entry.getKey() + " " + entry.getValue() + " time(s).");
        }
        if (moods != null) for (MoodRecord mood : moods) {
            if (mood == null || mood.type == null || mood.type.trim().isEmpty()) continue;
            String name = capitalizeWords(mood.type.trim());
            out.moodFrequencies.put(name, out.moodFrequencies.getOrDefault(name, 0) + 1);
        }
        if (pain != null) {
            double sum = 0; int count = 0;
            for (Integer value : pain) if (value != null && value >= 0 && value <= 10) { sum += value; count++; }
            out.averagePainScale = count == 0 ? 0 : sum / count;
        }
        out.foodAssociationObservations.add("Meal intake is not recorded in the current app, so no food–symptom association can be calculated.");
        out.personalizedRecommendations.add(starts.isEmpty()
                ? "Log period start dates and symptoms to build a descriptive history. No cycle prediction is available yet."
                : "These summaries describe recorded dates and logs only. Keep recording period start dates and symptoms; consult a clinician for health concerns.");
        return out;
    }
    /** Returns exact observed intervals in chronological order; no generated or interpolated values. */
    public static List<CycleInterval> getCycleIntervals(List<Long> periods, long asOfMillis) {
        List<Long> starts = normalize(periods, CycleCalculator.dayNumber(asOfMillis));
        List<CycleInterval> intervals = new ArrayList<>();
        for (int i = 1; i < starts.size(); i++) {
            long gap = starts.get(i) - starts.get(i - 1);
            if (gap > 0 && gap <= Integer.MAX_VALUE) intervals.add(new CycleInterval(starts.get(i - 1), starts.get(i)));
        }
        return intervals;
    }
    private static List<Long> normalize(List<Long> periods, long today) {
        List<Long> days = new ArrayList<>();
        if (periods == null) return days;
        for (Long value : periods) {
            if (value == null || value <= 0) continue;
            long day = CycleCalculator.dayNumber(value);
            if (day <= today && !days.contains(day)) days.add(day);
        }
        Collections.sort(days);
        return days;
    }
    private static String capitalizeWords(String input) {
        StringBuilder result = new StringBuilder();
        for (String word : input.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.length() > 0) result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
        }
        return result.toString().trim();
    }
}
