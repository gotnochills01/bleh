package com.example.mahila;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import org.json.JSONObject;
import org.json.JSONArray;
import androidx.appcompat.app.AlertDialog;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SymptomLoggerActivity extends AppCompatActivity {

    private ChipGroup symptomChipGroup;
    private TextView historyText;
    private DatabaseHelper dbHelper;
    private TokenManager tokenManager;
    private JSONArray remoteSymptoms = new JSONArray();
    private EditText symptomNotes;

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
        symptomNotes = findViewById(R.id.et_symptom_notes);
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
        String createdAt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        String notes = symptomNotes == null ? "" : symptomNotes.getText().toString().trim();

        for (String symptom : selected) {
            long localSymptomId = dbHelper.saveSymptomWithId(userEmail, symptom, "MODERATE", createdAt, false);

            try {
                JSONObject json = new JSONObject();
                json.put("symptomName", symptom);
                json.put("severity", "MODERATE");
                json.put("loggedDate", createdAt);
                json.put("notes", notes);
                if (localSymptomId > 0) json.put("clientRecordId", com.example.mahila.utils.ClientRecordIds.forRow(this, "symptoms", localSymptomId));

                ApiClient.postRequest(this, ApiService.SYMPTOMS, json, new ApiClient.ApiCallback<String>() {
                    @Override public void onSuccess(String result) {
                        if (localSymptomId > 0) dbHelper.markSymptomSynced(localSymptomId, userEmail);
                    }
                    @Override public void onError(String message) {}
                });
            } catch (Exception ignored) {}
        }

        Toast.makeText(this, "Symptoms logged successfully!", Toast.LENGTH_SHORT).show();
        loadHistory();
    }

    private void loadHistory() {
        if (historyText == null) return;

        String userEmail = tokenManager.getUserEmail();
        if (userEmail == null || userEmail.isEmpty()) {
            historyText.setText("No symptom history found.");
            return;
        }

        ApiClient.getRequest(this, ApiService.SYMPTOMS, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String result) {
                try {
                    remoteSymptoms = new JSONArray(result);
                    StringBuilder sb = new StringBuilder("Recent Symptom Log\nTap an entry to edit or delete it.\n");
                    for (int i=0; i<remoteSymptoms.length(); i++) {
                        JSONObject row=remoteSymptoms.getJSONObject(i);
                        sb.append("\n").append(row.optString("symptomName","Symptom"))
                                .append(" · ").append(row.optString("severity","MODERATE"))
                                .append(" · ").append(row.optString("loggedDate",""));
                        String notes=row.optString("notes",""); if(!notes.isEmpty()) sb.append("\n  ").append(notes);
                    }
                    historyText.setText(remoteSymptoms.length()==0 ? "No symptoms logged yet." : sb.toString());
                    historyText.setOnClickListener(v -> chooseSymptomAction());
                } catch(Exception e) { loadHistoryLocal(); }
            }
            @Override public void onError(String message) { loadHistoryLocal(); }
        });
    }

    private void loadHistoryLocal() {
        String userEmail=tokenManager.getUserEmail();
        StringBuilder sb = new StringBuilder("Recent Symptom Log (device cache):\n");
        try (Cursor cursor = dbHelper.getSymptoms(userEmail)) {
            if (cursor != null && cursor.moveToFirst()) {
                int count = 0;
                int symptomIdx = cursor.getColumnIndex(DatabaseHelper.KEY_SYMPTOM);
                int dateIdx = cursor.getColumnIndex(DatabaseHelper.KEY_CREATED_AT);

                do {
                    String symptom = symptomIdx >= 0 ? cursor.getString(symptomIdx) : "Symptom";
                    String date = dateIdx >= 0 ? cursor.getString(dateIdx) : "";
                    sb.append("• ").append(symptom).append(" (").append(date).append(")\n");
                    count++;
                } while (cursor.moveToNext() && count < 5);

                historyText.setText(sb.toString());
            } else {
                historyText.setText("No symptoms logged yet.");
            }
        } catch (Exception e) {
            historyText.setText("No symptoms logged yet.");
        }
    }

    private void chooseSymptomAction() {
        if(remoteSymptoms.length()==0) return;
        String[] labels=new String[remoteSymptoms.length()];
        for(int i=0;i<remoteSymptoms.length();i++){JSONObject r=remoteSymptoms.optJSONObject(i);labels[i]=r==null?"Symptom":r.optString("symptomName","Symptom")+" · "+r.optString("loggedDate","");}
        new AlertDialog.Builder(this).setTitle("Choose a symptom").setItems(labels,(d,index)->{
            JSONObject row=remoteSymptoms.optJSONObject(index); if(row==null)return;
            new AlertDialog.Builder(this).setTitle(row.optString("symptomName","Symptom")).setItems(new String[]{"Edit","Delete"},(a,which)->{if(which==0)editSymptom(row);else deleteSymptom(row);}).show();
        }).show();
    }

    private void editSymptom(JSONObject row) {
        EditText name=new EditText(this);name.setHint("Symptom");name.setText(row.optString("symptomName",""));
        EditText notes=new EditText(this);notes.setHint("Notes (optional)");notes.setText(row.optString("notes",""));
        Spinner severity=new Spinner(this);String[] levels={"MILD","MODERATE","SEVERE"};severity.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,levels));
        for(int i=0;i<levels.length;i++)if(levels[i].equalsIgnoreCase(row.optString("severity")))severity.setSelection(i);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(32,8,32,0);form.addView(name);form.addView(severity);form.addView(notes);
        new AlertDialog.Builder(this).setTitle("Edit symptom").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            try{JSONObject body=new JSONObject().put("symptomName",name.getText().toString().trim()).put("severity",severity.getSelectedItem().toString()).put("loggedDate",row.optString("loggedDate")).put("notes",notes.getText().toString().trim());
                long id=row.optLong("id");ApiClient.putRequest(this,ApiService.SYMPTOMS+"/"+id,body,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String s){updateLocalCopy(row,body);loadHistory();}@Override public void onError(String e){Toast.makeText(SymptomLoggerActivity.this,"Symptom was not updated: "+e,Toast.LENGTH_LONG).show();}});
            }catch(Exception e){Toast.makeText(this,"Symptom could not be prepared",Toast.LENGTH_SHORT).show();}
        }).show();
    }

    private void deleteSymptom(JSONObject row) {
        long id=row.optLong("id");ApiClient.deleteRequest(this,ApiService.SYMPTOMS+"/"+id,new ApiClient.ApiCallback<String>(){
            @Override public void onSuccess(String s){deleteLocalCopy(row);loadHistory();}
            @Override public void onError(String e){Toast.makeText(SymptomLoggerActivity.this,"Symptom was not deleted: "+e,Toast.LENGTH_LONG).show();}
        });
    }

    private void updateLocalCopy(JSONObject row,JSONObject body) {
        String email=tokenManager.getUserEmail(), clientId=row.optString("clientRecordId","");if(email==null||clientId.isEmpty())return;
        try(Cursor c=dbHelper.getSymptoms(email)){while(c!=null&&c.moveToNext()){long local=c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.KEY_ID));if(clientId.equals(com.example.mahila.utils.ClientRecordIds.forRow(this,"symptoms",local))){dbHelper.updateSymptom(local,email,body.optString("symptomName"),body.optString("severity"),body.optString("loggedDate"));break;}}}catch(Exception ignored){}
    }

    private void deleteLocalCopy(JSONObject row) {
        String email=tokenManager.getUserEmail(),clientId=row.optString("clientRecordId","");if(email==null||clientId.isEmpty())return;
        try(Cursor c=dbHelper.getSymptoms(email)){while(c!=null&&c.moveToNext()){long local=c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.KEY_ID));if(clientId.equals(com.example.mahila.utils.ClientRecordIds.forRow(this,"symptoms",local))){dbHelper.deleteSymptom(local,email);break;}}}catch(Exception ignored){}
    }
}
