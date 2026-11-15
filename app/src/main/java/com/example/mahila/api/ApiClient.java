package com.example.mahila.api;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.mahila.BuildConfig;

public class ApiClient {

    public interface ApiCallback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    private static final String EMULATOR_BASE_URL = "http://10.0.2.2:8080/";
    private static final String DEVICE_BASE_URL = BuildConfig.BACKEND_BASE_URL;
    private static Retrofit retrofit = null;
    private static final ExecutorService executor = Executors.newCachedThreadPool();

    public static synchronized String getBaseUrl() {
        if (BuildConfig.DEBUG && isEmulator()) {
            return EMULATOR_BASE_URL;
        }
        return DEVICE_BASE_URL.isEmpty() ? null : DEVICE_BASE_URL;
    }

    public static synchronized Retrofit getClient() {
        if (retrofit == null) {
            String baseUrl = getBaseUrl();
            if (baseUrl == null) {
                throw new IllegalStateException("No production API endpoint is configured in this build.");
            }
            retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    private static boolean isEmulator() {
        String fingerprint = Build.FINGERPRINT;
        String model = Build.MODEL;
        String product = Build.PRODUCT;
        String hardware = Build.HARDWARE;
        return (fingerprint != null && (fingerprint.startsWith("generic") || fingerprint.startsWith("unknown")))
                || (model != null && (model.contains("Emulator") || model.contains("Android SDK built for")))
                || (product != null && (product.contains("sdk_gphone") || product.equals("google_sdk")
                || product.equals("sdk") || product.equals("sdk_x86") || product.equals("vbox86p")))
                || (hardware != null && (hardware.equals("goldfish") || hardware.equals("ranchu")));
    }

    public static void getRequest(Context context, String endpoint, ApiCallback<String> callback) {
        executeRequest(context, "GET", endpoint, null, callback);
    }

    public static void postRequest(Context context, String endpoint, JSONObject payload, ApiCallback<String> callback) {
        executeRequest(context, "POST", endpoint, payload, callback);
    }

    public static void putRequest(Context context, String endpoint, JSONObject payload, ApiCallback<String> callback) {
        executeRequest(context, "PUT", endpoint, payload, callback);
    }

    public static void deleteRequest(Context context, String endpoint, ApiCallback<String> callback) {
        executeRequest(context, "DELETE", endpoint, null, callback);
    }

    private static void executeRequest(Context context, String method, String endpoint, JSONObject payload, ApiCallback<String> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String fullUrl = null;
            try {
                String baseUrl = getBaseUrl();
                if (baseUrl == null) {
                    notifyError(callback, "No production API endpoint is configured in this build.");
                    return;
                }
                if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
                    fullUrl = endpoint;
                } else {
                    if (endpoint.startsWith("/")) {
                        fullUrl = baseUrl + endpoint.substring(1);
                    } else {
                        fullUrl = baseUrl + endpoint;
                    }
                }

                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod(method);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(endpoint.contains(ApiService.AI_CHAT) ? 45000 : 10000);
                conn.setRequestProperty("Content-Type", "application/json; utf-8");
                conn.setRequestProperty("Accept", "application/json");

                if (context != null) {
                    TokenManager tokenManager = new TokenManager(context);
                    String token = tokenManager.getToken();
                    if (token != null && !token.isEmpty()) {
                        conn.setRequestProperty("Authorization", "Bearer " + token);
                    }
                }

                if (payload != null && ("POST".equals(method) || "PUT".equals(method))) {
                    conn.setDoOutput(true);
                    try (OutputStream os = conn.getOutputStream()) {
                        byte[] input = payload.toString().getBytes(StandardCharsets.UTF_8);
                        os.write(input, 0, input.length);
                    }
                }

                int responseCode = conn.getResponseCode();
                InputStream is = (responseCode >= 200 && responseCode < 300)
                        ? conn.getInputStream()
                        : conn.getErrorStream();

                StringBuilder response = new StringBuilder();
                if (is != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            response.append(line.trim());
                        }
                    }
                }

                String responseStr = response.toString();
                if (responseCode >= 200 && responseCode < 300) {
                    notifySuccess(callback, responseStr);
                } else {
                    String errorMsg = "HTTP " + responseCode;
                    if (!responseStr.isEmpty()) {
                        errorMsg += ": " + responseStr;
                    }
                    notifyError(callback, errorMsg);
                }

            } catch (SocketTimeoutException e) {
                notifyError(callback, "Connection timed out at " + fullUrl + ". " + developmentConnectionHelp());
            } catch (ConnectException e) {
                notifyError(callback, "Could not connect to " + fullUrl + ". " + developmentConnectionHelp());
            } catch (Exception e) {
                notifyError(callback, e.getMessage() != null ? e.getMessage() : "Network error");
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    private static String developmentConnectionHelp() {
        if (BuildConfig.DEBUG && !isEmulator()) {
            return "For a USB-connected phone, start Spring Boot on the laptop and run `adb reverse tcp:8080 tcp:8080` with an authorized USB-debugging connection. Then retry.";
        }
        if (BuildConfig.DEBUG) {
            return "Check that Spring Boot is running on the laptop at port 8080.";
        }
        return "Check the configured service and network connection.";
    }

    private static void notifySuccess(ApiCallback<String> callback, String result) {
        if (callback == null) return;
        postToMainThread(() -> callback.onSuccess(result));
    }

    private static void notifyError(ApiCallback<String> callback, String message) {
        if (callback == null) return;
        postToMainThread(() -> callback.onError(message));
    }

    private static void postToMainThread(Runnable runnable) {
        try {
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper != null) {
                new Handler(mainLooper).post(runnable);
                return;
            }
        } catch (Throwable ignored) {
            // Unmocked in JVM unit tests
        }
        runnable.run();
    }
}
