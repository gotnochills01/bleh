package com.example.mahila;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.mahila.api.TokenManager;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.notifications.ReminderScheduler;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class RemindersActivity extends AppCompatActivity {

    private static final int REQ_NOTIF_PERMISSION = 101;

    private MaterialSwitch switchPeriodReminders;
    private MaterialSwitch switchOvulationReminders;
    private TextInputEditText etMedName;
    private TextInputEditText etMedDosage;
    private TextInputEditText etMedFrequency;
    private LinearLayout containerMedsReminders;
    private LinearLayout containerMedications;
    private TextView tvEmptyReminders;
    private TextView tvEmptyMedications;

    private TokenManager tokenManager;
    private DatabaseHelper dbHelper;
    private boolean restoringReminderSwitches = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_reminders);

        View root = findViewById(R.id.reminders_root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        MaterialToolbar toolbar = findViewById(R.id.reminders_toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle("Reminders & Notifications");
            }
            toolbar.setNavigationOnClickListener(v -> finish());
        }

        tokenManager = new TokenManager(this);
        dbHelper = new DatabaseHelper(this);

        switchPeriodReminders = findViewById(R.id.switch_period_reminders);
        switchOvulationReminders = findViewById(R.id.switch_ovulation_reminders);
        etMedName = findViewById(R.id.et_med_name);
        etMedDosage = findViewById(R.id.et_med_dosage);
        etMedFrequency = findViewById(R.id.et_med_frequency);
        containerMedsReminders = findViewById(R.id.container_meds_reminders);
        containerMedications = findViewById(R.id.container_medications);
        tvEmptyReminders = findViewById(R.id.tv_empty_reminders);
        tvEmptyMedications = findViewById(R.id.tv_empty_medications);

        MaterialButton btnAddMed = findViewById(R.id.btn_add_med_reminder);
        if (btnAddMed != null) {
            btnAddMed.setOnClickListener(v -> addMedicationReminder());
        }

        if (switchPeriodReminders != null) {
            switchPeriodReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if(restoringReminderSwitches) return;
                checkNotificationPermission();
                String email = tokenManager.getUserEmail();
                if (isChecked) {
                    boolean scheduled = ReminderScheduler.schedulePeriodReminder(RemindersActivity.this, email, 2);
                    if (scheduled) {
                        setCycleReminder("PERIOD", "Period start reminder", true);
                        Toast.makeText(RemindersActivity.this, "Period reminder scheduled for estimated cycle start", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(RemindersActivity.this, "Insufficient period history to schedule estimates. Log your period first.", Toast.LENGTH_LONG).show();
                        switchPeriodReminders.setChecked(false);
                    }
                } else {
                    setCycleReminder("PERIOD", "Period start reminder", false);
                    int notifId = (email != null ? email.hashCode() & 0x7FFFFFFF : 100) % 10000 + 100;
                    ReminderScheduler.cancelNotification(RemindersActivity.this, notifId);
                    Toast.makeText(RemindersActivity.this, "Period reminder canceled", Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (switchOvulationReminders != null) {
            switchOvulationReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if(restoringReminderSwitches) return;
                checkNotificationPermission();
                String email = tokenManager.getUserEmail();
                if (isChecked) {
                    boolean scheduled = ReminderScheduler.scheduleOvulationReminder(RemindersActivity.this, email);
                    if (scheduled) {
                        setCycleReminder("OVULATION", "Ovulation window reminder", true);
                        Toast.makeText(RemindersActivity.this, "Ovulation window reminder scheduled", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(RemindersActivity.this, "Insufficient cycle data for ovulation estimates.", Toast.LENGTH_LONG).show();
                        switchOvulationReminders.setChecked(false);
                    }
                } else {
                    setCycleReminder("OVULATION", "Ovulation window reminder", false);
                    int notifId = (email != null ? email.hashCode() & 0x7FFFFFFF : 100) % 10000 + 200;
                    ReminderScheduler.cancelNotification(RemindersActivity.this, notifId);
                    Toast.makeText(RemindersActivity.this, "Ovulation reminder canceled", Toast.LENGTH_SHORT).show();
                }
            });
        }

        checkNotificationPermission();
        loadCycleReminderSwitches();
        loadRemindersHistory();
        loadMedications();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIF_PERMISSION
                );
            }
        }
    }

    private void setCycleReminder(String type, String title, boolean enabled) {
        ApiClient.getRequest(this, ApiService.REMINDERS, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String result) {
                try {
                    JSONArray rows = new JSONArray(result); JSONObject match = null;
                    for (int i=0;i<rows.length();i++) { JSONObject row=rows.getJSONObject(i); if (type.equals(row.optString("reminderType"))) { match=row; break; } }
                    JSONObject body=new JSONObject().put("reminderType",type).put("title",title).put("reminderTime","09:00").put("repeatDays","ONCE").put("isEnabled",enabled);
                    if (match != null) ApiClient.putRequest(RemindersActivity.this,ApiService.REMINDERS+"/"+match.optLong("id"),body,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){loadRemindersHistory();}@Override public void onError(String e){Toast.makeText(RemindersActivity.this,"Reminder setting was not saved: "+e,Toast.LENGTH_LONG).show();}});
                    else if(enabled) ApiClient.postRequest(RemindersActivity.this,ApiService.REMINDERS,body,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){loadRemindersHistory();}@Override public void onError(String e){Toast.makeText(RemindersActivity.this,"Reminder setting was not saved: "+e,Toast.LENGTH_LONG).show();}});
                } catch(Exception e){Toast.makeText(RemindersActivity.this,"Reminder setting could not be saved",Toast.LENGTH_SHORT).show();}
            }
            @Override public void onError(String message){Toast.makeText(RemindersActivity.this,"Reminder settings unavailable: "+message,Toast.LENGTH_LONG).show();}
        });
    }

    private void loadCycleReminderSwitches() {
        ApiClient.getRequest(this,ApiService.REMINDERS,new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray rows=new JSONArray(response); boolean period=false,ovulation=false;
                    for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);if(!r.optBoolean("isEnabled",false))continue;String type=r.optString("reminderType");if("PERIOD".equalsIgnoreCase(type))period=true;if("OVULATION".equalsIgnoreCase(type))ovulation=true;}
                    restoringReminderSwitches=true;if(switchPeriodReminders!=null)switchPeriodReminders.setChecked(period);if(switchOvulationReminders!=null)switchOvulationReminders.setChecked(ovulation);restoringReminderSwitches=false;
                }catch(Exception e){restoringReminderSwitches=false;}
            }
            @Override public void onError(String message){android.util.Log.i("RemindersActivity","Could not restore reminder switch settings: "+message);}
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Notification permission granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Notification permission required for status-bar reminders", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void addMedicationReminder() {
        checkNotificationPermission();
        String medName = etMedName != null ? etMedName.getText().toString().trim() : "";
        if (medName.isEmpty()) {
            Toast.makeText(this, "Please enter medication or reminder title", Toast.LENGTH_SHORT).show();
            return;
        }

        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) {
            Toast.makeText(this, "Please log in to set reminders", Toast.LENGTH_SHORT).show();
            return;
        }

        long reminderTime = System.currentTimeMillis() + (24L * 60 * 60 * 1000); // 24 hrs from now
        java.text.SimpleDateFormat timeFormat = new java.text.SimpleDateFormat("HH:mm", Locale.US);
        JSONObject reminder = new JSONObject();
        JSONObject medication = new JSONObject();
        try {
            reminder.put("reminderType", "MEDICATION").put("title", medName).put("reminderTime", timeFormat.format(new Date(reminderTime))).put("repeatDays", "DAILY").put("isEnabled", true);
            String dosage=etMedDosage!=null?etMedDosage.getText().toString().trim():"";
            String frequency=etMedFrequency!=null?etMedFrequency.getText().toString().trim():"Daily";
            medication.put("medicationName", medName).put("frequency", frequency.isEmpty()?"Daily":frequency).put("startDate", java.time.LocalDate.now().toString());
            if(!dosage.isEmpty()) medication.put("dosage",dosage);
        } catch (Exception e) { Toast.makeText(this, "Could not prepare medication reminder", Toast.LENGTH_SHORT).show(); return; }

        ApiClient.postRequest(this, ApiService.MEDICATIONS, medication, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String result) {
                ApiClient.postRequest(RemindersActivity.this, ApiService.REMINDERS, reminder, new ApiClient.ApiCallback<String>() {
                    @Override public void onSuccess(String saved) {
                        try { ReminderScheduler.scheduleServerReminder(RemindersActivity.this,new JSONObject(saved)); } catch (Exception ignored) { }
                        JSONObject event = new JSONObject();
                        try { event.put("title", "Medication reminder created").put("message", medName + " reminder was scheduled.").put("notificationType", "MEDICATION"); } catch (Exception ignored) { }
                        com.example.mahila.notifications.NotificationHistorySync.enqueue(RemindersActivity.this,event);
                        Toast.makeText(RemindersActivity.this, "Medication and reminder saved", Toast.LENGTH_SHORT).show();
                        if (etMedName != null) etMedName.setText(""); loadRemindersHistory(); loadMedications();
                    }
                    @Override public void onError(String message) { Toast.makeText(RemindersActivity.this, "Medication saved, reminder failed: " + message, Toast.LENGTH_LONG).show(); }
                });
            }
            @Override public void onError(String message) { Toast.makeText(RemindersActivity.this, "Medication was not saved: " + message, Toast.LENGTH_LONG).show(); }
        });
    }

    private void loadRemindersHistory() {
        if (containerMedsReminders == null) return;
        containerMedsReminders.removeAllViews();

        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) {
            if (tvEmptyReminders != null) tvEmptyReminders.setVisibility(View.VISIBLE);
            return;
        }
        ApiClient.getRequest(this, ApiService.REMINDERS, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String result) {
                try {
                    JSONArray rows = new JSONArray(result);
                    containerMedsReminders.removeAllViews();
                    if (tvEmptyReminders != null) tvEmptyReminders.setVisibility(rows.length() == 0 ? View.VISIBLE : View.GONE);
                    for (int i=0;i<rows.length();i++) {
                    JSONObject row = rows.getJSONObject(i);
                    if (!"PERIOD".equalsIgnoreCase(row.optString("reminderType")) && !"OVULATION".equalsIgnoreCase(row.optString("reminderType"))) ReminderScheduler.scheduleServerReminder(RemindersActivity.this,row);
                    final long remId = row.optLong("id", -1);
                    final String title = row.optString("title", "Reminder");
                    String time = row.optString("reminderTime", "");

                    CardView card = new CardView(RemindersActivity.this);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    params.setMargins(0, 0, 0, 16);
                    card.setLayoutParams(params);
                    card.setRadius(16f);
                    card.setCardElevation(2f);
                    card.setContentPadding(20, 20, 20, 20);

                    LinearLayout itemLayout = new LinearLayout(RemindersActivity.this);
                    itemLayout.setOrientation(LinearLayout.VERTICAL);

                    TextView tvTitle = new TextView(RemindersActivity.this);
                    tvTitle.setText(title);
                    tvTitle.setTextSize(15f);
                    tvTitle.setTextColor(0xFF3B1F2B);

                    TextView tvTime = new TextView(RemindersActivity.this);
                    tvTime.setText("Time: " + time + " · " + row.optString("repeatDays", "Daily"));
                    tvTime.setTextSize(13f);
                    tvTime.setTextColor(0xFF6E5A63);

                    MaterialButton btnDelete = new MaterialButton(RemindersActivity.this);
                    btnDelete.setText("Cancel Reminder");
                    btnDelete.setTextSize(12f);
                    btnDelete.setCornerRadius(10);
                    btnDelete.setOnClickListener(v -> {
                        if (remId > 0) {
                            ApiClient.deleteRequest(RemindersActivity.this, ApiService.REMINDERS + "/" + remId, new ApiClient.ApiCallback<String>() {
                                @Override public void onSuccess(String ignored) { ReminderScheduler.cancelNotification(RemindersActivity.this,ReminderScheduler.serverNotificationId(remId)); loadRemindersHistory(); }
                                @Override public void onError(String message) { Toast.makeText(RemindersActivity.this, "Reminder was not canceled: " + message, Toast.LENGTH_LONG).show(); }
                            });
                        }
                    });

                    itemLayout.addView(tvTitle);
                    itemLayout.addView(tvTime);
                    itemLayout.addView(btnDelete);
                    card.addView(itemLayout);

                    containerMedsReminders.addView(card);
                    }
                } catch (Exception e) { if (tvEmptyReminders != null) tvEmptyReminders.setVisibility(View.VISIBLE); }
            }
            @Override public void onError(String message) { if (tvEmptyReminders != null) tvEmptyReminders.setVisibility(View.VISIBLE); Toast.makeText(RemindersActivity.this, "Reminders could not be loaded: " + message, Toast.LENGTH_LONG).show(); }
        });
    }

    private void loadMedications() {
        if(containerMedications==null)return;
        ApiClient.getRequest(this,ApiService.MEDICATIONS,new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray rows=new JSONArray(response);containerMedications.removeAllViews();
                    if(tvEmptyMedications!=null)tvEmptyMedications.setVisibility(rows.length()==0?View.VISIBLE:View.GONE);
                    for(int i=0;i<rows.length();i++) addMedicationCard(rows.getJSONObject(i));
                }catch(Exception e){if(tvEmptyMedications!=null)tvEmptyMedications.setVisibility(View.VISIBLE);}
            }
            @Override public void onError(String message){if(tvEmptyMedications!=null)tvEmptyMedications.setVisibility(View.VISIBLE);Toast.makeText(RemindersActivity.this,"Medication records could not be loaded: "+message,Toast.LENGTH_LONG).show();}
        });
    }

    private void addMedicationCard(JSONObject medication) {
        long id=medication.optLong("id",-1);String name=medication.optString("medicationName","Medication");
        CardView card=new CardView(this);card.setRadius(16);card.setCardElevation(2);card.setContentPadding(20,16,20,16);
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        TextView details=new TextView(this);details.setText(name+"\n"+(medication.optString("dosage","").isEmpty()?"Dosage not set":medication.optString("dosage"))+" · "+medication.optString("frequency",""));details.setTextSize(15);body.addView(details);
        LinearLayout actions=new LinearLayout(this);MaterialButton edit=new MaterialButton(this);edit.setText("Edit");edit.setOnClickListener(v->editMedication(medication));MaterialButton delete=new MaterialButton(this);delete.setText("Delete");delete.setOnClickListener(v->ApiClient.deleteRequest(this,ApiService.MEDICATIONS+"/"+id,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){loadMedications();}@Override public void onError(String e){Toast.makeText(RemindersActivity.this,"Medication was not deleted: "+e,Toast.LENGTH_LONG).show();}}));actions.addView(edit);actions.addView(delete);body.addView(actions);card.addView(body);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);containerMedications.addView(card,p);
    }

    private void editMedication(JSONObject old) {
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(8),dp(20),0);
        TextInputEditText name=new TextInputEditText(this);name.setHint("Medication name");name.setText(old.optString("medicationName",""));
        TextInputEditText dosage=new TextInputEditText(this);dosage.setHint("Dosage");dosage.setText(old.optString("dosage",""));
        TextInputEditText frequency=new TextInputEditText(this);frequency.setHint("Frequency");frequency.setText(old.optString("frequency",""));form.addView(name);form.addView(dosage);form.addView(frequency);
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Edit medication").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{JSONObject update=new JSONObject().put("medicationName",name.getText().toString().trim()).put("dosage",dosage.getText().toString().trim()).put("frequency",frequency.getText().toString().trim());ApiClient.putRequest(this,ApiService.MEDICATIONS+"/"+old.optLong("id"),update,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){loadMedications();}@Override public void onError(String e){Toast.makeText(RemindersActivity.this,"Medication was not updated: "+e,Toast.LENGTH_LONG).show();}});}catch(Exception e){Toast.makeText(this,"Medication could not be prepared",Toast.LENGTH_SHORT).show();}}).show();
    }

    private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
}
