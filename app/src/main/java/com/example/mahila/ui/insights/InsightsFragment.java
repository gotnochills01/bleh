package com.example.mahila.ui.insights;

import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mahila.DatabaseHelper;
import com.example.mahila.R;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.AnalyticsEngine;
import com.example.mahila.utils.CycleCalculator;
import com.google.android.material.chip.Chip;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import androidx.core.content.ContextCompat;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public class InsightsFragment extends Fragment {

    private Chip chipCompleteness;
    private TextView tvCompletenessExplanation;
    private TextView tvAvgCycleLength;
    private TextView tvAvgPeriodDuration;
    private TextView tvCycleRegularityStatus;
    private TextView tvLastPeriodStart;
    private TextView tvCurrentCycleDay;
    private TextView tvCurrentCyclePhase;
    private TextView tvNextPeriodEstimate;
    private TextView tvSymptomSummaryList;
    private TextView tvFoodAssociationList;
    private TextView tvPersonalizedRecommendations;
    private TextView tvEstimateSummary;
    private TextView tvCompletenessDetail;
    private LinearLayout containerSymptomChart;
    private View containerInsightsDetails;
    private com.google.android.material.button.MaterialButton btnToggleDetails;
    private CycleHistoryChartView cycleHistoryChart;
    private TextView tvCycleChartEmpty, tvCycleVariability, tvCycleHistoryRow;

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
        tvLastPeriodStart = root.findViewById(R.id.tv_last_period_start);
        tvCurrentCycleDay = root.findViewById(R.id.tv_current_cycle_day);
        tvCurrentCyclePhase = root.findViewById(R.id.tv_current_cycle_phase);
        tvNextPeriodEstimate = root.findViewById(R.id.tv_next_period_estimate);
        tvSymptomSummaryList = root.findViewById(R.id.tv_symptom_summary_list);
        tvFoodAssociationList = root.findViewById(R.id.tv_food_association_list);
        tvPersonalizedRecommendations = root.findViewById(R.id.tv_personalized_recommendations);
        tvEstimateSummary = root.findViewById(R.id.tv_estimate_summary);
        tvCompletenessDetail = root.findViewById(R.id.tv_insights_completeness_detail);
        containerSymptomChart = root.findViewById(R.id.container_symptom_chart);
        containerInsightsDetails = root.findViewById(R.id.container_insights_details);
        btnToggleDetails = root.findViewById(R.id.btn_toggle_insights_details);
        cycleHistoryChart = root.findViewById(R.id.cycle_history_chart);
        tvCycleChartEmpty = root.findViewById(R.id.tv_cycle_chart_empty);
        tvCycleVariability = root.findViewById(R.id.tv_cycle_variability_summary);
        tvCycleHistoryRow = root.findViewById(R.id.tv_cycle_history_row);
        if (btnToggleDetails != null && containerInsightsDetails != null) {
            btnToggleDetails.setOnClickListener(v -> {
                boolean show = containerInsightsDetails.getVisibility() != View.VISIBLE;
                containerInsightsDetails.setVisibility(show ? View.VISIBLE : View.GONE);
                btnToggleDetails.setText(show ? "Hide details" : "ⓘ  About estimates");
            });
        }

        dbHelper = new DatabaseHelper(requireContext());
        tokenManager = new TokenManager(requireContext());

        loadLocalAnalytics();

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (dbHelper != null && getView() != null) loadLocalAnalytics();
    }

    private void loadLocalAnalytics() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.trim().isEmpty()) email = "";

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
        List<Long> completePeriodDurations = new ArrayList<>();
        List<AnalyticsEngine.SymptomRecord> symptoms = new ArrayList<>();
        List<AnalyticsEngine.MoodRecord> moods = new ArrayList<>();
        List<Integer> painScales = new ArrayList<>();

        // Load Periods
        try (Cursor pCursor = dbHelper.getPeriod(email)) {
            if (pCursor != null && pCursor.moveToFirst()) {
                int colDate = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                int colEndDate = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                int colPain = pCursor.getColumnIndex(DatabaseHelper.KEY_PAIN_SCALE);
                do {
                    if (colDate >= 0 && !pCursor.isNull(colDate)) {
                        long ts = pCursor.getLong(colDate);
                        if (ts > 0) periods.add(ts);
                        if (colEndDate >= 0 && !pCursor.isNull(colEndDate)) {
                            long end = pCursor.getLong(colEndDate);
                            long duration = dateOnlyDaysBetween(ts, end) + 1;
                            if (duration > 0) completePeriodDurations.add(duration);
                        }
                    }
                    if (colPain >= 0 && !pCursor.isNull(colPain)) {
                        painScales.add(pCursor.getInt(colPain));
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

        AnalyticsEngine.AnalyticsResult result = AnalyticsEngine.processAnalytics(periods, symptoms, moods, painScales,
                healthPreferences, diagnosedConditions);
        displayAnalyticsResult(result, completePeriodDurations);
        renderCycleHistory(periods, result);
        displayCycleEstimate(periods);
    }

    private void renderCycleHistory(List<Long> periods, AnalyticsEngine.AnalyticsResult result) {
        List<AnalyticsEngine.CycleInterval> intervals = AnalyticsEngine.getCycleIntervals(periods, System.currentTimeMillis());
        if (cycleHistoryChart != null) cycleHistoryChart.setIntervals(intervals);
        if (tvCycleChartEmpty != null) tvCycleChartEmpty.setVisibility(intervals.isEmpty() ? View.VISIBLE : View.GONE);
        if (cycleHistoryChart != null) cycleHistoryChart.setVisibility(intervals.isEmpty() ? View.GONE : View.VISIBLE);
        if (tvCycleVariability != null) {
            if (intervals.size() < 2) tvCycleVariability.setText("Add another recorded interval to compare how your cycle lengths vary.");
            else {
                int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
                for (AnalyticsEngine.CycleInterval item : intervals) { min = Math.min(min, item.lengthDays); max = Math.max(max, item.lengthDays); }
                String consistency = result.isIrregular ? "Lengths vary across this sample." : "Lengths are relatively consistent in this sample.";
                tvCycleVariability.setText(consistency + " Observed range: " + min + "–" + max + " days. This describes logged dates only.");
            }
        }
        if (tvCycleHistoryRow != null) {
            CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(periods, 0);
            String date = info.lastPeriodStartDate == null ? "Not available" : info.lastPeriodStartDate;
            String day = info.cycleDay > 0 ? "Day " + info.cycleDay : "Day unavailable";
            tvCycleHistoryRow.setText("Last period start  ·  " + date + "     " + day);
        }
    }

    private void displayCycleEstimate(List<Long> periods) {
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(periods, 0);
        if (tvLastPeriodStart != null) tvLastPeriodStart.setText("Last logged period start: "
                + (info.lastPeriodStartDate == null ? "Not available" : info.lastPeriodStartDate));
        if (tvCurrentCycleDay != null) tvCurrentCycleDay.setText(info.cycleDay > 0
                ? "Current cycle day: " + info.cycleDay + " since last logged start" : "Current cycle day: Not available");
        if (tvCurrentCyclePhase != null) tvCurrentCyclePhase.setText("Cycle phase: Not predicted from period dates alone");
        if (tvNextPeriodEstimate != null) tvNextPeriodEstimate.setText(info.nextPeriodDate);
        if (tvEstimateSummary != null) {
            tvEstimateSummary.setText(info.isEstimated
                    ? "Estimate based on " + info.intervalCount + " recorded intervals · dates are uncertain"
                    : info.intervalCount >= 2
                    ? "Review the recorded dates before using an estimate"
                    : "Log at least three period starts to build a personal estimate");
        }
        if (tvCycleRegularityStatus != null) tvCycleRegularityStatus.setText(info.statusMessage
                + " Period duration uses only saved start/end dates. Cycle dates alone do not predict ovulation or fertility.");
    }

    private void displayAnalyticsResult(AnalyticsEngine.AnalyticsResult result, List<Long> durations) {
        if (chipCompleteness != null) {
            chipCompleteness.setText(result.totalCycles + " intervals");
        }
        if (tvCompletenessExplanation != null) {
            tvCompletenessExplanation.setText(result.totalCycles >= 2
                    ? result.totalCycles + " historical intervals available for an estimate"
                    : "Need 3 period starts · " + result.uniquePeriodStarts + " recorded");
        }
        if (tvCompletenessDetail != null) tvCompletenessDetail.setText(result.completenessExplanation);

        if (tvAvgCycleLength != null) {
            tvAvgCycleLength.setText(result.totalCycles > 0
                    ? String.format(Locale.getDefault(), "%.1f days", result.averageCycleLength) : "Not available");
        }
        if (tvAvgPeriodDuration != null) {
            if (durations == null || durations.isEmpty()) tvAvgPeriodDuration.setText("Not available · log period end dates");
            else tvAvgPeriodDuration.setText(String.format(Locale.getDefault(), "%.1f days · %d complete periods",
                    durations.stream().mapToLong(Long::longValue).average().orElse(0), durations.size()));
        }

        if (tvCycleRegularityStatus != null) {
            if (result.isIrregular) {
                tvCycleRegularityStatus.setText("Observed interval range: " + String.format(Locale.getDefault(), "%.0f days", result.cycleVariationDays) + ". Variation does not diagnose a condition.");
            } else {
                tvCycleRegularityStatus.setText(result.totalCycles >= 2 ? "Recorded intervals show no large range in this small sample; this does not establish regularity." : "Not enough recorded intervals to assess variation.");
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
        renderSymptomChart(result);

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

    private long dateOnlyDaysBetween(long startMillis, long endMillis) {
        LocalDate start = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate end = Instant.ofEpochMilli(endMillis).atZone(ZoneId.systemDefault()).toLocalDate();
        return java.time.temporal.ChronoUnit.DAYS.between(start, end);
    }

    private void renderSymptomChart(AnalyticsEngine.AnalyticsResult result) {
        if (containerSymptomChart == null) return;
        containerSymptomChart.removeAllViews();
        if (result.symptomFrequencies.isEmpty()) return;
        int maximum = 1;
        for (Integer count : result.symptomFrequencies.values()) if (count != null) maximum = Math.max(maximum, count);
        for (java.util.Map.Entry<String, Integer> entry : result.symptomFrequencies.entrySet()) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, 4, 0, 4);

            TextView label = new TextView(requireContext());
            label.setText(entry.getKey());
            label.setTextColor(ContextCompat.getColor(requireContext(), R.color.deep_plum));
            label.setTextSize(13f);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(label, labelParams);

            LinearProgressIndicator bar = new LinearProgressIndicator(requireContext());
            bar.setMax(maximum);
            bar.setProgress(entry.getValue() == null ? 0 : entry.getValue());
            bar.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.muted_rose));
            bar.setTrackColor(ContextCompat.getColor(requireContext(), R.color.warm_sand));
            bar.setTrackCornerRadius(6);
            int barHeight = Math.round(8 * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(0, barHeight, 2f);
            barParams.setMarginEnd(10);
            row.addView(bar, barParams);

            TextView count = new TextView(requireContext());
            count.setText(String.valueOf(entry.getValue()));
            count.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            count.setTextSize(12f);
            row.addView(count);
            containerSymptomChart.addView(row);
        }
    }

}
