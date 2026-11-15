package com.example.mahila.utils;

import android.content.Context;
import com.example.mahila.DatabaseHelper;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** Downloads the authenticated account's server history and merges only into clean local rows. */
public final class RemoteHistorySync {
    private RemoteHistorySync() {}
    public interface Callback { void onComplete(); }

    public static void retrieve(Context context, Callback callback) {
        String email = new TokenManager(context).getUserEmail();
        if (email == null || email.isEmpty()) { if (callback != null) callback.onComplete(); return; }
        DatabaseHelper db = new DatabaseHelper(context.getApplicationContext());
        String[] endpoints = {ApiService.PERIODS, ApiService.PERIOD_FLOW_LOGS, ApiService.MOODS, ApiService.CONTACTS, ApiService.SYMPTOMS};
        AtomicInteger remaining = new AtomicInteger(endpoints.length);
        for (String endpoint : endpoints) ApiClient.getRequest(context, endpoint, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try { merge(endpoint, new JSONArray(response), email, db); } catch (Exception ignored) { }
                finish();
            }
            @Override public void onError(String error) { finish(); }
            private void finish() { if (remaining.decrementAndGet() == 0 && callback != null) callback.onComplete(); }
        });
    }

    private static void merge(String endpoint, JSONArray rows, String email, DatabaseHelper db) throws Exception {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String key = row.optString("clientRecordId", "");
            if (key.isEmpty() || "null".equals(key)) key = "server-" + endpoint.substring(endpoint.lastIndexOf('/') + 1) + "-" + row.optLong("id");
            if (endpoint.equals(ApiService.PERIODS)) {
                Date date = dateFormat.parse(row.getString("startDate"));
                String endDateText = row.optString("endDate", "");
                Date endDate = endDateText.isEmpty() || "null".equals(endDateText) ? null : dateFormat.parse(endDateText);
                if (date != null) db.mergeRemotePeriod(email, key, date.getTime(), endDate == null ? null : endDate.getTime(), row.optString("flowLevel", "MEDIUM"), row.optInt("painScale", 0));
            } else if (endpoint.equals(ApiService.PERIOD_FLOW_LOGS)) {
                db.mergeRemotePeriodFlow(email, key, row.optString("logDate", ""), row.optString("flowLevel", "MEDIUM"));
            } else if (endpoint.equals(ApiService.MOODS)) {
                db.mergeRemoteMood(email, key, row.optString("moodType", "CALM"), row.optInt("intensity", 3), row.optString("loggedDate", ""));
            } else if (endpoint.equals(ApiService.CONTACTS)) {
                db.mergeRemoteContact(email, key, row.optString("contactName", ""), row.optString("phoneNumber", ""));
            } else if (endpoint.equals(ApiService.SYMPTOMS)) {
                db.mergeRemoteSymptom(email, key, row.optString("symptomName", ""), row.optString("severity", "MODERATE"), row.optString("loggedDate", ""));
            }
        }
    }
}
