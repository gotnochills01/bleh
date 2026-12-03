package com.example.mahila;

import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.appbar.MaterialToolbar;

import org.json.JSONObject;

public class AiChatActivity extends BaseActivity {

    private LinearLayout containerChat;
    private EditText etPrompt;
    private ScrollView scrollChat;
    private MaterialButton btnSend;
    private LinearLayout loadingIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chat);

        containerChat = findViewById(R.id.container_chat_messages);
        etPrompt = findViewById(R.id.et_ai_prompt);
        scrollChat = findViewById(R.id.scroll_chat);
        btnSend = findViewById(R.id.btn_send_prompt);
        loadingIndicator = findViewById(R.id.layout_ai_loading);
        if (btnSend != null) btnSend.setText("");
        MaterialToolbar toolbar = findViewById(R.id.ai_toolbar);
        if (toolbar != null) toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }
        if (etPrompt != null) {
            etPrompt.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendMessage();
                    return true;
                }
                return false;
            });
        }

        addMessage("Hello! I am your Mahila AI Health Assistant. Ask me anything about menstrual health, PCOS, symptoms, nutrition, or wellness.", false);
    }

    private void setLoadingState(boolean isLoading) {
        if (loadingIndicator != null) loadingIndicator.setVisibility(isLoading ? android.view.View.VISIBLE : android.view.View.GONE);
        if (btnSend != null) {
            btnSend.setEnabled(!isLoading);
            btnSend.setContentDescription(isLoading ? "Sending message" : "Send message");
        }
        if (etPrompt != null) {
            etPrompt.setEnabled(!isLoading);
        }
    }

    private void sendMessage() {
        if (etPrompt == null) return;
        String query = etPrompt.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, getString(R.string.please_enter_prompt), Toast.LENGTH_SHORT).show();
            return;
        }

        addMessage(query, true);
        etPrompt.setText("");
        setLoadingState(true);

        try {
            TokenManager tokenManager = new TokenManager(this);
            JSONObject req = new JSONObject();
            req.put("prompt", query);
            req.put("category", "GENERAL");
            req.put("language", tokenManager.getLanguage());

            ApiClient.postRequest(this, ApiService.AI_CHAT, req, new ApiClient.ApiCallback<String>() {
                @Override
                public void onSuccess(String result) {
                    setLoadingState(false);
                    try {
                        JSONObject res = new JSONObject(result);
                        String status = res.optString("status", "OK");
                        String answer = res.optString("response", "");
                        if ("QUOTA_OR_RATE_LIMIT".equalsIgnoreCase(status)
                                || "QUOTA_EXCEEDED".equalsIgnoreCase(status)
                                || "RATE_LIMIT_EXCEEDED".equalsIgnoreCase(status)) {
                            addMessage(answer.isEmpty() ? "AI usage limit reached. Please try again later." : answer, false);
                            return;
                        }
                        String disclaimer = res.optString("disclaimer", "");
                        if (answer.trim().isEmpty()) {
                            addMessage("The backend returned an empty AI response. Please try again.", false);
                            return;
                        }

                        String displayText = answer;
                        if (!"OK".equalsIgnoreCase(status)
                                && !"PROVIDER_UNAVAILABLE".equalsIgnoreCase(status)) {
                            displayText = "Gemini status: " + status + "\n\n" + displayText;
                        }
                        if (!disclaimer.isEmpty()) {
                            displayText = displayText + "\n\n" + disclaimer;
                        }
                        addMessage(displayText, false);
                    } catch (Exception e) {
                        addMessage("Could not read the backend AI response. Please check the backend logs and try again.", false);
                    }
                }

                @Override
                public void onError(String message) {
                    setLoadingState(false);
                    String details = message == null || message.trim().isEmpty() ? "No error details were returned." : message;
                    addMessage("Could not reach the Mahila backend. " + details, false);
                }
            });
        } catch (Exception e) {
            setLoadingState(false);
            addMessage("Could not send your message to the Mahila backend. Please try again.", false);
        }
    }

    private void addMessage(String text, boolean isUser) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(16f);
        card.setCardElevation(1f);
        int horizontalPadding = (int) (16 * getResources().getDisplayMetrics().density);
        int verticalPadding = (int) (14 * getResources().getDisplayMetrics().density);
        card.setContentPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(15f);
        tv.setLineSpacing(2f, 1f);
        tv.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(this, R.font.nunito));

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int margin = (int) (32 * getResources().getDisplayMetrics().density);
        int bubbleWidth = Math.max(1, Math.min(screenWidth - margin, (int) (screenWidth * 0.88f)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(bubbleWidth, LinearLayout.LayoutParams.WRAP_CONTENT);
        int verticalMargin = (int) (5 * getResources().getDisplayMetrics().density);
        params.setMargins(0, verticalMargin, 0, verticalMargin);

        if (isUser) {
            params.gravity = Gravity.END;
            card.setCardBackgroundColor(0xFFF3E8EC); // Deep Plum light container
            tv.setTextColor(0xFF3B1F2B);
        } else {
            params.gravity = Gravity.START;
            card.setCardBackgroundColor(0xFFE4EFE6); // Sage Green light container
            tv.setTextColor(0xFF253D2A);
        }
        card.setLayoutParams(params);
        card.addView(tv);

        containerChat.addView(card);
        scrollChat.post(() -> scrollChat.fullScroll(ScrollView.FOCUS_DOWN));
    }
}
