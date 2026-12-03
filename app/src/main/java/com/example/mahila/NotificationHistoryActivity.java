package com.example.mahila;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.google.android.material.appbar.MaterialToolbar;
import org.json.JSONArray;
import org.json.JSONObject;
public class NotificationHistoryActivity extends AppCompatActivity {
 private LinearLayout list;
 @Override protected void onCreate(Bundle b){super.onCreate(b);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(16,8,16,16);MaterialToolbar bar=new MaterialToolbar(this);bar.setTitle("Notification history");bar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);bar.setNavigationOnClickListener(v->finish());root.addView(bar);list=new LinearLayout(this);list.setOrientation(1);root.addView(list);setContentView(root);load();}
 private void load(){com.example.mahila.notifications.NotificationHistorySync.flush(this,()->ApiClient.getRequest(this,ApiService.NOTIFICATIONS,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String s){try{JSONArray a=new JSONArray(s);list.removeAllViews();if(a.length()==0)addText("No notification history yet.");for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);addText(o.optString("title")+"\n"+o.optString("message")+"\n"+o.optString("createdAt"));}}catch(Exception e){addText("Notification history could not be read.");}}@Override public void onError(String e){Toast.makeText(NotificationHistoryActivity.this,"History unavailable: "+e,Toast.LENGTH_LONG).show();}}));}
 private void addText(String s){TextView t=new TextView(this);t.setText(s);t.setTextSize(16);t.setPadding(18,18,18,18);list.addView(t);}
}
