package com.example.mahila.ui.awareness;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.text.TextUtils;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.example.mahila.AwarenessDetailActivity;
import com.example.mahila.QuizActivity;
import com.example.mahila.R;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.chip.ChipGroup;
import org.json.JSONArray;
import org.json.JSONObject;

public class AwarenessFragment extends Fragment {
    private LinearLayout categoriesContainer;
    private String currentFilter = "all";
    private String quizProgressSummary = "Loading your saved quiz progress…";

    private static final String[][] ARTICLES = new String[][]{
            {"Menstrual Basics & Cycle Biology", "basics", "3 min read", "• Follicular Phase: Estrogen rises, building uterine lining.\n• Ovulatory Phase: Peak fertility window lasting ~24–36 hours.\n• Luteal Phase: Progesterone dominates before menarche.\n\nKey Takeaway: Understanding your cycle length variance helps differentiate regular fluctuations from hormonal imbalances.", "WHO & ACOG Evidence Guidelines"},
            {"PCOS & Endometriosis Symptom Care", "pcos", "5 min read", "• PCOS: Insulin resistance & androgen elevation causing irregular periods.\n• Endometriosis: Tissue similar to uterine lining growing outside uterus, causing chronic pelvic pain.\n\nIllustrative Scenario: Priya (age 24) experienced severe cramps and 45-day cycles. Consultation revealed mild PCOS; dietary changes and targeted care improved regularity.", "NIH Women's Health Research"},
            {"Menstrual Hygiene & Safety Standards", "hygiene", "4 min read", "• Change pads every 4–6 hours; menstrual cups every 8–12 hours.\n• Wash hands before and after product changes to prevent bacterial infection.\n• Avoid scented wash products that alter vaginal pH levels.", "CDC Reproductive Health Standards"},
            {"Myths vs Facts: Period Care", "myths", "3 min read", "• Myth: Exercise is unsafe during periods.\n• Fact: Gentle exercise reduces dysmenorrhea and releases endorphins.\n• Myth: Period pain is always normal.\n• Fact: Severe pain causing fainting or nausea requires medical evaluation.", "Johns Hopkins Medicine"}
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_awareness, container, false);

        Button btnStartQuiz = root.findViewById(R.id.btn_start_quiz);
        if (btnStartQuiz != null) {
            btnStartQuiz.setOnClickListener(v -> startActivity(new Intent(requireContext(), QuizActivity.class)));
        }

        LinearLayout containerCategories = root.findViewById(R.id.container_categories);
        categoriesContainer = containerCategories;
        ChipGroup chipGroup = root.findViewById(R.id.cg_awareness_filters);

        renderArticles(containerCategories, "all");

