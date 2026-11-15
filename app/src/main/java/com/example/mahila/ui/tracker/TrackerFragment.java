package com.example.mahila.ui.tracker;

import android.database.Cursor;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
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
import com.example.mahila.utils.PeriodDateRules;
import com.example.mahila.utils.SQLiteToMySQLMigrator;
import com.example.mahila.utils.RemoteHistorySync;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputLayout;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Calendar;
import java.util.Locale;

public class TrackerFragment extends Fragment {

    private EditText etPeriodDate;
    private MaterialButtonToggleGroup cgFlowLevel;
    private MaterialButtonToggleGroup cgMoodType;
    private Slider sliderPainScale;
    private TextView tvPainLabel;
    private TextView tvEmptyPeriodHistory;
    private TextView tvPeriodHistorySummary;
    private LinearLayout containerPeriodHistory;
    private LinearLayout containerDailyFlowHistory;
    private CalendarView periodCalendar;
    private MaterialButtonToggleGroup dailyFlowGroup;
    private TextView tvSelectedFlowDate;
    private String selectedCalendarDate;

    private TokenManager tokenManager;
    private DatabaseHelper dbHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_tracker, container, false);

        tokenManager = new TokenManager(requireContext());
        dbHelper = new DatabaseHelper(requireContext());

        etPeriodDate           = root.findViewById(R.id.et_period_date);
        cgFlowLevel            = root.findViewById(R.id.cg_flow_level);
        cgMoodType             = root.findViewById(R.id.cg_mood_type);
        enableSingleSelection(cgFlowLevel, R.id.chip_flow_medium);
        enableSingleSelection(cgMoodType, R.id.chip_mood_happy);
        sliderPainScale        = root.findViewById(R.id.sb_pain_scale);
        tvPainLabel            = root.findViewById(R.id.tv_pain_label);
        tvEmptyPeriodHistory   = root.findViewById(R.id.tv_empty_period_history);
        tvPeriodHistorySummary = root.findViewById(R.id.tv_period_history_summary);
        containerPeriodHistory = root.findViewById(R.id.container_period_history);
        containerDailyFlowHistory = root.findViewById(R.id.container_daily_flow_history);
        periodCalendar = root.findViewById(R.id.period_calendar);
        dailyFlowGroup = root.findViewById(R.id.tg_daily_flow);
        tvSelectedFlowDate = root.findViewById(R.id.tv_selected_flow_date);

        Calendar todayCalendar = Calendar.getInstance();
        selectedCalendarDate = isoDate(todayCalendar.getTimeInMillis());
        if (periodCalendar != null) periodCalendar.setOnDateChangeListener((view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.clear(); selected.set(year, month, day);
            selectedCalendarDate = isoDate(selected.getTimeInMillis());
            if (PeriodDateRules.parseStartDate(selectedCalendarDate) > 0 && etPeriodDate != null) {
                etPeriodDate.setText(selectedCalendarDate);
            }
            updateSelectedFlowDate();
        });
        enableSingleSelection(dailyFlowGroup, R.id.btn_daily_flow_medium);
        View saveDailyFlow = root.findViewById(R.id.btn_save_daily_flow);
        if (saveDailyFlow != null) saveDailyFlow.setOnClickListener(v -> saveDailyFlow());

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        if (etPeriodDate != null) etPeriodDate.setText(today);
        android.widget.EditText periodEnd = root.findViewById(R.id.et_period_end_date);
        if (periodEnd != null) periodEnd.setOnClickListener(v -> showEndDatePicker(periodEnd));
        if (etPeriodDate != null) etPeriodDate.setOnClickListener(v -> showPeriodDatePicker());
        TextInputLayout periodDateLayout = root.findViewById(R.id.til_period_date);
        if (periodDateLayout != null) periodDateLayout.setEndIconOnClickListener(v -> showPeriodDatePicker());

        if (sliderPainScale != null && tvPainLabel != null) {
            sliderPainScale.addOnChangeListener((slider, value, fromUser) ->
                    tvPainLabel.setText("Pain Scale: " + (int) value + " / 10"));
        }

        View btnSavePeriod = root.findViewById(R.id.btn_save_period);
        if (btnSavePeriod != null) btnSavePeriod.setOnClickListener(v -> savePeriod());

        View btnSaveMood = root.findViewById(R.id.btn_save_mood);
        if (btnSaveMood != null) btnSaveMood.setOnClickListener(v -> saveMood());

        loadPeriodHistory();
        updateSelectedFlowDate();

        return root;
    }

    private String getSelectedFlowLevel() {
        if (cgFlowLevel == null) return "MEDIUM";
        int id = cgFlowLevel.getCheckedButtonId();
        if (id == R.id.chip_flow_light) return "LIGHT";
        if (id == R.id.chip_flow_heavy) return "HEAVY";
        if (id == R.id.chip_flow_spotting) return "SPOTTING";
        return "MEDIUM";
    }

    private void enableSingleSelection(MaterialButtonToggleGroup group, int selectedId) {
        if (group == null) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof MaterialButton) ((MaterialButton) child).setCheckable(true);
        }
        group.check(selectedId);
    }

    private String getSelectedMoodType() {
        if (cgMoodType == null) return "HAPPY";
        int id = cgMoodType.getCheckedButtonId();
        if (id == R.id.chip_mood_calm) return "CALM";
        if (id == R.id.chip_mood_sad) return "SAD";
        if (id == R.id.chip_mood_anxious) return "ANXIOUS";
        if (id == R.id.chip_mood_angry) return "ANGRY";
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
                if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.GONE);
                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());

                int idCol = cursor.getColumnIndex(DatabaseHelper.KEY_ID);
                int dateCol = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                int flowCol = cursor.getColumnIndex(DatabaseHelper.KEY_FLOW_LEVEL);
                int painCol = cursor.getColumnIndex(DatabaseHelper.KEY_PAIN_SCALE);

                Long newerStart = null;
                double totalDuration = 0;
                int completeDurations = 0;
                int shortestCycle = Integer.MAX_VALUE, longestCycle = 0;
                long cycleTotal = 0;
                int cycleCount = 0;
                do {
                    final long recordId = idCol >= 0 ? cursor.getLong(idCol) : -1;
                    long ts = dateCol >= 0 ? cursor.getLong(dateCol) : 0;
                    int endCol = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                    Long endTs = endCol >= 0 && !cursor.isNull(endCol) ? cursor.getLong(endCol) : null;
                    String flow = flowCol >= 0 && !cursor.isNull(flowCol) ? cursor.getString(flowCol) : "MEDIUM";
                    int pain = painCol >= 0 ? cursor.getInt(painCol) : 0;

                    CardView card = new CardView(requireContext());
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    params.setMargins(0, 0, 0, 8);
                    card.setLayoutParams(params);
                    card.setRadius(16f);
                    card.setCardElevation(1f);
                    card.setCardBackgroundColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainerLow));
                    card.setContentPadding(12, 10, 12, 10);

                    LinearLayout itemLayout = new LinearLayout(requireContext());
                    itemLayout.setOrientation(LinearLayout.HORIZONTAL);
                    itemLayout.setGravity(android.view.Gravity.CENTER_VERTICAL);

                    TextView tvInfo = new TextView(requireContext());
                    tvInfo.setTextSize(13f);
                    tvInfo.setMaxLines(2);
                    String duration = endTs == null ? "Duration incomplete"
                            : endTs < ts ? "End date needs review"
                            : "Period " + (dateOnlyDaysBetween(ts, endTs) + 1) + " days";
                    int interval = newerStart == null ? -1 : dateOnlyDaysBetween(ts, newerStart);
                    tvInfo.setText(sdf.format(new Date(ts)) + (endTs == null ? "" : " – " + sdf.format(new Date(endTs)))
                            + " · " + duration + (interval > 0 ? " · Cycle " + interval + " days" : "")
                            + "\nStart-day flow: " + (flow == null ? "Medium" : flow.toLowerCase(Locale.getDefault()))
                            + " · Pain " + pain + "/10");
                    if (endTs != null && endTs >= ts) { totalDuration += dateOnlyDaysBetween(ts, endTs) + 1; completeDurations++; }
                    if (interval > 0) { shortestCycle = Math.min(shortestCycle, interval); longestCycle = Math.max(longestCycle, interval); cycleTotal += interval; cycleCount++; }
                    tvInfo.setTextColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorOnSurface));
                    itemLayout.addView(tvInfo, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                    MaterialButton btnDelete = new MaterialButton(requireContext());
                    btnDelete.setText("Delete");
                    btnDelete.setTextSize(12f);
                    btnDelete.setCornerRadius(10);
                    btnDelete.setMinHeight(36);
                    btnDelete.setInsetTop(0);
                    btnDelete.setInsetBottom(0);

                    MaterialButton btnEdit = new MaterialButton(requireContext());
                    btnEdit.setText("Edit");
                    btnEdit.setTextSize(12f);
                    btnEdit.setCornerRadius(10);
                    btnEdit.setMinHeight(36);
                    btnEdit.setInsetTop(0);
                    btnEdit.setInsetBottom(0);
                    btnEdit.setOnClickListener(v -> editPeriodDate(recordId, email, ts, endTs, flow, pain));
                    LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    actionParams.setMargins(4, 0, 0, 0);
                    btnEdit.setLayoutParams(actionParams);
                    btnDelete.setLayoutParams(actionParams);

                    btnDelete.setOnClickListener(v -> {
                        if (recordId > 0) {
                            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                    .setTitle("Delete period entry?")
                                    .setMessage("This saved period start and its flow and pain details will be removed.")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Delete", (dialog, which) -> {
                                        if (dbHelper.deletePeriod(recordId, email)) {
                                            Toast.makeText(requireContext(), "Period entry deleted", Toast.LENGTH_SHORT).show();
                                            ReminderScheduler.schedulePeriodReminder(requireContext(), email, 2);
                                            ReminderScheduler.scheduleOvulationReminder(requireContext(), email);
                                            loadPeriodHistory();
                                            syncPending();
                                        } else Toast.makeText(requireContext(), "Unable to delete this entry.", Toast.LENGTH_SHORT).show();
                                    }).show();
                        }
                    });

                    itemLayout.addView(btnDelete);
                    itemLayout.addView(btnEdit);
                    card.addView(itemLayout);

                    containerPeriodHistory.addView(card);
                    newerStart = ts;
                } while (cursor.moveToNext());
                if (tvPeriodHistorySummary != null) {
                    if (cycleCount == 0) tvPeriodHistorySummary.setText("Cycle comparisons need at least two distinct recorded starts.");
                    else tvPeriodHistorySummary.setText(String.format(Locale.getDefault(),
                            "Observed cycle average: %.1f days · shortest %d · longest %d · variability %d days. Average period duration: %s",
                            cycleTotal / (double) cycleCount, shortestCycle, longestCycle, longestCycle - shortestCycle,
                            completeDurations == 0 ? "not available until start and end dates are recorded"
                                    : String.format(Locale.getDefault(), "%.1f days (%d complete periods)", totalDuration / completeDurations, completeDurations)));
                }
            } else {
                if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.VISIBLE);
                if (tvPeriodHistorySummary != null) tvPeriodHistorySummary.setText("No history to compare yet.");
            }
        } catch (Exception e) {
            if (tvEmptyPeriodHistory != null) tvEmptyPeriodHistory.setVisibility(View.VISIBLE);
        }
        loadDailyFlowHistory();
    }

    private void savePeriod() {
        String dateStr = etPeriodDate != null ? etPeriodDate.getText().toString().trim() : "";
        String endDateStr = rootEndDateText();
        String flow = getSelectedFlowLevel();
        int pain = sliderPainScale != null ? (int) sliderPainScale.getValue() : 0;
        String email = tokenManager.getUserEmail();
        if (email == null || email.trim().isEmpty()) { Toast.makeText(requireContext(), "Please sign in to log a period.", Toast.LENGTH_SHORT).show(); return; }
        long periodMillis = PeriodDateRules.parseStartDate(dateStr);
        if (periodMillis <= 0) { Toast.makeText(requireContext(), "Enter a valid start date that is not in the future (yyyy-MM-dd).", Toast.LENGTH_SHORT).show(); return; }
        Long endMillis = null;
        if (!endDateStr.isEmpty()) {
            long parsedEnd = PeriodDateRules.parseStartDate(endDateStr);
            if (parsedEnd <= 0 || parsedEnd < periodMillis) { Toast.makeText(requireContext(), "End date must be on or after the start date and not in the future.", Toast.LENGTH_SHORT).show(); return; }
            endMillis = parsedEnd;
        }
        if (dbHelper.hasPeriodOverlap(email, periodMillis, endMillis, -1)) {
            Toast.makeText(requireContext(), "This period overlaps another completed period entry. Review the dates first.", Toast.LENGTH_SHORT).show(); return;
        }
        if (!dbHelper.savePeriod(email, periodMillis, endMillis, flow, pain, false)) {
            String message = dbHelper.hasPeriodOnDate(email, periodMillis, -1) ? "A period start is already logged for this date." : "Unable to save this period entry.";
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show(); return;
        }
        ReminderScheduler.schedulePeriodReminder(requireContext(), email, 2);
        ReminderScheduler.scheduleOvulationReminder(requireContext(), email);
        loadPeriodHistory();
        if (etPeriodDate != null) etPeriodDate.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
        android.widget.EditText endInput = getView() == null ? null : getView().findViewById(R.id.et_period_end_date);
        if (endInput != null) endInput.setText("");
        Toast.makeText(requireContext(), "Period entry saved on this device.", Toast.LENGTH_SHORT).show();
        syncPending();
    }

    private void showPeriodDatePicker() {
        Calendar selected = Calendar.getInstance();
        String current = etPeriodDate == null ? "" : etPeriodDate.getText().toString().trim();
        long parsed = PeriodDateRules.parseStartDate(current);
        if (parsed > 0) selected.setTimeInMillis(parsed);
        DatePickerDialog dialog = new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
            Calendar date = Calendar.getInstance();
            date.clear();
            date.set(year, month, day);
            String selectedDate = isoDate(date.getTimeInMillis());
            etPeriodDate.setText(selectedDate);
            selectedCalendarDate = selectedDate;
            if (periodCalendar != null) periodCalendar.setDate(date.getTimeInMillis(), true, true);
            updateSelectedFlowDate();
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void showEndDatePicker(android.widget.EditText input) {
        Calendar selected = Calendar.getInstance();
        long parsed = PeriodDateRules.parseStartDate(input.getText().toString().trim());
        if (parsed > 0) selected.setTimeInMillis(parsed);
        DatePickerDialog dialog = new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
            Calendar date = Calendar.getInstance(); date.clear(); date.set(year, month, day);
            input.setText(isoDate(date.getTimeInMillis()));
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void editPeriodDate(long id, String email, long currentMillis, Long currentEndMillis, String flow, int pain) {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 12, 40, 0);
        EditText startInput = new EditText(requireContext());
        startInput.setHint("Start date (yyyy-MM-dd)"); startInput.setInputType(android.text.InputType.TYPE_CLASS_DATETIME | android.text.InputType.TYPE_DATETIME_VARIATION_DATE);
        startInput.setText(isoDate(currentMillis)); form.addView(startInput);
        EditText endInput = new EditText(requireContext());
        endInput.setHint("End date (optional, yyyy-MM-dd)"); endInput.setInputType(android.text.InputType.TYPE_CLASS_DATETIME | android.text.InputType.TYPE_DATETIME_VARIATION_DATE);
        if (currentEndMillis != null) endInput.setText(isoDate(currentEndMillis)); form.addView(endInput);
        MaterialButtonToggleGroup flowGroup = new MaterialButtonToggleGroup(requireContext());
        flowGroup.setSingleSelection(true); flowGroup.setSelectionRequired(true);
        int[] flowIds = {View.generateViewId(), View.generateViewId(), View.generateViewId(), View.generateViewId()};
        String[] flows = {"LIGHT", "MEDIUM", "HEAVY", "SPOTTING"};
        for (int i = 0; i < flows.length; i++) {
            MaterialButton button = new MaterialButton(requireContext()); button.setId(flowIds[i]);
            button.setText(flows[i].substring(0, 1) + flows[i].substring(1).toLowerCase(Locale.ROOT));
            flowGroup.addView(button, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (flow.equalsIgnoreCase(flows[i])) flowGroup.check(flowIds[i]);
        }
        form.addView(flowGroup);
        com.google.android.material.slider.Slider painSlider = new com.google.android.material.slider.Slider(requireContext());
        painSlider.setValueFrom(0); painSlider.setValueTo(10); painSlider.setStepSize(1); painSlider.setValue(Math.max(0, Math.min(10, pain)));
        form.addView(painSlider);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Edit period entry").setView(form)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", (dialog, which) -> {
                    long updatedStart = PeriodDateRules.parseStartDate(startInput.getText().toString().trim());
                    String endText = endInput.getText().toString().trim();
                    if (currentEndMillis != null && endText.isEmpty()) {
                        Toast.makeText(requireContext(), "A saved end date cannot be cleared during edit. Delete the entry if it is incorrect.", Toast.LENGTH_LONG).show(); return;
                    }
                    Long updatedEnd = endText.isEmpty() ? null : PeriodDateRules.parseStartDate(endText);
                    if (updatedStart <= 0 || (!endText.isEmpty() && (updatedEnd == null || updatedEnd < updatedStart))) {
                        Toast.makeText(requireContext(), "Enter valid dates. End must be on or after start.", Toast.LENGTH_SHORT).show(); return;
                    }
                    if (dbHelper.hasPeriodOverlap(email, updatedStart, updatedEnd, id)) {
                        Toast.makeText(requireContext(), "The edited period would overlap another recorded period.", Toast.LENGTH_SHORT).show(); return;
                    }
                    int selected = flowGroup.getCheckedButtonId();
                    String updatedFlow = "MEDIUM";
                    for (int i = 0; i < flowIds.length; i++) if (selected == flowIds[i]) updatedFlow = flows[i];
                    if (!dbHelper.updatePeriod(id, email, updatedStart, updatedEnd, updatedFlow, (int) painSlider.getValue())) {
                        Toast.makeText(requireContext(), "Unable to update this period entry.", Toast.LENGTH_SHORT).show(); return;
                    }
                    loadPeriodHistory();
                    ReminderScheduler.schedulePeriodReminder(requireContext(), email, 2);
                    ReminderScheduler.scheduleOvulationReminder(requireContext(), email);
                    syncPending();
                    Toast.makeText(requireContext(), "Period entry updated.", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private String rootEndDateText() {
        android.widget.EditText input = getView() == null ? null : getView().findViewById(R.id.et_period_end_date);
        return input == null ? "" : input.getText().toString().trim();
    }

    private String isoDate(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(millis));
    }

    private int dateOnlyDaysBetween(long startMillis, long endMillis) {
        Calendar start = Calendar.getInstance(); start.setTimeInMillis(startMillis);
        Calendar end = Calendar.getInstance(); end.setTimeInMillis(endMillis);
        Calendar utcStart = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utcStart.clear(); utcStart.set(start.get(Calendar.YEAR), start.get(Calendar.MONTH), start.get(Calendar.DAY_OF_MONTH));
        Calendar utcEnd = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utcEnd.clear(); utcEnd.set(end.get(Calendar.YEAR), end.get(Calendar.MONTH), end.get(Calendar.DAY_OF_MONTH));
        return (int) java.util.concurrent.TimeUnit.MILLISECONDS.toDays(utcEnd.getTimeInMillis() - utcStart.getTimeInMillis());
    }

    private void updateSelectedFlowDate() {
        if (tvSelectedFlowDate != null) tvSelectedFlowDate.setText("Selected: " + selectedCalendarDate
                + (PeriodDateRules.parseStartDate(selectedCalendarDate) == 0 ? " · future dates are view-only" : ""));
        if (dailyFlowGroup != null) dailyFlowGroup.setEnabled(PeriodDateRules.parseStartDate(selectedCalendarDate) > 0);
        View save = getView() == null ? null : getView().findViewById(R.id.btn_save_daily_flow);
        if (save != null) save.setEnabled(PeriodDateRules.parseStartDate(selectedCalendarDate) > 0);
        if (dailyFlowGroup != null && PeriodDateRules.parseStartDate(selectedCalendarDate) > 0) {
            String email = tokenManager.getUserEmail();
            try (Cursor c = dbHelper.getPeriodFlowLogsForDateRange(email, selectedCalendarDate, selectedCalendarDate)) {
                if (c != null && c.moveToFirst()) {
                    String flow = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.KEY_FLOW_LEVEL));
                    dailyFlowGroup.check("LIGHT".equals(flow) ? R.id.btn_daily_flow_light
                            : "HEAVY".equals(flow) ? R.id.btn_daily_flow_heavy : R.id.btn_daily_flow_medium);
                } else dailyFlowGroup.check(R.id.btn_daily_flow_medium);
            }
        }
    }

    private void saveDailyFlow() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) { Toast.makeText(requireContext(), "Please sign in to log flow.", Toast.LENGTH_SHORT).show(); return; }
        if (PeriodDateRules.parseStartDate(selectedCalendarDate) <= 0) { Toast.makeText(requireContext(), "Choose today or an earlier date.", Toast.LENGTH_SHORT).show(); return; }
        int id = dailyFlowGroup.getCheckedButtonId();
        String flow = id == R.id.btn_daily_flow_light ? "LIGHT" : id == R.id.btn_daily_flow_heavy ? "HEAVY" : "MEDIUM";
        if (!dbHelper.saveOrUpdatePeriodFlow(email, selectedCalendarDate, flow)) {
            Toast.makeText(requireContext(), "Daily flow could not be saved.", Toast.LENGTH_SHORT).show(); return;
        }
        loadDailyFlowHistory();
        syncPending();
        Toast.makeText(requireContext(), "Daily flow saved.", Toast.LENGTH_SHORT).show();
    }

    private void loadDailyFlowHistory() {
        if (containerDailyFlowHistory == null || dbHelper == null || tokenManager == null) return;
        containerDailyFlowHistory.removeAllViews();
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) return;
        try (Cursor c = dbHelper.getPeriodFlowLogs(email)) {
            if (c == null || !c.moveToFirst()) return;
            do {
                long id = c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.KEY_ID));
                String date = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.KEY_FLOW_LOG_DATE));
                String flow = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.KEY_FLOW_LEVEL));
                TextView row = new TextView(requireContext());
                row.setText(date + " · " + flow.toLowerCase(Locale.ROOT) + " flow");
                row.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurface));
                row.setPadding(8, 8, 8, 8);
                row.setOnClickListener(v -> {
                    Calendar cdate = Calendar.getInstance();
                    try { cdate.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)); } catch (Exception ignored) { return; }
                    if (periodCalendar != null) periodCalendar.setDate(cdate.getTimeInMillis(), true, true);
                    selectedCalendarDate = date;
                    updateSelectedFlowDate();
                });
                LinearLayout entry = new LinearLayout(requireContext());
                entry.setGravity(android.view.Gravity.CENTER_VERTICAL);
                entry.addView(row, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                MaterialButton delete = new MaterialButton(requireContext());
                delete.setText("Delete"); delete.setMinHeight(36); delete.setInsetTop(0); delete.setInsetBottom(0);
                delete.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Delete daily flow log?")
                        .setNegativeButton("Cancel", null).setPositiveButton("Delete", (d, which) -> {
                            if (dbHelper.deletePeriodFlowLog(id, email)) { loadDailyFlowHistory(); syncPending(); }
                        }).show());
                entry.addView(delete);
                containerDailyFlowHistory.addView(entry);
            } while (c.moveToNext());
        }
        updateSelectedFlowDate();
    }
    private void saveMood() {
        String mood = getSelectedMoodType();
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        String email = tokenManager.getUserEmail();

        if (email == null || email.isEmpty()) { Toast.makeText(requireContext(), "Please sign in to record a mood.", Toast.LENGTH_SHORT).show(); return; }
        long localMoodId = dbHelper.saveMoodWithId(email, mood, 3, today, false);
        if (localMoodId <= 0) { Toast.makeText(requireContext(), "Mood could not be saved on this device.", Toast.LENGTH_SHORT).show(); return; }

        syncPending();
    }

    private void syncPending() {
        if (!isAdded()) return;
        SQLiteToMySQLMigrator.checkAndMigrate(requireContext(), new SQLiteToMySQLMigrator.MigrationCallback() {
            @Override public void onSuccess() { RemoteHistorySync.retrieve(requireContext(), null); }
            @Override public void onFailure(String error) { }
        });
    }
}
