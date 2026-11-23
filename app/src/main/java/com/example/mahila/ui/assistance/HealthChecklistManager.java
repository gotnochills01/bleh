package com.example.mahila.ui.assistance;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HealthChecklistManager {

    private static final String PREF_NAME = "mahila_health_checklist_prefs";
    private static final String AUTH_PREF_NAME = "mahila_auth_prefs";
    private final SharedPreferences prefs;
    private final String userEmail;

    public HealthChecklistManager(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences authPrefs = context.getSharedPreferences(AUTH_PREF_NAME, Context.MODE_PRIVATE);
        String email = authPrefs.getString("user_email", null);
        this.userEmail = email != null && !email.isEmpty() ? email : "guest_user";
    }

    private String getTodayDateKey() {
        String dateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        return userEmail + "_" + dateStr + "_";
    }

    public List<ChecklistItem> getChecklist() {
        List<ChecklistItem> list = new ArrayList<>();
        String prefix = getTodayDateKey();

        list.add(createItem(prefix, "water", "Drink enough water", "Hydrate with 8-10 glasses daily for energy & skin health.", "💧"));
        list.add(createItem(prefix, "nutrition", "Eat healthy and nutritious food", "Include iron-rich foods, green leafy veggies & proteins.", "🥗"));
        list.add(createItem(prefix, "hygiene", "Maintain personal hygiene", "Daily personal care & regular sanitary hygiene.", "🧼"));
        list.add(createItem(prefix, "exercise", "Exercise or walk regularly", "30 mins of walking, yoga, or stretching.", "🧘‍♀️"));
        list.add(createItem(prefix, "sleep", "Get adequate sleep", "Aim for 7-8 hours of restful, restorative sleep.", "😴"));
        list.add(createItem(prefix, "menstrual", "Track menstrual health", "Log cycle dates, flow, and symptoms in tracker.", "🌸"));
        list.add(createItem(prefix, "checkup", "Schedule regular health checkups", "Annual exams, Pap tests & routine blood tests.", "🩺"));
        list.add(createItem(prefix, "medicine", "Take prescribed medicines on time", "Take daily vitamins, iron supplements or meds.", "💊"));

        return list;
    }

    private ChecklistItem createItem(String prefix, String key, String title, String subtitle, String emoji) {
        boolean completed = prefs.getBoolean(prefix + key, false);
        return new ChecklistItem(key, title, subtitle, emoji, completed);
    }

    public void setItemCompleted(String itemKey, boolean isCompleted) {
        String key = getTodayDateKey() + itemKey;
        prefs.edit().putBoolean(key, isCompleted).apply();
    }

    public void resetDailyChecklist() {
        String prefix = getTodayDateKey();
        prefs.edit()
                .putBoolean(prefix + "water", false)
                .putBoolean(prefix + "nutrition", false)
                .putBoolean(prefix + "hygiene", false)
                .putBoolean(prefix + "exercise", false)
                .putBoolean(prefix + "sleep", false)
                .putBoolean(prefix + "menstrual", false)
                .putBoolean(prefix + "checkup", false)
                .putBoolean(prefix + "medicine", false)
                .apply();
    }

    public int getCompletedCount(List<ChecklistItem> items) {
        int count = 0;
        if (items != null) {
            for (ChecklistItem item : items) {
                if (item.isCompleted()) count++;
            }
        }
        return count;
    }

    public int getProgressPercentage(List<ChecklistItem> items) {
        if (items == null || items.isEmpty()) return 0;
        int completed = getCompletedCount(items);
        return (int) Math.round(((double) completed / items.size()) * 100);
    }
}
