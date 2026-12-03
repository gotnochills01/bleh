package com.example.mahila.ui.assistance;

import android.content.Context;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;

/** Authenticated checklist API client. Completion state is owned by MySQL, not device preferences. */
public class HealthChecklistManager {
    private final Context context;
    public HealthChecklistManager(Context context) { this.context=context.getApplicationContext(); }
    public void getChecklist(Consumer<List<ChecklistItem>> success, Consumer<String> failure) {
        ApiClient.getRequest(context, ApiService.CHECKLIST + "?date=" + today(), new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try { JSONArray rows=new JSONArray(response); List<ChecklistItem> items=new ArrayList<>();
                    for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);items.add(new ChecklistItem(r.optString("itemKey"),r.optString("title"),r.optString("subtitle"),r.optBoolean("completed",false)));}
                    migrateLegacyCompletions(items);
                    success.accept(items);
                } catch(Exception e){failure.accept("Checklist data could not be read");}
            }
            @Override public void onError(String message){failure.accept(message);}
        });
    }
    public void setItemCompleted(String itemKey, boolean completed, Runnable success, Consumer<String> failure) {
        setItemCompletedForDate(itemKey,completed,today(),success,failure);
    }
    private void setItemCompletedForDate(String itemKey,boolean completed,String date,Runnable success,Consumer<String> failure) {
        ApiClient.putRequest(context,ApiService.CHECKLIST+"/"+itemKey+"?date="+date+"&completed="+completed,new JSONObject(),new ApiClient.ApiCallback<String>(){
            @Override public void onSuccess(String response){success.run();}
            @Override public void onError(String message){failure.accept(message);}
        });
    }
    public void resetDailyChecklist(Runnable success, Consumer<String> failure) {
        ApiClient.putRequest(context,ApiService.CHECKLIST+"/reset?date="+today(),new JSONObject(),new ApiClient.ApiCallback<String>(){
            @Override public void onSuccess(String response){success.run();}
            @Override public void onError(String message){failure.accept(message);}
        });
    }
    private String today(){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}
    private void migrateLegacyCompletions(List<ChecklistItem> items) {
        TokenManager session=new TokenManager(context);String email=session.getUserEmail();if(email==null||email.isEmpty())return;
        String marker="migrated_checklist_"+email;android.content.SharedPreferences auth=context.getSharedPreferences("mahila_auth_prefs",Context.MODE_PRIVATE);
        if(auth.getBoolean(marker,false))return;
        android.content.SharedPreferences legacy=context.getSharedPreferences("mahila_health_checklist_prefs",Context.MODE_PRIVATE);
        String prefix=email+"_";Map<String,String> pending=new LinkedHashMap<>();
        for(Map.Entry<String,?> entry:legacy.getAll().entrySet()) {
            if(!(entry.getValue() instanceof Boolean)||!((Boolean)entry.getValue())||!entry.getKey().startsWith(prefix))continue;
            String suffix=entry.getKey().substring(prefix.length());if(suffix.length()<12||suffix.charAt(10)!='_')continue;
            String date=suffix.substring(0,10),key=suffix.substring(11);
            if(!Arrays.asList("water","nutrition","hygiene","exercise","sleep","menstrual","checkup","medicine").contains(key))continue;
            pending.put(date+"|"+key,date+"|"+key);
            if(date.equals(today()))for(ChecklistItem item:items)if(item.getId().equals(key))item.setCompleted(true);
        }
        if(pending.isEmpty()){auth.edit().putBoolean(marker,true).apply();return;}
        java.util.concurrent.atomic.AtomicInteger remaining=new java.util.concurrent.atomic.AtomicInteger(pending.size());java.util.concurrent.atomic.AtomicBoolean failed=new java.util.concurrent.atomic.AtomicBoolean(false);
        for(String value:pending.values()){String[] fields=value.split("\\|",2);setItemCompletedForDate(fields[1],true,fields[0],()->{if(remaining.decrementAndGet()==0&&!failed.get())auth.edit().putBoolean(marker,true).apply();},message->failed.set(true));}
    }
    public int getCompletedCount(List<ChecklistItem> items){int count=0;if(items!=null)for(ChecklistItem item:items)if(item.isCompleted())count++;return count;}
    public int getProgressPercentage(List<ChecklistItem> items){return items==null||items.isEmpty()?0:(int)Math.round(100.0*getCompletedCount(items)/items.size());}
}
