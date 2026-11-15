package com.example.mahila;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.dto.NutritionDTO;
import com.example.mahila.utils.NutritionFilterRules;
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
    private View btnRetryNutrition;
    private ChipGroup chipGroupPhase, chipGroupDiet, chipGroupBudget;

    private String selectedPhase = "ALL";
    private String selectedDiet = "ALL";
    private String selectedBudget = "ALL";

    private final List<NutritionDTO> list = new ArrayList<>();
    private NutritionAdapter adapter;
    private int requestGeneration;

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
        btnRetryNutrition = findViewById(R.id.btn_retry_nutrition);
        btnRetryNutrition.setOnClickListener(v -> loadNutritionData());
        chipGroupPhase = findViewById(R.id.chip_group_phase);
        chipGroupDiet = findViewById(R.id.chip_group_diet);
        chipGroupBudget = findViewById(R.id.chip_group_budget);

        rvNutrition.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NutritionAdapter(this, list);
        rvNutrition.setAdapter(adapter);

        chipGroupPhase.check(R.id.chip_all_phases);
        setupFilterListeners();
        TextView btnReset = findViewById(R.id.btn_reset_nutrition_filters);
        btnReset.setOnClickListener(v -> {
            selectedPhase = "ALL"; selectedDiet = "ALL"; selectedBudget = "ALL";
            chipGroupPhase.check(R.id.chip_all_phases); chipGroupDiet.check(R.id.chip_diet_all); chipGroupBudget.check(R.id.chip_budget_all);
            loadNutritionData();
        });
        loadNutritionData();
    }

    private void setupFilterListeners() {
        chipGroupPhase.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_menstrual)) selectedPhase = "MENSTRUAL";
            else if (checkedIds.contains(R.id.chip_follicular)) selectedPhase = "FOLLICULAR";
            else if (checkedIds.contains(R.id.chip_ovulatory)) selectedPhase = "OVULATORY";
            else if (checkedIds.contains(R.id.chip_luteal)) selectedPhase = "LUTEAL";
            else selectedPhase = "ALL";
            loadNutritionData();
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
        loadFromLocalCache();
        final int generation = ++requestGeneration;
        tvNutritionStatus.setText("Refreshing recommendations from the configured data service…");
        btnRetryNutrition.setVisibility(View.GONE);

        // Query remote Spring Boot backend
        String endpoint = NutritionFilterRules.endpoint(ApiService.NUTRITION, selectedPhase, selectedDiet, selectedBudget);
        ApiClient.getRequest(this, endpoint, new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String response) {
                if (generation != requestGeneration || isFinishing()) return;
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

                        dbHelper.saveNutritionItemToCache(id, p, cat, food, nut, ben, dt, bgt, ev, warn, url);
                        remoteList.add(new NutritionDTO(id, p, cat, food, nut, ben, dt, bgt, ev, warn, url));
                    }

                    list.clear();
                    list.addAll(remoteList);
                    updateUiState();
                    tvNutritionStatus.setText(remoteList.isEmpty()
                            ? "The data service returned no recommendations for these filters. Try All or change a filter."
                            : "Recommendations loaded from the configured data service. They are general information, not personalized medical advice.");
                    btnRetryNutrition.setVisibility(View.GONE);
                } catch (Exception e) {
                    tvNutritionStatus.setText("The data service response could not be read. "
                            + (list.isEmpty() ? "No saved recommendations are available." : "Showing saved recommendations, which may be outdated."));
                    btnRetryNutrition.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(String message) {
                if (generation != requestGeneration || isFinishing()) return;
                tvNutritionStatus.setText("Could not refresh recommendations: " + message
                        + (list.isEmpty() ? ". No saved recommendations match these filters." : ". Showing saved recommendations, which may be outdated."));
                btnRetryNutrition.setVisibility(View.VISIBLE);
            }
        });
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

    private void updateUiState() {
        adapter.notifyDataSetChanged();
        if (list.isEmpty()) {
            tvEmptyNutrition.setText("No recommendations match these filters. Try All Phases, All Diets, or All Budgets.");
            tvEmptyNutrition.setVisibility(View.VISIBLE);
            findViewById(R.id.btn_reset_nutrition_filters).setVisibility(View.VISIBLE);
            rvNutrition.setVisibility(View.GONE);
        } else {
            tvEmptyNutrition.setText("");
            tvEmptyNutrition.setVisibility(View.GONE);
            findViewById(R.id.btn_reset_nutrition_filters).setVisibility(View.GONE);
            rvNutrition.setVisibility(View.VISIBLE);
        }
    }
}
