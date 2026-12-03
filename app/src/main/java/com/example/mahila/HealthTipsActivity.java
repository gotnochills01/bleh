package com.example.mahila;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

public class HealthTipsActivity extends AppCompatActivity {

    private AppPreferences preferences;

    private final String[] tipTitles = {
        "Stay hydrated",
        "Gentle movement",
        "Rest when you need it",
        "Period hygiene",
        "Balanced nutrition & iron",
        "Managing cramps safely",
        "Tracking periods & symptoms",
        "Emotional wellbeing",
        "When to seek medical advice",
        "Warmth & relaxation",
        "Skin & self-care",
        "Consistent sleep schedule"
    };

    private final int[] cardIds = {
        R.id.card_tip_hydrated,
        R.id.card_tip_movement,
        R.id.card_tip_rest,
        R.id.card_tip_hygiene,
        R.id.card_tip_nutrition,
        R.id.card_tip_cramps,
        R.id.card_tip_tracking,
        R.id.card_tip_emotional,
        R.id.card_tip_medical,
        R.id.card_tip_warmth,
        R.id.card_tip_skincare,
        R.id.card_tip_sleep
    };

    private final int[] titleIds = {
        R.id.text_tip_hydrated_title,
        R.id.text_tip_movement_title,
        R.id.text_tip_rest_title,
        R.id.text_tip_hygiene_title,
        R.id.text_tip_nutrition_title,
        R.id.text_tip_cramps_title,
        R.id.text_tip_tracking_title,
        R.id.text_tip_emotional_title,
        R.id.text_tip_medical_title,
        R.id.text_tip_warmth_title,
        R.id.text_tip_skincare_title,
        R.id.text_tip_sleep_title
    };

    private final TextView[] titleViews = new TextView[12];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_health_tips);

        View root = findViewById(R.id.health_tips_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.health_tips_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Health Tips");
        }
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        preferences = new AppPreferences(this);

        for (int i = 0; i < 12; i++) {
            final int index = i;
            titleViews[i] = findViewById(titleIds[i]);
            View card = findViewById(cardIds[i]);
            if (card != null) {
                card.setOnClickListener(v -> saveTip(tipTitles[index]));
            }
        }

        showLastOpenedTip();
    }

    @Override
    protected void onResume() {
        super.onResume();
        showLastOpenedTip();
    }

    private void saveTip(String title) {
        String userEmail = preferences.getCurrentUserEmail();
        if (userEmail.isEmpty()) {
            Toast.makeText(this, "Guest Mode: Health tip preferences are not saved.", Toast.LENGTH_SHORT).show();
            return;
        }
        preferences.saveLastHealthTip(userEmail, title);
        showLastOpenedTip();
        Toast.makeText(this, "Saved \"" + title + "\" as your last opened tip", Toast.LENGTH_SHORT).show();
    }

    private void showLastOpenedTip() {
        String userEmail = preferences.getCurrentUserEmail();
        String lastTip = preferences.getLastHealthTip(userEmail);
        for (int i = 0; i < 12; i++) {
            if (titleViews[i] != null) {
                titleViews[i].setText(labelFor(tipTitles[i], lastTip));
            }
        }
    }

    private String labelFor(String title, String lastTip) {
        if (!lastTip.isEmpty() && title.equals(lastTip)) {
            return title + " (last opened)";
        }
        return title;
    }
}
