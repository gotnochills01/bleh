package com.example.mahila.ui.assistance;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mahila.R;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AssistanceFragment extends Fragment {

    private static final int REQ_GPS_PERM = 301;

    private TextInputEditText etLocationQuery;
    private MaterialButton btnSearchCenters, btnUseCurrentLocation, btnResetChecklist, btnReadNextTip;
    private ChipGroup chipGroupCategories;
    private RecyclerView rvHealthcareCenters, rvHealthChecklist, rvGovSchemes, rvEmergencyHelplines;
    private LinearLayout layoutNoResults;

    private TextView tvChecklistProgress, tvTipTitle, tvTipBody;
    private Chip chipTipCategory;
    private LinearProgressIndicator progressChecklist;

    private HealthcareCenterRepository centerRepository;
    private HealthcareCenterAdapter centerAdapter;
    private HealthChecklistManager checklistManager;
    private HealthChecklistAdapter checklistAdapter;

    private FusedLocationProviderClient fusedLocationClient;
    private String currentCategoryFilter = "All Facilities";
    private int currentTipIndex = 0;
    private boolean checklistSignInNoticeShown;

    private final List<HealthTip> healthTips = new ArrayList<>();

    private static class HealthTip {
        final String category;
        final String title;
        final String body;

        HealthTip(String category, String title, String body) {
            this.category = category;
            this.title = title;
            this.body = body;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_assistance, container, false);

        centerRepository = new HealthcareCenterRepository();
        checklistManager = new HealthChecklistManager(requireContext());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext());

        initViews(root);
        setupHealthcareSearchSection();
        setupChecklistSection();
        setupGovSchemesSection();
        setupEmergencyHelplinesSection();
        setupHealthTipsSection();

        return root;
    }

    private void initViews(View root) {
        etLocationQuery = root.findViewById(R.id.et_location_query);
        btnSearchCenters = root.findViewById(R.id.btn_search_centers);
        btnUseCurrentLocation = root.findViewById(R.id.btn_use_current_location);
        chipGroupCategories = root.findViewById(R.id.chip_group_categories);
        rvHealthcareCenters = root.findViewById(R.id.rv_healthcare_centers);
        layoutNoResults = root.findViewById(R.id.layout_no_results);

        tvChecklistProgress = root.findViewById(R.id.tv_checklist_progress);
        progressChecklist = root.findViewById(R.id.progress_checklist);
        btnResetChecklist = root.findViewById(R.id.btn_reset_checklist);
        rvHealthChecklist = root.findViewById(R.id.rv_health_checklist);

        rvGovSchemes = root.findViewById(R.id.rv_gov_schemes);
        rvEmergencyHelplines = root.findViewById(R.id.rv_emergency_helplines);

        chipTipCategory = root.findViewById(R.id.chip_tip_category);
        tvTipTitle = root.findViewById(R.id.tv_tip_title);
        tvTipBody = root.findViewById(R.id.tv_tip_body);
        btnReadNextTip = root.findViewById(R.id.btn_read_next_tip);
    }

    private void setupHealthcareSearchSection() {
        centerAdapter = new HealthcareCenterAdapter(requireContext());
        rvHealthcareCenters.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvHealthcareCenters.setAdapter(centerAdapter);

        performCenterSearch();

        btnSearchCenters.setOnClickListener(v -> performCenterSearch());

        if (btnUseCurrentLocation != null) {
            btnUseCurrentLocation.setOnClickListener(v -> handleOptionalGpsSearch());
        }

        etLocationQuery.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performCenterSearch();
                return true;
            }
            return false;
        });

        chipGroupCategories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_cat_govt) {
                currentCategoryFilter = "Government Hospitals";
            } else if (checkedId == R.id.chip_cat_women) {
                currentCategoryFilter = "Women's Healthcare Centres";
            } else if (checkedId == R.id.chip_cat_maternity) {
                currentCategoryFilter = "Maternity Hospitals";
            } else if (checkedId == R.id.chip_cat_gyno) {
                currentCategoryFilter = "Gynaecology Clinics";
            } else if (checkedId == R.id.chip_cat_diagnostic) {
                currentCategoryFilter = "Diagnostic Centres";
            } else {
                currentCategoryFilter = "All Facilities";
            }
            performCenterSearch();
        });
    }

    private void performCenterSearch() {
        String query = etLocationQuery.getText() != null ? etLocationQuery.getText().toString().trim() : "";
        List<HealthcareCenter> results = centerRepository.searchCenters(query, currentCategoryFilter);

        if (results.isEmpty()) {
            rvHealthcareCenters.setVisibility(View.GONE);
            layoutNoResults.setVisibility(View.VISIBLE);
        } else {
            layoutNoResults.setVisibility(View.GONE);
            rvHealthcareCenters.setVisibility(View.VISIBLE);
            centerAdapter.updateCenters(results);
        }
    }

    private void handleOptionalGpsSearch() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQ_GPS_PERM);
            return;
        }

        fetchLocationAndPopulateQuery();
    }

    private void fetchLocationAndPopulateQuery() {
        LocationManager lm = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        boolean gpsEnabled = false;
        if (lm != null) {
            try { gpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER); } catch (Exception ignored) {}
        }

        if (!gpsEnabled) {
            Toast.makeText(requireContext(), "Location services are turned off. Please type your city name above.", Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(requireContext(), "Detecting your current location...", Toast.LENGTH_SHORT).show();

        CancellationTokenSource tokenSource = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.getToken())
                .addOnSuccessListener(location -> {
                    if (!isAdded()) return;
                    if (location != null) {
                        try {
                            Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
                            List<Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                            if (addresses != null && !addresses.isEmpty()) {
                                Address addr = addresses.get(0);
                                String locality = addr.getLocality() != null ? addr.getLocality() :
                                        (addr.getSubAdminArea() != null ? addr.getSubAdminArea() : addr.getAdminArea());
                                if (locality != null && !locality.isEmpty()) {
                                    etLocationQuery.setText(locality);
                                    performCenterSearch();
                                    Toast.makeText(requireContext(), "Found location: " + locality, Toast.LENGTH_SHORT).show();
                                    return;
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                    Toast.makeText(requireContext(), "Location detected. Type city name above for precise search.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Unable to fetch GPS location. Type city name above.", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_GPS_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchLocationAndPopulateQuery();
            } else {
                Toast.makeText(requireContext(), "Location permission denied. Enter your city or PIN code above manually.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void setupChecklistSection() {
        checklistAdapter = new HealthChecklistAdapter(requireContext(), (item, isChecked) -> {
            checklistManager.setItemCompleted(item.getId(), isChecked,
                    this::updateChecklistUI,
                    message -> { if (isAdded()) Toast.makeText(requireContext(), "Checklist could not be saved to your account", Toast.LENGTH_LONG).show(); });
        });

        rvHealthChecklist.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvHealthChecklist.setAdapter(checklistAdapter);

        if (btnResetChecklist != null) {
            btnResetChecklist.setOnClickListener(v -> {
                checklistManager.resetDailyChecklist(this::updateChecklistUI,
                        message -> { if (isAdded()) Toast.makeText(requireContext(), "Checklist could not be reset on the server", Toast.LENGTH_LONG).show(); });
            });
        }

        updateChecklistUI();
    }

    private void updateChecklistUI() {
        checklistManager.getChecklist(items -> {
            if (!isAdded()) return;
            checklistAdapter.setItems(items);
            int count = checklistManager.getCompletedCount(items);
            int percentage = checklistManager.getProgressPercentage(items);
            if (tvChecklistProgress != null) tvChecklistProgress.setText(percentage + "% Completed • " + count + " of " + items.size() + " daily tasks");
            if (progressChecklist != null) progressChecklist.setProgress(percentage, true);
        }, message -> {
            if (!isAdded() || checklistSignInNoticeShown) return;
            checklistSignInNoticeShown = true;
            View anchor = requireActivity().findViewById(R.id.bottom_navigation);
            Snackbar notice = Snackbar.make(rvHealthChecklist,
                    "Sign in and connect to load your saved checklist", Snackbar.LENGTH_SHORT);
            if (anchor != null) notice.setAnchorView(anchor);
            notice.show();
        });
    }

    private void setupGovSchemesSection() {
        List<GovScheme> schemes = new ArrayList<>();
        schemes.add(new GovScheme(
                "s1",
                "Ayushman Bharat – PM-JAY",
                "World's largest government-funded health assurance scheme providing cashless hospitalization.",
                "Poor, vulnerable families identified via SEC 2011 census database.",
                "₹5 Lakh cashless health coverage per family per year for secondary and tertiary care hospitalization.",
                "https://pmjay.gov.in/"
        ));

        schemes.add(new GovScheme(
                "s2",
                "Pradhan Mantri Surakshit Matritva Abhiyan (PMSMA)",
                "Guarantees free, quality antenatal care and comprehensive health checkups for pregnant women.",
                "All pregnant women in their 2nd & 3rd trimesters of pregnancy.",
                "Free specialist antenatal checkups on the 9th of every month across accredited government health facilities.",
                "https://pmsma.mohfw.gov.in/"
        ));

        schemes.add(new GovScheme(
                "s3",
                "Janani Suraksha Yojana (JSY)",
                "Safe motherhood intervention under National Health Mission promoting institutional deliveries.",
                "Pregnant women from BPL/SC/ST families giving birth at government hospitals.",
                "Direct cash transfer assistance (₹1,400 rural / ₹1,000 urban) to reduce maternal and neonatal mortality.",
                "https://nhm.gov.in/index1.php?lang=1&level=3&sublinkid=841&lid=309"
        ));

        schemes.add(new GovScheme(
                "s4",
                "Janani Shishu Suraksha Karyakram (JSSK)",
                "Eliminates out-of-pocket expenses for pregnant women & sick infants accessing public healthcare.",
                "All pregnant women delivering at public health institutions & sick infants up to 1 year.",
                "Free delivery (including C-section), free medicines, diagnostic tests, blood transfusion & free transport.",
                "https://nhm.gov.in/index1.php?lang=1&level=3&sublinkid=842&lid=310"
        ));

        schemes.add(new GovScheme(
                "s5",
                "Pradhan Mantri Bhartiya Janaushadhi Pariyojana",
                "Provides quality generic medicines and affordable oxo-biodegradable sanitary napkins.",
                "Open to all citizens across Jan Aushadhi Kendras nationwide.",
                "High quality generic medicines at 50%-90% lower cost & 'Suvidha' eco-friendly sanitary pads at ₹1 per pad.",
                "https://janaushadhi.gov.in/"
        ));

        GovSchemeAdapter adapter = new GovSchemeAdapter(requireContext(), schemes);
        rvGovSchemes.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvGovSchemes.setAdapter(adapter);
    }

    private void setupEmergencyHelplinesSection() {
        List<AssistanceHelpline> helplines = new ArrayList<>();
        helplines.add(new AssistanceHelpline("National Emergency Response System", "112", "All-in-one emergency response for police, fire, medical emergency services.", "* Nationwide active 24/7 helpline."));
        helplines.add(new AssistanceHelpline("Ambulance Emergency", "108", "Free emergency medical ambulance & patient transport services.", "* Operational in participating states."));
        helplines.add(new AssistanceHelpline("Women Helpline", "181", "24/7 confidential helpline for women affected by violence or seeking emergency care.", "* Toll-free women support helpline."));
        helplines.add(new AssistanceHelpline("Tele-MANAS Mental Health Support", "14416", "Tele Mental Health Assistance and Networking Across States by Ministry of Health.", "* Free 24/7 mental health counseling."));
        helplines.add(new AssistanceHelpline("National Health Helpline", "104", "Medical guidance, health information & grievance redressal hotline.", "* Available in selected states."));

        AssistanceHelplineAdapter adapter = new AssistanceHelplineAdapter(requireContext(), helplines);
        rvEmergencyHelplines.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvEmergencyHelplines.setAdapter(adapter);
    }

    private void setupHealthTipsSection() {
        healthTips.add(new HealthTip("Menstrual Hygiene", "Sanitary Care & Hygiene Practices", "Change sanitary pads or menstrual cups every 4-6 hours. Wash with gentle warm water and avoid harsh scented soaps to maintain natural pH balance."));
        healthTips.add(new HealthTip("Nutrition & Iron", "Iron-Rich Foods for Haemoglobin", "Include spinach, beetroot, chickpeas, lentils, dates, and Vitamin C rich citrus fruits to boost iron absorption and combat fatigue."));
        healthTips.add(new HealthTip("Mental Wellness", "Stress Reduction & Self-Care", "Practice 10 minutes of deep breathing, mindfulness meditation, or gentle yoga daily to balance cortisol stress hormones."));
        healthTips.add(new HealthTip("Physical Fitness", "Pelvic Floor & Core Strength", "Incorporate daily Kegel exercises and 30 minutes of brisk walking to support reproductive health, circulation, and joint flexibility."));
        healthTips.add(new HealthTip("Personal Hygiene", "Intimate Care & Breathable Fabrics", "Wear clean, breathable cotton underwear and avoid tight synthetic clothing to prevent fungal or bacterial infections."));
        healthTips.add(new HealthTip("Preventive Healthcare", "Regular Pap Smears & Breast Self-Exams", "Perform monthly breast self-examinations after your period ends, and schedule routine cervical cancer Pap smears with your gynecologist every 3 years."));

        displayCurrentTip();

        if (btnReadNextTip != null) {
            btnReadNextTip.setOnClickListener(v -> {
                currentTipIndex = (currentTipIndex + 1) % healthTips.size();
                displayCurrentTip();
            });
        }
    }

    private void displayCurrentTip() {
        if (healthTips.isEmpty()) return;
        HealthTip tip = healthTips.get(currentTipIndex);
        if (chipTipCategory != null) chipTipCategory.setText(tip.category);
        if (tvTipTitle != null) tvTipTitle.setText(tip.title);
        if (tvTipBody != null) tvTipBody.setText(tip.body);
    }
}
