package com.example.mahila;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

public class LandingActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AppPreferences appPreferences = new AppPreferences(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_landing);

        View root = findViewById(R.id.landing_root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        MaterialButton btnGetStarted = findViewById(R.id.btn_get_started);
        TextView tvLoginPrompt = findViewById(R.id.tv_login_prompt);

        if (btnGetStarted != null) {
            btnGetStarted.setOnClickListener(v -> {
                if (appPreferences.isLoggedIn()) {
                    openMainActivity();
                } else {
                    startActivity(new Intent(LandingActivity.this, LoginActivity.class));
                }
            });
        }

        if (tvLoginPrompt != null) {
            tvLoginPrompt.setOnClickListener(v -> {
                startActivity(new Intent(LandingActivity.this, LoginActivity.class));
            });
        }
    }

    private void openMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
