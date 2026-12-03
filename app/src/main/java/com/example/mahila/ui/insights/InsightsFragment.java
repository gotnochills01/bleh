package com.example.mahila.ui.insights;

import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mahila.DatabaseHelper;
import com.example.mahila.R;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.AnalyticsEngine;
import com.google.android.material.chip.Chip;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InsightsFragment extends Fragment {

    private Chip chipCompleteness;
    private TextView tvCompletenessExplanation;
    private TextView tvAvgCycleLength;
    private TextView tvAvgPeriodDuration;
    private TextView tvCycleRegularityStatus;
    private TextView tvCycleLengthHistory;
    private TextView tvSymptomSummaryList;
    private TextView tvMoodSummaryList;
    private TextView tvFoodAssociationList;
    private TextView tvPersonalizedRecommendations;
    private TextView tvAnalyticsSource;

    private DatabaseHelper dbHelper;
    private TokenManager tokenManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_insights, container, false);

        chipCompleteness = root.findViewById(R.id.chip_completeness_badge);
        tvCompletenessExplanation = root.findViewById(R.id.tv_completeness_explanation);
        tvAvgCycleLength = root.findViewById(R.id.tv_avg_cycle_length);
        tvAvgPeriodDuration = root.findViewById(R.id.tv_avg_period_duration);
        tvCycleRegularityStatus = root.findViewById(R.id.tv_cycle_regularity_status);
        tvCycleLengthHistory = root.findViewById(R.id.tv_cycle_length_history);
        tvSymptomSummaryList = root.findViewById(R.id.tv_symptom_summary_list);
        tvMoodSummaryList = root.findViewById(R.id.tv_mood_summary_list);
        tvFoodAssociationList = root.findViewById(R.id.tv_food_association_list);
        tvPersonalizedRecommendations = root.findViewById(R.id.tv_personalized_recommendations);
        tvAnalyticsSource = root.findViewById(R.id.tv_analytics_source);

        bindExpandableSection(root, R.id.header_cycle_section, R.id.content_cycle_section,
                "Cycle and period history", true);
        bindExpandableSection(root, R.id.header_symptoms_section, R.id.content_symptoms_section,
                "Symptoms and mood", false);
        bindExpandableSection(root, R.id.header_food_section, R.id.content_food_section,
                "Food and symptom associations", false);
        bindExpandableSection(root, R.id.header_recommendations_section, R.id.content_recommendations_section,
                "Personalized recommendations", false);

        dbHelper = new DatabaseHelper(requireContext());
        tokenManager = new TokenManager(requireContext());

        return root;
    }

    @Override public void onResume() {
        super.onResume();
        if (dbHelper != null && tokenManager != null) {
            loadLocalAnalytics();
            loadRemoteBackendAnalytics();
        }
    }

    private void loadLocalAnalytics() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.trim().isEmpty()) email = "guest@mahila.local";

        String healthPreferences = "";
        String diagnosedConditions = "";
        try (Cursor userCursor = dbHelper.getUser(email)) {
            if (userCursor != null && userCursor.moveToFirst()) {
                int prefIdx = userCursor.getColumnIndex(DatabaseHelper.KEY_HEALTH_PREFERENCES);
                int condIdx = userCursor.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);
                if (prefIdx >= 0 && !userCursor.isNull(prefIdx)) {
                    healthPreferences = userCursor.getString(prefIdx);
                }
                if (condIdx >= 0 && !userCursor.isNull(condIdx)) {
                    diagnosedConditions = userCursor.getString(condIdx);
                }
            }
        } catch (Exception ignored) {}

        List<Long> periods = new ArrayList<>();
        List<Long> durations = new ArrayList<>();
        List<AnalyticsEngine.SymptomRecord> symptoms = new ArrayList<>();
        List<AnalyticsEngine.MoodRecord> moods = new ArrayList<>();
        List<Integer> painScales = new ArrayList<>();

        // Load Periods
        try (Cursor pCursor = dbHelper.getPeriod(email)) {
            if (pCursor != null && pCursor.moveToFirst()) {
                int colDate = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                int colPain = pCursor.getColumnIndex(DatabaseHelper.KEY_PAIN_SCALE);
                int colEnd = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                do {
                    if (colDate >= 0 && !pCursor.isNull(colDate)) {
                        long ts = pCursor.getLong(colDate);
                        if (ts > 0) periods.add(ts);
                    }
                    if (colPain >= 0 && !pCursor.isNull(colPain)) {
                        painScales.add(pCursor.getInt(colPain));
                    }
                    if (colDate >= 0 && colEnd >= 0 && !pCursor.isNull(colDate) && !pCursor.isNull(colEnd)) {
                        long days = (pCursor.getLong(colEnd) - pCursor.getLong(colDate)) / 86400000L + 1;
                        if (days >= 1 && days <= 14) durations.add(days);
                    }
                } while (pCursor.moveToNext());
            }
        } catch (Exception ignored) {}

        // Load Symptoms
        try (Cursor sCursor = dbHelper.getSymptoms(email)) {
            if (sCursor != null && sCursor.moveToFirst()) {
                int colSym = sCursor.getColumnIndex(DatabaseHelper.KEY_SYMPTOM);
                int colSev = sCursor.getColumnIndex(DatabaseHelper.KEY_SEVERITY);
                int colDate = sCursor.getColumnIndex(DatabaseHelper.KEY_CREATED_AT);
                do {
                    String sym = colSym >= 0 && !sCursor.isNull(colSym) ? sCursor.getString(colSym) : null;
                    String sev = colSev >= 0 && !sCursor.isNull(colSev) ? sCursor.getString(colSev) : "MODERATE";
                    String date = colDate >= 0 && !sCursor.isNull(colDate) ? sCursor.getString(colDate) : "";
                    if (sym != null) {
                        symptoms.add(new AnalyticsEngine.SymptomRecord(sym, sev, date));
                    }
                } while (sCursor.moveToNext());
            }
        } catch (Exception ignored) {}

        // Load Moods
        try (Cursor mCursor = dbHelper.getMoods(email)) {
            if (mCursor != null && mCursor.moveToFirst()) {
                int colType = mCursor.getColumnIndex(DatabaseHelper.KEY_MOOD_TYPE);
                int colInt = mCursor.getColumnIndex(DatabaseHelper.KEY_INTENSITY);
                int colDate = mCursor.getColumnIndex(DatabaseHelper.KEY_LOGGED_DATE);
                do {
                    String type = colType >= 0 && !mCursor.isNull(colType) ? mCursor.getString(colType) : null;
                    int intensity = colInt >= 0 && !mCursor.isNull(colInt) ? mCursor.getInt(colInt) : 3;
                    String date = colDate >= 0 && !mCursor.isNull(colDate) ? mCursor.getString(colDate) : "";
                    if (type != null) {
                        moods.add(new AnalyticsEngine.MoodRecord(type, intensity, date));
                    }
                } while (mCursor.moveToNext());
            }
        } catch (Exception ignored) {}

        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(periods, durations, symptoms, moods, painScales,
                healthPreferences, diagnosedConditions);
        displayAnalyticsResult(result);
        if (tvAnalyticsSource != null) {
            tvAnalyticsSource.setText("Based on saved entries on this device. Refreshing account data when available.");
        }
    }

    private void bindExpandableSection(View root, int headerId, int contentId, String title, boolean initiallyExpanded) {
        TextView header = root.findViewById(headerId);
        View content = root.findViewById(contentId);
        if (header == null || content == null) return;
        header.setTag(initiallyExpanded);
        content.setVisibility(initiallyExpanded ? View.VISIBLE : View.GONE);
        updateSectionHeader(header, title, initiallyExpanded);
        header.setOnClickListener(v -> {
            boolean expanded = !Boolean.TRUE.equals(header.getTag());
            header.setTag(expanded);
            content.setVisibility(expanded ? View.VISIBLE : View.GONE);
            updateSectionHeader(header, title, expanded);
        });
    }

    private void updateSectionHeader(TextView header, String title, boolean expanded) {
        header.setText(title + (expanded ? "  −" : "  +"));
        header.setContentDescription(title + (expanded ? ", expanded" : ", collapsed"));
    }

    private void displayAnalyticsResult(AnalyticsEngine.AnalyticsResult result) {
        if (chipCompleteness != null) {
            chipCompleteness.setText(result.completenessStatus + " DATA");
        }
        if (tvCompletenessExplanation != null) {
            tvCompletenessExplanation.setText(result.completenessExplanation);
        }

        if (tvAvgCycleLength != null) {
            tvAvgCycleLength.setText(result.hasReliableCycleEstimate
                    ? String.format(java.util.Locale.getDefault(), "%.1f Days", result.averageCycleLength)
                    : "Not enough data");
        }
        if (tvAvgPeriodDuration != null) {
            tvAvgPeriodDuration.setText(result.hasPeriodDurationData
                    ? String.format(java.util.Locale.getDefault(), "%.1f Days", result.averagePeriodDuration)
                    : "Not enough data");
        }

        if (tvCycleRegularityStatus != null) {
            if (!result.hasReliableCycleEstimate) {
                tvCycleRegularityStatus.setText("Cycle pattern unavailable: check period start dates and keep logging. No estimate is shown until at least two valid intervals are recorded.");
            } else if (result.cycleLengthHistory.size() < 3) {
                tvCycleRegularityStatus.setText("Cycle regularity is not assessed yet. The displayed average is based on two recorded intervals; keep logging to build a stronger pattern.");
            } else if (result.isIrregular) {
                tvCycleRegularityStatus.setText("Recorded cycle intervals vary by more than 4 days. This is an observation from your logs, not a diagnosis; predictions are approximate.");
            } else {
                tvCycleRegularityStatus.setText("Your recorded cycle intervals are relatively consistent (variation no more than 4 days). This describes logged dates, not a medical assessment.");
            }
        }
        if (tvCycleLengthHistory != null) {
            if (result.cycleLengthHistory.isEmpty()) tvCycleLengthHistory.setText("Cycle lengths will appear after at least two valid intervals are available.");
            else {
                StringBuilder history = new StringBuilder("Recorded cycle intervals (newest first): ");
                for (int i = 0; i < result.cycleLengthHistory.size(); i++) {
                    if (i > 0) history.append(" · ");
                    history.append(result.cycleLengthHistory.get(i)).append(" days");
                }
                tvCycleLengthHistory.setText(history.toString());
            }
        }

        if (tvSymptomSummaryList != null) {
            if (result.neutralSymptomSummaries.isEmpty()) {
                tvSymptomSummaryList.setText("No symptoms logged yet. Use the Symptom Logger to track patterns across your cycle.");
            } else {
                StringBuilder sb = new StringBuilder();
                for (String line : result.neutralSymptomSummaries) {
                    sb.append("• ").append(line).append("\n\n");
                }
                tvSymptomSummaryList.setText(sb.toString().trim());
            }
        }

        if (tvMoodSummaryList != null) {
            if (result.moodFrequencies.isEmpty()) {
                tvMoodSummaryList.setText("No moods logged yet. Add mood entries to see which feelings occur most often in your recorded history.");
            } else {
                StringBuilder moods = new StringBuilder();
                for (java.util.Map.Entry<String, Integer> entry : result.moodFrequencies.entrySet())
                    moods.append("• ").append(entry.getKey()).append(": ").append(entry.getValue()).append(" logged entries\n");
                tvMoodSummaryList.setText(moods.toString().trim());
            }
        }

        if (tvFoodAssociationList != null) {
            StringBuilder sb = new StringBuilder();
            for (String line : result.foodAssociationObservations) {
                sb.append("• ").append(line).append("\n\n");
            }
            tvFoodAssociationList.setText(sb.toString().trim());
        }

        if (tvPersonalizedRecommendations != null) {
            StringBuilder sb = new StringBuilder();
            for (String line : result.personalizedRecommendations) {
                sb.append("• ").append(line).append("\n\n");
            }
            if (sb.length() == 0) {
                tvPersonalizedRecommendations.setText("No personalized suggestions available yet. Track your cycle and symptoms to unlock them.");
            } else {
                tvPersonalizedRecommendations.setText(sb.toString().trim());
            }
        }
    }

    private void loadRemoteBackendAnalytics() {
        String token = tokenManager.getToken();
        if (token == null || token.trim().isEmpty()) return;

        ApiClient.getRequest(requireContext(), ApiService.ANALYTICS, new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String response) {
                try {
                    JSONObject obj = new JSONObject(response);
                    double avgCycle = obj.optDouble("averageCycleLength", 0.0);
                    double avgDuration = obj.optDouble("averagePeriodDuration", 0.0);
                    String regularity = obj.optString("cycleRegularity", "Not assessed");
                    org.json.JSONArray remoteHistory = obj.optJSONArray("cycleLengthHistory");
                    List<Integer> intervals = validIntervals(remoteHistory);
                    displayAccountAnalytics(obj, intervals, avgCycle, avgDuration, regularity);
                } catch (Exception ignored) {}
            }

            @Override
            public void onError(String message) {
                if (tvAnalyticsSource != null) {
                    tvAnalyticsSource.setText("Backend refresh unavailable. Showing saved entries on this device.");
                }
            }
        });
    }

    private List<Integer> validIntervals(org.json.JSONArray history) {
        List<Integer> values = new ArrayList<>();
        if (history == null) return values;
        for (int i = 0; i < history.length(); i++) {
            int days = history.optInt(i, 0);
            if (days >= 15 && days <= 60) values.add(days);
        }
        return values;
    }

    private void displayAccountAnalytics(JSONObject data, List<Integer> intervals,
                                         double apiAverageCycle, double averagePeriod, String apiRegularity) {
        int intervalCount = intervals.size();
        String completeness = intervalCount >= 3 ? "ROBUST" : intervalCount >= 2 ? "MODERATE" : "INSUFFICIENT";
        double averageCycle = 0.0;
        if (intervalCount >= 2) {
            long sum = 0;
            for (int days : intervals) sum += days;
            averageCycle = sum / (double) intervalCount;
            // Prefer the mean of the exact displayed intervals so the number and explanation cannot drift.
            if (apiAverageCycle <= 0.0 || Math.abs(apiAverageCycle - averageCycle) > 0.05) {
                apiAverageCycle = averageCycle;
            }
        }
        if (chipCompleteness != null) chipCompleteness.setText(completeness + " DATA");
        if (tvAvgCycleLength != null) {
            tvAvgCycleLength.setText(intervalCount >= 2
                    ? String.format(Locale.getDefault(), "%.1f days", apiAverageCycle)
                    : "Not enough data");
        }
        if (tvAvgPeriodDuration != null) {
            tvAvgPeriodDuration.setText(averagePeriod > 0.0
                    ? String.format(Locale.getDefault(), "%.1f days", averagePeriod)
                    : "Not enough data");
        }

        String intervalSummary = joinIntervals(intervals);
        String explanation;
        String regularity;
        if (intervalCount < 2) {
            explanation = intervalCount == 0
                    ? "Fewer than two valid intervals are available in the account data. Summaries use recorded entries only; estimates are observational, not a diagnosis."
                    : "One valid interval is available. A cycle average needs at least two intervals; estimates are observational, not a diagnosis.";
            regularity = "Cycle regularity is not assessed until at least three valid intervals are recorded.";
        } else if (intervalCount == 2) {
            explanation = "Two recorded intervals (" + intervalSummary + ") average "
                    + String.format(Locale.getDefault(), "%.1f", apiAverageCycle)
                    + " days. This is an early observational estimate; record at least one more valid interval before assessing regularity. It is not a diagnosis.";
            regularity = "Cycle regularity is not assessed yet; three valid intervals are needed for a pattern.";
        } else {
            explanation = "Cycle trends use " + intervalCount + " valid recorded intervals (" + intervalSummary
                    + "). These are observational estimates, not a diagnosis.";
            double mean = apiAverageCycle;
            int greatestDifference = intervals.stream().mapToInt(days -> (int) Math.abs(days - Math.round(mean))).max().orElse(0);
            regularity = greatestDifference > 4
                    ? "Recorded intervals vary by more than 4 days. This is an observation, not a diagnosis."
                    : (apiRegularity.toLowerCase(Locale.ROOT).contains("variable")
                    ? "Recorded intervals vary. This is an observation, not a diagnosis."
                    : "Recorded intervals are relatively consistent. This is an observation, not a diagnosis.");
        }
        if (tvCompletenessExplanation != null) tvCompletenessExplanation.setText(explanation);
        if (tvCycleRegularityStatus != null) tvCycleRegularityStatus.setText(regularity);
        if (tvCycleLengthHistory != null) {
            tvCycleLengthHistory.setText(intervals.isEmpty()
                    ? "Cycle lengths will appear after valid recorded starts are available."
                    : "Recorded intervals (newest first): " + intervalSummary);
        }

        org.json.JSONObject symptomCounts = data.optJSONObject("symptomFrequencies");
        org.json.JSONObject moodCounts = data.optJSONObject("moodFrequencies");
        displayFrequencyMap(tvSymptomSummaryList, symptomCounts,
                "No symptoms are recorded in the account data yet.");
        displayFrequencyMap(tvMoodSummaryList, moodCounts,
                "No moods are recorded in the account data yet.");
        if (tvFoodAssociationList != null) {
            tvFoodAssociationList.setText("Food and meal logs are not included in the synchronized analytics data, so no food-related pattern can be calculated from this dataset.");
        }
        renderAccountRecommendations(symptomCounts, moodCounts, completeness, apiAverageCycle);
        if (tvAnalyticsSource != null) tvAnalyticsSource.setText("Based on account records returned by the backend.");
    }

    private String joinIntervals(List<Integer> intervals) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < intervals.size(); i++) {
            if (i > 0) text.append(", ");
            text.append(intervals.get(i)).append(" days");
        }
        return text.toString();
    }

    private void displayFrequencyMap(TextView target, JSONObject frequencies, String emptyMessage) {
        if (target == null) return;
        if (frequencies == null || frequencies.length() == 0) {
            target.setText(emptyMessage);
            return;
        }
        List<Map.Entry<String, Integer>> values = new ArrayList<>();
        java.util.Iterator<String> keys = frequencies.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            values.add(new java.util.AbstractMap.SimpleImmutableEntry<>(key, frequencies.optInt(key, 0)));
        }
        values.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()));
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, Integer> entry : values) {
            if (result.length() > 0) result.append('\n');
            result.append("• ").append(entry.getKey()).append(": ").append(entry.getValue()).append(" logged entries");
        }
        target.setText(result.toString());
    }

    private void renderAccountRecommendations(JSONObject symptoms, JSONObject moods, String completeness, double averageCycle) {
        if (tvPersonalizedRecommendations == null) return;
        List<String> suggestions = new ArrayList<>();
        if (symptoms != null && symptoms.length() > 0) {
            Map.Entry<String, Integer> mostFrequent = mostFrequent(symptoms);
            if (mostFrequent != null) {
                suggestions.add("You logged " + mostFrequent.getKey() + " most often (" + mostFrequent.getValue()
                        + " entries). Continue noting dates and whether it affects daily activities so you can discuss the pattern with a clinician if needed.");
            }
        }
        if (moods != null && moods.length() > 0) {
            Map.Entry<String, Integer> mostFrequent = mostFrequent(moods);
            if (mostFrequent != null) {
                suggestions.add("Your most logged mood is " + mostFrequent.getKey() + " (" + mostFrequent.getValue()
                        + " entries). Keep recording dates to see whether it repeats around a similar point in your cycle.");
            }
        }
        if ("ROBUST".equals(completeness) && averageCycle > 0) {
            suggestions.add("Keep recording period starts to see how your "
                    + String.format(Locale.getDefault(), "%.1f-day", averageCycle)
                    + " average changes. This is an observational estimate, not a prediction or diagnosis.");
        }
        tvPersonalizedRecommendations.setText(suggestions.isEmpty()
                ? "There is not enough synchronized symptom, mood, or cycle history for a personalized suggestion yet. Add entries to build a useful pattern."
                : android.text.TextUtils.join("\n\n", suggestions));
    }

    private Map.Entry<String, Integer> mostFrequent(JSONObject counts) {
        if (counts == null || counts.length() == 0) return null;
        Map.Entry<String, Integer> mostFrequent = null;
        java.util.Iterator<String> keys = counts.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Map.Entry<String, Integer> candidate = new java.util.AbstractMap.SimpleImmutableEntry<>(key, counts.optInt(key, 0));
            if (mostFrequent == null || candidate.getValue() > mostFrequent.getValue()) mostFrequent = candidate;
        }
        return mostFrequent;
    }
}
