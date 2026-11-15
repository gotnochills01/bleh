package com.example.mahila;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.app.DatePickerDialog;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.mahila.api.ApiClient;
import com.example.mahila.utils.SQLiteToMySQLMigrator;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.button.MaterialButtonToggleGroup;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Calendar;

public class SymptomLoggerActivity extends AppCompatActivity {

    private ChipGroup symptomChipGroup;
    private TextView historyText;
    private LinearLayout historyContainer;
    private MaterialButton selectedDateButton;
    private MaterialButtonToggleGroup severityGroup;
    private String selectedDate;
    private long editingSymptomId = -1;
    private DatabaseHelper dbHelper;
    private TokenManager tokenManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_symptom_logger);

        View root = findViewById(R.id.symptom_logger_root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        MaterialToolbar toolbar = findViewById(R.id.symptom_logger_toolbar);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> finish());
        }

        dbHelper = new DatabaseHelper(this);
        tokenManager = new TokenManager(this);

        symptomChipGroup = findViewById(R.id.symptom_chip_group);
        historyText = findViewById(R.id.text_symptom_history);
        historyContainer = findViewById(R.id.container_symptom_history);
        selectedDateButton = findViewById(R.id.button_symptom_date);
        severityGroup = findViewById(R.id.tg_symptom_severity);
        if (severityGroup != null) {
            for (int i = 0; i < severityGroup.getChildCount(); i++) {
                if (severityGroup.getChildAt(i) instanceof MaterialButton) ((MaterialButton) severityGroup.getChildAt(i)).setCheckable(true);
            }
            severityGroup.check(R.id.btn_severity_moderate);
        }
        selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        updateDateButton();
        if (selectedDateButton != null) selectedDateButton.setOnClickListener(v -> chooseDate());
        MaterialButton saveButton = findViewById(R.id.button_save_symptoms);

        populateDefaultChips();

        if (saveButton != null) {
            saveButton.setOnClickListener(v -> saveSymptoms());
        }

        loadHistory();
    }

    private void populateDefaultChips() {
        if (symptomChipGroup == null) return;
        symptomChipGroup.removeAllViews();

        String[] symptoms = {"Cramps", "Headache", "Bloating", "Fatigue", "Acne", "Mood Swings", "Backache"};
        for (String s : symptoms) {
            Chip chip = new Chip(this);
            chip.setText(s);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(true);
            chip.setChipBackgroundColor(ContextCompat.getColorStateList(this, R.color.chip_segment_bg));
            chip.setChipStrokeColor(ContextCompat.getColorStateList(this, R.color.chip_segment_stroke));
            chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
            chip.setTextColor(ContextCompat.getColorStateList(this, R.color.deep_plum));
            chip.setRippleColor(ContextCompat.getColorStateList(this, R.color.button_primary_ripple));
            chip.setEnsureMinTouchTargetSize(true);
            chip.setMinimumHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            symptomChipGroup.addView(chip);
        }
    }

    private void saveSymptoms() {
        if (symptomChipGroup == null) return;

        List<String> selected = new ArrayList<>();
        for (int i = 0; i < symptomChipGroup.getChildCount(); i++) {
            View v = symptomChipGroup.getChildAt(i);
            if (v instanceof Chip) {
                Chip chip = (Chip) v;
                if (chip.isChecked()) {
                    selected.add(chip.getText().toString());
                }
            }
        }

        if (selected.isEmpty()) {
            Toast.makeText(this, "Please select at least one symptom", Toast.LENGTH_SHORT).show();
            return;
        }

        String userEmail = tokenManager.getUserEmail();
        if (userEmail == null || userEmail.trim().isEmpty()) {
            Toast.makeText(this, "Sign in before saving symptom entries", Toast.LENGTH_SHORT).show();
            return;
        }
        String severity = getSelectedSeverity();

        if (editingSymptomId > 0) {
            if (selected.size() != 1) {
                Toast.makeText(this, "Choose exactly one symptom to update this entry.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!dbHelper.updateSymptom(editingSymptomId, userEmail, selected.get(0), severity, selectedDate)) {
                Toast.makeText(this, "Symptom entry could not be updated.", Toast.LENGTH_SHORT).show();
                return;
            }
            editingSymptomId = -1;
            saveButtonLabel(false);
            loadHistory();
            Toast.makeText(this, "Symptom entry updated.", Toast.LENGTH_SHORT).show();
            SQLiteToMySQLMigrator.checkAndMigrate(this, null);
            return;
        }

        boolean allSaved = true;
        boolean anySaved = false;
        for (String symptom : selected) {
            boolean saved = dbHelper.saveSymptom(userEmail, symptom, severity, selectedDate, false);
            allSaved &= saved;
            anySaved |= saved;
        }

        Toast.makeText(this, allSaved ? "Symptoms logged successfully!" : "Some symptoms could not be saved", Toast.LENGTH_SHORT).show();
        loadHistory();
        if (anySaved) SQLiteToMySQLMigrator.checkAndMigrate(this, null);
    }

    private void loadHistory() {
        if (historyContainer == null) return;
        historyContainer.removeAllViews();

        String userEmail = tokenManager.getUserEmail();
        if (userEmail == null || userEmail.isEmpty()) {
            showHistoryMessage("Sign in to view your symptom history.");
            return;
        }

        try (Cursor cursor = dbHelper.getSymptoms(userEmail)) {
            if (cursor != null && cursor.moveToFirst()) {
                TextView heading = new TextView(this);
                heading.setText("Recent Symptom Log");
                heading.setTextColor(ContextCompat.getColor(this, R.color.deep_plum));
                heading.setTextSize(16f);
                heading.setTypeface(null, android.graphics.Typeface.BOLD);
                historyContainer.addView(heading);
                int symptomIdx = cursor.getColumnIndex(DatabaseHelper.KEY_SYMPTOM);
                int dateIdx = cursor.getColumnIndex(DatabaseHelper.KEY_CREATED_AT);
                int severityIdx = cursor.getColumnIndex(DatabaseHelper.KEY_SEVERITY);
                int idIdx = cursor.getColumnIndex(DatabaseHelper.KEY_ID);

                do {
                    String symptom = symptomIdx >= 0 ? cursor.getString(symptomIdx) : "Symptom";
                    String date = dateIdx >= 0 ? cursor.getString(dateIdx) : "";
                    String severity = severityIdx >= 0 ? cursor.getString(severityIdx) : "MODERATE";
                    long id = idIdx >= 0 ? cursor.getLong(idIdx) : -1;
                    LinearLayout row = new LinearLayout(this);
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    row.setPadding(0, 8, 0, 8);
                    TextView item = new TextView(this);
                    item.setText("• " + symptom + " · " + date + " · " + (severity == null ? "moderate" : severity.toLowerCase(Locale.ROOT)));
                    item.setTextColor(ContextCompat.getColor(this, R.color.deep_plum));
                    row.addView(item, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    MaterialButton edit = new MaterialButton(this);
                    edit.setText("Edit"); edit.setMinHeight(36); edit.setInsetTop(0); edit.setInsetBottom(0);
                    edit.setOnClickListener(v -> beginEdit(id, symptom, severity, date));
                    MaterialButton delete = new MaterialButton(this);
                    delete.setText("Delete"); delete.setMinHeight(36); delete.setInsetTop(0); delete.setInsetBottom(0);
                    delete.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                            .setTitle("Delete symptom entry?").setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (dialog, which) -> {
                                if (dbHelper.deleteSymptom(id, userEmail)) {
                                    loadHistory();
                                    SQLiteToMySQLMigrator.checkAndMigrate(this, null);
                                }
                            }).show());
                    row.addView(edit); row.addView(delete);
                    historyContainer.addView(row);
                } while (cursor.moveToNext());
            } else {
                showHistoryMessage("No symptoms logged yet.");
            }
        } catch (Exception e) {
            showHistoryMessage("Symptom history could not be loaded. Please retry.");
        }
    }

    private void chooseDate() {
        Calendar selected = Calendar.getInstance();
        try { selected.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDate)); } catch (Exception ignored) { }
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar date = Calendar.getInstance(); date.clear(); date.set(year, month, day);
            if (date.after(Calendar.getInstance())) { Toast.makeText(this, "Choose today or an earlier date.", Toast.LENGTH_SHORT).show(); return; }
            selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime());
            updateDateButton();
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void updateDateButton() {
        if (selectedDateButton != null) selectedDateButton.setText("Date: " + selectedDate);
    }

    private String getSelectedSeverity() {
        int id = severityGroup == null ? R.id.btn_severity_moderate : severityGroup.getCheckedButtonId();
        return id == R.id.btn_severity_mild ? "MILD" : id == R.id.btn_severity_severe ? "SEVERE" : "MODERATE";
    }

    private void beginEdit(long id, String symptom, String severity, String date) {
        editingSymptomId = id;
        selectedDate = date;
        updateDateButton();
        if (severityGroup != null) severityGroup.check("MILD".equalsIgnoreCase(severity) ? R.id.btn_severity_mild
                : "SEVERE".equalsIgnoreCase(severity) ? R.id.btn_severity_severe : R.id.btn_severity_moderate);
        if (symptomChipGroup != null) for (int i = 0; i < symptomChipGroup.getChildCount(); i++) {
            View child = symptomChipGroup.getChildAt(i);
            if (child instanceof Chip) ((Chip) child).setChecked(symptom.equals(((Chip) child).getText().toString()));
        }
        saveButtonLabel(true);
    }

    private void saveButtonLabel(boolean editing) {
        MaterialButton button = findViewById(R.id.button_save_symptoms);
        if (button != null) button.setText(editing ? "Update Symptom Entry" : "Save Selected Symptoms");
    }

    private void showHistoryMessage(String message) {
        if (historyContainer == null) return;
        TextView text = new TextView(this); text.setText(message);
        text.setTextColor(ContextCompat.getColor(this, R.color.deep_plum));
        historyContainer.addView(text);
    }
}
