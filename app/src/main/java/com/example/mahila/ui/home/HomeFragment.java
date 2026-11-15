package com.example.mahila.ui.home;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mahila.AiChatActivity;
import com.example.mahila.AppPreferences;
import com.example.mahila.DatabaseHelper;
import com.example.mahila.MainActivity;
import com.example.mahila.NutritionActivity;
import com.example.mahila.R;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.CycleCalculator;
import com.example.mahila.utils.ProfileAvatar;
import com.example.mahila.utils.ProfileFieldValues;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class HomeFragment extends Fragment {

    private TextView tvGreeting;
    private TextView tvUserName;
    private TextView tvCycleDay;
    private TextView tvCyclePhase;
    private TextView tvNextPeriod;
    private TextView tvFertileWindow;
    private TextView tvAiInsightText;
    private TextView tvAiInsightDetail;
    private Chip chipPhaseBadge;
    private LinearProgressIndicator cycleProgress;
    private MaterialButton btnViewCycleInsights;
    private ShapeableImageView imgProfile;

    private TokenManager tokenManager;
    private AppPreferences appPreferences;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false);

        tvGreeting      = root.findViewById(R.id.tv_greeting);
        tvUserName      = root.findViewById(R.id.tv_user_name);
        tvCycleDay      = root.findViewById(R.id.tv_cycle_day);
        tvCyclePhase    = root.findViewById(R.id.tv_cycle_phase);
        tvNextPeriod    = root.findViewById(R.id.tv_next_period);
        tvFertileWindow = root.findViewById(R.id.tv_fertile_window);
        tvAiInsightText = root.findViewById(R.id.tv_ai_insight_text);
        tvAiInsightDetail = root.findViewById(R.id.tv_ai_insight_detail);
        btnViewCycleInsights = root.findViewById(R.id.btn_view_cycle_insights);
        chipPhaseBadge  = root.findViewById(R.id.chip_phase_badge);
        cycleProgress = root.findViewById(R.id.progress_cycle);
        imgProfile      = root.findViewById(R.id.img_profile);

        // Time-of-day greeting
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting = hour < 12 ? "Good Morning," : hour < 17 ? "Good Afternoon," : "Good Evening,";
        if (tvGreeting != null) tvGreeting.setText(greeting);

        // Retrieve user session & profile details
        tokenManager = new TokenManager(requireContext());
        appPreferences = new AppPreferences(requireContext());
        String email = tokenManager.getUserEmail();
        String name = tokenManager.getUserName();

        displayAvatar();
        refreshCycleSummary();

        List<Long> periodHistory = new ArrayList<>();
        String diagnosedConditions = null;

        if (email != null && !email.isEmpty()) {
            try (DatabaseHelper db = new DatabaseHelper(requireContext())) {
                Cursor uCursor = db.getUser(email);
                if (uCursor != null && uCursor.moveToFirst()) {
                    if (name == null || name.isEmpty() || name.equalsIgnoreCase("Friend") || name.equalsIgnoreCase("User")) {
                        int nameCol = uCursor.getColumnIndex(DatabaseHelper.KEY_NAME);
                        if (nameCol >= 0 && !uCursor.isNull(nameCol)) {
                            name = uCursor.getString(nameCol);
                        }
                    }
                    int condCol = uCursor.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);
                    if (condCol >= 0 && !uCursor.isNull(condCol)) {
                        diagnosedConditions = uCursor.getString(condCol);
                    }
                    uCursor.close();
                }

                Cursor cursor = db.getPeriod(email);
                if (cursor != null && cursor.moveToFirst()) {
                    int col = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                    do {
                        if (col >= 0 && !cursor.isNull(col)) {
                            long ts = cursor.getLong(col);
                            if (ts > 0) periodHistory.add(ts);
                        }
                    } while (cursor.moveToNext());
                    cursor.close();
                }
            } catch (Exception ignored) {}
        }

        name = ProfileFieldValues.forDisplay(name);
        if (name.isEmpty()) name = "Friend";
        tvUserName.setText(name);

        // Cycle calculations
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(periodHistory, 0);
        updateCycleInsight(info);

        if (!info.isEstimated) {
            tvCycleDay.setText(info.cycleDay > 0 ? "Day " + info.cycleDay : "Day --");
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText("Not estimated");
            if (chipPhaseBadge != null) {
                chipPhaseBadge.setText(periodHistory.isEmpty() ? "Log period starts" : "More history needed");
            }
            if (cycleProgress != null) { cycleProgress.setMax(1); cycleProgress.setProgress(0); }
        } else {
            tvCycleDay.setText("Day " + info.cycleDay);
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText("Not estimated");

            if (chipPhaseBadge != null) {
                chipPhaseBadge.setText(info.isIrregular ? "Estimate · variable" : "Estimate");
            }
            if (cycleProgress != null) {
                cycleProgress.setMax(Math.max(1, (int) Math.round(info.averageCycleLength)));
                cycleProgress.setProgress(Math.min(cycleProgress.getMax(), info.cycleDay));
            }

        }

        // Quick action buttons
        MaterialButton btnLogPeriod = root.findViewById(R.id.btn_quick_log_period);
        if (btnLogPeriod != null) {
            btnLogPeriod.setOnClickListener(v -> {
                    Intent trackerIntent = new Intent(requireContext(), com.example.mahila.MainActivity.class);
                    trackerIntent.putExtra("OPEN_TAB", "TRACKER");
                    startActivity(trackerIntent);
            });
        }

        MaterialButton btnLogSymptoms = root.findViewById(R.id.btn_quick_log_symptoms);
        if (btnLogSymptoms != null) {
            btnLogSymptoms.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.example.mahila.SymptomLoggerActivity.class)));
        }

        MaterialButton btnAiChat = root.findViewById(R.id.btn_quick_ai_chat);
        if (btnAiChat != null) {
            btnAiChat.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), AiChatActivity.class)));
        }

        // Insights Card click listeners
        View cardInsights = root.findViewById(R.id.card_insights_banner);
        if (cardInsights != null) {
            cardInsights.setOnClickListener(v -> openInsightsFragment());
        }

        MaterialButton btnOpenInsights = root.findViewById(R.id.btn_open_insights);
        if (btnOpenInsights != null) {
            btnOpenInsights.setOnClickListener(v -> openInsightsFragment());
        }
        if (btnViewCycleInsights != null) btnViewCycleInsights.setOnClickListener(v -> openInsightsFragment());

        // Nutrition Card click listeners
        View cardNutrition = root.findViewById(R.id.card_nutrition_banner);
        if (cardNutrition != null) {
            cardNutrition.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), NutritionActivity.class)));
        }

        MaterialButton btnOpenNutrition = root.findViewById(R.id.btn_open_nutrition);
        if (btnOpenNutrition != null) {
            btnOpenNutrition.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), NutritionActivity.class)));
        }

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        displayAvatar();
        refreshCycleSummary();
    }

    private void refreshCycleSummary() {
        if (!isAdded() || tvCycleDay == null || tokenManager == null) return;
        String email = tokenManager.getUserEmail();
        List<Long> history = new ArrayList<>();
        if (email != null && !email.trim().isEmpty()) {
            try (DatabaseHelper db = new DatabaseHelper(requireContext()); Cursor c = db.getPeriod(email)) {
                if (c != null && c.moveToFirst()) {
                    int col = c.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                    do { if (col >= 0 && !c.isNull(col)) history.add(c.getLong(col)); } while (c.moveToNext());
                }
            } catch (Exception ignored) { }
        }
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 0);
        updateCycleInsight(info);
        if (!info.isEstimated) {
            tvCycleDay.setText(info.cycleDay > 0 ? "Day " + info.cycleDay : "Day --");
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText("Not estimated");
            if (chipPhaseBadge != null) chipPhaseBadge.setText(history.isEmpty() ? "Log period starts" : "More history needed");
            if (cycleProgress != null) { cycleProgress.setMax(1); cycleProgress.setProgress(0); }
        } else {
            tvCycleDay.setText("Day " + info.cycleDay);
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText("Not estimated");
            if (chipPhaseBadge != null) chipPhaseBadge.setText(info.isIrregular ? "Estimate · variable" : "Estimate");
            if (cycleProgress != null) {
                cycleProgress.setMax(Math.max(1, (int) Math.round(info.averageCycleLength)));
                cycleProgress.setProgress(Math.min(cycleProgress.getMax(), info.cycleDay));
            }
        }
    }

    private void updateCycleInsight(CycleCalculator.CycleInfo info) {
        if (tvAiInsightText == null) return;
        if (!info.isEstimated) {
            tvAiInsightText.setText("Add period starts to build your personal estimate.");
            if (info.intervalCount >= 2) tvAiInsightText.setText("Review recorded dates before using a cycle estimate.");
            if (tvAiInsightDetail != null) tvAiInsightDetail.setText("");
        } else {
            String summary = info.isIrregular ? "Your recorded cycles vary. " : "Your recorded cycles are relatively consistent. ";
            tvAiInsightText.setText(summary + "Next period estimate: " + info.nextPeriodDate + ".");
            if (tvAiInsightDetail != null) tvAiInsightDetail.setText("Based on " + info.intervalCount + " recorded intervals.");
        }
    }
    private void displayAvatar() {
        if (imgProfile == null) return;

        if (tokenManager == null) tokenManager = new TokenManager(requireContext());
        if (appPreferences == null) appPreferences = new AppPreferences(requireContext());

        String email = tokenManager.getUserEmail();
        if (email == null) email = "";

        ProfileAvatar.bind(requireContext(), imgProfile, appPreferences, email, 8);
    }

    private void openInsightsFragment() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToInsights();
        }
    }


}
