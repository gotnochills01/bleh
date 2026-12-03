package com.example.mahila;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.example.mahila.api.TokenManager;
import com.example.mahila.ui.assistance.AssistanceFragment;
import com.example.mahila.ui.awareness.AwarenessFragment;
import com.example.mahila.ui.home.HomeFragment;
import com.example.mahila.ui.insights.InsightsFragment;
import com.example.mahila.ui.profile.ProfileFragment;
import com.example.mahila.ui.tracker.TrackerFragment;
import com.example.mahila.utils.LocaleHelper;
import com.example.mahila.utils.SQLiteToMySQLMigrator;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

public class MainActivity extends BaseActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private NavigationView navigationView;
    private TokenManager tokenManager;
    private AppPreferences appPreferences;

    @Override protected void onResume() {
        super.onResume();
        com.example.mahila.notifications.NotificationHistorySync.flush(this, () -> { });
        com.example.mahila.notifications.ReminderScheduler.syncRemoteReminders(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tokenManager = new TokenManager(this);
        appPreferences = new AppPreferences(this);
        LocaleHelper.setLocale(this, tokenManager.getLanguage());

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        drawerLayout = findViewById(R.id.drawer_layout);
        toolbar = findViewById(R.id.main_toolbar);
        navigationView = findViewById(R.id.navigation_view);
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        drawerLayout.setScrimColor(ContextCompat.getColor(this, R.color.deep_plum));

        // Edge-to-edge window insets
        View mainCoordinator = findViewById(R.id.main_coordinator);
        View fragmentContainer = findViewById(R.id.fragment_container);
        if (mainCoordinator != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainCoordinator, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                toolbar.setPadding(0, systemBars.top, 0, 0);
                bottomNav.setPadding(0, 0, 0, systemBars.bottom);
                // Keep scrollable tab content above the full measured navigation bar,
                // including its system-bar inset on gesture-navigation devices.
                bottomNav.post(() -> {
                    int navigationHeight = bottomNav.getHeight();
                    if (navigationHeight <= 0 || fragmentContainer == null) return;
                    android.view.ViewGroup.LayoutParams rawParams = fragmentContainer.getLayoutParams();
                    if (rawParams instanceof android.view.ViewGroup.MarginLayoutParams) {
                        android.view.ViewGroup.MarginLayoutParams params =
                                (android.view.ViewGroup.MarginLayoutParams) rawParams;
                        if (params.bottomMargin != navigationHeight) {
                            params.bottomMargin = navigationHeight;
                            fragmentContainer.setLayoutParams(params);
                        }
                    }
                });
                return insets;
            });
        }

        // Toolbar Navigation Drawer toggle
        toolbar.setNavigationOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        // Setup Drawer Header Info
        View headerView = navigationView.getHeaderView(0);
        if (headerView != null) {
            TextView tvTitle = headerView.findViewById(R.id.tv_drawer_app_title);
            TextView tvName = headerView.findViewById(R.id.tv_drawer_user_name);
            TextView tvEmail = headerView.findViewById(R.id.tv_drawer_user_email);
            // The header keeps its light gradient in both themes; enforce matching dark text at runtime.
            if (tvTitle != null) tvTitle.setTextColor(ContextCompat.getColor(this, R.color.drawer_header_text));
            if (tvName != null) {
                String userName = tokenManager.getUserName();
                tvName.setText(userName != null && !userName.isEmpty() ? userName : getString(R.string.mahila_user_default));
                tvName.setTextColor(ContextCompat.getColor(this, R.color.drawer_header_text));
            }
            if (tvEmail != null) {
                String userEmail = tokenManager.getUserEmail();
                if (userEmail == null || userEmail.isEmpty()) {
                    userEmail = appPreferences.getCurrentUserEmail();
                }
                tvEmail.setText(userEmail != null && !userEmail.isEmpty() ? userEmail : getString(R.string.guest_mode_label));
                tvEmail.setTextColor(ContextCompat.getColor(this, R.color.drawer_header_secondary));
            }
        }

        navigationView.setNavigationItemSelectedListener(this);
        navigationView.setCheckedItem(R.id.drawer_insights);

        // Bottom Navigation Tab Switching
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                selectedFragment = new HomeFragment();
                toolbar.setTitle(R.string.app_name);
            } else if (itemId == R.id.nav_tracker) {
                selectedFragment = new TrackerFragment();
                toolbar.setTitle(R.string.period_tracker_title);
            } else if (itemId == R.id.nav_assistance) {
                selectedFragment = new AssistanceFragment();
                toolbar.setTitle(R.string.medical_assistance_title);
            } else if (itemId == R.id.nav_awareness) {
                selectedFragment = new AwarenessFragment();
                toolbar.setTitle(R.string.awareness_hub_title);
            } else if (itemId == R.id.nav_profile) {
                selectedFragment = new ProfileFragment();
                toolbar.setTitle(R.string.profile_health_title);
            }

            if (selectedFragment != null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, selectedFragment)
                        .commit();
                return true;
            }
            return false;
        });

        // Check if intent launched with specific tab request (e.g. from MedicalAssistanceActivity)
        String openTab = getIntent() != null ? getIntent().getStringExtra("OPEN_TAB") : null;
        if (savedInstanceState == null) {
            if ("ASSISTANCE".equalsIgnoreCase(openTab)) {
                bottomNav.setSelectedItemId(R.id.nav_assistance);
            } else if ("INSIGHTS".equalsIgnoreCase(openTab)) {
                navigateToInsights();
            } else {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new HomeFragment())
                        .commit();
                toolbar.setTitle(R.string.app_name);
            }
        }

        // Safe background SQLite to MySQL migration check
        SQLiteToMySQLMigrator.checkAndMigrate(this, new SQLiteToMySQLMigrator.MigrationCallback() {
            @Override
            public void onSuccess() {
                // Migrated cleanly or already up-to-date
            }

            @Override
            public void onFailure(String error) {
                // Offline mode preserved with local SQLite
            }
        });
    }

    public void navigateToInsights() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new InsightsFragment())
                .commit();
        if (toolbar != null) {
            toolbar.setTitle(R.string.insights_analytics_title);
        }
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.drawer_insights) {
            navigationView.setCheckedItem(id);
            navigateToInsights();
        } else if (id == R.id.drawer_nutrition) {
            navigationView.setCheckedItem(id);
            startActivity(new Intent(this, NutritionActivity.class));
        } else if (id == R.id.drawer_health_tips) {
            navigationView.setCheckedItem(id);
            startActivity(new Intent(this, HealthTipsActivity.class));
        } else if (id == R.id.drawer_settings || id == R.id.drawer_language) {
            navigationView.setCheckedItem(id == R.id.drawer_settings ? R.id.drawer_settings : R.id.drawer_language);
            startActivity(new Intent(this, SettingsActivity.class));
        } else if (id == R.id.drawer_emergency_contacts) {
            navigationView.setCheckedItem(id);
            startActivity(new Intent(this, EmergencyContactsActivity.class));
        } else if (id == R.id.drawer_notifications) {
            navigationView.setCheckedItem(id);
            startActivity(new Intent(this, NotificationHistoryActivity.class));
        } else if (id == R.id.drawer_privacy) {
            navigationView.setCheckedItem(id);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.drawer_privacy_title)
                    .setMessage(R.string.drawer_privacy_message)
                    .setPositiveButton(R.string.got_it, null)
                    .show();
        } else if (id == R.id.drawer_about) {
            navigationView.setCheckedItem(id);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.drawer_about_title)
                    .setMessage(R.string.drawer_about_message)
                    .setPositiveButton(R.string.close, null)
                    .show();
        } else if (id == R.id.drawer_logout) {
            navigationView.setCheckedItem(id);
            tokenManager.clear();
            appPreferences.logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }
}
