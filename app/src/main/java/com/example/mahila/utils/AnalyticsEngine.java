package com.example.mahila.utils;

import java.util.*;

public class AnalyticsEngine {

    public static class AnalyticsResult {
        public int totalCycles;
        public double averageCycleLength;
        public double averagePeriodDuration;
        public boolean hasPeriodDurationData;
        public boolean isIrregular;
        public boolean hasReliableCycleEstimate;
        public String completenessStatus; // "INSUFFICIENT", "MODERATE", "ROBUST"
        public String completenessExplanation;
        public Map<String, Integer> symptomFrequencies = new LinkedHashMap<>();
        public Map<String, Integer> moodFrequencies = new LinkedHashMap<>();
        public double averagePainScale;
        public List<String> neutralSymptomSummaries = new ArrayList<>();
        public List<String> foodAssociationObservations = new ArrayList<>();
        public List<String> personalizedRecommendations = new ArrayList<>();
        public List<Integer> cycleLengthHistory = new ArrayList<>();

        public AnalyticsResult() {}
    }

    public static class SymptomRecord {
        public String name;
        public String severity;
        public String date;

        public SymptomRecord(String name, String severity, String date) {
            this.name = name;
            this.severity = severity;
            this.date = date;
        }
    }

    public static class MoodRecord {
        public String type;
        public int intensity;
        public String date;

        public MoodRecord(String type, int intensity, String date) {
            this.type = type;
            this.intensity = intensity;
            this.date = date;
        }
    }

    public static AnalyticsResult processAnalytics(List<Long> periodHistoryMillis, List<SymptomRecord> symptoms, List<MoodRecord> moods, List<Integer> painScales) {
        return processAnalytics(periodHistoryMillis, symptoms, moods, painScales, null, null);
    }

    public static AnalyticsResult processAnalytics(List<Long> periodHistoryMillis, List<SymptomRecord> symptoms, List<MoodRecord> moods, List<Integer> painScales,
                                                String healthPreferences, String diagnosedConditions) {
        return processAnalytics(periodHistoryMillis, null, symptoms, moods, painScales, healthPreferences, diagnosedConditions);
    }

    public static AnalyticsResult processAnalytics(List<Long> periodHistoryMillis, List<Long> periodDurationsDays,
                                                List<SymptomRecord> symptoms, List<MoodRecord> moods, List<Integer> painScales,
                                                String healthPreferences, String diagnosedConditions) {
        AnalyticsResult result = new AnalyticsResult();

        // 1. Cycle & History Analytics
        List<Long> episodeStarts = normalizePeriodEpisodes(periodHistoryMillis);
        List<Long> validGaps = new ArrayList<>();
        for (int i = 0; i + 1 < episodeStarts.size(); i++) {
            long gap = (episodeStarts.get(i) - episodeStarts.get(i + 1)) / 86400000L;
            if (gap >= 15 && gap <= 60) { validGaps.add(gap); result.cycleLengthHistory.add((int) gap); }
        }
        if (validGaps.size() < 2) {
            result.totalCycles = 0;
            result.averageCycleLength = 0.0;
            result.averagePeriodDuration = 0.0;
            result.isIrregular = false;
            result.completenessStatus = "INSUFFICIENT";
            result.completenessExplanation = episodeStarts.isEmpty()
                    ? "No valid period start dates are recorded yet. Log period starts to build your history."
                    : "Your recorded dates do not yet show two typical cycle intervals. Dates less than 15 days apart may be daily flow entries or need review. No cycle estimate is shown; your saved records were not changed.";
        } else {
            result.totalCycles = episodeStarts.size();
            result.completenessStatus = validGaps.size() >= 3 ? "ROBUST" : "MODERATE";
            StringBuilder intervalSummary = new StringBuilder();
            for (int i = 0; i < result.cycleLengthHistory.size(); i++) {
                if (i > 0) intervalSummary.append(", ");
                intervalSummary.append(result.cycleLengthHistory.get(i)).append(" days");
            }
            result.completenessExplanation = validGaps.size() >= 3
                    ? "Cycle trends use " + validGaps.size() + " valid intervals between distinct period starts (" + intervalSummary + ")."
                    : "Two recorded intervals (" + intervalSummary + ") average "
                    + String.format(Locale.getDefault(), "%.1f", (double) validGaps.stream().mapToLong(Long::longValue).sum() / validGaps.size())
                    + " days. This is an early estimate; record at least one more valid interval before assessing regularity.";
            long total = 0;
            for (Long gap : validGaps) total += gap;
            result.averageCycleLength = (double) total / validGaps.size();
            result.averagePeriodDuration = 0.0;
            result.hasReliableCycleEstimate = true;
            long maxVariance = 0;
            for (Long gap : validGaps) maxVariance = Math.max(maxVariance, Math.abs(gap - Math.round(result.averageCycleLength)));
            result.isIrregular = maxVariance > 4;
        }

        if (periodDurationsDays != null) {
            double sum = 0;
            int count = 0;
            for (Long duration : periodDurationsDays) {
                if (duration != null && duration >= 1 && duration <= 14) { sum += duration; count++; }
            }
            if (count > 0) {
                result.averagePeriodDuration = sum / count;
                result.hasPeriodDurationData = true;
            }
        }

        // 2. Symptom Frequency & Neutral Summaries
        if (symptoms != null && !symptoms.isEmpty()) {
            for (SymptomRecord s : symptoms) {
                if (s.name != null && !s.name.trim().isEmpty()) {
                    String normName = capitalizeWords(s.name.trim());
                    result.symptomFrequencies.put(normName, result.symptomFrequencies.getOrDefault(normName, 0) + 1);
                }
            }

            for (Map.Entry<String, Integer> entry : result.symptomFrequencies.entrySet()) {
                String symptom = entry.getKey();
                int count = entry.getValue();
                    result.neutralSymptomSummaries.add("You logged " + symptom + " " + count + " times.");
            }
        }

        // 3. Mood & Pain Analytics
        if (moods != null && !moods.isEmpty()) {
            for (MoodRecord m : moods) {
                if (m.type != null && !m.type.trim().isEmpty()) {
                    String normType = capitalizeWords(m.type.trim());
                    result.moodFrequencies.put(normType, result.moodFrequencies.getOrDefault(normType, 0) + 1);
                }
            }
        }

        if (painScales != null && !painScales.isEmpty()) {
            double totalPain = 0;
            int count = 0;
            for (Integer pain : painScales) {
                if (pain != null && pain >= 0) {
                    totalPain += pain;
                    count++;
                }
            }
            result.averagePainScale = count > 0 ? (totalPain / count) : 0.0;
            if (count > 0) result.neutralSymptomSummaries.add(String.format(Locale.getDefault(), "Average logged period pain: %.1f out of 10 across %d entries.", result.averagePainScale, count));
        }

        // 4. Food & Symptom Neutral Associations
        addCycleComparison(result, periodHistoryMillis, symptoms);
        result.foodAssociationObservations.add("Food and meal history is not recorded, so no food-related pattern can be calculated yet.");

        result.personalizedRecommendations = buildPersonalizedRecommendations(periodHistoryMillis, symptoms, moods, painScales,
                healthPreferences, diagnosedConditions, result);
        return result;
    }