        if (chipGroup != null) {
            chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
                String tag = "all";
                if (checkedId == R.id.chip_filter_basics) tag = "basics";
                else if (checkedId == R.id.chip_filter_pcos) tag = "pcos";
                else if (checkedId == R.id.chip_filter_hygiene) tag = "hygiene";
                else if (checkedId == R.id.chip_filter_myths) tag = "myths";
                currentFilter = tag;
                renderArticles(containerCategories, tag);
            });
        }
        ApiClient.getRequest(requireContext(), ApiService.QUIZ_PROGRESS, new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray items = new JSONArray(response);
                    if (items.length() == 0) quizProgressSummary = "No completed quizzes saved yet.";
                    else {
                        JSONObject latest = items.getJSONObject(0);
                        quizProgressSummary = "Completed quizzes: " + items.length() + "  •  Latest: "
                                + latest.optInt("score") + "/" + latest.optInt("totalQuestions") + "  •  "
                                + latest.optString("category", "Quiz");
                    }
                } catch (Exception e) { quizProgressSummary = "Quiz progress is temporarily unavailable."; }
                if (isAdded()) renderArticles(categoriesContainer, currentFilter);
            }
            @Override public void onError(String error) {
                quizProgressSummary = "Quiz progress is unavailable while offline.";
                if (isAdded()) renderArticles(categoriesContainer, currentFilter);
            }
        });

        return root;
    }

    private void renderArticles(LinearLayout container, String filterTag) {
        if (container == null) return;
        container.removeAllViews();

        TextView progress = new TextView(requireContext());
        progress.setText(quizProgressSummary);
        progress.setTextSize(14f);
        progress.setTextColor(MaterialColors.getColor(progress, com.google.android.material.R.attr.colorOnSurfaceVariant));
        progress.setPadding(8, 10, 8, 14);
        container.addView(progress);

        for (String[] article : ARTICLES) {
            String title = article[0];
            String tag = article[1];
            String readTime = article[2];
            String content = article[3];
            String source = article[4];

            if (!filterTag.equals("all") && !tag.equals(filterTag)) {
                continue;
            }

            CardView card = new CardView(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, 0, 10);
            card.setLayoutParams(params);
            card.setRadius(20f);
            card.setCardElevation(1f);
            card.setCardBackgroundColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainerLow));
            card.setContentPadding(18, 16, 18, 16);

            LinearLayout itemLayout = new LinearLayout(requireContext());
            itemLayout.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = new TextView(requireContext());
            tvTitle.setText(title + "  •  " + readTime);
            tvTitle.setTextSize(16f);
            tvTitle.setTextColor(MaterialColors.getColor(tvTitle, com.google.android.material.R.attr.colorOnSurface));
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvBody = new TextView(requireContext());
            tvBody.setText(getArticleExcerpt(content));
            tvBody.setTextSize(14f);
            tvBody.setTextColor(MaterialColors.getColor(tvBody, com.google.android.material.R.attr.colorOnSurfaceVariant));
            tvBody.setMaxLines(2);
            tvBody.setEllipsize(TextUtils.TruncateAt.END);
            tvBody.setPadding(0, 8, 0, 6);
            tvBody.setLineSpacing(4f, 1f);

            TextView tvSource = new TextView(requireContext());
            tvSource.setText("Source: " + source + "  (Tap to open in-app page)");
            tvSource.setTextSize(12f);
            tvSource.setTextColor(MaterialColors.getColor(tvSource, com.google.android.material.R.attr.colorTertiary));
            tvSource.setTypeface(null, android.graphics.Typeface.BOLD);

            itemLayout.addView(tvTitle);
            itemLayout.addView(tvBody);
            itemLayout.addView(tvSource);
            card.addView(itemLayout);

            card.setOnClickListener(v -> {
                Intent detailIntent = new Intent(requireContext(), AwarenessDetailActivity.class);
                detailIntent.putExtra(AwarenessDetailActivity.EXTRA_TITLE, title);
                detailIntent.putExtra(AwarenessDetailActivity.EXTRA_READ_TIME, readTime);
                detailIntent.putExtra(AwarenessDetailActivity.EXTRA_CONTENT, content);
                detailIntent.putExtra(AwarenessDetailActivity.EXTRA_SOURCE, source);
                detailIntent.putExtra(AwarenessDetailActivity.EXTRA_TAG, tag);
                startActivity(detailIntent);
            });

            container.addView(card);
        }

        // Medical Disclaimer Banner
        CardView disclaimerCard = new CardView(requireContext());
        LinearLayout.LayoutParams dParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dParams.setMargins(0, 12, 0, 24);
        disclaimerCard.setLayoutParams(dParams);
        disclaimerCard.setRadius(18f);
        disclaimerCard.setCardElevation(0f);
        disclaimerCard.setCardBackgroundColor(MaterialColors.getColor(disclaimerCard, com.google.android.material.R.attr.colorSurfaceContainer));
        disclaimerCard.setContentPadding(16, 14, 16, 14);

        TextView tvDisclaimer = new TextView(requireContext());
        tvDisclaimer.setText("Educational information only; it is not personal medical advice. See each article's sources and speak with a qualified clinician for individual care.");
        tvDisclaimer.setTextSize(12f);
        tvDisclaimer.setTextColor(MaterialColors.getColor(tvDisclaimer, com.google.android.material.R.attr.colorOnSurfaceVariant));
        tvDisclaimer.setLineSpacing(3f, 1f);

        disclaimerCard.addView(tvDisclaimer);
        container.addView(disclaimerCard);
    }

    private String getArticleExcerpt(String content) {
        if (content == null) return "";
        String compact = content.replace('\n', ' ').replace("•", " ").replaceAll("\\s+", " ").trim();
        String[] sentences = compact.split("(?<=[.!?])\\s+", 2);
        return sentences.length > 0 ? sentences[0] : compact;
    }
}
