package com.mahila.service;

import com.mahila.dto.AnalyticsDTO;
import com.mahila.model.Mood;
import com.mahila.model.Period;
import com.mahila.model.Symptom;
import com.mahila.model.User;
import com.mahila.repository.MoodRepository;
import com.mahila.repository.PeriodRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AnalyticsService {

    @Autowired
    private PeriodRepository periodRepository;

    @Autowired
    private SymptomRepository symptomRepository;

    @Autowired
    private MoodRepository moodRepository;

    @Autowired
    private UserRepository userRepository;

    public AnalyticsDTO getAnalytics(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<Period> periods = periodRepository.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(user.getId());
        List<Symptom> symptoms = symptomRepository.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(user.getId());
        List<Mood> moods = moodRepository.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(user.getId());

        double avgCycleLength = 0.0;
        double avgPeriodDuration = 0.0;
        String regularity = "Not assessed: record at least two valid intervals";
        String completeness = "INSUFFICIENT";
        String completenessExplanation = "Log period start dates to build a cycle history. Summaries use only saved entries.";
        List<Integer> cycleHistory = new ArrayList<>();

        List<java.time.LocalDate> episodeStarts = distinctPeriodStarts(periods);

        // Calculate period durations
        List<Long> durations = new ArrayList<>();
        for (Period p : periods) {
            if (p.getStartDate() != null && !p.getStartDate().isAfter(java.time.LocalDate.now())
                    && p.getEndDate() != null && !p.getEndDate().isAfter(java.time.LocalDate.now())) {
                long dur = ChronoUnit.DAYS.between(p.getStartDate(), p.getEndDate()) + 1;
                if (dur > 0 && dur <= 14) {
                    durations.add(dur);
                }
            }
        }
        if (!durations.isEmpty()) {
            avgPeriodDuration = durations.stream().mapToLong(Long::longValue).average().orElse(0.0);
        }

        // Calculate cycle lengths
        List<Long> gaps = new ArrayList<>();
        for (int i = 0; i + 1 < episodeStarts.size(); i++) {
            long days = ChronoUnit.DAYS.between(episodeStarts.get(i + 1), episodeStarts.get(i));
            if (days >= 15 && days <= 60) {
                gaps.add(days);
                cycleHistory.add((int) days);
            }
        }
        if (gaps.size() >= 2) {
            completeness = gaps.size() >= 3 ? "ROBUST" : "MODERATE";
            avgCycleLength = gaps.stream().mapToLong(Long::longValue).average().orElse(0.0);
            double cycleAverage = avgCycleLength;
            long variance = gaps.stream().mapToLong(g -> Math.abs(g - Math.round(cycleAverage))).max().orElse(0L);
            String intervalSummary = String.join(", ", gaps.stream().map(g -> g + " days").toList());
            if (gaps.size() < 3) {
                regularity = "Not assessed: only two valid intervals; record at least one more";
                completenessExplanation = "Two recorded intervals (" + intervalSummary + ") average "
                        + String.format(Locale.ROOT, "%.1f", avgCycleLength)
                        + " days. This is an early estimate; record at least one more valid interval before assessing regularity.";
            } else {
                regularity = variance > 4 ? "Variable recorded intervals" : "Relatively consistent recorded intervals";
                completenessExplanation = "Cycle summaries use " + gaps.size()
                        + " valid intervals between distinct period starts (" + intervalSummary + ").";
            }
        }

        Map<String, Integer> symptomFreq = new HashMap<>();
        for (Symptom s : symptoms) {
            symptomFreq.put(s.getSymptomName(), symptomFreq.getOrDefault(s.getSymptomName(), 0) + 1);
        }
        String topSymptom = symptomFreq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("None logged");

        Map<String, Integer> moodFreq = new HashMap<>();
        for (Mood m : moods) {
            moodFreq.put(m.getMoodType(), moodFreq.getOrDefault(m.getMoodType(), 0) + 1);
        }
        String topMood = moodFreq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("None logged");

        return AnalyticsDTO.builder()
                .averageCycleLength(avgCycleLength)
                .averagePeriodDuration(avgPeriodDuration)
                .cycleRegularity(regularity)
                .dataCompletenessStatus(completeness)
                .completenessExplanation(completenessExplanation)
                .mostCommonSymptom(topSymptom)
                .mostCommonMood(topMood)
                .totalCyclesTracked(episodeStarts.size())
                .cycleLengthHistory(cycleHistory)
                .symptomFrequencies(symptomFreq)
                .moodFrequencies(moodFreq)
                .build();
    }

    /** Treat duplicate dates and adjacent daily flow entries as one bleeding episode. Does not alter stored periods. */
    private List<java.time.LocalDate> distinctPeriodStarts(List<Period> periods) {
        List<java.time.LocalDate> dates = periods.stream()
                .filter(Objects::nonNull)
                .map(Period::getStartDate)
                .filter(Objects::nonNull)
                .filter(date -> !date.isAfter(java.time.LocalDate.now()))
                .distinct()
                .sorted(Comparator.reverseOrder())
                .toList();
        List<java.time.LocalDate> starts = new ArrayList<>();
        if (dates.isEmpty()) return starts;
        java.time.LocalDate episodeStart = dates.get(0);
        for (int i = 1; i < dates.size(); i++) {
            long gap = ChronoUnit.DAYS.between(dates.get(i), episodeStart);
            if (gap <= 7) episodeStart = dates.get(i);
            else { starts.add(episodeStart); episodeStart = dates.get(i); }
        }
        starts.add(episodeStart);
        return starts;
    }
}
