package com.example.mahila.utils;

import android.content.Context;
import android.provider.Settings;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Stable per-install IDs for rows synced to the backend. */
public final class ClientRecordIds {
    private static final String PREFS = "mahila_sync_ids";
    private static final String INSTALLATION_ID = "installation_id";

    private ClientRecordIds() {}

    public static String forRow(Context context, String table, long localId) {
        android.content.SharedPreferences prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        String mapped=prefs.getString("record:"+table+":"+localId,null);
        if(mapped!=null&&!mapped.isEmpty()) return mapped;
        String installationId = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
        if (installationId == null || installationId.isEmpty()) {
            android.content.SharedPreferences fallbackPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            installationId = fallbackPrefs.getString(INSTALLATION_ID, null);
            if (installationId == null) {
                installationId = UUID.randomUUID().toString();
                fallbackPrefs.edit().putString(INSTALLATION_ID, installationId).apply();
            }
        }
        String name = context.getPackageName() + ":" + installationId + ":" + table + ":" + localId;
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString();
    }

    public static void bindRow(Context context,String table,long localId,String remoteRecordId) {
        if(remoteRecordId==null||remoteRecordId.trim().isEmpty()) return;
        context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString("record:"+table+":"+localId,remoteRecordId).apply();
    }

    public static void bindServerId(Context context,String table,long localId,long serverId) {
        if(serverId>0) context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putLong("server:"+table+":"+localId,serverId).apply();
    }

    public static long serverIdForRow(Context context,String table,long localId) {
        return context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getLong("server:"+table+":"+localId,-1L);
    }
}
