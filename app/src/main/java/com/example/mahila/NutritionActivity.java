package com.example.mahila;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.dto.NutritionDTO;
import com.example.mahila.utils.CycleCalculator;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class NutritionActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private TokenManager tokenManager;
    private RecyclerView rvNutrition;
    private TextView tvEmptyNutrition;
    private TextView tvNutritionStatus;
    private ProgressBar progressNutrition;
    private TextView tvNutritionContext;
    private View btnRetryNutrition;
    private ChipGroup chipGroupPhase, chipGroupDiet, chipGroupBudget;

    private String selectedPhase = "ALL";
    private String selectedDiet = "ALL";
    private String selectedBudget = "ALL";
    private int requestSequence = 0;
    private boolean requestFailed = false;
    private boolean userSelectedPhase = false;
    private boolean applyingAutoPhase = false;
    private boolean firstResume = true;
    private String detectedPhaseLabel = "General";
    private String symptomContext = "No symptom entries are saved yet.";
    private String profileContext = "";

    private final List<NutritionDTO> list = new ArrayList<>();
    private NutritionAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nutrition);

        dbHelper = new DatabaseHelper(this);
        tokenManager = new TokenManager(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rvNutrition = findViewById(R.id.rv_nutrition);
        tvEmptyNutrition = findViewById(R.id.tv_empty_nutrition);
        tvNutritionStatus = findViewById(R.id.tv_nutrition_status);
        tvNutritionContext = findViewById(R.id.tv_nutrition_context);
        progressNutrition = findViewById(R.id.progress_nutrition);
        btnRetryNutrition = findViewById(R.id.btn_retry_nutrition);
        chipGroupPhase = findViewById(R.id.chip_group_phase);
        chipGroupDiet = findViewById(R.id.chip_group_diet);
        chipGroupBudget = findViewById(R.id.chip_group_budget);

        rvNutrition.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NutritionAdapter(this, list);
        rvNutrition.setAdapter(adapter);

        detectActiveCyclePhase();
        setupFilterListeners();
        btnRetryNutrition.setOnClickListener(v -> loadNutritionData());
        loadNutritionData();
    }

    @Override protected void onResume() {
        super.onResume();
        if (firstResume) { firstResume = false; return; }
        if (!userSelectedPhase) detectActiveCyclePhase();
        loadSavedRecommendationContext();
        updateNutritionContext();
        loadNutritionData();
    }

    private void detectActiveCyclePhase() {
        String email = tokenManager.getUserEmail();
        List<Long> starts = new ArrayList<>();
        if (email != null && !email.isEmpty()) {
            try (Cursor cursor = dbHelper.getPeriod(email)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idxDate = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                    do { if (idxDate >= 0 && !cursor.isNull(idxDate)) starts.add(cursor.getLong(idxDate)); } while (cursor.moveToNext());
                }
            }
        }
        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(starts, AppPreferences.CYCLE_LENGTH_DAYS);
        applyingAutoPhase = true;
        if (info.hasSufficientHistory && info.currentPhase != null) {
            detectedPhaseLabel = info.currentPhase;
                String phaseStr = info.currentPhase.toLowerCase();
                if (phaseStr.contains("menstrual")) {
                    selectedPhase = "MENSTRUAL";
                    chipGroupPhase.check(R.id.chip_menstrual);
                } else if (phaseStr.contains("follicular")) {
                    selectedPhase = "FOLLICULAR";
                    chipGroupPhase.check(R.id.chip_follicular);
                } else if (phaseStr.contains("ovulat")) {
                    selectedPhase = "OVULATORY";
                    chipGroupPhase.check(R.id.chip_ovulatory);
                } else if (phaseStr.contains("luteal")) {
                    selectedPhase = "LUTEAL";
                    chipGroupPhase.check(R.id.chip_luteal);
                } else {
                    selectedPhase = "ALL";
                    chipGroupPhase.check(R.id.chip_all_phases);
                }
        } else {
            selectedPhase = "ALL";
            detectedPhaseLabel = "General recommendations";
            chipGroupPhase.check(R.id.chip_all_phases);
        }
        applyingAutoPhase = false;
        loadSavedRecommendationContext();
        updateNutritionContext();
    }

    private void setupFilterListeners() {
        chipGroupPhase.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!applyingAutoPhase) userSelectedPhase = true;
            if (checkedIds.contains(R.id.chip_menstrual)) selectedPhase = "MENSTRUAL";
            else if (checkedIds.contains(R.id.chip_follicular)) selectedPhase = "FOLLICULAR";
            else if (checkedIds.contains(R.id.chip_ovulatory)) selectedPhase = "OVULATORY";
            else if (checkedIds.contains(R.id.chip_luteal)) selectedPhase = "LUTEAL";
            else selectedPhase = "ALL";
            updateNutritionContext();
            if (!applyingAutoPhase) loadNutritionData();
        });

        chipGroupDiet.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_veg)) selectedDiet = "VEGETARIAN";
            else if (checkedIds.contains(R.id.chip_vegan)) selectedDiet = "VEGAN";
            else if (checkedIds.contains(R.id.chip_nonveg)) selectedDiet = "NON_VEG";
            else selectedDiet = "ALL";
            loadNutritionData();
        });

        chipGroupBudget.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_budget_low)) selectedBudget = "BUDGET";
            else if (checkedIds.contains(R.id.chip_budget_med)) selectedBudget = "MODERATE";
            else selectedBudget = "ALL";
            loadNutritionData();
        });
    }

    private void loadNutritionData() {
        // Load offline cached items first
        requestFailed = false;
        loadFromLocalCache();
        final int requestId = ++requestSequence;
        progressNutrition.setVisibility(View.VISIBLE);
        tvEmptyNutrition.setVisibility(View.GONE);
        btnRetryNutrition.setVisibility(View.GONE);
        tvNutritionStatus.setText(list.isEmpty()
                ? "Loading recommendations…"
                : "Showing saved recommendations while checking for updates.");
        tvNutritionStatus.setVisibility(View.VISIBLE);

        // Query remote Spring Boot backend
        StringBuilder endpoint = new StringBuilder(ApiService.NUTRITION);
        boolean hasParam = false;

        if (!"ALL".equalsIgnoreCase(selectedPhase)) {
            endpoint.append("?phase=").append(selectedPhase);
            hasParam = true;
        }

        if (!"ALL".equalsIgnoreCase(selectedDiet)) {
            endpoint.append(hasParam ? "&" : "?").append("dietaryType=").append(selectedDiet);
            hasParam = true;
        }

        if (!"ALL".equalsIgnoreCase(selectedBudget)) {
            endpoint.append(hasParam ? "&" : "?").append("budgetLevel=").append(selectedBudget);
        }

        ApiClient.getRequest(this, endpoint.toString(), new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String response) {
                if (requestId != requestSequence || isFinishing() || isDestroyed()) return;
                try {
                    JSONArray arr = new JSONArray(response);
                    List<NutritionDTO> remoteList = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject obj = arr.getJSONObject(i);
                        long id = obj.optLong("id");
                        String p = obj.optString("cyclePhase");
                        String cat = obj.optString("mealCategory");
                        String food = obj.optString("foodItemName");
                        String nut = obj.optString("keyNutrients");
                        String ben = obj.optString("healthBenefits");
                        String dt = obj.optString("dietaryType");
                        String bgt = obj.optString("budgetLevel");
                        String ev = obj.optString("evidenceLevel");
                        String warn = obj.optString("safetyWarnings");
                        String url = obj.optString("evidenceUrl");
                        String profileNote = obj.optString("personalizationNote", "");

                        dbHelper.saveNutritionItemToCache(id, p, cat, food, nut, ben, dt, bgt, ev, warn, url);
                        NutritionDTO recommendation = new NutritionDTO(id, p, cat, food, nut, ben, dt, bgt, ev, warn, url);
                        recommendation.setPersonalizationNote(profileNote);
                        if (!profileNote.isEmpty()) profileContext = profileNote;
                        remoteList.add(recommendation);
                    }

                    list.clear();
                    list.addAll(remoteList);
                    requestFailed = false;
                    updateUiState();
                    updateNutritionContext();
                    progressNutrition.setVisibility(View.GONE);
                    tvNutritionStatus.setVisibility(View.GONE);
                    btnRetryNutrition.setVisibility(View.GONE);
                } catch (Exception parseError) {
                    android.util.Log.e("NutritionActivity", "Could not parse nutrition response", parseError);
                    showNutritionError("The backend returned an unreadable nutrition response ("
                            + parseError.getClass().getSimpleName()
                            + "). Your saved recommendations are still available.");
                }
            }

            @Override
            public void onError(String message) {
                if (requestId != requestSequence || isFinishing() || isDestroyed()) return;
                String status = list.isEmpty()
                        ? "Could not load recommendations. Check that the backend is running; for a USB phone, run adb reverse tcp:8080 tcp:8080, then retry."
                        : "Could not refresh from the backend. Showing saved recommendations instead. Check the backend connection and retry.";
                showNutritionError(status);
            }
        });
    }

    private void showNutritionError(String message) {
        requestFailed = true;
        progressNutrition.setVisibility(View.GONE);
        tvNutritionStatus.setText(message);
        tvNutritionStatus.setVisibility(View.VISIBLE);
        btnRetryNutrition.setVisibility(View.VISIBLE);
        updateUiState();
    }

    private void loadFromLocalCache() {
        list.clear();
        Cursor cursor = dbHelper.getCachedNutritionRecommendations(selectedPhase, selectedDiet, selectedBudget);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_ID));
                String phase = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_CYCLE_PHASE));
                String category = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_MEAL_CATEGORY));
                String foodName = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_FOOD_ITEM_NAME));
                String nutrients = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_KEY_NUTRIENTS));
                String benefits = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_HEALTH_BENEFITS));
                String diet = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_DIETARY_TYPE));
                String budget = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_BUDGET_LEVEL));
                String evidence = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_EVIDENCE_LEVEL));
                String warnings = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_SAFETY_WARNINGS));
                String url = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.KEY_EVIDENCE_URL));

                list.add(new NutritionDTO(id, phase, category, foodName, nutrients, benefits, diet, budget, evidence, warnings, url));
            }
            cursor.close();
        }

        updateUiState();
    }

    private void loadSavedRecommendationContext() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) return;
        symptomContext = "No symptom entries are saved yet.";
        profileContext = "";
        java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        try (Cursor cursor = dbHelper.getSymptoms(email)) {
            if (cursor != null && cursor.moveToFirst()) {
                int name = cursor.getColumnIndex(DatabaseHelper.KEY_SYMPTOM);
                do { if (name >= 0 && !cursor.isNull(name)) { String value = cursor.getString(name); counts.put(value, counts.getOrDefault(value, 0) + 1); } } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {}
        if (!counts.isEmpty()) {
            symptomContext = counts.entrySet().stream().sorted((a,b) -> b.getValue().compareTo(a.getValue())).limit(3)
                    .map(entry -> entry.getKey() + " (" + entry.getValue() + ")")
                    .collect(java.util.stream.Collectors.joining(", ", "Saved symptoms: ", "."));
        }
        try (Cursor cursor = dbHelper.getUser(email)) {
            if (cursor != null && cursor.moveToFirst()) {
                int conditions = cursor.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);
                if (conditions >= 0 && !cursor.isNull(conditions) && !cursor.getString(conditions).trim().isEmpty())
                    profileContext = "Your profile has health notes. Use clinician guidance for any prescribed food restrictions.";
            }
        } catch (Exception ignored) {}
    }

    private void updateNutritionContext() {
        if (tvNutritionContext == null) return;
        String phase = "ALL".equals(selectedPhase)
                ? "Your period history is not yet long enough for a cycle-phase estimate. General and all-phase foods are shown."
                : "Showing " + selectedPhase.substring(0, 1) + selectedPhase.substring(1).toLowerCase(java.util.Locale.ROOT) + " recommendations based on your saved period history.";
        if ("ALL".equals(selectedPhase) && userSelectedPhase)
            phase = "Showing foods across all phases, including general options.";
        tvNutritionContext.setText(phase + "\n" + symptomContext + (profileContext.isEmpty() ? "" : "\n" + profileContext));
    }

    private void updateUiState() {
        adapter.notifyDataSetChanged();
        if (list.isEmpty()) {
            tvEmptyNutrition.setVisibility(requestFailed ? View.GONE : View.VISIBLE);
            rvNutrition.setVisibility(View.GONE);
        } else {
            tvEmptyNutrition.setVisibility(View.GONE);
            rvNutrition.setVisibility(View.VISIBLE);
        }
    }
}