    private static void addCycleComparison(AnalyticsResult result, List<Long> periods, List<SymptomRecord> symptoms) {
        List<Long> starts = normalizePeriodEpisodes(periods);
        if (starts.size() < 3 || symptoms == null || symptoms.isEmpty()) {
            result.foodAssociationObservations.add("Cycle-to-cycle symptom changes need at least three distinct period starts and dated symptom entries.");
            return;
        }
        long recentStart = starts.get(0), recentEnd = starts.get(1);
        long priorStart = starts.get(1), priorEnd = starts.get(2);
        Map<String, Integer> recent = new LinkedHashMap<>(), prior = new LinkedHashMap<>();
        for (SymptomRecord symptom : symptoms) {
            if (symptom == null || symptom.name == null || symptom.date == null || symptom.date.length() < 10) continue;
            try {
                java.util.Date parsed = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(symptom.date.substring(0, 10));
                if (parsed == null) continue;
                Calendar date = Calendar.getInstance(); date.setTime(parsed); date.set(Calendar.HOUR_OF_DAY, 0); date.set(Calendar.MINUTE, 0); date.set(Calendar.SECOND, 0); date.set(Calendar.MILLISECOND, 0);
                long time = date.getTimeInMillis();
                if (time >= recentEnd && time < recentStart) recent.merge(capitalizeWords(symptom.name), 1, Integer::sum);
                else if (time >= priorEnd && time < priorStart) prior.merge(capitalizeWords(symptom.name), 1, Integer::sum);
            } catch (Exception ignored) {}
        }
        if (recent.isEmpty() && prior.isEmpty()) {
            result.foodAssociationObservations.add("No dated symptoms fell within the two most recent cycle intervals, so there is no cycle-to-cycle comparison yet.");
            return;
        }
        Set<String> names = new LinkedHashSet<>(); names.addAll(recent.keySet()); names.addAll(prior.keySet());
        List<String> changes = new ArrayList<>();
        for (String name : names) {
            int now = recent.getOrDefault(name, 0), before = prior.getOrDefault(name, 0);
            if (now != before) changes.add(name + ": " + before + " to " + now + " logged entries");
        }
        result.foodAssociationObservations.add(changes.isEmpty()
                ? "Symptom counts were the same in the two latest recorded cycle intervals. This is an observation from your logs, not a prediction."
                : "Between your two latest recorded cycle intervals, symptom counts changed: " + String.join("; ", changes) + ". This is an observation, not a cause or diagnosis.");
    }

