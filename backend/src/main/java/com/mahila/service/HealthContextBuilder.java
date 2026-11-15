package com.mahila.service;

import com.mahila.model.Period;
import com.mahila.model.Symptom;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Builds a bounded, factual context from saved records; never infers missing records. */
public final class HealthContextBuilder {
    private HealthContextBuilder() { }

    public static String build(List<Period> periods, List<Symptom> symptoms, LocalDate today) {
        List<Period> recordedPeriods = periods == null ? new ArrayList<>() : periods.stream()
                .filter(p -> p != null && !Boolean.TRUE.equals(p.getIsDeleted()) && p.getStartDate() != null)
                .sorted(Comparator.comparing(Period::getStartDate)).collect(Collectors.toList());
        List<LocalDate> starts = new ArrayList<>();
        for (Period period : recordedPeriods) {
            if (starts.isEmpty() || !starts.get(starts.size() - 1).equals(period.getStartDate())) starts.add(period.getStartDate());
        }

        List<Symptom> recordedSymptoms = symptoms == null ? new ArrayList<>() : symptoms.stream()
                .filter(s -> s != null && !Boolean.TRUE.equals(s.getIsDeleted()) && s.getLoggedDate() != null
                        && s.getSymptomName() != null && !s.getSymptomName().isBlank())
                .sorted(Comparator.comparing(Symptom::getLoggedDate).reversed()).limit(100)
                .collect(Collectors.toList());

        StringBuilder out = new StringBuilder("SAVED MAHILA HEALTH RECORD CONTEXT (facts only; records may be incomplete):\n");
        if (starts.isEmpty()) {
            out.append("No saved period start dates are available. Do not assume any cycle length or period history.\n");
        } else {
            out.append("Recorded period starts (oldest to newest, at most 36): ");
            int from = Math.max(0, starts.size() - 36);
            List<LocalDate> boundedStarts = starts.subList(from, starts.size());
            out.append(boundedStarts.stream().map(LocalDate::toString).collect(Collectors.joining(", "))).append(".\n");
            List<Long> durations = recordedPeriods.stream()
                    .filter(p -> p.getEndDate() != null && !p.getEndDate().isBefore(p.getStartDate()))
                    .map(p -> ChronoUnit.DAYS.between(p.getStartDate(), p.getEndDate()) + 1)
                    .filter(days -> days > 0 && days <= 30).collect(Collectors.toList());
            if (durations.isEmpty()) out.append("Period duration: unavailable; no valid saved start/end pair is recorded.\n");
            else out.append(String.format(java.util.Locale.ROOT, "Recorded period duration average: %.1f days across %d complete entries.\n",
                    durations.stream().mapToLong(Long::longValue).average().orElse(0), durations.size()));

            List<Long> cycleLengths = new ArrayList<>();
            for (int i = 1; i < boundedStarts.size(); i++) {
                long days = ChronoUnit.DAYS.between(boundedStarts.get(i - 1), boundedStarts.get(i));
                if (days > 0) cycleLengths.add(days);
            }
            if (cycleLengths.isEmpty()) out.append("Observed cycle intervals: none; at least two distinct starts are needed.\n");
            else {
                out.append("Observed consecutive start-date intervals in days (oldest to newest): ")
                        .append(cycleLengths.stream().map(String::valueOf).collect(Collectors.joining(", "))).append(".\n");
                long min = cycleLengths.stream().mapToLong(Long::longValue).min().orElse(0);
                long max = cycleLengths.stream().mapToLong(Long::longValue).max().orElse(0);
                out.append(String.format(java.util.Locale.ROOT, "Observed interval average %.1f days; shortest %d, longest %d, range %d days. These are descriptions, not a diagnosis or guaranteed prediction.\n",
                        cycleLengths.stream().mapToLong(Long::longValue).average().orElse(0), min, max, max - min));
                appendSymptomsByObservedInterval(out, boundedStarts, recordedSymptoms, today);
            }
        }

        if (recordedSymptoms.isEmpty()) {
            out.append("No saved symptom logs are available. Do not assume symptoms.\n");
        } else {
            out.append("Saved symptom logs (most recent first; maximum 100), each with the source date and severity: ");
            out.append(recordedSymptoms.stream().map(s -> s.getLoggedDate() + " " + s.getSymptomName()
                    + " (" + (s.getSeverity() == null ? "severity not recorded" : s.getSeverity()) + ")")
                    .collect(Collectors.joining("; "))).append(".\n");
        }
        out.append("Only call a pattern repeated if it is present in the listed dated records. Never invent a missing date, symptom, diagnosis, treatment, or personal history.");
        return out.toString();
    }

    private static void appendSymptomsByObservedInterval(StringBuilder out, List<LocalDate> starts,
                                                         List<Symptom> symptoms, LocalDate today) {
        if (starts.size() < 2 || symptoms.isEmpty()) return;
        out.append("Symptom logs grouped only by recorded cycle boundaries (not causal): ");
        List<String> groups = new ArrayList<>();
        for (int i = 1; i < starts.size(); i++) {
            LocalDate start = starts.get(i - 1), next = starts.get(i);
            Map<String, Long> counts = symptoms.stream().filter(s -> !s.getLoggedDate().isBefore(start) && s.getLoggedDate().isBefore(next))
                    .collect(Collectors.groupingBy(Symptom::getSymptomName, TreeMap::new, Collectors.counting()));
            if (!counts.isEmpty()) groups.add(start + " to " + next + ": " + counts);
        }
        LocalDate latest = starts.get(starts.size() - 1);
        Map<String, Long> recent = symptoms.stream().filter(s -> !s.getLoggedDate().isBefore(latest)
                        && !s.getLoggedDate().isAfter(today))
                .collect(Collectors.groupingBy(Symptom::getSymptomName, TreeMap::new, Collectors.counting()));
        if (!recent.isEmpty()) groups.add("since latest recorded start " + latest + " (interval incomplete): " + recent);
        out.append(groups.isEmpty() ? "no logs fell inside recorded intervals" : String.join("; ", groups)).append(".\n");
    }
}
