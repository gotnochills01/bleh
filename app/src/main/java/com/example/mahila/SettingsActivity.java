package com.example.mahila;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.content.ClipData;
import android.provider.OpenableColumns;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.LocaleHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SettingsActivity extends BaseActivity {

    private Spinner spLanguage;
    private TokenManager tokenManager;
    private TextView tvSelectedLanguage;
    private ActivityResultLauncher<String> createExportDocument;
    private String pendingExportJson;

    private static final String[] CODES = new String[]{"en", "kn", "hi", "ta", "te", "ml"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tokenManager = new TokenManager(this);
        createExportDocument = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"), this::saveExportToUri);
        setContentView(R.layout.activity_settings);

        spLanguage = findViewById(R.id.sp_language);
        tvSelectedLanguage = findViewById(R.id.tv_selected_language);

        String[] languages = new String[]{
                getString(R.string.language_english),
                getString(R.string.language_kannada),
                getString(R.string.language_hindi),
                getString(R.string.language_tamil),
                getString(R.string.language_telugu),
                getString(R.string.language_malayalam)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, languages);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spLanguage.setAdapter(adapter);

        String curLang = tokenManager.getLanguage();
        for (int i = 0; i < CODES.length; i++) {
            if (CODES[i].equalsIgnoreCase(curLang)) {
                spLanguage.setSelection(i);
                break;
            }
        }
        updateSelectedLanguageLabel();

        spLanguage.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                updateSelectedLanguageLabel();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
                updateSelectedLanguageLabel();
            }
        });

        Button btnApply = findViewById(R.id.btn_apply_language);
        if (btnApply != null) {
            btnApply.setOnClickListener(v -> {
                int pos = spLanguage.getSelectedItemPosition();
                String selectedCode = CODES[pos];
                tokenManager.setLanguage(selectedCode);
                LocaleHelper.setLocale(SettingsActivity.this, selectedCode);
                String selectedLanguageName = getLanguageDisplayName(selectedCode);
                Toast.makeText(this, getString(R.string.language_updated_to, selectedLanguageName), Toast.LENGTH_SHORT).show();
                recreate();
            });
        }

        Button btnReminders = findViewById(R.id.btn_reminders);
        if (btnReminders != null) {
            btnReminders.setOnClickListener(v -> startActivity(new Intent(this, RemindersActivity.class)));
        }
        Button btnAppointments = findViewById(R.id.btn_appointments);
        if (btnAppointments != null) btnAppointments.setOnClickListener(v -> startActivity(new Intent(this, AppointmentsActivity.class)));

        Button btnExport = findViewById(R.id.btn_export_data);
        if (btnExport != null) {
            btnExport.setOnClickListener(v -> startHealthExport());
        }

        Button btnLogout = findViewById(R.id.btn_logout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                tokenManager.clear();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        }
    }

    private void startHealthExport() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.trim().isEmpty()) {
            Toast.makeText(this, "Sign in to export your health data.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            pendingExportJson = buildHealthExport(email).toString(2);
            String date = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
            createExportDocument.launch("mahila_health_data_" + date + ".json");
        } catch (Exception e) {
            pendingExportJson = null;
            Toast.makeText(this, "Health data could not be prepared for export.", Toast.LENGTH_LONG).show();
        }
    }

    private JSONObject buildHealthExport(String email) throws Exception {
        DatabaseHelper database = new DatabaseHelper(this);
        JSONObject export = new JSONObject();
        export.put("format", "mahila-health-data-v1");
        export.put("exportedAt", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date()));
        export.put("userEmail", email);
        export.put("scope", "User-scoped profile and health records cached on this device. Passwords and authentication tokens are excluded.");

        JSONObject profile = new JSONObject();
        try (Cursor cursor = database.getUser(email)) {
            if (cursor != null && cursor.moveToFirst()) {
                putCursorColumns(profile, cursor, DatabaseHelper.KEY_NAME, DatabaseHelper.KEY_EMAIL,
                        DatabaseHelper.KEY_AGE, DatabaseHelper.KEY_DATE_OF_BIRTH, DatabaseHelper.KEY_BLOOD_GROUP,
                        DatabaseHelper.KEY_CITY, DatabaseHelper.KEY_WEIGHT, DatabaseHelper.KEY_HEIGHT,
                        DatabaseHelper.KEY_DIAGNOSED_CONDITIONS, DatabaseHelper.KEY_EMERGENCY_NOTES,
                        DatabaseHelper.KEY_HEALTH_PREFERENCES);
            }
        }
        export.put("profile", profile);
        export.put("periods", readRows(database.getPeriod(email), DatabaseHelper.KEY_ID,
                DatabaseHelper.KEY_PERIOD_DATE, DatabaseHelper.KEY_PERIOD_END_DATE, DatabaseHelper.KEY_FLOW_LEVEL,
                DatabaseHelper.KEY_PAIN_SCALE, DatabaseHelper.KEY_PERIOD_NOTES));
        export.put("symptoms", readRows(database.getSymptoms(email), DatabaseHelper.KEY_ID,
                DatabaseHelper.KEY_SYMPTOM, DatabaseHelper.KEY_SEVERITY, DatabaseHelper.KEY_CREATED_AT));
        export.put("moods", readRows(database.getMoods(email), DatabaseHelper.KEY_ID,
                DatabaseHelper.KEY_MOOD_TYPE, DatabaseHelper.KEY_INTENSITY, DatabaseHelper.KEY_LOGGED_DATE));
        export.put("emergencyContacts", readRows(database.getContacts(email), DatabaseHelper.KEY_ID,
                DatabaseHelper.KEY_CONTACT_NAME, DatabaseHelper.KEY_CONTACT_PHONE));
        export.put("reminders", readRows(database.getReminders(email), DatabaseHelper.KEY_ID,
                DatabaseHelper.KEY_REMINDER_TITLE, DatabaseHelper.KEY_REMINDER_CATEGORY,
                DatabaseHelper.KEY_REMINDER_TIME, DatabaseHelper.KEY_REMINDER_ENABLED));
        return export;
    }

    private JSONArray readRows(Cursor cursor, String... columns) throws Exception {
        JSONArray rows = new JSONArray();
        try (Cursor c = cursor) {
            if (c == null) return rows;
            while (c.moveToNext()) {
                JSONObject row = new JSONObject();
                putCursorColumns(row, c, columns);
                rows.put(row);
            }
        }
        return rows;
    }

    private void putCursorColumns(JSONObject target, Cursor cursor, String... columns) throws Exception {
        for (String column : columns) {
            int index = cursor.getColumnIndex(column);
            if (index < 0 || cursor.isNull(index)) continue;
            switch (cursor.getType(index)) {
                case Cursor.FIELD_TYPE_INTEGER:
                    target.put(column, cursor.getLong(index));
                    break;
                case Cursor.FIELD_TYPE_FLOAT:
                    target.put(column, cursor.getDouble(index));
                    break;
                case Cursor.FIELD_TYPE_BLOB:
                    // Binary values (including profile photos) are intentionally excluded.
                    break;
                default:
                    String value = cursor.getString(index);
                    if (value != null && !"null".equalsIgnoreCase(value.trim())) target.put(column, value);
            }
        }
    }

    private void saveExportToUri(Uri destination) {
        if (destination == null) {
            pendingExportJson = null;
            return; // User cancelled the system picker.
        }
        if (pendingExportJson == null) {
            Toast.makeText(this, "Export data is no longer available. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }
        String filename = queryDisplayName(destination);
        try (OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
            if (output == null) throw new IOException("The selected location did not provide a writable file.");
            output.write(pendingExportJson.getBytes(StandardCharsets.UTF_8));
            output.flush();
            pendingExportJson = null;
            new AlertDialog.Builder(this)
                    .setTitle("Export complete")
                    .setMessage("Saved " + filename + " to the location you selected.")
                    .setNegativeButton("Done", null)
                    .setPositiveButton("Share", (dialog, which) -> shareExport(destination, filename))
                    .show();
        } catch (Exception e) {
            pendingExportJson = null;
            Toast.makeText(this, "Could not save " + filename + ". Choose another location and try again.", Toast.LENGTH_LONG).show();
        }
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0 && !cursor.isNull(index)) return cursor.getString(index);
            }
        } catch (Exception ignored) {}
        String segment = uri.getLastPathSegment();
        return segment == null || segment.trim().isEmpty() ? "Mahila health data JSON" : segment;
    }

    private void shareExport(Uri uri, String filename) {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("application/json");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.putExtra(Intent.EXTRA_SUBJECT, filename);
        share.setClipData(ClipData.newUri(getContentResolver(), filename, uri));
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(share, "Share health data"));
        } catch (Exception e) {
            Toast.makeText(this, "The file was saved, but no app is available to share it.", Toast.LENGTH_LONG).show();
        }
    }

    private void updateSelectedLanguageLabel() {
        if (tvSelectedLanguage == null) return;
        String selectedText = spLanguage != null && spLanguage.getSelectedItem() != null
                ? spLanguage.getSelectedItem().toString()
                : getString(R.string.language_english);
        tvSelectedLanguage.setText(getString(R.string.language_selected_label, selectedText));
    }

    private String getLanguageDisplayName(String code) {
        String normalized = LocaleHelper.normalizeLanguageCode(code);
        if (LocaleHelper.LANGUAGE_KN.equals(normalized)) {
            return getString(R.string.language_kannada);
        }
        if (LocaleHelper.LANGUAGE_HI.equals(normalized)) {
            return getString(R.string.language_hindi);
        }
        if (LocaleHelper.LANGUAGE_TA.equals(normalized)) {
            return getString(R.string.language_tamil);
        }
        if (LocaleHelper.LANGUAGE_TE.equals(normalized)) {
            return getString(R.string.language_telugu);
        }
        if (LocaleHelper.LANGUAGE_ML.equals(normalized)) {
            return getString(R.string.language_malayalam);
        }
        return getString(R.string.language_english);
    }
}