    /** Collapses duplicate dates and runs of daily flow logs into period episodes without editing stored data. */
    private static List<Long> normalizePeriodEpisodes(List<Long> rawDates) {
        List<Long> days = new ArrayList<>();
        if (rawDates != null) {
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0); today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0);
            long todayMillis = today.getTimeInMillis();
            for (Long value : rawDates) {
                if (value == null || value <= 0) continue;
                Calendar date = Calendar.getInstance();
                date.setTimeInMillis(value);
                date.set(Calendar.HOUR_OF_DAY, 0); date.set(Calendar.MINUTE, 0); date.set(Calendar.SECOND, 0); date.set(Calendar.MILLISECOND, 0);
                long day = date.getTimeInMillis();
                if (day <= todayMillis && !days.contains(day)) days.add(day);
            }
        }
        Collections.sort(days, Collections.reverseOrder());
        List<Long> starts = new ArrayList<>();
        if (days.isEmpty()) return starts;
        long episodeStart = days.get(0);
        for (int i = 1; i < days.size(); i++) {
            long gap = (episodeStart - days.get(i)) / 86400000L;
            if (gap <= 7) episodeStart = days.get(i);
            else { starts.add(episodeStart); episodeStart = days.get(i); }
        }
        starts.add(episodeStart);
        return starts;
    }

    private static List<String> buildPersonalizedRecommendations(List<Long> periodHistoryMillis, List<SymptomRecord> symptoms,
                                                              List<MoodRecord> moods, List<Integer> painScales,
                                                              String healthPreferences, String diagnosedConditions,
                                                              AnalyticsResult result) {
        List<String> recommendations = new ArrayList<>();

        if (periodHistoryMillis == null || periodHistoryMillis.isEmpty()) {
            recommendations.add("Log your period start dates to build a cycle pattern. Once you have a few cycles, Mahila can suggest general phase-aware wellness habits.");
        }

        if (result.isIrregular) {
            recommendations.add("Your recent cycle timing varies more than a typical 28-day rhythm. Treat this as an estimate and keep logging dates, symptoms, and pain so patterns become clearer over time.");
        }

        if ("ROBUST".equals(result.completenessStatus) && result.hasReliableCycleEstimate && !periodHistoryMillis.isEmpty()) {
            CycleCalculator.CycleInfo cycleInfo = CycleCalculator.calculateCycleInfoFromHistory(periodHistoryMillis, 28);
            if (cycleInfo != null && cycleInfo.hasSufficientHistory && cycleInfo.currentPhase != null) {
                recommendations.add("Your logged starts suggest " + cycleInfo.currentPhase.toLowerCase() + " now. This estimate uses your saved cycle dates and can shift as you add history.");
            }
        }

        if (symptoms != null && !symptoms.isEmpty()) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (SymptomRecord symptom : symptoms) {
                if (symptom != null && symptom.name != null && !symptom.name.trim().isEmpty()) {
                    String key = capitalizeWords(symptom.name.trim());
                    counts.put(key, counts.getOrDefault(key, 0) + 1);
                }
            }

            if (!counts.isEmpty()) {
                String topSymptom = "";
                int topCount = 0;
                for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                    if (entry.getValue() > topCount) {
                        topSymptom = entry.getKey();
                        topCount = entry.getValue();
                    }
                }

                recommendations.add("You logged " + topSymptom + " most often (" + topCount + " entries). Consider noting when it occurs and whether it affects daily activities; this can make a clinician conversation more specific.");
            }
        }

        if (moods != null && !moods.isEmpty()) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (MoodRecord mood : moods) if (mood != null && mood.type != null) counts.merge(capitalizeWords(mood.type), 1, Integer::sum);
            Map.Entry<String, Integer> common = counts.entrySet().stream().max(Map.Entry.comparingByValue()).orElse(null);
            if (common != null) recommendations.add("Your most logged mood is " + common.getKey() + " (" + common.getValue() + " entries). Keep tracking dates to see whether it repeats at a similar point in your cycle.");
        }

        if (painScales != null && !painScales.isEmpty()) {
            double painAvg = 0.0;
            int count = 0;
            for (Integer pain : painScales) {
                if (pain != null && pain >= 0) {
                    painAvg += pain;
                    count++;
                }
            }
            if (count > 0) {
                painAvg = painAvg / count;
                if (painAvg >= 5.0) {
                    recommendations.add("Your logged pain trend is higher than average. Gentle rest, hydration, and pacing activity may help you feel more comfortable, and severe or persistent pain should be assessed by a clinician.");
                }
            }
        }

        if (healthPreferences != null && !healthPreferences.trim().isEmpty()) {
            String prefText = healthPreferences.trim();
            recommendations.add("Your saved preferences suggest a focus on " + prefText + ". Use this as a general lifestyle reminder and adjust based on what feels well for you.");
        }

        if (diagnosedConditions != null && !diagnosedConditions.trim().isEmpty()) {
            String conditions = diagnosedConditions.trim();
            recommendations.add("Your profile notes conditions or care context: " + conditions + ". These suggestions are general wellness support only and not a replacement for medical guidance.");
        }

        if (recommendations.isEmpty()) {
            recommendations.add("There is not enough recorded information for a personalized recommendation yet. Add dated period, symptom, or mood entries to build a useful pattern.");
        }

        return recommendations;
    }

    private static String capitalizeWords(String input) {
        if (input == null || input.isEmpty()) return "";
        String[] words = input.toLowerCase().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.length() > 0) {
                sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
            }
        }
        return sb.toString().trim();
    }
}
