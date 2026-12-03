package com.example.mahila.ui.home;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.mahila.AiChatActivity;
import com.example.mahila.AppPreferences;
import com.example.mahila.DatabaseHelper;
import com.example.mahila.MainActivity;
import com.example.mahila.NutritionActivity;
import com.example.mahila.R;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.CycleCalculator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.imageview.ShapeableImageView;

import java.io.File;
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
    private TextView tvCycleHistoryGuidance;
    private Chip chipPhaseBadge;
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
        tvCycleHistoryGuidance = root.findViewById(R.id.tv_cycle_history_guidance);
        chipPhaseBadge  = root.findViewById(R.id.chip_phase_badge);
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

        if (name == null || name.trim().isEmpty()) name = "Friend";
        tvUserName.setText(name);

        // Cycle calculations
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(periodHistory, 28);

        if (!info.hasSufficientHistory) {
            tvCycleDay.setVisibility(View.GONE);
            tvCyclePhase.setVisibility(View.GONE);
            View predictions = root.findViewById(R.id.layout_cycle_predictions);
            if (predictions != null) predictions.setVisibility(View.GONE);
            View cycleDivider = root.findViewById(R.id.view_cycle_summary_divider);
            if (cycleDivider != null) cycleDivider.setVisibility(View.GONE);
            if (chipPhaseBadge != null) chipPhaseBadge.setText("More history needed");
            if (tvCycleHistoryGuidance != null) {
                tvCycleHistoryGuidance.setText(info.statusMessage);
                tvCycleHistoryGuidance.setVisibility(View.VISIBLE);
            }
            MaterialButton cycleLogButton = root.findViewById(R.id.btn_cycle_log_period);
            if (cycleLogButton != null) {
                cycleLogButton.setVisibility(View.VISIBLE);
                cycleLogButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.example.mahila.PeriodTrackerActivity.class)));
            }
        } else {
            tvCycleDay.setVisibility(View.VISIBLE);
            tvCyclePhase.setVisibility(View.VISIBLE);
            View predictions = root.findViewById(R.id.layout_cycle_predictions);
            if (predictions != null) predictions.setVisibility(View.VISIBLE);
            View cycleDivider = root.findViewById(R.id.view_cycle_summary_divider);
            if (cycleDivider != null) cycleDivider.setVisibility(View.VISIBLE);
            if (tvCycleHistoryGuidance != null) tvCycleHistoryGuidance.setVisibility(View.GONE);
            MaterialButton cycleLogButton = root.findViewById(R.id.btn_cycle_log_period);
            if (cycleLogButton != null) cycleLogButton.setVisibility(View.GONE);
            tvCycleDay.setText("Day " + info.cycleDay);
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText(info.ovulationWindow);

            if (chipPhaseBadge != null) {
                chipPhaseBadge.setText(info.isIrregular ? info.currentPhase + " (Irregular)" : info.currentPhase);
            }

        }

        // Quick action buttons
        MaterialButton btnLogPeriod = root.findViewById(R.id.btn_quick_log_period);
        if (btnLogPeriod != null) {
            btnLogPeriod.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.example.mahila.PeriodTrackerActivity.class)));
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
        if (!isAdded() || tvCycleDay == null) return;
        if (tokenManager == null) tokenManager = new TokenManager(requireContext());
        String email = tokenManager.getUserEmail();
        List<Long> history = new ArrayList<>();
        String diagnosedConditions = null;
        if (email != null && !email.isEmpty()) {
            try (DatabaseHelper db = new DatabaseHelper(requireContext())) {
                Cursor user = db.getUser(email);
                if (user != null) {
                    if (user.moveToFirst()) {
                        int conditionColumn = user.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);
                        if (conditionColumn >= 0 && !user.isNull(conditionColumn)) diagnosedConditions = user.getString(conditionColumn);
                    }
                    user.close();
                }
                try (Cursor cursor = db.getPeriod(email)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int dateColumn = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                        long previousDay = Long.MIN_VALUE;
                        if (dateColumn >= 0) do {
                            long timestamp = cursor.getLong(dateColumn);
                            Calendar day = Calendar.getInstance();
                            day.setTimeInMillis(timestamp);
                            day.set(Calendar.HOUR_OF_DAY, 0); day.set(Calendar.MINUTE, 0); day.set(Calendar.SECOND, 0); day.set(Calendar.MILLISECOND, 0);
                            long normalized = day.getTimeInMillis();
                            if (normalized != previousDay) history.add(normalized);
                            previousDay = normalized;
                        } while (cursor.moveToNext());
                    }
                }
            } catch (Exception ignored) { }
        }
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        View root = getView();
        if (root == null) return;
        View predictions = root.findViewById(R.id.layout_cycle_predictions);
        MaterialButton cycleLogButton = root.findViewById(R.id.btn_cycle_log_period);
        if (!info.hasSufficientHistory) {
            tvCycleDay.setVisibility(View.GONE);
            tvCyclePhase.setVisibility(View.GONE);
            if (predictions != null) predictions.setVisibility(View.GONE);
            View cycleDivider = root.findViewById(R.id.view_cycle_summary_divider);
            if (cycleDivider != null) cycleDivider.setVisibility(View.GONE);
            if (chipPhaseBadge != null) chipPhaseBadge.setText("More history needed");
            if (tvCycleHistoryGuidance != null) { tvCycleHistoryGuidance.setText(info.statusMessage); tvCycleHistoryGuidance.setVisibility(View.VISIBLE); }
            if (cycleLogButton != null) cycleLogButton.setVisibility(View.VISIBLE);
        } else {
            tvCycleDay.setVisibility(View.VISIBLE);
            tvCyclePhase.setVisibility(View.VISIBLE);
            if (predictions != null) predictions.setVisibility(View.VISIBLE);
            View cycleDivider = root.findViewById(R.id.view_cycle_summary_divider);
            if (cycleDivider != null) cycleDivider.setVisibility(View.VISIBLE);
            if (tvCycleHistoryGuidance != null) tvCycleHistoryGuidance.setVisibility(View.GONE);
            if (cycleLogButton != null) cycleLogButton.setVisibility(View.GONE);
            tvCycleDay.setText("Day " + info.cycleDay);
            tvCyclePhase.setText(info.currentPhase);
            tvNextPeriod.setText(info.nextPeriodDate);
            tvFertileWindow.setText(info.ovulationWindow);
            if (chipPhaseBadge != null) chipPhaseBadge.setText(info.isIrregular ? info.currentPhase + " (estimate)" : info.currentPhase + " (estimate)");
        }
    }

    private void displayAvatar() {
        if (imgProfile == null) return;

        if (tokenManager == null) tokenManager = new TokenManager(requireContext());
        if (appPreferences == null) appPreferences = new AppPreferences(requireContext());

        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) email = "guest_user";

        String path = appPreferences.getProfileImagePath(email);
        if (path != null && !path.isEmpty()) {
            File file = new File(path);
            if (file.exists()) {
                Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bitmap != null) {
                    imgProfile.setImageBitmap(bitmap);
                    imgProfile.setPadding(0, 0, 0, 0);
                    imgProfile.setImageTintList(null);
                    return;
                }
            }
        }

        // Fallback vector
        imgProfile.setImageResource(R.drawable.ic_person);
        int paddingDp = (int) (10 * getResources().getDisplayMetrics().density);
        imgProfile.setPadding(paddingDp, paddingDp, paddingDp, paddingDp);
        imgProfile.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.deep_plum));
    }

    private void openInsightsFragment() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToInsights();
        }
    }

}
