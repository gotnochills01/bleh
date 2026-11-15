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

        List<Period> periods = periodRepository.findByUserIdOrderByStartDateDesc(user.getId());
        List<Symptom> symptoms = symptomRepository.findByUserIdOrderByLoggedDateDesc(user.getId());
        List<Mood> moods = moodRepository.findByUserIdOrderByLoggedDateDesc(user.getId());

        Double avgCycleLength = null;
        Double avgPeriodDuration = null;
        String regularity = "Insufficient recorded intervals";
        String completeness = "INSUFFICIENT";
        List<Integer> cycleHistory = new ArrayList<>();

        // Calculate period durations
        List<Long> durations = new ArrayList<>();
        for (Period p : periods) {
            if (p.getStartDate() != null && p.getEndDate() != null) {
                long dur = ChronoUnit.DAYS.between(p.getStartDate(), p.getEndDate()) + 1;
                if (dur > 0 && dur <= 14) {
                    durations.add(dur);
                }
            }
        }
        if (!durations.isEmpty()) {
            avgPeriodDuration = durations.stream().mapToLong(Long::longValue).average().orElseThrow();
        }

        // Calculate cycle lengths
        for (int i = periods.size() - 1; i > 0; i--) {
            if (periods.get(i).getStartDate() == null || periods.get(i - 1).getStartDate() == null) continue;
            long days = ChronoUnit.DAYS.between(periods.get(i).getStartDate(), periods.get(i - 1).getStartDate());
            if (days > 0 && days <= Integer.MAX_VALUE) cycleHistory.add((int) days);
        }
        if (!cycleHistory.isEmpty()) {
            List<Integer> sorted = new ArrayList<>(cycleHistory);
            Collections.sort(sorted);
            int middle = sorted.size() / 2;
            avgCycleLength = sorted.size() % 2 == 1 ? sorted.get(middle)
                    : (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
            completeness = sorted.size() >= 2 ? "PARTIAL" : "LIMITED";
            int spread = sorted.get(sorted.size() - 1) - sorted.get(0);
            regularity = sorted.size() < 2 ? "Need more intervals to compare variation"
                    : spread > 7 ? "Recorded intervals vary substantially in this sample"
                    : "Recorded intervals are relatively consistent in this sample";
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
                .mostCommonSymptom(topSymptom)
                .mostCommonMood(topMood)
                .totalCyclesTracked(cycleHistory.size())
                .cycleLengthHistory(cycleHistory)
                .symptomFrequencies(symptomFreq)
                .moodFrequencies(moodFreq)
                .build();
    }
}
