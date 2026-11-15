package com.example.mahila.ui.assistance;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import android.preference.PreferenceManager;

import com.example.mahila.BuildConfig;
import com.example.mahila.EmergencyContactsActivity;
import com.example.mahila.HealthcareSearchRules;
import com.example.mahila.MedicalLocationHelper;
import com.example.mahila.MainActivity;
import com.example.mahila.R;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.MapTileProviderBase;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class AssistanceFragment extends Fragment {

    private static final String TAG = "MahilaAssistance";

    private static final int REQ_LOCATION_PERM = 201;
    private static volatile long overpassCooldownUntilMs;
    private static volatile long lastProviderRequestAtMs;

    private TextInputEditText etLocationQuery;
    private TextView tvProviderSubtitle;
    private LinearLayout containerProviderResults;
    private TextView tvMapPlaceholder;
    private MapView mapView;
    private MyLocationNewOverlay myLocationOverlay;
    private Marker searchCenterMarker;
    private final List<Marker> providerMarkers = new ArrayList<>();
    private FusedLocationProviderClient fusedLocationClient;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Handler mapTileStatusHandler;
    private boolean mapTilesLoaded;
    private int failedMapTileCount;
    private final Runnable mapLoadTimeout = () -> showMapTileErrorIfNeeded();
    private GeoPoint currentSearchLatLng;
    private String selectedCategory = HealthcareSearchRules.GYNECOLOGISTS;
    private List<MedicalProvider> currentProviders = new ArrayList<>();
    private int currentDisplayCount;
    private final AtomicInteger searchGeneration = new AtomicInteger();

    public static class MedicalProvider {
        public String name;
        public String category;
        public String address;
        public String phone;
        public String website;
        public String bookingUrl;
        public String facilityType;
        public String specialty;
        public String sourceId;
        public String sourceUpdatedAt;
        public double distanceKm;
        public String distanceStr;
        public GeoPoint latLng;

        public MedicalProvider(String name, String category, String address, String phone, String website,
                               String bookingUrl, String facilityType, String specialty, String sourceId,
                               String sourceUpdatedAt, double distanceKm, String distanceStr, GeoPoint latLng) {
            this.name = name;
            this.category = category;
            this.address = address;
            this.phone = phone;
            this.website = website;
            this.bookingUrl = bookingUrl;
            this.facilityType = facilityType;
            this.specialty = specialty;
            this.sourceId = sourceId;
            this.sourceUpdatedAt = sourceUpdatedAt;
            this.distanceKm = distanceKm;
            this.distanceStr = distanceStr;
            this.latLng = latLng;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context context = requireContext().getApplicationContext();
        Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context));
        java.io.File osmBase = new java.io.File(context.getCacheDir(), "osmdroid");
        java.io.File osmTiles = new java.io.File(osmBase, "tiles");
        if ((!osmBase.exists() && !osmBase.mkdirs()) || (!osmTiles.exists() && !osmTiles.mkdirs())) {
            Log.w(TAG, "Unable to create osmdroid cache directories: " + osmBase);
        }
        Configuration.getInstance().setOsmdroidBasePath(osmBase);
        Configuration.getInstance().setOsmdroidTileCache(osmTiles);
        Configuration.getInstance().setUserAgentValue("Mahila/" + BuildConfig.VERSION_NAME
                + " (com.example.mahila)");
        Bundle args = getArguments();
        if (args != null && args.containsKey(MainActivity.EXTRA_ASSISTANCE_LATITUDE)
                && args.containsKey(MainActivity.EXTRA_ASSISTANCE_LONGITUDE)) {
            GeoPoint passed = new GeoPoint(args.getDouble(MainActivity.EXTRA_ASSISTANCE_LATITUDE),
                    args.getDouble(MainActivity.EXTRA_ASSISTANCE_LONGITUDE));
            if (MedicalLocationHelper.isValidLocation(passed)) currentSearchLatLng = passed;
            else Log.w(TAG, "Ignoring invalid coordinates passed from MedicalAssistanceActivity");
        }
        View root = inflater.inflate(R.layout.fragment_assistance, container, false);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext());

        etLocationQuery = root.findViewById(R.id.et_location_query);
        tvProviderSubtitle = root.findViewById(R.id.tv_provider_results_subtitle);
        containerProviderResults = root.findViewById(R.id.container_provider_results);
        tvMapPlaceholder = root.findViewById(R.id.tv_map_placeholder_text);
        setupOsmMap(root);

        View btnGps = root.findViewById(R.id.btn_use_gps);
        if (btnGps != null) btnGps.setOnClickListener(v -> promptAndRequestGpsLocation());

        View btnSearch = root.findViewById(R.id.btn_search_location);
        if (btnSearch != null) btnSearch.setOnClickListener(v -> executeProviderSearch(selectedCategory));

        View btnGyno = root.findViewById(R.id.btn_map_gyno);
        if (btnGyno != null) btnGyno.setOnClickListener(v -> executeProviderSearch("Gynecologists"));

        View btnHospitals = root.findViewById(R.id.btn_map_hospitals);
        if (btnHospitals != null) btnHospitals.setOnClickListener(v -> executeProviderSearch("Hospitals"));

        View btnClinics = root.findViewById(R.id.btn_map_clinics);
        if (btnClinics != null) btnClinics.setOnClickListener(v -> executeProviderSearch("Clinics"));

        View btnWomenCenters = root.findViewById(R.id.btn_map_women_centers);
        if (btnWomenCenters != null) btnWomenCenters.setOnClickListener(v -> executeProviderSearch("Women Centers"));

        TextView tvTitle = root.findViewById(R.id.tv_age_recommendation_title);
        TextView tvBody  = root.findViewById(R.id.tv_age_recommendation_body);

        applyRecommendedActions(tvTitle, tvBody);

        return root;
    }

    private void setupOsmMap(View root) {
        mapView = root.findViewById(R.id.map_view);
        if (mapView == null) return;
        mapView.setTileSource(new XYTileSource("OpenStreetMap", 0, 19, 256, ".png",
                new String[]{"https://tile.openstreetmap.org/"}, "© OpenStreetMap contributors"));
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(true);
        mapView.getController().setZoom(currentSearchLatLng == null ? 3.0 : 13.0);
        mapView.getController().setCenter(currentSearchLatLng == null
                ? new GeoPoint(20.5937, 78.9629) : currentSearchLatLng);
        Log.i(TAG, "OSM map configured: https://tile.openstreetmap.org/{z}/{x}/{y}.png; cache="
                + new java.io.File(requireContext().getCacheDir(), "osmdroid/tiles").getAbsolutePath());
        mapView.getOverlays().add(new CopyrightOverlay(requireContext()));
        myLocationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(requireContext()), mapView);
        mapView.getOverlays().add(myLocationOverlay);
        mapTilesLoaded = false;
        failedMapTileCount = 0;
        mapTileStatusHandler = new Handler(Looper.getMainLooper()) {
            @Override public void handleMessage(android.os.Message message) {
                if (message.what == MapTileProviderBase.MAPTILE_SUCCESS_ID) {
                    mapTilesLoaded = true;
                    failedMapTileCount = 0;
                    mainHandler.removeCallbacks(mapLoadTimeout);
                    if (tvMapPlaceholder != null) tvMapPlaceholder.setVisibility(View.GONE);
                } else if (message.what == MapTileProviderBase.MAPTILE_FAIL_ID && !mapTilesLoaded) {
                    failedMapTileCount++;
                    Log.w(TAG, "OpenStreetMap tile request failed (" + failedMapTileCount + " failures)");
                    if (failedMapTileCount >= 3) showMapTileErrorIfNeeded();
                }
            }
        };
        mapView.getTileProvider().getTileRequestCompleteHandlers().add(mapTileStatusHandler);
        mainHandler.postDelayed(mapLoadTimeout, 15_000L);

        TextView attribution = root.findViewById(R.id.tv_osm_map_attribution);
        if (attribution != null) attribution.setOnClickListener(v -> openWebLink("https://www.openstreetmap.org/copyright"));
        View retry = root.findViewById(R.id.btn_retry_map);
        if (retry != null) retry.setOnClickListener(v -> retryMapTiles());

        if (currentSearchLatLng != null) {
            mapView.getController().animateTo(currentSearchLatLng, 13.0, 300L);
            executeProviderSearch(selectedCategory);
        } else if (hasLocationPermission()) {
            myLocationOverlay.enableMyLocation();
            detectAndSetUserLocation();
        } else if (tvProviderSubtitle != null) {
            tvProviderSubtitle.setText("Location unavailable. Allow GPS access or enter a city name above to search for nearby care.");
        }
        if (tvMapPlaceholder != null && !hasInternetConnection()) {
            tvMapPlaceholder.setText("Map tiles need an internet connection. Check your connection and tap Retry map. Provider search remains available.");
            tvMapPlaceholder.setVisibility(View.VISIBLE);
        }
    }

    private void retryMapTiles() {
        if (mapView == null) return;
        if (!hasInternetConnection()) {
            if (tvMapPlaceholder != null) {
                tvMapPlaceholder.setText("Map tiles are unavailable offline. Connect to the internet and tap Retry map. Provider search remains available.");
                tvMapPlaceholder.setVisibility(View.VISIBLE);
            }
            return;
        }
        mapTilesLoaded = false;
        failedMapTileCount = 0;
        mainHandler.removeCallbacks(mapLoadTimeout);
        mainHandler.postDelayed(mapLoadTimeout, 15_000L);
        if (tvMapPlaceholder != null) tvMapPlaceholder.setVisibility(View.GONE);
        mapView.getTileProvider().clearTileCache();
        mapView.getTileProvider().getTileCache().clear();
        mapView.setTileSource(new XYTileSource("OpenStreetMap", 0, 19, 256, ".png",
                new String[]{"https://tile.openstreetmap.org/"}, "© OpenStreetMap contributors"));
        mapView.invalidate();
        Toast.makeText(requireContext(), "Retrying map tiles…", Toast.LENGTH_SHORT).show();
    }

    private void showMapTileErrorIfNeeded() {
        if (!isAdded() || mapTilesLoaded || tvMapPlaceholder == null) return;
        Log.e(TAG, "OpenStreetMap tiles did not load before timeout; failures=" + failedMapTileCount);
        tvMapPlaceholder.setText("Map tiles could not be loaded. Check your internet connection or try again later, then tap Retry map. Provider search and directions remain available.");
        tvMapPlaceholder.setVisibility(View.VISIBLE);
    }

    private boolean hasInternetConnection() {
        if (!isAdded()) return false;
        ConnectivityManager manager = (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return false;
        android.net.Network network = manager.getActiveNetwork();
        NetworkCapabilities capabilities = network == null ? null : manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (mapView != null) {
            mainHandler.removeCallbacks(mapLoadTimeout);
            if (mapTileStatusHandler != null) {
                mapView.getTileProvider().getTileRequestCompleteHandlers().remove(mapTileStatusHandler);
                mapTileStatusHandler.removeCallbacksAndMessages(null);
                mapTileStatusHandler = null;
            }
            mapView.onDetach();
            mapView = null;
            myLocationOverlay = null;
            searchCenterMarker = null;
            providerMarkers.clear();
        }
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        searchGeneration.incrementAndGet();
        executorService.shutdownNow();
        super.onDestroy();
    }

    private void promptAndRequestGpsLocation() {
        if (!hasLocationPermission()) {

            if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                    || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Location Permission Needed")
                        .setMessage("Mahila uses your location only to search for nearby healthcare providers and show your position on the map. You can also search by city without granting GPS access.")
                        .setPositiveButton("Grant Access", (dialog, which) -> requestGpsLocation())
                        .setNegativeButton("Cancel", null)
                        .show();
            } else {
                requestGpsLocation();
            }
        } else {
            checkGpsHardwareAndFetch();
        }
    }

    private void requestGpsLocation() {
        requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        }, REQ_LOCATION_PERM);
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void checkGpsHardwareAndFetch() {
        LocationManager lm = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        boolean gpsEnabled = false;
        boolean networkEnabled = false;

        if (lm != null) {
            try { gpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (Exception ignored) {}
            try { networkEnabled = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER); } catch (Exception ignored) {}
        }

        if (!gpsEnabled && !networkEnabled) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Location Services Disabled")
                    .setMessage("GPS is currently turned off on your device. Enable location in device settings or enter your city manually in the search bar above.")
                    .setPositiveButton("Location Settings", (dialog, which) -> {
                        startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        detectAndSetUserLocation();
        Toast.makeText(requireContext(), "Checking GPS location for nearby healthcare providers...", Toast.LENGTH_SHORT).show();
    }

    private void detectAndSetUserLocation() {
        if (!hasLocationPermission()) return;

        if (fusedLocationClient == null) {
            return;
        }

        CancellationTokenSource tokenSource = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.getToken())
                .addOnSuccessListener(location -> {
                    if (!isAdded()) {
                        return;
                    }

                    if (location != null) {
                        currentSearchLatLng = new GeoPoint(location.getLatitude(), location.getLongitude());
                        Log.i(TAG, "GPS location obtained for provider search: " + currentSearchLatLng.getLatitude()
                                + "," + currentSearchLatLng.getLongitude());
                        if (mapView != null) mapView.getController().animateTo(currentSearchLatLng, 13.0, 500L);
                        executeProviderSearch(selectedCategory);
                        return;
                    }

                    currentSearchLatLng = null;
                    showLocationUnavailableState(selectedCategory);
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) {
                        return;
                    }
                    Log.e(TAG, "GPS location request failed", e);
                    currentSearchLatLng = null;
                    showLocationUnavailableState(selectedCategory);
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION_PERM) {
            boolean granted = false;
            for (int result : grantResults) granted |= result == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                if (myLocationOverlay != null) myLocationOverlay.enableMyLocation();
                checkGpsHardwareAndFetch();
            } else {
                if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                        && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                    // Permanently denied
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Location Permission Permanently Denied")
                            .setMessage("GPS permission is disabled in App Settings. Enable Location in Settings to automatically detect nearby medical assistance, or search manually by city above.")
                            .setPositiveButton("Open App Settings", (dialog, which) -> {
                                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                Uri uri = Uri.fromParts("package", requireContext().getPackageName(), null);
                                intent.setData(uri);
                                startActivity(intent);
                            })
                            .setNegativeButton("Search Manually", null)
                            .show();
                } else {
                    Toast.makeText(requireContext(), "Location permission denied. Enter city name manually above.", Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    private void showLocationUnavailableState(String category) {
        if (tvProviderSubtitle != null) {
            tvProviderSubtitle.setText("Enter a city or locality, or choose Use GPS. Location permission is optional for manual search.");
        }

        if (containerProviderResults != null) {
            containerProviderResults.removeAllViews();
            addStatusCard("Location needed", "Search for " + category + " by city, or grant location access with Use GPS.", true, category);
        }
    }

    private void addStatusCard(String titleText, String bodyText, boolean retry, String category) {
        if (!isAdded() || containerProviderResults == null) return;
        CardView card = new CardView(requireContext());
        card.setRadius(16f);
        card.setCardElevation(1f);
        card.setUseCompatPadding(true);
        card.setContentPadding(20, 16, 20, 16);
        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(requireContext());
        title.setText(titleText);
        title.setTextSize(15f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(0xFF3B1F2B);
        TextView body = new TextView(requireContext());
        body.setText(bodyText);
        body.setTextSize(13f);
        body.setTextColor(0xFF6E5A63);
        body.setPadding(0, 8, 0, 4);
        content.addView(title);
        content.addView(body);
        if (retry) {
            MaterialButton button = new MaterialButton(requireContext());
            boolean needsLocation = "Location needed".equals(titleText);
            button.setText(needsLocation ? "Use GPS" : "Retry search");
            button.setOnClickListener(v -> {
                if (needsLocation) promptAndRequestGpsLocation();
                else executeProviderSearch(category);
            });
            content.addView(button);
        }
        if ("Search unavailable".equals(titleText) || "No matching places found".equals(titleText)) {
            MaterialButton maps = new MaterialButton(requireContext());
            maps.setText("Search in Maps");
            maps.setOnClickListener(v -> {
                GeoPoint point = currentSearchLatLng;
                String enteredLocation = etLocationQuery != null && etLocationQuery.getText() != null
                        ? etLocationQuery.getText().toString().trim() : "";
                String query = category + (!enteredLocation.isEmpty() ? " near " + enteredLocation
                        : point == null ? "" : " near " + point.getLatitude() + "," + point.getLongitude());
                openMapsQuery(query);
            });
            content.addView(maps);
        }
        card.addView(content);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 16);
        containerProviderResults.addView(card, params);
    }

    private void executeProviderSearch(String category) {
        if (!isAdded() || containerProviderResults == null) return;
        String normalized = HealthcareSearchRules.normalizeCategory(category);
        if (normalized.isEmpty()) return;
        selectedCategory = normalized;
        int generation = searchGeneration.incrementAndGet();
        currentProviders.clear();
        currentDisplayCount = 0;
        containerProviderResults.removeAllViews();
        clearProviderMarkers();
        String userQuery = etLocationQuery != null && etLocationQuery.getText() != null
                ? etLocationQuery.getText().toString().trim() : "";
        if (!userQuery.isEmpty()) currentSearchLatLng = null;
        if (userQuery.isEmpty() && !MedicalLocationHelper.isValidLocation(currentSearchLatLng)) {
            showLocationUnavailableState(normalized);
            return;
        }

        if (tvProviderSubtitle != null) tvProviderSubtitle.setText("Searching OpenStreetMap data for " + normalized + "…");
        addStatusCard("Searching nearby", "Searching OpenStreetMap for " + normalized + " within "
                + (HealthcareSearchRules.DEFAULT_RADIUS_METERS / 1000) + " km…", false, normalized);
        ProgressBar progress = new ProgressBar(requireContext());
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        progressParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        progressParams.setMargins(0, 16, 0, 16);
        containerProviderResults.addView(progress, progressParams);
        Context appContext = requireContext().getApplicationContext();
        GeoPoint gpsPoint = currentSearchLatLng;
        executorService.execute(() -> {
            GeoPoint point;
            SearchOutcome outcome = null;
            try {
                point = userQuery.isEmpty() ? gpsPoint : geocodeCity(appContext, userQuery);
            } catch (Exception e) {
                Log.e(TAG, "Location lookup failed for category=" + normalized, e);
                point = null;
                outcome = SearchOutcome.failure(e.getMessage() == null
                        ? "Location lookup failed. Check the city or locality and retry." : e.getMessage());
            }
            if (outcome == null && !MedicalLocationHelper.isValidLocation(point)) {
                outcome = SearchOutcome.failure(userQuery.isEmpty()
                        ? "Location is unavailable. Enter a city or use GPS."
                        : "We could not find that city or locality. Check the spelling or try a nearby larger place.");
            } else if (outcome == null) {
                try {
                    Log.i(TAG, "Provider search started: category=" + normalized + ", lat=" + point.getLatitude()
                            + ", lon=" + point.getLongitude() + ", radiusMeters=" + HealthcareSearchRules.DEFAULT_RADIUS_METERS);
                    List<MedicalProvider> providers = fetchRealOverpassProviders(normalized, point);
                    outcome = SearchOutcome.success(point, providers);
                } catch (IOException e) {
                    Log.e(TAG, "Overpass request failed for category=" + normalized + " at "
                            + point.getLatitude() + "," + point.getLongitude(), e);
                    overpassCooldownUntilMs = Math.max(overpassCooldownUntilMs, System.currentTimeMillis() + 15_000L);
                    String detail = e instanceof java.net.SocketTimeoutException
                            ? "OpenStreetMap search timed out. Wait briefly and retry."
                            : (e.getMessage() == null ? "OpenStreetMap search is unavailable. Please retry." : e.getMessage());
                    outcome = SearchOutcome.failure(detail);
                } catch (Exception e) {
                    Log.e(TAG, "Could not parse/process Overpass result for category=" + normalized, e);
                    outcome = SearchOutcome.failure("OpenStreetMap returned data Mahila could not read ("
                            + e.getClass().getSimpleName() + "). Please retry.");
                }
            }
            SearchOutcome finalOutcome = outcome;
            mainHandler.post(() -> {
                if (!isAdded() || generation != searchGeneration.get() || getView() == null) return;
                displaySearchOutcome(normalized, finalOutcome, generation);
            });
        });
    }

    private void displaySearchOutcome(String category, SearchOutcome outcome, int generation) {
        if (!isAdded() || generation != searchGeneration.get()) return;
        if (containerProviderResults != null) containerProviderResults.removeAllViews();
        if (outcome.error != null) {
            if (tvProviderSubtitle != null) tvProviderSubtitle.setText(outcome.error);
            addStatusCard("Search unavailable", outcome.error, true, category);
            return;
        }
        currentSearchLatLng = outcome.location;
        showSearchCenter(outcome.location);
        if (tvProviderSubtitle != null) {
            tvProviderSubtitle.setText(outcome.providers.isEmpty()
                    ? "No named " + category.toLowerCase(Locale.ROOT) + " with matching OpenStreetMap healthcare tags were found within 10 km. Try another location or category."
                    : "Found " + outcome.providers.size() + " mapped " + category.toLowerCase(Locale.ROOT)
                    + " within 10 km. Results are sorted by distance; OSM records are not independently verified.");
        }
        addShareLocationCard(outcome.location);
        if (outcome.providers.isEmpty()) {
            addStatusCard("No matching places found", "OpenStreetMap may not have mapped providers for this area. Try another city, use a broader category, or open Maps to search independently.", true, category);
            return;
        }
        currentProviders = outcome.providers;
        // Cards are paginated for responsiveness, while every valid result gets a map marker.
        for (MedicalProvider provider : currentProviders) addProviderMarker(provider);
        renderNextProviderPage();
    }

    private void loadMoreProviders() {
        if (!isAdded() || currentDisplayCount >= currentProviders.size()) return;
        if (containerProviderResults.getChildCount() > 0
                && containerProviderResults.getChildAt(containerProviderResults.getChildCount() - 1) instanceof MaterialButton) {
            containerProviderResults.removeViewAt(containerProviderResults.getChildCount() - 1);
        }
        renderNextProviderPage();
    }

    private void renderNextProviderPage() {
        int end = Math.min(currentDisplayCount + HealthcareSearchRules.PAGE_SIZE, currentProviders.size());
        while (currentDisplayCount < end) addProviderCard(currentProviders.get(currentDisplayCount++));
        if (currentDisplayCount < currentProviders.size()) addLoadMoreButton();
    }

    private void addLoadMoreButton() {
        MaterialButton button = new MaterialButton(requireContext());
        button.setText("Load more results (" + currentDisplayCount + " of " + currentProviders.size() + ")");
        button.setOnClickListener(v -> loadMoreProviders());
        containerProviderResults.addView(button);
    }

    private void addProviderCard(MedicalProvider provider) {
        if (!isAdded() || containerProviderResults == null) return;
        CardView card = new CardView(requireContext());
        card.setRadius(16f);
        card.setCardElevation(2f);
        card.setContentPadding(20, 16, 20, 16);
        card.setOnClickListener(v -> {
            focusProvider(provider);
        });
        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(requireContext());
        name.setText(provider.name + " · " + provider.distanceStr);
        name.setTextSize(16f);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setTextColor(0xFF3B1F2B);
        TextView details = new TextView(requireContext());
        StringBuilder detailText = new StringBuilder(provider.facilityType);
        detailText.append(provider.specialty.isEmpty()
                ? "\nSpecialty not listed in source data" : "\nSpecialty listed: " + provider.specialty);
        detailText.append("\n").append(provider.address);
        detailText.append(provider.phone.isEmpty()
                ? "\nPhone not listed in source data" : "\nPhone listed: " + provider.phone);
        if (HealthcareSearchRules.GYNECOLOGISTS.equals(provider.category)) {
            detailText.append("\nQualifications and clinic affiliation are not provided by this map record.");
        }
        if (provider.website.isEmpty()) detailText.append("\nWebsite not listed in source data");
        if (provider.bookingUrl.isEmpty()) detailText.append("\nAppointment booking link not listed; availability is unknown");
        if (!provider.sourceUpdatedAt.isEmpty()) detailText.append("\nOSM data snapshot: ").append(provider.sourceUpdatedAt);
        detailText.append("\nOpenStreetMap community data · not independently verified");
        details.setText(detailText.toString());
        details.setTextSize(13f);
        details.setTextColor(0xFF6E5A63);
        details.setPadding(0, 6, 0, 8);
        content.addView(name);
        content.addView(details);
        LinearLayout actions = new LinearLayout(requireContext());
        actions.setOrientation(LinearLayout.HORIZONTAL);
        addActionButton(actions, "Directions", v -> openMapsDirections(provider));
        if (!provider.phone.isEmpty()) addActionButton(actions, "Call", v -> dialPhone(provider.phone));
        addActionButton(actions, "Copy address", v -> copyAddress(provider.address));
        content.addView(actions);
        if (!provider.website.isEmpty()) addActionButton(content, "Website (OSM listing)", v -> openWebLink(provider.website));
        if (!provider.bookingUrl.isEmpty()) addActionButton(content, "Booking link (availability not confirmed)", v -> openWebLink(provider.bookingUrl));
        addActionButton(content, "Open OSM source record", v -> openWebLink(
                "https://www.openstreetmap.org/" + provider.sourceId));
        card.addView(content);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 16);
        containerProviderResults.addView(card, params);
    }

    private void addProviderMarker(MedicalProvider provider) {
        if (mapView == null || !MedicalLocationHelper.isValidLocation(provider.latLng)) return;
        Marker marker = new Marker(mapView);
        marker.setPosition(provider.latLng);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(provider.name);
        marker.setSnippet(provider.address + " · " + provider.distanceStr);
        marker.setRelatedObject(provider.sourceId);
        marker.setSubDescription(provider.facilityType + (provider.specialty.isEmpty()
                ? "" : " · " + provider.specialty) + "\nOpenStreetMap community data, not independently verified.");
        marker.setOnMarkerClickListener((clicked, view) -> {
            focusProvider(provider);
            clicked.showInfoWindow();
            return true;
        });
        providerMarkers.add(marker);
        mapView.getOverlays().add(marker);
        mapView.invalidate();
    }

    private void focusProvider(MedicalProvider provider) {
        if (mapView == null || !MedicalLocationHelper.isValidLocation(provider.latLng)) return;
        mapView.getController().animateTo(provider.latLng, 16.0, 500L);
        for (Marker marker : providerMarkers) {
            if (provider.sourceId.equals(marker.getRelatedObject())) {
                marker.showInfoWindow();
                break;
            }
        }
    }

    private void clearProviderMarkers() {
        if (mapView != null) {
            if (searchCenterMarker != null) mapView.getOverlays().remove(searchCenterMarker);
            mapView.getOverlays().removeAll(providerMarkers);
            mapView.invalidate();
        }
        providerMarkers.clear();
        searchCenterMarker = null;
    }

    private void showSearchCenter(GeoPoint point) {
        clearProviderMarkers();
        if (mapView == null) return;
        mapView.getController().animateTo(point, 13.0, 500L);
        searchCenterMarker = new Marker(mapView);
        searchCenterMarker.setPosition(point);
        searchCenterMarker.setTitle("Selected search location");
        searchCenterMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapView.getOverlays().add(searchCenterMarker);
        mapView.invalidate();
    }

    private void addActionButton(LinearLayout container, String label, View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(requireContext());
        button.setText(label);
        button.setTextSize(11f);
        button.setCornerRadius(10);
        boolean horizontal = container.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                horizontal ? 0 : LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, horizontal ? 1f : 0f);
        params.setMarginEnd(6);
        button.setLayoutParams(params);
        button.setOnClickListener(listener);
        container.addView(button);
    }

    private static final class SearchOutcome {
        final GeoPoint location;
        final List<MedicalProvider> providers;
        final String error;

        private SearchOutcome(GeoPoint location, List<MedicalProvider> providers, String error) {
            this.location = location;
            this.providers = providers;
            this.error = error;
        }

        static SearchOutcome success(GeoPoint location, List<MedicalProvider> providers) {
            return new SearchOutcome(location, providers, null);
        }

        static SearchOutcome failure(String error) {
            return new SearchOutcome(null, java.util.Collections.emptyList(), error);
        }
    }

    private void addShareLocationCard(GeoPoint point) {
        CardView shareCard = new CardView(requireContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 16);
        shareCard.setLayoutParams(params);
        shareCard.setRadius(16f);
        shareCard.setCardElevation(1f);
        shareCard.setContentPadding(20, 20, 20, 20);

        LinearLayout shareLayout = new LinearLayout(requireContext());
        shareLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvShareTitle = new TextView(requireContext());
        tvShareTitle.setText("Selected Search Location");
        tvShareTitle.setTextSize(14f);
        tvShareTitle.setTextColor(0xFF3B1F2B);
        tvShareTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvShareBody = new TextView(requireContext());
        tvShareBody.setText("Lat/Lng: " + String.format(Locale.US, "%.4f, %.4f", point.getLatitude(), point.getLongitude()));
        tvShareBody.setTextSize(13f);
        tvShareBody.setTextColor(0xFF6E5A63);
        tvShareBody.setPadding(0, 4, 0, 10);

        LinearLayout shareBtnRow = new LinearLayout(requireContext());
        shareBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        MaterialButton btnOpenMaps = new MaterialButton(requireContext());
        btnOpenMaps.setText("Open Maps");
        btnOpenMaps.setTextSize(12f);
        btnOpenMaps.setCornerRadius(10);
        LinearLayout.LayoutParams b1Params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b1Params.setMarginEnd(8);
        btnOpenMaps.setLayoutParams(b1Params);
        btnOpenMaps.setOnClickListener(v -> openMapsQuery(point.getLatitude() + "," + point.getLongitude()));

        MaterialButton btnShareSheet = new MaterialButton(requireContext());
        btnShareSheet.setText("Share Location");
        btnShareSheet.setTextSize(12f);
        btnShareSheet.setCornerRadius(10);
        btnShareSheet.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnShareSheet.setOnClickListener(v -> shareLocationLink(point));

        shareBtnRow.addView(btnOpenMaps);
        shareBtnRow.addView(btnShareSheet);

        shareLayout.addView(tvShareTitle);
        shareLayout.addView(tvShareBody);
        shareLayout.addView(shareBtnRow);

        shareCard.addView(shareLayout);
        containerProviderResults.addView(shareCard);
    }

    private void shareLocationLink(GeoPoint point) {
        String mapsUrl = "https://www.openstreetmap.org/?mlat=" + point.getLatitude() + "&mlon=" + point.getLongitude()
                + "#map=16/" + point.getLatitude() + "/" + point.getLongitude();
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "My Location via Mahila Health");
        shareIntent.putExtra(Intent.EXTRA_TEXT, "Here is the location selected for healthcare search: " + mapsUrl);
        startActivity(Intent.createChooser(shareIntent, "Share Location Link"));
    }

    private GeoPoint geocodeCity(Context context, String cityName) {
        try {
            Geocoder geocoder = new Geocoder(context, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocationName(cityName, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                return new GeoPoint(addr.getLatitude(), addr.getLongitude());
            }
        } catch (Exception e) {
            Log.e(TAG, "City geocoding failed for query='" + cityName + "'", e);
            throw new IllegalStateException("Location lookup failed: "
                    + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()), e);
        }
        return null;
    }

    private List<MedicalProvider> fetchRealOverpassProviders(String category, GeoPoint center) throws Exception {
        long now = System.currentTimeMillis();
        if (now < overpassCooldownUntilMs) {
            throw new IOException("OpenStreetMap search is cooling down after a busy response. Wait briefly or use Search in Maps.");
        }
        synchronized (AssistanceFragment.class) {
            long waitMs = 2500L - (now - lastProviderRequestAtMs);
            if (waitMs > 0) Thread.sleep(waitMs);
            lastProviderRequestAtMs = System.currentTimeMillis();
        }
        String query = HealthcareSearchRules.buildOverpassQuery(category, center.getLatitude(), center.getLongitude());
        Log.d(TAG, "Overpass query category=" + category + ", center=" + center.getLatitude() + ","
                + center.getLongitude() + ", radiusMeters=" + HealthcareSearchRules.DEFAULT_RADIUS_METERS
                + ", query=" + query);
        HttpURLConnection connection = (HttpURLConnection) new URL("https://overpass-api.de/api/interpreter").openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(12_000);
        connection.setReadTimeout(35_000);
        connection.setRequestProperty("User-Agent", "MahilaHealthcareSearch/1.0 Android");
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        connection.setDoOutput(true);
        byte[] body = ("data=" + java.net.URLEncoder.encode(query, "UTF-8")).getBytes(StandardCharsets.UTF_8);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(body);
        } catch (IOException e) {
            connection.disconnect();
            throw e;
        }
        int status;
        try {
            status = connection.getResponseCode();
        } catch (IOException e) {
            connection.disconnect();
            Log.e(TAG, "Overpass did not return an HTTP response", e);
            throw e;
        }
        Log.i(TAG, "Overpass HTTP status=" + status + " category=" + category + " requestBytes=" + body.length);
        if (status != HttpURLConnection.HTTP_OK) {
            String errorDetail = readResponseSnippet(connection.getErrorStream());
            connection.disconnect();
            Log.e(TAG, "Overpass HTTP error=" + status + " response=" + errorDetail);
            if (status == 429) {
                overpassCooldownUntilMs = System.currentTimeMillis() + 60_000L;
                throw new IOException("OpenStreetMap is rate-limiting searches. Wait about a minute or use Search in Maps.");
            }
            if (status == 502 || status == 503 || status == 504) {
                overpassCooldownUntilMs = System.currentTimeMillis() + 20_000L;
                throw new IOException("OpenStreetMap search is temporarily busy. Wait briefly or use Search in Maps.");
            }
            throw new IOException("OpenStreetMap search returned HTTP " + status
                    + (errorDetail.isEmpty() ? ". Please retry." : ": " + errorDetail));
        }
        StringBuilder json = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) json.append(line);
        } finally {
            connection.disconnect();
        }
        JSONObject root = new JSONObject(json.toString());
        String remark = root.optString("remark", "");
        if (!remark.isEmpty()) throw new IOException("OpenStreetMap could not complete this search. Please retry.");
        JSONArray elements = root.optJSONArray("elements");
        Log.i(TAG, "Overpass response parsed: category=" + category + ", bytes="
                + json.toString().getBytes(StandardCharsets.UTF_8).length + ", elements="
                + (elements == null ? 0 : elements.length()) + ", remark=" + remark);
        String sourceUpdatedAt = root.optJSONObject("osm3s") == null ? ""
                : root.optJSONObject("osm3s").optString("timestamp_osm_base", "");
        Map<String, MedicalProvider> providers = new LinkedHashMap<>();
        if (elements == null) return new ArrayList<>();
        for (int i = 0; i < elements.length(); i++) {
            JSONObject element = elements.optJSONObject(i);
            if (element == null) continue;
            JSONObject tagsObject = element.optJSONObject("tags");
            if (tagsObject == null) continue;
            Map<String, String> tags = new HashMap<>();
            java.util.Iterator<String> keys = tagsObject.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                tags.put(key, tagsObject.optString(key, ""));
            }
            if (!HealthcareSearchRules.isRelevant(category, tags)) continue;

            JSONObject point = element.optJSONObject("center");
            double latitude = point == null ? element.optDouble("lat", Double.NaN) : point.optDouble("lat", Double.NaN);
            double longitude = point == null ? element.optDouble("lon", Double.NaN) : point.optDouble("lon", Double.NaN);
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                    || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) continue;
            double distance = HealthcareSearchRules.distanceKm(center.getLatitude(), center.getLongitude(), latitude, longitude);
            if (distance > HealthcareSearchRules.DEFAULT_RADIUS_METERS / 1000.0) continue;

            String address = buildAddress(tags, latitude, longitude);
            String phone = HealthcareSearchRules.firstNonBlank(tags, "phone", "contact:phone", "contact:mobile");
            String website = safeHttpUrl(HealthcareSearchRules.firstNonBlank(tags, "website", "contact:website", "url"));
            String bookingUrl = safeHttpUrl(HealthcareSearchRules.firstNonBlank(tags,
                    "contact:booking", "booking", "url:booking"));
            String facilityType = HealthcareSearchRules.firstNonBlank(tags, "healthcare", "amenity", "office");
            boolean medicallyTagged = "hospital".equals(tags.get("healthcare")) || "clinic".equals(tags.get("healthcare"))
                    || "doctor".equals(tags.get("healthcare")) || "centre".equals(tags.get("healthcare"))
                    || "center".equals(tags.get("healthcare")) || "midwife".equals(tags.get("healthcare"))
                    || "birthing_centre".equals(tags.get("healthcare")) || "healthcare".equals(tags.get("office"))
                    || "hospital".equals(tags.get("amenity")) || "clinic".equals(tags.get("amenity"))
                    || "doctors".equals(tags.get("amenity"));
            if (HealthcareSearchRules.WOMEN_CENTERS.equals(category) && !medicallyTagged) {
                String orgType = HealthcareSearchRules.firstNonBlank(tags, "social_facility", "office", "amenity");
                facilityType = "Non-medical support organization" + (orgType.isEmpty() ? "" : " (" + orgType + ")");
            }
            String specialty = HealthcareSearchRules.firstNonBlank(tags,
                    "healthcare:speciality", "healthcare:specialty", "doctor:speciality");
            String elementType = element.optString("type", "object");
            String id = elementType + "/" + element.optString("id", "");
            String name = HealthcareSearchRules.firstNonBlank(tags, "name", "official_name", "alt_name");
            if (name.isEmpty()) name = "Unnamed mapped facility (" + id + ")";
            String distanceText = String.format(Locale.US, "%.1f km", distance);
            providers.put(id, new MedicalProvider(name, category, address, phone, website, bookingUrl,
                    facilityType.isEmpty() ? "Type not specified in source data" : facilityType,
                    specialty, id, sourceUpdatedAt, distance, distanceText, new GeoPoint(latitude, longitude)));
        }
        List<MedicalProvider> sorted = new ArrayList<>(providers.values());
        sorted.sort((first, second) -> Double.compare(first.distanceKm, second.distanceKm));
        return sorted;
    }

    private String readResponseSnippet(java.io.InputStream stream) {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder snippet = new StringBuilder();
            char[] buffer = new char[512];
            int count;
            while (snippet.length() < 2000 && (count = reader.read(buffer, 0,
                    Math.min(buffer.length, 2000 - snippet.length()))) > 0) snippet.append(buffer, 0, count);
            return snippet.toString().replaceAll("\\s+", " ").trim();
        } catch (IOException e) {
            Log.w(TAG, "Unable to read Overpass error response", e);
            return "";
        }
    }

    private String buildAddress(Map<String, String> tags, double latitude, double longitude) {
        StringBuilder address = new StringBuilder();
        String houseNumber = HealthcareSearchRules.firstNonBlank(tags, "addr:housenumber");
        String street = HealthcareSearchRules.firstNonBlank(tags, "addr:street");
        if (!houseNumber.isEmpty() || !street.isEmpty()) {
            if (!houseNumber.isEmpty()) address.append(houseNumber);
            if (!houseNumber.isEmpty() && !street.isEmpty()) address.append(' ');
            if (!street.isEmpty()) address.append(street);
        }
        for (String key : new String[]{"addr:suburb", "addr:city", "addr:state", "addr:postcode", "addr:country"}) {
            String value = HealthcareSearchRules.firstNonBlank(tags, key);
            if (!value.isEmpty()) {
                if (address.length() > 0) address.append(", ");
                address.append(value);
            }
        }
        if (address.length() == 0) {
            return "Address not listed · Map location " + String.format(Locale.US, "%.5f, %.5f", latitude, longitude);
        }
        return address.toString();
    }

    private String safeHttpUrl(String value) {
        if (value == null || value.trim().isEmpty()) return "";
        String url = value.trim();
        return url.matches("(?i)^https?://[^\\s]+$") ? url : "";
    }

    private void openMapsQuery(String query) {
        Uri uri = Uri.parse("https://www.openstreetmap.org/search?query=" + Uri.encode(query));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            startActivity(mapIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "No map application or browser available.", Toast.LENGTH_SHORT).show();
        }
    }

    private void openMapsDirections(MedicalProvider provider) {
        if (provider.latLng == null) {
            openWebLink("https://www.openstreetmap.org/search?query=" + Uri.encode(provider.name + ", " + provider.address));
            return;
        }
        String destination = provider.latLng.getLatitude() + "," + provider.latLng.getLongitude();
        openWebLink("https://www.openstreetmap.org/directions?engine=fossgis_osrm_car&to=" + Uri.encode(destination));
    }

    private void openWebLink(String url) {
        if (!isAdded()) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "No browser or maps application is available.", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyAddress(String address) {
        if (!isAdded()) return;
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Healthcare provider address", address));
            Toast.makeText(requireContext(), "Address copied", Toast.LENGTH_SHORT).show();
        }
    }

    private void dialPhone(String number) {
        String uriStr = EmergencyContactsActivity.buildDialUriString(number);
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse(uriStr));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "No phone dialer application available.", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyRecommendedActions(TextView tvTitle, TextView tvBody) {
        if (tvTitle == null || tvBody == null) return;
        tvTitle.setText("Recommended next steps");
        tvBody.setText("Choose a care category to search nearby. These actions do not assume a diagnosis or require your date of birth.");
        if (!(tvBody.getParent() instanceof ViewGroup)) return;
        ViewGroup cardContent = (ViewGroup) tvBody.getParent();
        addRecommendationButton(cardContent, "Find a gynecologist", HealthcareSearchRules.GYNECOLOGISTS);
        addRecommendationButton(cardContent, "Find a hospital", HealthcareSearchRules.HOSPITALS);
        addRecommendationButton(cardContent, "Find a clinic", HealthcareSearchRules.CLINICS);
        addRecommendationButton(cardContent, "Find a women's health center", HealthcareSearchRules.WOMEN_CENTERS);
        MaterialButton emergencyButton = new MaterialButton(requireContext());
        emergencyButton.setText("Emergency help and contacts");
        emergencyButton.setCornerRadius(10);
        LinearLayout.LayoutParams emergencyParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        emergencyParams.topMargin = 8;
        emergencyButton.setLayoutParams(emergencyParams);
        emergencyButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), EmergencyContactsActivity.class)));
        cardContent.addView(emergencyButton);
    }

    private void addRecommendationButton(ViewGroup parent, String label, String category) {
        MaterialButton button = new MaterialButton(requireContext());
        button.setText(label);
        button.setCornerRadius(10);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = 8;
        button.setLayoutParams(params);
        button.setOnClickListener(v -> executeProviderSearch(category));
        parent.addView(button);
    }
}
