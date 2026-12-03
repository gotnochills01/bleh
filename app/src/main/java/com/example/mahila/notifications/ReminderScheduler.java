package com.example.mahila.notifications;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;

import com.example.mahila.DatabaseHelper;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.CycleCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;

public class ReminderScheduler {

    public static boolean scheduleNotification(Context context, int notificationId, String title, String message, String channelId, long timeMillis) {
        return scheduleNotification(context, notificationId, title, message, channelId, timeMillis, "");
    }

    private static boolean scheduleNotification(Context context, int notificationId, String title, String message, String channelId, long timeMillis, String repeatDays) {
        if (timeMillis <= System.currentTimeMillis()) {
            return false;
        }

        NotificationReceiver.createNotificationChannels(context);

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return false;

        Intent intent = new Intent(context, NotificationReceiver.class);
        intent.putExtra(NotificationReceiver.EXTRA_TITLE, title);
        intent.putExtra(NotificationReceiver.EXTRA_MESSAGE, message);
        intent.putExtra(NotificationReceiver.EXTRA_CHANNEL_ID, channelId);
        intent.putExtra(NotificationReceiver.EXTRA_NOTIFICATION_ID, notificationId);
        intent.putExtra(NotificationReceiver.EXTRA_REPEAT_DAYS, repeatDays);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
            }
            return true;
        } catch (SecurityException e) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int serverNotificationId(long reminderId) { return (int)(Math.abs(reminderId) % 1000000L) + 10000; }

    public static void syncRemoteReminders(Context context) {
        syncRemoteReminders(context, () -> { });
    }

    public static void syncRemoteReminders(Context context,Runnable finished) {
        ApiClient.getRequest(context, ApiService.REMINDERS, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray rows=new JSONArray(response); java.util.Set<String> current=new java.util.HashSet<>();boolean period=false,ovulation=false;
                    for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);long id=row.optLong("id",-1);if(id>=0)current.add(String.valueOf(id));String type=row.optString("reminderType");if(row.optBoolean("isEnabled",true)&&"PERIOD".equalsIgnoreCase(type))period=true;else if(row.optBoolean("isEnabled",true)&&"OVULATION".equalsIgnoreCase(type))ovulation=true;else if(!"PERIOD".equalsIgnoreCase(type)&&!"OVULATION".equalsIgnoreCase(type))scheduleServerReminder(context,row);}
                    android.content.SharedPreferences prefs=context.getSharedPreferences("mahila_server_reminder_alarms",Context.MODE_PRIVATE);
                    java.util.Set<String> previous=prefs.getStringSet("ids",new java.util.HashSet<>());
                    for(String old:previous)if(!current.contains(old))try{cancelNotification(context,serverNotificationId(Long.parseLong(old)));}catch(Exception ignored){}
                    prefs.edit().putStringSet("ids",new java.util.HashSet<>(current)).apply();
                    String email=new TokenManager(context).getUserEmail();int periodAlarm=email==null?100:(email.hashCode()&0x7fffffff)%10000+100;int ovulationAlarm=email==null?200:(email.hashCode()&0x7fffffff)%10000+200;
                    if(!period)cancelNotification(context,periodAlarm);if(!ovulation)cancelNotification(context,ovulationAlarm);
                    if(period||ovulation)syncCyclePredictions(context,email,period,ovulation);
                }
                catch(Exception ignored) { }
                finally { if(finished!=null)finished.run(); }
            }
            @Override public void onError(String message) { android.util.Log.w("ReminderScheduler","Reminder sync unavailable"); if(finished!=null)finished.run(); }
        });
    }

    private static void syncCyclePredictions(Context context,String email,boolean periodEnabled,boolean ovulationEnabled) {
        if(email==null||email.isEmpty())return;
        ApiClient.getRequest(context,ApiService.PERIODS,new ApiClient.ApiCallback<String>(){
            @Override public void onSuccess(String response){try{
                JSONArray rows=new JSONArray(response);List<Long> starts=new ArrayList<>();java.text.SimpleDateFormat parser=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);
                for(int i=0;i<rows.length();i++){String date=rows.getJSONObject(i).optString("startDate","");java.util.Date parsed=parser.parse(date);if(parsed!=null)starts.add(parsed.getTime());}
                CycleCalculator.CycleInfo info=CycleCalculator.calculateCycleInfoFromHistory(starts,28);if(!info.hasSufficientHistory)return;
                long latest=starts.stream().mapToLong(Long::longValue).max().orElse(0);long now=System.currentTimeMillis();long cycle=(long)(info.averageCycleLength*24L*60*60*1000);if(cycle<=0)return;
                if(periodEnabled){long fire=latest+cycle-2L*24*60*60*1000;while(fire<=now)fire+=cycle;scheduleNotification(context,(email.hashCode()&0x7fffffff)%10000+100,"Estimated Period Reminder","Your next estimated period is approaching. Dates are estimates.",NotificationReceiver.CHANNEL_PERIOD,fire);}
                if(ovulationEnabled){long fire=latest+(long)((info.averageCycleLength-14)*24L*60*60*1000);while(fire<=now)fire+=cycle;scheduleNotification(context,(email.hashCode()&0x7fffffff)%10000+200,"Estimated Ovulation Window","Your estimated fertile window is approaching. Dates are estimates.",NotificationReceiver.CHANNEL_PERIOD,fire);}
            }catch(Exception e){android.util.Log.w("ReminderScheduler","Period history could not be used for reminder sync");}}
            @Override public void onError(String message){android.util.Log.w("ReminderScheduler","Period history unavailable for reminder sync");}
        });
    }

    public static void scheduleServerReminder(Context context, JSONObject reminder) {
        long id=reminder.optLong("id",-1); if(id<0)return;
        int alarmId=serverNotificationId(id);
        if(!reminder.optBoolean("isEnabled",true)){cancelNotification(context,alarmId);return;}
        String time=reminder.optString("reminderTime","");
        if("PERIOD".equalsIgnoreCase(reminder.optString("reminderType"))||"OVULATION".equalsIgnoreCase(reminder.optString("reminderType")))return;
        try {
            String[] parts=time.split(":"); Calendar next=Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY,Integer.parseInt(parts[0]));next.set(Calendar.MINUTE,Integer.parseInt(parts[1]));next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);
            String repeat=reminder.optString("repeatDays","DAILY");
            if(next.getTimeInMillis()<=System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR,1);
            if("ONCE".equalsIgnoreCase(repeat)&&next.get(Calendar.DAY_OF_YEAR)!=Calendar.getInstance().get(Calendar.DAY_OF_YEAR))return;
            String title=reminder.optString("title","Health reminder");
            scheduleNotification(context,alarmId,title,"It is time for: "+title,NotificationReceiver.CHANNEL_MEDS,next.getTimeInMillis(),repeat);
        } catch(Exception e){android.util.Log.w("ReminderScheduler","Reminder schedule data was invalid");}
    }

    public static void rescheduleRepeated(Context context,int id,String title,String message,String channel,String days) {
        if(days==null||days.isEmpty()||"ONCE".equalsIgnoreCase(days))return;
        Calendar next=Calendar.getInstance();next.add(Calendar.DAY_OF_YEAR,1);next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);
        if(!"DAILY".equalsIgnoreCase(days)) {
            for(int i=0;i<7;i++,next.add(Calendar.DAY_OF_YEAR,1)) {
                String day=next.getDisplayName(Calendar.DAY_OF_WEEK,Calendar.SHORT,Locale.US).toUpperCase(Locale.ROOT);
                if(days.toUpperCase(Locale.ROOT).contains(day.substring(0,3)))break;
            }
        }
        scheduleNotification(context,id,title,message,channel,next.getTimeInMillis(),days);
    }

    public static void cancelNotification(Context context, int notificationId) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, NotificationReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );

        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    public static boolean schedulePeriodReminder(Context context, String userEmail, int daysBefore) {
        if (userEmail == null || userEmail.isEmpty()) return false;

        DatabaseHelper db = new DatabaseHelper(context);
        List<Long> history = new ArrayList<>();
        try (Cursor cursor = db.getPeriod(userEmail)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                do {
                    if (col >= 0 && !cursor.isNull(col)) {
                        long ts = cursor.getLong(col);
                        if (ts > 0) history.add(ts);
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {}

        if (history.isEmpty()) return false;

        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        if (info.isEstimated && history.size() < 1) return false;

        long latestMillis = history.get(0);
        long estimatedNextPeriodMillis = latestMillis + (long) (info.averageCycleLength * 24L * 60 * 60 * 1000);
        long reminderTimeMillis = estimatedNextPeriodMillis - (daysBefore * 24L * 60 * 60 * 1000);

        if (reminderTimeMillis <= System.currentTimeMillis()) {
            reminderTimeMillis = System.currentTimeMillis() + (10L * 60 * 1000); // fallback +10 mins
        }

        String title = "Estimated Period Reminder";
        String message = "Your next estimated period is starting on " + info.nextPeriodDate + " (Calendar Estimate).";

        int notifId = (userEmail.hashCode() & 0x7FFFFFFF) % 10000 + 100;
        return scheduleNotification(context, notifId, title, message, NotificationReceiver.CHANNEL_PERIOD, reminderTimeMillis);
    }

    public static boolean scheduleOvulationReminder(Context context, String userEmail) {
        if (userEmail == null || userEmail.isEmpty()) return false;

        DatabaseHelper db = new DatabaseHelper(context);
        List<Long> history = new ArrayList<>();
        try (Cursor cursor = db.getPeriod(userEmail)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(DatabaseHelper.KEY_PERIOD_DATE);
                do {
                    if (col >= 0 && !cursor.isNull(col)) {
                        long ts = cursor.getLong(col);
                        if (ts > 0) history.add(ts);
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {}

        if (history.isEmpty()) return false;

        CycleCalculator.CycleInfo info = CycleCalculator.calculateCycleInfoFromHistory(history, 28);
        long latestMillis = history.get(0);
        long estimatedOvulationMillis = latestMillis + (long) ((info.averageCycleLength - 14) * 24L * 60 * 60 * 1000);

        if (estimatedOvulationMillis <= System.currentTimeMillis()) {
            estimatedOvulationMillis = System.currentTimeMillis() + (30L * 60 * 1000); // fallback +30 mins
        }

        String title = "Estimated Ovulation Window";
        String message = "Your estimated fertile/ovulation window is active (" + info.ovulationWindow + "). Calendar estimate only.";

        int notifId = (userEmail.hashCode() & 0x7FFFFFFF) % 10000 + 200;
        return scheduleNotification(context, notifId, title, message, NotificationReceiver.CHANNEL_PERIOD, estimatedOvulationMillis);
    }

    public static void rescheduleAllOnBoot(Context context) {
        TokenManager tm = new TokenManager(context);
        String userEmail = tm.getUserEmail();
        if (userEmail != null && !userEmail.isEmpty()) {
            schedulePeriodReminder(context, userEmail, 2);
            scheduleOvulationReminder(context, userEmail);
        }
    }
}
