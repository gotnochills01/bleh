package com.example.mahila;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;

public class AppointmentsActivity extends AppCompatActivity {
    private LinearLayout list;
    @Override protected void onCreate(Bundle b) { super.onCreate(b); setContentView(makeScreen()); refresh(); }
    private View makeScreen() {
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(20,12,20,20);
        MaterialToolbar bar=new MaterialToolbar(this); bar.setTitle("Appointments"); bar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material); bar.setNavigationOnClickListener(v->finish()); root.addView(bar);
        MaterialButton add=new MaterialButton(this); add.setText("Add appointment"); add.setOnClickListener(v->edit(null)); root.addView(add);
        androidx.core.widget.NestedScrollView scroll=new androidx.core.widget.NestedScrollView(this); list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); scroll.addView(list); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); return root;
    }
    private void refresh(){ ApiClient.getRequest(this,ApiService.APPOINTMENTS,new ApiClient.ApiCallback<String>(){
        @Override public void onSuccess(String s){try{JSONArray a=new JSONArray(s);list.removeAllViews();for(int i=0;i<a.length();i++)show(a.getJSONObject(i));}catch(Exception e){Toast.makeText(AppointmentsActivity.this,"Appointment data could not be read",Toast.LENGTH_SHORT).show();}}
        @Override public void onError(String e){Toast.makeText(AppointmentsActivity.this,"Appointments could not be loaded: "+e,Toast.LENGTH_LONG).show();}
    });}
    private void show(JSONObject o){long id=o.optLong("id");CardView c=new CardView(this);c.setRadius(18);c.setCardElevation(2);c.setContentPadding(20,16,20,16);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);TextView t=new TextView(this);String doctor=o.optString("doctorName","Appointment");t.setText(doctor+"\n"+o.optString("specialization","")+"\n"+o.optString("appointmentDateTime",""));t.setTextSize(16);box.addView(t);LinearLayout actions=new LinearLayout(this);MaterialButton edit=new MaterialButton(this);edit.setText("Edit");edit.setOnClickListener(v->edit(o));MaterialButton del=new MaterialButton(this);del.setText("Delete");del.setOnClickListener(v->ApiClient.deleteRequest(this,ApiService.APPOINTMENTS+"/"+id,new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){refresh();}@Override public void onError(String e){Toast.makeText(AppointmentsActivity.this,e,Toast.LENGTH_SHORT).show();}}));actions.addView(edit);actions.addView(del);box.addView(actions);c.addView(box);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=16;list.addView(c,p);}
    private void edit(JSONObject old){try{boolean update=old!=null;LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);EditText doctor=input("Doctor name",old==null?"":old.optString("doctorName"));EditText spec=input("Specialization",old==null?"":old.optString("specialization"));EditText clinic=input("Clinic or hospital",old==null?"":old.optString("clinicOrHospital"));EditText date=input("Date and time (YYYY-MM-DD HH:MM)",old==null?"":old.optString("appointmentDateTime").replace('T',' '));EditText notes=input("Notes",old==null?"":old.optString("notes"));for(EditText x:new EditText[]{doctor,spec,clinic,date,notes})form.addView(x);new androidx.appcompat.app.AlertDialog.Builder(this).setTitle(update?"Edit appointment":"Add appointment").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{String ds=date.getText().toString().trim();if(ds.length()==16)ds += ":00";JSONObject payload=new JSONObject().put("doctorName",doctor.getText().toString().trim()).put("specialization",spec.getText().toString().trim()).put("clinicOrHospital",clinic.getText().toString().trim()).put("appointmentDateTime",ds.replace(' ','T')).put("notes",notes.getText().toString());if(payload.getString("doctorName").isBlank()||ds.length()<19)throw new IllegalArgumentException();ApiClient.ApiCallback<String> cb=new ApiClient.ApiCallback<String>(){@Override public void onSuccess(String r){refresh();}@Override public void onError(String e){Toast.makeText(AppointmentsActivity.this,"Appointment was not saved: "+e,Toast.LENGTH_LONG).show();}};if(update)ApiClient.putRequest(this,ApiService.APPOINTMENTS+"/"+old.optLong("id"),payload,cb);else ApiClient.postRequest(this,ApiService.APPOINTMENTS,payload,cb);}catch(Exception ex){Toast.makeText(this,"Enter a doctor and a valid date/time",Toast.LENGTH_LONG).show();}}).show();}catch(Exception ignored){}}
    private EditText input(String hint,String value){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setSingleLine(false);return e;}
}
