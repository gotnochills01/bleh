package com.example.mahila.notifications;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.UUID;

/** Durable retry queue; server event IDs make retries idempotent. */
public final class NotificationHistorySync {
    private static final String PREFS="mahila_notification_sync";
    private static final String KEY="pending_events";
    private NotificationHistorySync() {}
    public static void enqueue(Context context, JSONObject event) {
        String owner=new TokenManager(context).getUserEmail();if(owner==null||owner.isEmpty()||new TokenManager(context).getToken()==null)return;
        try { event.put("_ownerEmail",owner); } catch(Exception ignored) { }
        if(!event.has("clientEventId")) try { event.put("clientEventId",UUID.randomUUID().toString()); } catch(Exception ignored) {}
        synchronized(NotificationHistorySync.class){SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);JSONArray old;try{old=new JSONArray(p.getString(KEY,"[]"));}catch(Exception e){old=new JSONArray();}old.put(event);p.edit().putString(KEY,old.toString()).apply();}
        flush(context,()->{});
    }
    public static void flush(Context context,Runnable finished){
        final Context app=context.getApplicationContext();JSONArray queue;
        synchronized(NotificationHistorySync.class){try{queue=new JSONArray(app.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(KEY,"[]"));}catch(Exception e){queue=new JSONArray();}}
        flushAt(app,queue,0,finished);
    }
    private static void flushAt(Context context,JSONArray queue,int index,Runnable finished){
        if(index>=queue.length()){if(finished!=null)finished.run();return;}
        JSONObject item=queue.optJSONObject(index);if(item==null){flushAt(context,queue,index+1,finished);return;}
        TokenManager session=new TokenManager(context);String active=session.getUserEmail();
        if(session.getToken()==null||active==null||!active.equalsIgnoreCase(item.optString("_ownerEmail",""))){flushAt(context,queue,index+1,finished);return;}
        JSONObject payload;try{payload=new JSONObject(item.toString());payload.remove("_ownerEmail");}catch(Exception e){flushAt(context,queue,index+1,finished);return;}
        ApiClient.postRequest(context,ApiService.NOTIFICATIONS,payload,new ApiClient.ApiCallback<String>(){
            @Override public void onSuccess(String result){remove(context,item.optString("clientEventId"));flush(context,finished);}
            @Override public void onError(String error){if(finished!=null)finished.run();}
        });
    }
    private static void remove(Context context,String eventId){
        synchronized(NotificationHistorySync.class){SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);JSONArray old;try{old=new JSONArray(p.getString(KEY,"[]"));}catch(Exception e){old=new JSONArray();}JSONArray keep=new JSONArray();for(int i=0;i<old.length();i++){JSONObject row=old.optJSONObject(i);if(row!=null&&!eventId.equals(row.optString("clientEventId")))keep.put(row);}p.edit().putString(KEY,keep.toString()).apply();}
    }
}
