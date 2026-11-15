package com.example.mahila;

import android.os.Bundle;
import android.widget.*;
import android.view.inputmethod.EditorInfo;
import androidx.appcompat.app.AppCompatActivity;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.AiChatResponseFormatter;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.SQLiteToMySQLMigrator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;
import org.json.JSONArray;

public class AiChatActivity extends BaseActivity {

    private LinearLayout containerChat;
    private EditText etPrompt;
    private ScrollView scrollChat;
    private MaterialButton btnSend;
    private ProgressBar progress;
    private boolean requestInProgress;
    private String pendingQuestion;
    // Recent successful turns are held only for this screen session; they are not persisted.
    private final JSONArray conversationHistory = new JSONArray();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chat);

        containerChat = findViewById(R.id.container_chat_messages);
        etPrompt = findViewById(R.id.et_ai_prompt);
        scrollChat = findViewById(R.id.scroll_chat);
        btnSend = findViewById(R.id.btn_send_prompt);
        progress = findViewById(R.id.progress_ai);

        int[] suggestionIds = {R.id.chip_ai_track, R.id.chip_ai_cramps, R.id.chip_ai_care};
        for (int id : suggestionIds) {
            Chip suggestion = findViewById(id);
            if (suggestion != null) suggestion.setOnClickListener(v -> {
                etPrompt.setText(suggestion.getText());
                etPrompt.setSelection(etPrompt.length());
                sendMessage();
            });
        }

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }
        if (etPrompt != null) {
            etPrompt.setOnEditorActionListener((view, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendMessage();
                    return true;
                }
                return false;
            });
        }

        if (savedInstanceState != null && savedInstanceState.containsKey("ai_conversation_history")) {
            try {
                JSONArray restored = new JSONArray(savedInstanceState.getString("ai_conversation_history", "[]"));
                for (int i = 0; i < restored.length(); i++) conversationHistory.put(restored.getJSONObject(i));
            } catch (Exception ignored) { conversationHistory.length(); }
        }
        if (conversationHistory.length() == 0) {
            addMessage("Hello! I am your Mahila AI Women's Health Assistant. Ask me about menstrual health, PCOS, symptoms, reproductive health, or wellbeing.", false);
        } else {
            for (int i = 0; i < conversationHistory.length(); i++) {
                JSONObject turn = conversationHistory.optJSONObject(i);
                if (turn != null) addMessage(turn.optString("text", ""), "user".equals(turn.optString("role")));
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString("ai_conversation_history", conversationHistory.toString());
        super.onSaveInstanceState(outState);
    }

    private void setLoadingState(boolean isLoading) {
        requestInProgress = isLoading;
        if (progress != null) progress.setVisibility(isLoading ? android.view.View.VISIBLE : android.view.View.GONE);
        if (btnSend != null) {
            btnSend.setEnabled(!isLoading);
            btnSend.setText(isLoading ? getString(R.string.thinking) : getString(R.string.send));
        }
        if (etPrompt != null) {
            etPrompt.setEnabled(!isLoading);
        }
    }

    private void sendMessage() {
        if (requestInProgress) return;
        if (etPrompt == null) return;
        String query = etPrompt.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, getString(R.string.please_enter_prompt), Toast.LENGTH_SHORT).show();
            return;
        }

        pendingQuestion = query;
        addMessage(query, true);
        etPrompt.setText("");
        setLoadingState(true);

        syncHealthRecordsThenAsk(query);
    }

    private void syncHealthRecordsThenAsk(String query) {
        SQLiteToMySQLMigrator.checkAndMigrate(this, new SQLiteToMySQLMigrator.MigrationCallback() {
            @Override public void onSuccess() { requestAiAnswer(query); }
            @Override public void onFailure(String error) {
                setLoadingState(false);
                showAiFailure("Your saved health records could not be synchronized, so personalized insights were not generated. Check your connection and retry.");
            }
        });
    }

    private void requestAiAnswer(String query) {
        try {
            TokenManager tokenManager = new TokenManager(this);
            JSONObject req = new JSONObject();
            req.put("prompt", query);
            req.put("category", "GENERAL");
            req.put("language", tokenManager.getLanguage());
            req.put("history", conversationHistory);

            ApiClient.postRequest(this, ApiService.AI_CHAT, req, new ApiClient.ApiCallback<String>() {
                @Override
                public void onSuccess(String result) {
                    setLoadingState(false);
                    try {
                        JSONObject res = new JSONObject(result);
                        String answer = res.optString("response", "");
                        String disclaimer = res.optString("disclaimer", "");
                        addMessage(AiChatResponseFormatter.format(answer, disclaimer), false);
                        rememberSuccessfulTurn(query, answer);
                        pendingQuestion = null;
                    } catch (Exception e) {
                        showAiFailure(getString(R.string.ai_invalid_response));
                    }
                }

                @Override
                public void onError(String message) {
                    setLoadingState(false);
                    showAiFailure(message);
                }
            });
        } catch (Exception e) {
            setLoadingState(false);
            showAiFailure(getString(R.string.ai_fallback_notice));
        }
    }

    private void rememberSuccessfulTurn(String query, String answer) throws Exception {
        conversationHistory.put(new JSONObject().put("role", "user").put("text", query));
        conversationHistory.put(new JSONObject().put("role", "model").put("text", answer));
        while (conversationHistory.length() > 12) {
            conversationHistory.remove(0);
            conversationHistory.remove(0);
        }
    }

    private void showAiFailure(String details) {
        String safeDetails = getString(R.string.ai_fallback_notice);
        if (details != null && !details.trim().isEmpty()) {
            int jsonStart = details.indexOf('{');
            if (jsonStart >= 0) {
                try {
                    String message = new JSONObject(details.substring(jsonStart)).optString("message", "");
                    if (!message.trim().isEmpty()) safeDetails = message.trim();
                } catch (Exception ignored) {
                    // Keep the safe localized message for unexpected response formats.
                }
            } else if (!details.startsWith("HTTP ")) {
                safeDetails = details.trim();
            }
        }
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(16f);
        card.setCardElevation(1f);
        card.setContentPadding(16, 12, 16, 12);
        card.setCardBackgroundColor(0xFFF4E8E8);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView text = new TextView(this);
        text.setText(safeDetails);
        text.setTextColor(0xFF3B1F2B);
        text.setTextSize(14f);
        body.addView(text);
        if (pendingQuestion != null) {
            MaterialButton retry = new MaterialButton(this);
            retry.setText("Retry");
            retry.setOnClickListener(v -> {
                if (requestInProgress || pendingQuestion == null) return;
                setLoadingState(true);
                syncHealthRecordsThenAsk(pendingQuestion);
            });
            body.addView(retry);
        }
        card.addView(body);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 8);
        card.setLayoutParams(params);
        containerChat.addView(card);
        scrollChat.post(() -> scrollChat.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void addMessage(String text, boolean isUser) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(16f);
        card.setCardElevation(1f);
        float density = getResources().getDisplayMetrics().density;
        card.setContentPadding(Math.round(16 * density), Math.round(12 * density),
                Math.round(16 * density), Math.round(12 * density));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        int maxBubbleWidth = Math.round(getResources().getDisplayMetrics().widthPixels * 0.86f);
        tv.setMaxWidth(Math.max(160, maxBubbleWidth - Math.round(32 * density)));
        tv.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(this, R.font.nunito));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 8);

        if (isUser) {
            params.gravity = android.view.Gravity.END;
            card.setCardBackgroundColor(0xFFF3E8EC); // Deep Plum light container
            tv.setTextColor(0xFF3B1F2B);
        } else {
            params.gravity = android.view.Gravity.START;
            card.setCardBackgroundColor(0xFFE4EFE6); // Sage Green light container
            tv.setTextColor(0xFF253D2A);
        }
        card.setLayoutParams(params);
        card.addView(tv);

        containerChat.addView(card);
        scrollChat.post(() -> scrollChat.fullScroll(ScrollView.FOCUS_DOWN));
    }
}
