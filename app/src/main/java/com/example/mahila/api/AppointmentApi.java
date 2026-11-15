package com.example.mahila.api;

import android.content.Context;
import org.json.JSONObject;

/** Authenticated client for server appointments. Appointment records are not locally queued because the app currently has no appointment editor. */
public final class AppointmentApi {
    private AppointmentApi() {}
    public static void list(Context c, ApiClient.ApiCallback<String> cb) { ApiClient.getRequest(c, ApiService.APPOINTMENTS, cb); }
    public static void create(Context c, JSONObject body, ApiClient.ApiCallback<String> cb) { ApiClient.postRequest(c, ApiService.APPOINTMENTS, body, cb); }
    public static void update(Context c, long id, JSONObject body, ApiClient.ApiCallback<String> cb) { ApiClient.putRequest(c, ApiService.APPOINTMENTS + "/" + id, body, cb); }
    public static void delete(Context c, long id, ApiClient.ApiCallback<String> cb) { ApiClient.deleteRequest(c, ApiService.APPOINTMENTS + "/" + id, cb); }
}
