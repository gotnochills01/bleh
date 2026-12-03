package com.example.mahila.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {

    private static final String TAG = "ApiClient";
    private static final String DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:8080/";
    private static final String DEFAULT_USB_DEVICE_BASE_URL = "http://127.0.0.1:8080/";
    private static String customBaseUrl = null;

    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 35000;
    // Exceeds the backend's 60s overall Gemini request budget, including bounded retries.
    private static final int AI_CHAT_READ_TIMEOUT_MS = 70000;

    private static final ExecutorService executor = Executors.newFixedThreadPool(4);
    private static Handler mainHandler = null;

    public interface ApiCallback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    private static synchronized void postToMainThread(Runnable runnable) {
        if (mainHandler == null) {
            try {
                Looper looper = Looper.getMainLooper();
                if (looper != null) {
                    mainHandler = new Handler(looper);
                }
            } catch (Exception ignored) {}
        }
        if (mainHandler != null) {
            mainHandler.post(runnable);
        } else {
            runnable.run();
        }
    }

    public static void setCustomBaseUrl(String url) {
        if (url != null && !url.trim().isEmpty()) {
            if (!url.endsWith("/")) {
                url = url + "/";
            }
            customBaseUrl = url;
        } else {
            customBaseUrl = null;
        }
    }

    public static String getBaseUrl() {
        if (customBaseUrl != null) return customBaseUrl;
        return isEmulator() ? DEFAULT_EMULATOR_BASE_URL : DEFAULT_USB_DEVICE_BASE_URL;
    }

    private static boolean isEmulator() {
        String fingerprint = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
        String model = Build.MODEL == null ? "" : Build.MODEL;
        String product = Build.PRODUCT == null ? "" : Build.PRODUCT;
        String hardware = Build.HARDWARE == null ? "" : Build.HARDWARE;
        return fingerprint.startsWith("generic") || fingerprint.startsWith("unknown")
                || model.contains("Emulator") || model.contains("Android SDK built for")
                || product.contains("sdk") || product.contains("emulator")
                || hardware.contains("goldfish") || hardware.contains("ranchu");
    }

    private static String buildFullUrl(String endpoint) {
        if (endpoint == null) endpoint = "";
        if (endpoint.startsWith("/")) {
            endpoint = endpoint.substring(1);
        }
        return getBaseUrl() + endpoint;
    }

    public static void postRequest(Context context, String endpoint, JSONObject body, ApiCallback<String> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String fullUrl = buildFullUrl(endpoint);
            Log.d(TAG, "Executing POST request to: " + fullUrl);

            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(ApiService.AI_CHAT.equals(endpoint) ? AI_CHAT_READ_TIMEOUT_MS : READ_TIMEOUT_MS);
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");

                TokenManager tm = new TokenManager(context);
                String token = tm.getToken();
                if (token != null && !token.trim().isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }

                if (body != null) {
                    conn.setDoOutput(true);
                    try (OutputStream os = conn.getOutputStream()) {
                        byte[] input = body.toString().getBytes(StandardCharsets.UTF_8);
                        os.write(input, 0, input.length);
                    }
                }

                int code = conn.getResponseCode();
                Log.d(TAG, "POST " + fullUrl + " returned status code: " + code);

                if (code >= 200 && code < 300) {
                    String response = readStream(conn.getInputStream());
                    postToMainThread(() -> callback.onSuccess(response));
                } else {
                    String errorBody = readStream(conn.getErrorStream());
                    String errorMessage = formatHttpErrorMessage(code, errorBody);
                    Log.w(TAG, "POST " + fullUrl + " failed: " + errorMessage);
                    postToMainThread(() -> callback.onError(errorMessage));
                }

            } catch (ConnectException e) {
                String msg = "Could not connect to server at " + fullUrl + ". Start the backend on port 8080; for a USB-connected phone run adb reverse tcp:8080 tcp:8080. Android emulators use the configured emulator host.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (SocketTimeoutException e) {
                String msg = "Server connection timed out at " + fullUrl + ". Please try again.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (Exception e) {
                String msg = "Network error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void putRequest(Context context, String endpoint, JSONObject body, ApiCallback<String> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String fullUrl = buildFullUrl(endpoint);
            Log.d(TAG, "Executing PUT request to: " + fullUrl);

            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");

                TokenManager tm = new TokenManager(context);
                String token = tm.getToken();
                if (token != null && !token.trim().isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }

                if (body != null) {
                    conn.setDoOutput(true);
                    try (OutputStream os = conn.getOutputStream()) {
                        byte[] input = body.toString().getBytes(StandardCharsets.UTF_8);
                        os.write(input, 0, input.length);
                    }
                }

                int code = conn.getResponseCode();
                Log.d(TAG, "PUT " + fullUrl + " returned status code: " + code);

                if (code >= 200 && code < 300) {
                    String response = readStream(conn.getInputStream());
                    postToMainThread(() -> callback.onSuccess(response));
                } else {
                    String errorBody = readStream(conn.getErrorStream());
                    String errorMessage = formatHttpErrorMessage(code, errorBody);
                    Log.w(TAG, "PUT " + fullUrl + " failed: " + errorMessage);
                    postToMainThread(() -> callback.onError(errorMessage));
                }

            } catch (ConnectException e) {
                String msg = "Could not connect to server at " + fullUrl + ". Start the backend on port 8080; for a USB-connected phone run adb reverse tcp:8080 tcp:8080. Android emulators use the configured emulator host.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (SocketTimeoutException e) {
                String msg = "Server connection timed out at " + fullUrl + ". Please try again.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (Exception e) {
                String msg = "Network error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void getRequest(Context context, String endpoint, ApiCallback<String> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String fullUrl = buildFullUrl(endpoint);
            Log.d(TAG, "Executing GET request to: " + fullUrl);

            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");

                TokenManager tm = new TokenManager(context);
                String token = tm.getToken();
                if (token != null && !token.trim().isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }

                int code = conn.getResponseCode();
                Log.d(TAG, "GET " + fullUrl + " returned status code: " + code);

                if (code >= 200 && code < 300) {
                    String response = readStream(conn.getInputStream());
                    postToMainThread(() -> callback.onSuccess(response));
                } else {
                    String errorBody = readStream(conn.getErrorStream());
                    String errorMessage = formatHttpErrorMessage(code, errorBody);
                    Log.w(TAG, "GET " + fullUrl + " failed: " + errorMessage);
                    postToMainThread(() -> callback.onError(errorMessage));
                }

            } catch (ConnectException e) {
                String msg = "Could not connect to server at " + fullUrl + ". Start the backend on port 8080; for a USB-connected phone run adb reverse tcp:8080 tcp:8080. Android emulators use the configured emulator host.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (SocketTimeoutException e) {
                String msg = "Server connection timed out at " + fullUrl + ". Please try again.";
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } catch (Exception e) {
                String msg = "Network error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
                Log.e(TAG, msg, e);
                postToMainThread(() -> callback.onError(msg));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void deleteRequest(Context context, String endpoint, ApiCallback<String> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String fullUrl = buildFullUrl(endpoint);
            try {
                conn = (HttpURLConnection) new URL(fullUrl).openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestMethod("DELETE");
                conn.setRequestProperty("Accept", "application/json");
                String token = new TokenManager(context).getToken();
                if (token != null && !token.trim().isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    String response = readStream(conn.getInputStream());
                    postToMainThread(() -> callback.onSuccess(response));
                } else {
                    String errorBody = readStream(conn.getErrorStream());
                    String errorMessage = formatHttpErrorMessage(code, errorBody);
                    postToMainThread(() -> callback.onError(errorMessage));
                }
            } catch (Exception e) {
                String message = "Network error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
                postToMainThread(() -> callback.onError(message));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line.trim());
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String formatHttpErrorMessage(int statusCode, String errorBody) {
        if (errorBody != null && !errorBody.trim().isEmpty()) {
            try {
                JSONObject json = new JSONObject(errorBody);
                if (json.has("message")) {
                    return json.getString("message");
                } else if (json.has("error")) {
                    return json.getString("error");
                }
            } catch (Exception ignored) {
                return errorBody;
            }
        }
        switch (statusCode) {
            case 400:
                return "Bad Request. Check your input details.";
            case 401:
                return "Invalid email or password.";
            case 403:
                return "Access forbidden by server.";
            case 404:
                return "Server endpoint not found.";
            case 500:
                return "Internal server error on backend.";
            default:
                return "Server returned HTTP error " + statusCode;
        }
    }
}
