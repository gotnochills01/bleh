package com.example.mahila.ui.tracker;

import android.content.res.Configuration;
import android.database.Cursor;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewParent;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.widget.GridLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.example.mahila.DatabaseHelper;
import com.example.mahila.R;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.notifications.ReminderScheduler;
import com.example.mahila.utils.CycleCalculator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.slider.Slider;
import org.json.JSONObject;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

public class TrackerFragment extends Fragment {

    private EditText etPeriodDate;
    private ChipGroup cgFlowLevel;
    private ChipGroup cgMoodType;
    private Slider sliderPainScale;
    private TextView tvPainLabel;
    private TextView tvEmptyPeriodHistory;
    private LinearLayout containerPeriodHistory;

    private TokenManager tokenManager;
    private DatabaseHelper dbHelper;
    private GridLayout calendarGrid;
    private TextView calendarMonthTitle;
    private Calendar visibleMonth = Calendar.getInstance();
    private boolean periodRefreshInFlight = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_tracker, container, false);

        tokenManager = new TokenManager(requireContext());
        dbHelper = new DatabaseHelper(requireContext());

        etPeriodDate           = root.findViewById(R.id.et_period_date);
        cgFlowLevel            = root.findViewById(R.id.cg_flow_level);
        cgMoodType             = root.findViewById(R.id.cg_mood_type);
        sliderPainScale        = root.findViewById(R.id.sb_pain_scale);
        tvPainLabel            = root.findViewById(R.id.tv_pain_label);
        tvEmptyPeriodHistory   = root.findViewById(R.id.tv_empty_period_history);
        containerPeriodHistory = root.findViewById(R.id.container_period_history);

        calendarGrid = root.findViewById(R.id.grid_period_calendar);
        calendarMonthTitle = root.findViewById(R.id.tv_calendar_month);
        visibleMonth.set(Calendar.DAY_OF_MONTH, 1);
        root.findViewById(R.id.btn_calendar_previous).setOnClickListener(v -> { visibleMonth.add(Calendar.MONTH, -1); renderCalendar(); loadPeriodHistory(); });
        root.findViewById(R.id.btn_calendar_next).setOnClickListener(v -> { visibleMonth.add(Calendar.MONTH, 1); renderCalendar(); loadPeriodHistory(); });
        root.findViewById(R.id.btn_add_period_entry).setOnClickListener(v -> showPeriodEditor(null, null, null, "MEDIUM", 0, ""));

        // The new period editor groups a complete period episode; keep the daily mood and symptom tools.
        View oldSaveButton = root.findViewById(R.id.btn_save_period);
        ViewParent parent = oldSaveButton == null ? null : oldSaveButton.getParent();
        while (parent instanceof View && !(parent instanceof com.google.android.material.card.MaterialCardView)) parent = parent.getParent();
        if (parent instanceof View) ((View) parent).setVisibility(View.GONE);

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        if (etPeriodDate != null) {
            etPeriodDate.setText(today);
            etPeriodDate.setOnClickListener(v -> showDatePicker());
        }

        if (sliderPainScale != null && tvPainLabel != null) {
            sliderPainScale.addOnChangeListener((slider, value, fromUser) ->
                    tvPainLabel.setText("Pain Scale: " + (int) value + " / 10"));
        }

        View btnSavePeriod = root.findViewById(R.id.btn_save_period);
        if (btnSavePeriod != null) btnSavePeriod.setOnClickListener(v -> savePeriod());

        View btnOpenSymptomLogger = root.findViewById(R.id.btn_open_symptom_logger);
        if (btnOpenSymptomLogger != null) {
            btnOpenSymptomLogger.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.example.mahila.SymptomLoggerActivity.class)));
        }

        View btnSaveMood = root.findViewById(R.id.btn_save_mood);
        if (btnSaveMood != null) btnSaveMood.setOnClickListener(v -> saveMood());

        renderCalendar();
        loadPeriodHistory();
        refreshPeriodsFromServer();

        return root;
    }

    private String getSelectedFlowLevel() {
        if (cgFlowLevel == null) return "MEDIUM";
        int id = cgFlowLevel.getCheckedChipId();
        if (id == R.id.chip_flow_light) return "LIGHT";
        if (id == R.id.chip_flow_heavy) return "HEAVY";
        if (id == R.id.chip_flow_spotting) return "SPOTTING";
        return "MEDIUM";
    }

    private String getSelectedMoodType() {
        if (cgMoodType == null) return "HAPPY";
        int id = cgMoodType.getCheckedChipId();
        if (id == R.id.chip_mood_calm) return "CALM";
        if (id == R.id.chip_mood_sad) return "SAD";
        if (id == R.id.chip_mood_anxious) return "ANXIOUS";
        if (id == R.id.chip_mood_angry) return "ANGRY";
        if (id == R.id.chip_mood_stressed) return "STRESSED";
        return "HAPPY";
    }

    private void loadPeriodHistory() {
        if (containerPeriodHistory == null) return;
        containerPeriodHistory.removeAllViews();

        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) {
            if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.VISIBLE);
            return;
        }

        try (Cursor cursor = dbHelper.getPeriod(email)) {
            if (cursor != null && cursor.moveToFirst()) {
                int visibleCount = 0;
                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());

                int idCol = cursor.getColumnIndex(DatabaseHelper.KEY_ID);
                int dateCol = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                int endDateCol = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                int flowCol = cursor.getColumnIndex(DatabaseHelper.KEY_FLOW_LEVEL);
                int painCol = cursor.getColumnIndex(DatabaseHelper.KEY_PAIN_SCALE);

                do {
                    final long recordId = idCol >= 0 ? cursor.getLong(idCol) : -1;
                    long ts = dateCol >= 0 ? cursor.getLong(dateCol) : 0;
                    long endTs = endDateCol >= 0 && !cursor.isNull(endDateCol) ? cursor.getLong(endDateCol) : 0;
                    String flow = flowCol >= 0 && !cursor.isNull(flowCol) ? cursor.getString(flowCol) : "MEDIUM";
                    int pain = painCol >= 0 ? cursor.getInt(painCol) : 0;
                    Calendar recordMonth = Calendar.getInstance(); recordMonth.setTimeInMillis(ts);
                    if (recordMonth.get(Calendar.YEAR) != visibleMonth.get(Calendar.YEAR) || recordMonth.get(Calendar.MONTH) != visibleMonth.get(Calendar.MONTH)) continue;
                    visibleCount++;
                    String notes = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_NOTES) >= 0 && !cursor.isNull(cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_NOTES)) ? cursor.getString(cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_NOTES)) : "";

                    CardView card = new CardView(requireContext());
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    params.setMargins(0, 0, 0, 16);
                    card.setLayoutParams(params);
                    card.setRadius(16f);
                    card.setCardElevation(2f);
                    card.setContentPadding(20, 20, 20, 20);
                    card.setCardBackgroundColor(MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorSurfaceContainerLow, 0xFFF5F5F5));

                    LinearLayout itemLayout = new LinearLayout(requireContext());
                    itemLayout.setOrientation(LinearLayout.VERTICAL);

                    TextView tvInfo = new TextView(requireContext());
                    String dateRange = sdf.format(new Date(ts)) + (endTs > 0 ? " – " + sdf.format(new Date(endTs)) : "");
                    tvInfo.setText(dateRange + "\nFlow: " + flow + "  ·  Pain: " + pain + "/10" + (notes.isEmpty() ? "" : "\n" + notes));
                    tvInfo.setTextSize(14f);
                    tvInfo.setTextColor(MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorOnSurface, 0xFF1C1B1F));

                    MaterialButton btnDelete = new MaterialButton(requireContext());
                    btnDelete.setText("Edit");
                    btnDelete.setTextSize(12f);
                    btnDelete.setCornerRadius(10);

                    btnDelete.setOnClickListener(v -> {
                        showPeriodEditor(recordId, ts, endTs > 0 ? endTs : null, flow, pain, notes);
                    });

                    MaterialButton btnDeleteEntry = new MaterialButton(requireContext());
                    btnDeleteEntry.setText("Delete");
                    btnDeleteEntry.setTextSize(12f);
                    btnDeleteEntry.setCornerRadius(10);
                    btnDeleteEntry.setOnClickListener(v -> confirmDeletePeriod(recordId, email));

                    itemLayout.addView(tvInfo);
                    LinearLayout actions = new LinearLayout(requireContext());
                    actions.setOrientation(LinearLayout.HORIZONTAL);
                    actions.addView(btnDelete, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    actions.addView(btnDeleteEntry, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    itemLayout.addView(actions);
                    card.addView(itemLayout);

                    containerPeriodHistory.addView(card);
                } while (cursor.moveToNext());
                if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(visibleCount == 0 ? View.VISIBLE : View.GONE);
            } else {
                if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.VISIBLE);
        }
        renderCalendar();
    }

    private void refreshPeriodsFromServer() {
        if(!isAdded() || periodRefreshInFlight || tokenManager.getUserEmail()==null || tokenManager.getUserEmail().isEmpty()) return;
        periodRefreshInFlight=true;
        String email=tokenManager.getUserEmail();
        ApiClient.getRequest(requireContext(),ApiService.PERIODS,new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                periodRefreshInFlight=false;
                if(!isAdded()) return;
                try {
                    org.json.JSONArray rows=new org.json.JSONArray(response);
                    java.util.Set<String> serverKeys=new java.util.HashSet<>();
                    java.util.Set<String> serverDates=new java.util.HashSet<>();
                    for(int i=0;i<rows.length();i++) {
                        org.json.JSONObject row=rows.getJSONObject(i);
                        String clientId=row.optString("clientRecordId","");
                        long serverId=row.optLong("id",-1L);
                        String start=row.optString("startDate","");
                        if(!clientId.isEmpty()) serverKeys.add(clientId);
                        if(!start.isEmpty()) serverDates.add(start);
                        long startMs=parseDateMillis(start);
                        if(startMs<=0) continue;
                        long endMs=parseDateMillis(row.optString("endDate",""));
                        long localId=findLocalPeriod(email,clientId,startMs);
                        String flow=row.optString("flowLevel","MEDIUM"); int pain=row.optInt("painScale",0); String notes=row.optString("notes","");
                        if(localId<0) {
                            localId=dbHelper.savePeriodWithId(email,startMs,flow,pain,true,endMs>0?endMs:null,notes);
                        } else {
                            if(isLocalPeriodSynced(email,localId)) {
                                if(serverId>0) com.example.mahila.utils.ClientRecordIds.bindServerId(requireContext(),"periods",localId,serverId);
                                if(!clientId.isEmpty()) com.example.mahila.utils.ClientRecordIds.bindRow(requireContext(),"periods",localId,clientId);
                                dbHelper.updatePeriod(localId,email,startMs,endMs>0?endMs:null,flow,pain,notes);
                                dbHelper.markPeriodSynced(localId,email);
                            }
                        }
                        if(localId>0&&isLocalPeriodSynced(email,localId)){if(!clientId.isEmpty()) com.example.mahila.utils.ClientRecordIds.bindRow(requireContext(),"periods",localId,clientId); if(serverId>0) com.example.mahila.utils.ClientRecordIds.bindServerId(requireContext(),"periods",localId,serverId);}
                    }
                    // Prune only synced local cache entries whose server record is absent; preserve pending offline entries.
                    try(Cursor cursor=dbHelper.getPeriod(email)) {
                        java.util.List<Long> remove=new java.util.ArrayList<>();
                        int idCol=cursor==null?-1:cursor.getColumnIndex(DatabaseHelper.KEY_ID), dateCol=cursor==null?-1:cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE), syncCol=cursor==null?-1:cursor.getColumnIndex(DatabaseHelper.KEY_IS_SYNCED);
                        while(cursor!=null&&cursor.moveToNext()) {
                            long id=cursor.getLong(idCol); if(syncCol<0||cursor.getInt(syncCol)!=1) continue;
                            String key=com.example.mahila.utils.ClientRecordIds.forRow(requireContext(),"periods",id);
                            String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(cursor.getLong(dateCol)));
                            if(!serverKeys.contains(key)&&!serverDates.contains(day)) remove.add(id);
                        }
                        for(Long id:remove) dbHelper.deletePeriod(id,email);
                    }
                    renderCalendar(); loadPeriodHistory();
                } catch(Exception e) { android.util.Log.w("TrackerFragment","Could not merge periods from backend",e); }
            }
            @Override public void onError(String error) { periodRefreshInFlight=false; android.util.Log.i("TrackerFragment","Period API unavailable; showing cached records"); }
        });
    }

    private long parseDateMillis(String value) {
        if(value==null||value.isEmpty()||"null".equals(value)) return -1;
        try { SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US); f.setLenient(false); Date d=f.parse(value); return d==null?-1:d.getTime(); }
        catch(Exception e){return -1;}
    }

    private long findLocalPeriod(String email,String remoteClientId,long startMs) {
        try(Cursor c=dbHelper.getPeriod(email)) {
            int idCol=c==null?-1:c.getColumnIndex(DatabaseHelper.KEY_ID), dateCol=c==null?-1:c.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
            while(c!=null&&c.moveToNext()) { long id=c.getLong(idCol); if(!remoteClientId.isEmpty()&&remoteClientId.equals(com.example.mahila.utils.ClientRecordIds.forRow(requireContext(),"periods",id))) return id; if(dateCol>=0&&c.getLong(dateCol)==startMs) return id; }
        } catch(Exception ignored){}
        return -1;
    }

    private boolean isLocalPeriodSynced(String email,long id) {
        try(Cursor c=dbHelper.getPeriod(email)) { int idCol=c==null?-1:c.getColumnIndex(DatabaseHelper.KEY_ID), syncCol=c==null?-1:c.getColumnIndex(DatabaseHelper.KEY_IS_SYNCED); while(c!=null&&c.moveToNext()) if(c.getLong(idCol)==id) return syncCol>=0&&c.getInt(syncCol)==1; } catch(Exception ignored){}
        return false;
    }

    @Override public void onResume() { super.onResume(); if(tokenManager!=null) refreshPeriodsFromServer(); }

    private void renderCalendar() {
        if (calendarGrid == null || !isAdded()) return;
        calendarGrid.removeAllViews();
        calendarMonthTitle.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(visibleMonth.getTime()));
        String[] weekdays = {"S", "M", "T", "W", "T", "F", "S"};
        for (int i = 0; i < 7; i++) addCalendarCell(weekdays[i], i, 0, 0, false, false, false);

        Set<Integer> periodDays = new HashSet<>();
        Set<Integer> symptomDays = new HashSet<>();
        List<Long> starts = new java.util.ArrayList<>();
        String email = tokenManager.getUserEmail();
        if (email != null && !email.isEmpty()) {
            try (Cursor c = dbHelper.getPeriod(email)) {
                if (c != null && c.moveToFirst()) {
                    int s = c.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE), e = c.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                    do {
                        long start = c.getLong(s); starts.add(start);
                        Calendar day = Calendar.getInstance(); day.setTimeInMillis(start);
                        Calendar end = Calendar.getInstance(); end.setTimeInMillis(e >= 0 && !c.isNull(e) ? c.getLong(e) : start);
                        for (Calendar d = (Calendar) day.clone(); !d.after(end); d.add(Calendar.DAY_OF_MONTH, 1)) {
                            if (d.get(Calendar.YEAR) == visibleMonth.get(Calendar.YEAR) && d.get(Calendar.MONTH) == visibleMonth.get(Calendar.MONTH)) periodDays.add(d.get(Calendar.DAY_OF_MONTH));
                        }
                    } while (c.moveToNext());
                }
            } catch (Exception ignored) {}
            try (Cursor c = dbHelper.getSymptoms(email)) {
                if (c != null && c.moveToFirst()) {
                    int dateCol = c.getColumnIndex(DatabaseHelper.KEY_CREATED_AT);
                    do {
                        if (dateCol >= 0 && !c.isNull(dateCol)) {
                            String date = c.getString(dateCol);
                            try {
                                Calendar day = Calendar.getInstance(); day.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date.substring(0, 10)));
                                if (day.get(Calendar.YEAR) == visibleMonth.get(Calendar.YEAR) && day.get(Calendar.MONTH) == visibleMonth.get(Calendar.MONTH)) symptomDays.add(day.get(Calendar.DAY_OF_MONTH));
                            } catch (Exception ignored) {}
                        }
                    } while (c.moveToNext());
                }
            } catch (Exception ignored) {}
        }
        Set<Integer> predictedDays = new HashSet<>();
        com.example.mahila.utils.CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(starts, 28);
        if (info.hasSufficientHistory && !starts.isEmpty()) {
            long latest = starts.stream().mapToLong(Long::longValue).max().orElse(0);
            Calendar predicted = Calendar.getInstance(); predicted.setTimeInMillis(latest); predicted.add(Calendar.DAY_OF_YEAR, (int)Math.round(info.averageCycleLength));
            for (int i = 0; i < 5; i++, predicted.add(Calendar.DAY_OF_MONTH, 1)) {
                if (predicted.get(Calendar.YEAR) == visibleMonth.get(Calendar.YEAR) && predicted.get(Calendar.MONTH) == visibleMonth.get(Calendar.MONTH)) predictedDays.add(predicted.get(Calendar.DAY_OF_MONTH));
            }
        }
        Calendar first = (Calendar) visibleMonth.clone();
        int offset = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int count = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int day = 1; day <= count; day++) {
            int position = offset + day - 1;
            addCalendarCell(String.valueOf(day), position % 7, position / 7 + 1,
                    day, periodDays.contains(day), predictedDays.contains(day), symptomDays.contains(day));
        }
    }

    private void addCalendarCell(String label, int column, int row, int day, boolean period, boolean predicted, boolean symptom) {
        TextView cell = new TextView(requireContext());
        cell.setText(label); cell.setGravity(Gravity.CENTER); cell.setTextSize(day == 0 ? 12 : 14); cell.setMinHeight(dp(42));
        
        boolean isDarkMode = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        
        Calendar todayCal = Calendar.getInstance();
        boolean isToday = (day > 0 
                && visibleMonth.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR)
                && visibleMonth.get(Calendar.MONTH) == todayCal.get(Calendar.MONTH)
                && day == todayCal.get(Calendar.DAY_OF_MONTH));

        int defaultTextColor = isDarkMode ? 0xFFE6E1E5 : 0xFF1C1B1F;
        if (day == 0) {
            defaultTextColor = isDarkMode ? 0xFFCAC4D0 : 0xFF49454F;
        }
        cell.setTextColor(defaultTextColor);

        GradientDrawable mark = new GradientDrawable();
        mark.setCornerRadius(dp(10));

        if (period) {
            mark.setColor(isDarkMode ? 0xFF8C3F53 : 0xFFF4B8C8);
            cell.setBackground(mark);
            cell.setTextColor(isDarkMode ? 0xFFFFD9E2 : 0xFF3B1F2B);
        } else if (predicted) {
            mark.setColor(isDarkMode ? 0xFF28476B : 0xFFDCE8F7);
            cell.setBackground(mark);
            cell.setTextColor(isDarkMode ? 0xFFD1E4FF : 0xFF18324A);
        } else if (symptom) {
            mark.setColor(isDarkMode ? 0xFF634012 : 0xFFFFE4B5);
            cell.setBackground(mark);
            cell.setTextColor(isDarkMode ? 0xFFFFECC4 : 0xFF493512);
        } else if (isToday) {
            mark.setColor(isDarkMode ? 0xFF005151 : 0xFFE0F2F1);
            cell.setBackground(mark);
            cell.setTextColor(isDarkMode ? 0xFF80CBC4 : 0xFF00695C);
            cell.setTypeface(null, Typeface.BOLD);
        }

        GridLayout.LayoutParams params = new GridLayout.LayoutParams(GridLayout.spec(row), GridLayout.spec(column, 1f));
        params.width = 0; params.height = dp(44); params.setGravity(Gravity.FILL); params.setMargins(dp(1), dp(1), dp(1), dp(1));
        calendarGrid.addView(cell, params);
    }

    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private void showPeriodEditor(Long id, Long startMillis, Long endMillis, String flow, int pain, String notes) {
        if (!isAdded()) return;
        Calendar initialStart = Calendar.getInstance();
        if (startMillis == null) {
            initialStart = (Calendar) visibleMonth.clone();
            Calendar currentMonth = Calendar.getInstance(); currentMonth.set(Calendar.DAY_OF_MONTH, 1);
            if (visibleMonth.get(Calendar.YEAR) == currentMonth.get(Calendar.YEAR) && visibleMonth.get(Calendar.MONTH) == currentMonth.get(Calendar.MONTH)) initialStart.setTimeInMillis(System.currentTimeMillis());
        }
        final Calendar[] start = {initialStart}, end = {null};
        if (startMillis != null) start[0].setTimeInMillis(startMillis);
        if (endMillis != null) { end[0] = Calendar.getInstance(); end[0].setTimeInMillis(endMillis); }
        LinearLayout form = new LinearLayout(requireContext()); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(20), dp(8), dp(20), 0);
        TextView startButton = new TextView(requireContext()); startButton.setPadding(0, dp(14), 0, dp(14)); startButton.setText("Start: " + dateLabel(start[0])); form.addView(startButton);
        TextView endButton = new TextView(requireContext()); endButton.setPadding(0, dp(14), 0, dp(14)); endButton.setText("End: " + (end[0] == null ? "Not set" : dateLabel(end[0]))); form.addView(endButton);
        String[] flows = {"LIGHT", "MEDIUM", "HEAVY", "SPOTTING"};
        Spinner flowSpinner = new Spinner(requireContext()); flowSpinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, flows));
        for (int i=0;i<flows.length;i++) if (flows[i].equalsIgnoreCase(flow)) flowSpinner.setSelection(i);
        form.addView(flowSpinner);
        SeekBar painBar = new SeekBar(requireContext()); painBar.setMax(10); painBar.setProgress(Math.max(0, Math.min(10, pain))); form.addView(painBar);
        TextView painLabel = new TextView(requireContext()); painLabel.setText("Pain: " + painBar.getProgress() + "/10"); form.addView(painLabel);
        painBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(SeekBar s,int p,boolean u){painLabel.setText("Pain: "+p+"/10");} public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){} });
        EditText notesInput = new EditText(requireContext()); notesInput.setHint("Notes (optional)"); notesInput.setText(notes); form.addView(notesInput);
        startButton.setOnClickListener(v -> pickDate(start[0], selected -> { start[0] = selected; startButton.setText("Start: " + dateLabel(selected)); if (end[0] != null && end[0].before(selected)) { end[0] = null; endButton.setText("End: Not set"); } }));
        endButton.setOnClickListener(v -> pickDate(end[0] == null ? start[0] : end[0], selected -> { if (selected.before(start[0])) { Toast.makeText(requireContext(), "End must be on or after start", Toast.LENGTH_SHORT).show(); return; } end[0] = selected; endButton.setText("End: " + dateLabel(selected)); }));
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(id == null ? "Add period" : "Edit period")
                .setView(form).setNegativeButton("Cancel", null).setPositiveButton("Save", (dialog, which) -> savePeriodEntry(id, start[0], end[0], (String)flowSpinner.getSelectedItem(), painBar.getProgress(), notesInput.getText().toString().trim())).show();
    }

    private interface DatePicked { void picked(Calendar date); }
    private void pickDate(Calendar initial, DatePicked callback) {
        Calendar c = (Calendar) initial.clone();
        DatePickerDialog picker = new DatePickerDialog(requireContext(), (view, year, month, day) -> { Calendar selected = Calendar.getInstance(); selected.set(year, month, day, 0, 0, 0); selected.set(Calendar.MILLISECOND, 0); if (isFutureDay(selected)) { showFutureDateMessage(); return; } callback.picked(selected); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis()); picker.show();
    }
    private String dateLabel(Calendar c) { return new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(c.getTime()); }

    private void savePeriodEntry(Long id, Calendar start, Calendar end, String flow, int pain, String notes) {
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) { Toast.makeText(requireContext(), "Please log in first", Toast.LENGTH_SHORT).show(); return; }
        start = normalizedDay(start);
        if (end != null) end = normalizedDay(end);
        if (isFutureDay(start) || (end != null && isFutureDay(end))) { showFutureDateMessage(); return; }
        long startMs = start.getTimeInMillis(), endMs = end == null ? -1 : end.getTimeInMillis();
        if (end != null && (end.before(start) || (endMs-startMs)/86400000L > 13)) { Toast.makeText(requireContext(), "Period duration must be between 1 and 14 days", Toast.LENGTH_SHORT).show(); return; }
        if (hasLocalPeriodOverlap(id, email, startMs, endMs)) { Toast.makeText(requireContext(), "These dates overlap another period entry", Toast.LENGTH_LONG).show(); return; }
        long rowId;
        if (id == null) rowId = dbHelper.savePeriodWithId(email, startMs, flow, pain, false, end == null ? null : endMs, notes);
        else { boolean updated = dbHelper.updatePeriod(id, email, startMs, end == null ? null : endMs, flow, pain, notes); rowId = updated ? id : -1; }
        if (rowId <= 0) { Toast.makeText(requireContext(), "Could not save this period", Toast.LENGTH_SHORT).show(); return; }
        String recordId = com.example.mahila.utils.ClientRecordIds.forRow(requireContext(), "periods", rowId);
        JSONObject json = new JSONObject();
        try { json.put("clientRecordId", recordId); json.put("startDate", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(start.getTime())); if(end != null) json.put("endDate", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(end.getTime())); json.put("flowLevel", flow); json.put("painScale", pain); json.put("notes", notes); }
        catch (JSONException ignored) {}
        android.content.Context appContext=requireContext().getApplicationContext();
        long remoteId=com.example.mahila.utils.ClientRecordIds.serverIdForRow(appContext,"periods",rowId);
        ApiClient.ApiCallback<String> savedCallback = new ApiClient.ApiCallback<String>() {
            public void onSuccess(String result) {
                try { org.json.JSONObject saved=new org.json.JSONObject(result); com.example.mahila.utils.ClientRecordIds.bindServerId(appContext,"periods",rowId,saved.optLong("id",-1)); String returnedClientId=saved.optString("clientRecordId",""); if(!returnedClientId.isEmpty()) com.example.mahila.utils.ClientRecordIds.bindRow(appContext,"periods",rowId,returnedClientId); } catch(Exception ignored){}
                dbHelper.markPeriodSynced(rowId, email); if(isAdded()) { renderCalendar(); loadPeriodHistory(); Toast.makeText(requireContext(), "Period saved", Toast.LENGTH_SHORT).show(); }
            }
            public void onError(String error) { if(isAdded()) { renderCalendar(); loadPeriodHistory(); Toast.makeText(requireContext(), "Saved on this device; server sync will retry when online", Toast.LENGTH_LONG).show(); } }
        };
        if(id!=null&&remoteId>0) ApiClient.putRequest(requireContext(),ApiService.PERIODS+"/"+remoteId,json,savedCallback);
        else ApiClient.postRequest(requireContext(), ApiService.PERIODS, json, savedCallback);
        visibleMonth.setTimeInMillis(startMs); visibleMonth.set(Calendar.DAY_OF_MONTH,1); renderCalendar(); loadPeriodHistory();
        ReminderScheduler.schedulePeriodReminder(requireContext(), email, 2);
        ReminderScheduler.scheduleOvulationReminder(requireContext(), email);
    }

    private boolean hasLocalPeriodOverlap(Long excludeId, String email, long start, long end) {
        try (Cursor c = dbHelper.getPeriod(email)) {
            if (c == null || !c.moveToFirst()) return false;
            int idCol=c.getColumnIndex(DatabaseHelper.KEY_ID), startCol=c.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE), endCol=c.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
            long candidateStart=dayMillis(start), candidateEnd=end<0?candidateStart:dayMillis(end);
            do { long rowId=c.getLong(idCol); if(excludeId!=null && excludeId==rowId) continue; long otherStart=dayMillis(c.getLong(startCol)), otherEnd=endCol>=0&&!c.isNull(endCol)?dayMillis(c.getLong(endCol)):otherStart; if(candidateStart<=otherEnd && candidateEnd>=otherStart) return true; } while(c.moveToNext());
        } catch(Exception ignored) {} return false;
    }

    private Calendar normalizedDay(Calendar value) {
        Calendar day = (Calendar) value.clone();
        day.set(Calendar.HOUR_OF_DAY, 0); day.set(Calendar.MINUTE, 0); day.set(Calendar.SECOND, 0); day.set(Calendar.MILLISECOND, 0);
        return day;
    }
    private boolean isFutureDay(Calendar value) {
        return normalizedDay(value).after(normalizedDay(Calendar.getInstance()));
    }
    private void showFutureDateMessage() {
        if (isAdded()) Toast.makeText(requireContext(), "You cannot log a period for a future date.", Toast.LENGTH_LONG).show();
    }
    private long dayMillis(long value) { Calendar c=Calendar.getInstance(); c.setTimeInMillis(value); c.set(Calendar.HOUR_OF_DAY,0); c.set(Calendar.MINUTE,0); c.set(Calendar.SECOND,0); c.set(Calendar.MILLISECOND,0); return c.getTimeInMillis(); }

    private void confirmDeletePeriod(long id, String email) {
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Delete period entry?").setMessage("This entry will be removed from your visible history.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", (dialog, which) -> {
                    String localKey = com.example.mahila.utils.ClientRecordIds.forRow(requireContext(), "periods", id);
                    long serverId=com.example.mahila.utils.ClientRecordIds.serverIdForRow(requireContext(),"periods",id);
                    try (Cursor c = dbHelper.getPeriod(email)) {
                        int syncCol=c==null?-1:c.getColumnIndex(DatabaseHelper.KEY_IS_SYNCED); boolean synced=c!=null&&c.moveToFirst()&&syncCol>=0&&c.getInt(syncCol)==1;
                        if (!synced) { dbHelper.deletePeriod(id,email); loadPeriodHistory(); return; }
                    }
                    String deleteEndpoint=serverId>0?ApiService.PERIODS+"/"+serverId:ApiService.PERIODS+"/client/"+localKey;
                    ApiClient.deleteRequest(requireContext(), deleteEndpoint, new ApiClient.ApiCallback<String>() {
                        public void onSuccess(String result) { dbHelper.deletePeriod(id,email); if(isAdded()) loadPeriodHistory(); }
                        public void onError(String error) { if(isAdded()) Toast.makeText(requireContext(),"Could not delete on the server: "+error,Toast.LENGTH_LONG).show(); }
                    });
                }).show();
    }

    private void showDatePicker() {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        try {
            String currentText = etPeriodDate != null && etPeriodDate.getText() != null ? etPeriodDate.getText().toString().trim() : "";
            if (!currentText.isEmpty()) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                Date parsed = sdf.parse(currentText);
                if (parsed != null) calendar.setTime(parsed);
            }
        } catch (Exception ignored) {}

        android.app.DatePickerDialog dialog = new android.app.DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    java.util.Calendar selected = java.util.Calendar.getInstance();
                    selected.set(year, month, dayOfMonth, 0, 0, 0);
                    selected.set(java.util.Calendar.MILLISECOND, 0);

                    if (isFutureDay(selected)) {
                        showFutureDateMessage();
                        return;
                    }

                    String formatted = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(selected.getTime());
                    if (etPeriodDate != null) {
                        etPeriodDate.setText(formatted);
                    }
                },
                calendar.get(java.util.Calendar.YEAR),
                calendar.get(java.util.Calendar.MONTH),
                calendar.get(java.util.Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void savePeriod() {
        String dateStr = etPeriodDate != null ? etPeriodDate.getText().toString().trim() : "";
        String flow = getSelectedFlowLevel();
        int pain = sliderPainScale != null ? (int) sliderPainScale.getValue() : 0;
        String email = tokenManager.getUserEmail();

        long periodMillis = System.currentTimeMillis();
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            sdf.setLenient(false);
            Date d = sdf.parse(dateStr);
            if (d != null) {
                java.util.Calendar selected = java.util.Calendar.getInstance();
                selected.setTime(d);
                selected.set(java.util.Calendar.HOUR_OF_DAY, 0);
                selected.set(java.util.Calendar.MINUTE, 0);
                selected.set(java.util.Calendar.SECOND, 0);
                selected.set(java.util.Calendar.MILLISECOND, 0);

                if (isFutureDay(selected)) {
                    showFutureDateMessage();
                    return;
                }
                periodMillis = d.getTime();
            }
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Please choose a valid period date.", Toast.LENGTH_SHORT).show();
            return;
        }

        long localPeriodId = email != null && !email.isEmpty()
                ? dbHelper.savePeriodWithId(email, periodMillis, flow, pain, false, null) : -1;
        if (email != null && !email.isEmpty()) {
            ReminderScheduler.schedulePeriodReminder(requireContext(), email, 2);
            ReminderScheduler.scheduleOvulationReminder(requireContext(), email);
        }

        try {
            JSONObject obj = new JSONObject();
            obj.put("startDate", dateStr);
            if (localPeriodId > 0) obj.put("clientRecordId", com.example.mahila.utils.ClientRecordIds.forRow(requireContext(), "periods", localPeriodId));
            obj.put("flowLevel", flow);
            obj.put("painScale", pain);

            ApiClient.postRequest(requireContext(), ApiService.PERIODS, obj, new ApiClient.ApiCallback<String>() {
                @Override public void onSuccess(String result) {
                    if (email != null && !email.isEmpty() && localPeriodId > 0) dbHelper.markPeriodSynced(localPeriodId, email);
                    Toast.makeText(requireContext(), "Period entry saved and synced!", Toast.LENGTH_SHORT).show();
                    loadPeriodHistory();
                }
                @Override public void onError(String message) {
                    Toast.makeText(requireContext(), "Offline Mode: Entry logged locally", Toast.LENGTH_SHORT).show();
                    loadPeriodHistory();
                }
            });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Offline Mode: Entry logged locally", Toast.LENGTH_SHORT).show();
            loadPeriodHistory();
        }
    }

    private void saveMood() {
        String mood = getSelectedMoodType();
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        String email = tokenManager.getUserEmail();

        long localMoodId = email != null && !email.isEmpty() ? dbHelper.saveMoodWithId(email, mood, 3, today, false) : -1;

        try {
            JSONObject obj = new JSONObject();
            obj.put("moodType", mood);
            obj.put("intensity", 3);
            obj.put("loggedDate", today);
            if (localMoodId > 0) obj.put("clientRecordId", com.example.mahila.utils.ClientRecordIds.forRow(requireContext(), "moods", localMoodId));

            ApiClient.postRequest(requireContext(), ApiService.MOODS, obj, new ApiClient.ApiCallback<String>() {
                @Override public void onSuccess(String result) {
                    if (email != null && !email.isEmpty() && localMoodId > 0) dbHelper.markMoodSynced(localMoodId, email);
                    Toast.makeText(requireContext(), "Mood recorded and synced!", Toast.LENGTH_SHORT).show();
                }
                @Override public void onError(String message) {
                    Toast.makeText(requireContext(), "Offline Mode: Mood recorded locally", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Offline Mode: Mood recorded locally", Toast.LENGTH_SHORT).show();
        }
    }
}
