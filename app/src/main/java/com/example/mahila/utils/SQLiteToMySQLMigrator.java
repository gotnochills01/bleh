package com.example.mahila.utils;

import android.content.Context;
import android.database.Cursor;

import com.example.mahila.DatabaseHelper;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SQLiteToMySQLMigrator {

    public interface MigrationCallback {
        void onSuccess();
        void onFailure(String error);
    }

    public static void checkAndMigrate(Context context, MigrationCallback callback) {
        TokenManager tokenManager = new TokenManager(context);

        DatabaseHelper dbHelper = new DatabaseHelper(context);
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) {
            if (callback != null) callback.onSuccess();
            return;
        }

        // AI chat calls this before every question. Avoid a migration request when the
        // authenticated account is already initialized and all local rows are synced.
        if (tokenManager.isMigrated() && !hasPendingRecords(dbHelper, email)) {
            if (callback != null) callback.onSuccess();
            return;
        }

        try {
            JSONObject payload = new JSONObject();
            java.util.Map<String, java.util.List<String>> pendingKeys = new java.util.HashMap<>();
            for (String table : new String[]{DatabaseHelper.TABLE_PERIODS, DatabaseHelper.TABLE_PERIOD_FLOW_LOGS, DatabaseHelper.TABLE_MOODS, DatabaseHelper.TABLE_CONTACTS, DatabaseHelper.TABLE_SYMPTOMS}) pendingKeys.put(table, new java.util.ArrayList<>());
            payload.put("email", email);
            // Initial import only; normal profile edits use the profile API and never overwrite newer server values.
            Cursor uCursor = tokenManager.isMigrated() ? null : dbHelper.getUser(email);
            if (uCursor != null && uCursor.moveToFirst()) {
                int nameCol = uCursor.getColumnIndex(DatabaseHelper.KEY_NAME);
                int ageCol = uCursor.getColumnIndex(DatabaseHelper.KEY_AGE);
                int dobCol = uCursor.getColumnIndex(DatabaseHelper.KEY_DATE_OF_BIRTH);
                int bloodCol = uCursor.getColumnIndex(DatabaseHelper.KEY_BLOOD_GROUP);
                int cityCol = uCursor.getColumnIndex(DatabaseHelper.KEY_CITY);
                int notesCol = uCursor.getColumnIndex(DatabaseHelper.KEY_EMERGENCY_NOTES);
                int weightCol = uCursor.getColumnIndex(DatabaseHelper.KEY_WEIGHT);
                int heightCol = uCursor.getColumnIndex(DatabaseHelper.KEY_HEIGHT);
                int conditionsCol = uCursor.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);

                if (nameCol >= 0 && !uCursor.isNull(nameCol)) payload.put("name", uCursor.getString(nameCol));
                if (ageCol >= 0 && !uCursor.isNull(ageCol)) payload.put("age", uCursor.getInt(ageCol));
                if (dobCol >= 0 && !uCursor.isNull(dobCol)) payload.put("dateOfBirth", uCursor.getString(dobCol));
                if (bloodCol >= 0 && !uCursor.isNull(bloodCol)) payload.put("bloodGroup", uCursor.getString(bloodCol));
                if (cityCol >= 0 && !uCursor.isNull(cityCol)) payload.put("city", uCursor.getString(cityCol));
                if (notesCol >= 0 && !uCursor.isNull(notesCol)) payload.put("emergencyMedicalNotes", uCursor.getString(notesCol));
                if (weightCol >= 0 && !uCursor.isNull(weightCol) && uCursor.getDouble(weightCol) > 0) payload.put("weightKg", uCursor.getDouble(weightCol));
                if (heightCol >= 0 && !uCursor.isNull(heightCol) && uCursor.getDouble(heightCol) > 0) payload.put("heightCm", uCursor.getDouble(heightCol));
                if (conditionsCol >= 0 && !uCursor.isNull(conditionsCol)) payload.put("diagnosedConditions", uCursor.getString(conditionsCol));
                uCursor.close();
            }
            if (uCursor != null) uCursor.close();

            // Extract Unsynced Periods
            JSONArray periodsArray = new JSONArray();
            JSONArray deletedPeriods = new JSONArray();
            Cursor pCursor = dbHelper.getUnsyncedPeriods(email);
            if (pCursor != null && pCursor.moveToFirst()) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                do {
                    int dateIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                    int endDateIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_END_DATE);
                    int flowIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_FLOW_LEVEL);
                    int painIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_PAIN_SCALE);
                    int clientIdIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_CLIENT_RECORD_ID);
                    int idIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_ID);
                    int deletedIdx = pCursor.getColumnIndex(DatabaseHelper.KEY_IS_DELETED);
                    String clientKey = clientIdIdx >= 0 ? pCursor.getString(clientIdIdx) : null;
                    if (idIdx >= 0 && clientKey != null) pendingKeys.get(DatabaseHelper.TABLE_PERIODS).add(clientKey);
                    if (deletedIdx >= 0 && pCursor.getInt(deletedIdx) == 1) {
                        if (clientKey != null) deletedPeriods.put(clientKey);
                        continue;
                    }

                    if (dateIdx >= 0) {
                        long dateMillis = pCursor.getLong(dateIdx);
                        String dateStr = sdf.format(new Date(dateMillis));
                        JSONObject pObj = new JSONObject();
                        pObj.put("startDate", dateStr);
                        if (endDateIdx >= 0 && !pCursor.isNull(endDateIdx)) pObj.put("endDate", sdf.format(new Date(pCursor.getLong(endDateIdx))));
                        pObj.put("flowLevel", flowIdx >= 0 && !pCursor.isNull(flowIdx) ? pCursor.getString(flowIdx) : "MEDIUM");
                        pObj.put("painScale", painIdx >= 0 && !pCursor.isNull(painIdx) ? pCursor.getInt(painIdx) : 3);
                        if (clientIdIdx >= 0 && !pCursor.isNull(clientIdIdx)) pObj.put("clientRecordId", pCursor.getString(clientIdIdx));
                        periodsArray.put(pObj);
                    }
                } while (pCursor.moveToNext());
                pCursor.close();
            }
            if (pCursor != null) pCursor.close();
            payload.put("periods", periodsArray);
            payload.put("deletedPeriodClientRecordIds", deletedPeriods);

            JSONArray flowLogs = new JSONArray();
            JSONArray deletedFlowLogs = new JSONArray();
            Cursor flowCursor = dbHelper.getUnsyncedPeriodFlowLogs(email);
            if (flowCursor != null && flowCursor.moveToFirst()) {
                do {
                    int dateIdx = flowCursor.getColumnIndex(DatabaseHelper.KEY_FLOW_LOG_DATE);
                    int flowIdx = flowCursor.getColumnIndex(DatabaseHelper.KEY_FLOW_LEVEL);
                    int clientIdx = flowCursor.getColumnIndex(DatabaseHelper.KEY_CLIENT_RECORD_ID);
                    int deletedIdx = flowCursor.getColumnIndex(DatabaseHelper.KEY_IS_DELETED);
                    String clientKey = clientIdx >= 0 ? flowCursor.getString(clientIdx) : null;
                    if (clientKey != null) pendingKeys.get(DatabaseHelper.TABLE_PERIOD_FLOW_LOGS).add(clientKey);
                    if (deletedIdx >= 0 && flowCursor.getInt(deletedIdx) == 1) {
                        if (clientKey != null) deletedFlowLogs.put(clientKey);
                        continue;
                    }
                    if (dateIdx >= 0 && flowIdx >= 0 && clientKey != null) {
                        JSONObject flow = new JSONObject();
                        flow.put("logDate", flowCursor.getString(dateIdx));
                        flow.put("flowLevel", flowCursor.getString(flowIdx));
                        flow.put("clientRecordId", clientKey);
                        flowLogs.put(flow);
                    }
                } while (flowCursor.moveToNext());
                flowCursor.close();
            }
            if (flowCursor != null) flowCursor.close();
            payload.put("periodFlowLogs", flowLogs);
            payload.put("deletedPeriodFlowClientRecordIds", deletedFlowLogs);

            // Extract Unsynced Symptoms
            JSONArray symptomsArray = new JSONArray();
            JSONArray deletedSymptoms = new JSONArray();
            Cursor sCursor = dbHelper.getUnsyncedSymptoms(email);
            if (sCursor != null && sCursor.moveToFirst()) {
                do {
                    int nameIdx = sCursor.getColumnIndex(DatabaseHelper.KEY_SYMPTOM);
                    int dateIdx = sCursor.getColumnIndex(DatabaseHelper.KEY_CREATED_AT);
                    int clientIdx = sCursor.getColumnIndex(DatabaseHelper.KEY_CLIENT_RECORD_ID);
                    int deletedIdx = sCursor.getColumnIndex(DatabaseHelper.KEY_IS_DELETED);
                    String clientKey = clientIdx >= 0 ? sCursor.getString(clientIdx) : null;
                    if (clientKey != null) pendingKeys.get(DatabaseHelper.TABLE_SYMPTOMS).add(clientKey);
                    if (deletedIdx >= 0 && sCursor.getInt(deletedIdx) == 1) { if (clientKey != null) deletedSymptoms.put(clientKey); continue; }
                    String name = nameIdx >= 0 ? sCursor.getString(nameIdx) : "Cramps";
                    String date = dateIdx >= 0 ? sCursor.getString(dateIdx) : new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
                    JSONObject sObj = new JSONObject();
                    sObj.put("symptomName", name);
                    int severityIdx = sCursor.getColumnIndex(DatabaseHelper.KEY_SEVERITY);
                    sObj.put("severity", severityIdx >= 0 && !sCursor.isNull(severityIdx) ? sCursor.getString(severityIdx) : "MODERATE");
                    sObj.put("loggedDate", date);
                    if (clientKey != null) sObj.put("clientRecordId", clientKey);
                    symptomsArray.put(sObj);
                } while (sCursor.moveToNext());
                sCursor.close();
            }
            if (sCursor != null) sCursor.close();
            payload.put("symptoms", symptomsArray);
            payload.put("deletedSymptomClientRecordIds", deletedSymptoms);

            // Extract Unsynced Contacts
            JSONArray contactsArray = new JSONArray();
            JSONArray deletedContacts = new JSONArray();
            Cursor cCursor = dbHelper.getUnsyncedContacts(email);
            if (cCursor != null && cCursor.moveToFirst()) {
                do {
                    int nameIdx = cCursor.getColumnIndex(DatabaseHelper.KEY_CONTACT_NAME);
                    int phoneIdx = cCursor.getColumnIndex(DatabaseHelper.KEY_CONTACT_PHONE);
                    int clientIdx = cCursor.getColumnIndex(DatabaseHelper.KEY_CLIENT_RECORD_ID);
                    int deletedIdx = cCursor.getColumnIndex(DatabaseHelper.KEY_IS_DELETED);
                    String clientKey = clientIdx >= 0 ? cCursor.getString(clientIdx) : null;
                    if (clientKey != null) pendingKeys.get(DatabaseHelper.TABLE_CONTACTS).add(clientKey);
                    if (deletedIdx >= 0 && cCursor.getInt(deletedIdx) == 1) { if (clientKey != null) deletedContacts.put(clientKey); continue; }
                    String name = nameIdx >= 0 ? cCursor.getString(nameIdx) : "Contact";
                    String phone = phoneIdx >= 0 ? cCursor.getString(phoneIdx) : "";
                    JSONObject cObj = new JSONObject();
                    cObj.put("contactName", name);
                    cObj.put("phoneNumber", phone);
                    cObj.put("category", "OTHER");
                    cObj.put("isFavorite", false);
                    if (clientKey != null) cObj.put("clientRecordId", clientKey);
                    contactsArray.put(cObj);
                } while (cCursor.moveToNext());
                cCursor.close();
            }
            payload.put("contacts", contactsArray);
            payload.put("deletedContactClientRecordIds", deletedContacts);

            // Extract Unsynced Moods
            JSONArray moodsArray = new JSONArray();
            JSONArray deletedMoods = new JSONArray();
            Cursor mCursor = dbHelper.getUnsyncedMoods(email);
            if (mCursor != null && mCursor.moveToFirst()) {
                do {
                    int moodIdx = mCursor.getColumnIndex(DatabaseHelper.KEY_MOOD_TYPE);
                    int intensityIdx = mCursor.getColumnIndex(DatabaseHelper.KEY_INTENSITY);
                    int dateIdx = mCursor.getColumnIndex(DatabaseHelper.KEY_LOGGED_DATE);
                    int clientIdIdx = mCursor.getColumnIndex(DatabaseHelper.KEY_CLIENT_RECORD_ID);
                    int deletedIdx = mCursor.getColumnIndex(DatabaseHelper.KEY_IS_DELETED);
                    String clientKey = clientIdIdx >= 0 ? mCursor.getString(clientIdIdx) : null;
                    if (clientKey != null) pendingKeys.get(DatabaseHelper.TABLE_MOODS).add(clientKey);
                    if (deletedIdx >= 0 && mCursor.getInt(deletedIdx) == 1) { if (clientKey != null) deletedMoods.put(clientKey); continue; }

                    String moodType = moodIdx >= 0 && !mCursor.isNull(moodIdx) ? mCursor.getString(moodIdx) : "HAPPY";
                    int intensity = intensityIdx >= 0 && !mCursor.isNull(intensityIdx) ? mCursor.getInt(intensityIdx) : 3;
                    String dateStr = dateIdx >= 0 && !mCursor.isNull(dateIdx) ? mCursor.getString(dateIdx) : new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());

                    JSONObject mObj = new JSONObject();
                    mObj.put("moodType", moodType);
                    mObj.put("intensity", intensity);
                    mObj.put("loggedDate", dateStr);
                    if (clientIdIdx >= 0 && !mCursor.isNull(clientIdIdx)) mObj.put("clientRecordId", mCursor.getString(clientIdIdx));
                    moodsArray.put(mObj);
                } while (mCursor.moveToNext());
                mCursor.close();
            }
            payload.put("moods", moodsArray);
            payload.put("deletedMoodClientRecordIds", deletedMoods);

            ApiClient.postRequest(context, ApiService.MIGRATION_SYNC, payload, new ApiClient.ApiCallback<String>() {
                @Override
                public void onSuccess(String result) {
                    tokenManager.setMigrated(true);
                    for (String table : pendingKeys.keySet()) for (String key : pendingKeys.get(table)) dbHelper.markClientRecordSynced(table, email, key);
                    if (callback != null) callback.onSuccess();
                }

                @Override
                public void onError(String message) {
                    if (callback != null) callback.onFailure(message);
                }
            });

        } catch (Exception e) {
            if (callback != null) callback.onFailure(e.getMessage());
        }
    }

    private static boolean hasPendingRecords(DatabaseHelper dbHelper, String email) {
        Cursor[] pending = new Cursor[5];
        try {
            pending[0] = dbHelper.getUnsyncedPeriods(email);
            pending[1] = dbHelper.getUnsyncedPeriodFlowLogs(email);
            pending[2] = dbHelper.getUnsyncedMoods(email);
            pending[3] = dbHelper.getUnsyncedContacts(email);
            pending[4] = dbHelper.getUnsyncedSymptoms(email);
            for (Cursor cursor : pending) {
                if (cursor != null && cursor.getCount() > 0) return true;
            }
            return false;
        } catch (Exception ignored) {
            // Fail open: the migration below reports a useful error if the table cannot be read.
            return true;
        } finally {
            for (Cursor cursor : pending) {
                if (cursor != null) cursor.close();
            }
        }
    }
}
