package com.example.mahila;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.dto.QuizQuestionDTO;
import com.google.android.material.chip.ChipGroup;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class QuizActivity extends AppCompatActivity {

    private TextView tvQuestionText, tvCount, tvExplanation;
    private RadioGroup rgOptions;
    private RadioButton rbOpt0, rbOpt1, rbOpt2, rbOpt3;
    private ProgressBar pbQuiz;
    private ChipGroup cgCategoryFilters;
    private Button btnNext;

    private List<QuizQuestionDTO> questions = new ArrayList<>();
    private int currentIndex = 0;
    private int score = 0;
    private boolean isSubmitting = false;
    private final List<JSONObject> submittedAnswers = new ArrayList<>();
    private final List<String> answerReview = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        tvQuestionText    = findViewById(R.id.tv_question_text);
        tvCount           = findViewById(R.id.tv_question_count);
        rgOptions         = findViewById(R.id.rg_options);
        rbOpt0            = findViewById(R.id.rb_opt0);
        rbOpt1            = findViewById(R.id.rb_opt1);
        rbOpt2            = findViewById(R.id.rb_opt2);
        rbOpt3            = findViewById(R.id.rb_opt3);
        pbQuiz            = findViewById(R.id.pb_quiz);

        btnNext = findViewById(R.id.btn_next_question);
        if (btnNext != null) {
            btnNext.setOnClickListener(v -> submitAnswer());
        }

        loadQuestionsForCategory(null);
    }

    private void loadQuestionsForCategory(String category) {
        questions.clear();
        currentIndex = 0;
        score = 0;
        submittedAnswers.clear();
        answerReview.clear();
        isSubmitting = false;

        String endpoint = ApiService.QUIZZES;
        if (category != null && !category.trim().isEmpty()) {
            try { endpoint += "?category=" + java.net.URLEncoder.encode(category, "UTF-8"); }
            catch (java.io.UnsupportedEncodingException ignored) { }
        }
        ApiClient.getRequest(this, endpoint, new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                try {
                    JSONArray arr = new JSONArray(result);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject obj = arr.getJSONObject(i);
                        QuizQuestionDTO q = new QuizQuestionDTO();
                        q.setId(obj.has("id") && !obj.isNull("id") ? obj.optLong("id") : null);
                        q.setCategory(obj.optString("category"));
                        q.setDifficulty(obj.optString("difficulty"));
                        q.setQuestionText(obj.optString("questionText"));
                        q.setCorrectOptionIndex(obj.optInt("correctOptionIndex", 0));
                        q.setExplanation(obj.optString("explanation", ""));
                        List<String> optList = readOptions(obj);
                        if (q.getQuestionText() == null || q.getQuestionText().trim().isEmpty()
                                || q.getCorrectOptionIndex() == null
                                || q.getCorrectOptionIndex() < 0 || q.getCorrectOptionIndex() >= optList.size()) {
                            throw new org.json.JSONException("Quiz question is incomplete");
                        }
                        q.setOptions(optList);
                        q.shuffleOptions(new java.util.Random());
                        questions.add(q);
                    }
                    if (questions.isEmpty()) showLoadError("No quiz questions are available. Please try again later.");
                    else displayQuestion();
                } catch (Exception e) {
                    showLoadError("Could not read quiz questions from the server. Please try again.");
                }
            }

            @Override
            public void onError(String message) {
                showLoadError("Could not load quiz questions. Check your connection and try again.");
            }
        });
    }

    /** Accepts the backend DTO's options array and legacy optionA-optionD JSON fields. */
    private List<String> readOptions(JSONObject question) throws org.json.JSONException {
        List<String> options = new ArrayList<>();
        JSONArray array = question.optJSONArray("options");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, "").trim();
                if (!value.isEmpty() && !"null".equalsIgnoreCase(value)) options.add(value);
            }
        }
        if (options.size() != 4) {
            options.clear();
            String[] keys = {"optionA", "optionB", "optionC", "optionD"};
            for (String key : keys) {
                String value = question.optString(key, "").trim();
                if (value.isEmpty() || "null".equalsIgnoreCase(value)) {
                    throw new org.json.JSONException("Quiz response is missing " + key);
                }
                options.add(value);
            }
        }
        if (options.size() != 4) throw new org.json.JSONException("Quiz response must contain four answer choices");
        return options;
    }

    private void showLoadError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    private void displayQuestion() {
        isSubmitting = false;
        if (btnNext != null) btnNext.setEnabled(true);

        if (currentIndex >= questions.size()) {
            showScoreSummary();
            return;
        }

        QuizQuestionDTO q = questions.get(currentIndex);
        if (tvCount != null) tvCount.setText("Question " + (currentIndex + 1) + " of " + questions.size());
        if (pbQuiz != null) {
            pbQuiz.setMax(questions.size());
            pbQuiz.setProgress(currentIndex + 1);
        }

        if (tvQuestionText != null) tvQuestionText.setText(q.getQuestionText());
        List<String> opts = q.getOptions();
        if (rbOpt0 != null) rbOpt0.setText(opts.get(0));
        if (rbOpt1 != null) rbOpt1.setText(opts.get(1));
        if (rbOpt2 != null) rbOpt2.setText(opts.get(2));
        if (rbOpt3 != null) rbOpt3.setText(opts.get(3));

        if (rgOptions != null) rgOptions.clearCheck();
    }

    private void submitAnswer() {
        if (isSubmitting) return;

        if (rgOptions == null) return;
        int checkedId = rgOptions.getCheckedRadioButtonId();
        if (checkedId == -1) {
            Toast.makeText(this, "Please select an answer!", Toast.LENGTH_SHORT).show();
            return;
        }

        isSubmitting = true;
        if (btnNext != null) btnNext.setEnabled(false);

        int selectedIdx = -1;
        if (checkedId == R.id.rb_opt0) selectedIdx = 0;
        else if (checkedId == R.id.rb_opt1) selectedIdx = 1;
        else if (checkedId == R.id.rb_opt2) selectedIdx = 2;
        else if (checkedId == R.id.rb_opt3) selectedIdx = 3;

        QuizQuestionDTO q = questions.get(currentIndex);
        try { submittedAnswers.add(new JSONObject().put("questionId", q.getId()).put("selectedOptionIndex", q.getOriginalOptionIndex(selectedIdx))); }
        catch (org.json.JSONException ignored) { }
        boolean answerCorrect = selectedIdx == q.getCorrectOptionIndex();
        String chosenText = selectedIdx >= 0 && selectedIdx < q.getOptions().size() ? q.getOptions().get(selectedIdx) : "";
        String correctText = q.getOptions().get(q.getCorrectOptionIndex());
        String explanation = q.getExplanation() == null ? "" : q.getExplanation().trim();
        answerReview.add((currentIndex + 1) + ". " + q.getQuestionText()
                + "\nYour answer: " + chosenText + (answerCorrect ? " (correct)" : " (incorrect)")
                + "\nCorrect answer: " + correctText
                + (explanation.isEmpty() ? "" : "\nWhy: " + explanation));
        if (answerCorrect) {
            score++;
        }
        currentIndex++;
        String feedback = (answerCorrect ? "Correct." : "Incorrect.")
                + "\n\nCorrect answer: " + q.getOptions().get(q.getCorrectOptionIndex());
        if (q.getExplanation() != null && !q.getExplanation().trim().isEmpty()) {
            feedback += "\n\nExplanation: " + q.getExplanation().trim();
        }
        new AlertDialog.Builder(this)
                .setTitle(answerCorrect ? "Correct answer" : "Review answer")
                .setMessage(feedback)
                .setPositiveButton(currentIndex >= questions.size() ? "Finish" : "Next question",
                        (dialog, which) -> displayQuestion())
                .setCancelable(false)
                .show();
    }

    private void showScoreSummary() {
        boolean signedIn = new com.example.mahila.api.TokenManager(this).getToken() != null
                && !new com.example.mahila.api.TokenManager(this).getToken().trim().isEmpty();
        if (signedIn) submitQuizProgress();
        StringBuilder finalMessage = new StringBuilder("Your Score: ").append(score).append(" / ").append(questions.size())
                .append("\n\nAnswer review:\n\n");
        for (String answer : answerReview) finalMessage.append(answer).append("\n\n");
        finalMessage.append(signedIn ? "Educational quiz only; this is not a medical diagnosis."
                : "Sign in to save quiz progress and view history. This quiz is educational, not a medical diagnosis.");
        AlertDialog.Builder summary = new AlertDialog.Builder(this)
                .setTitle("Quiz Completed")
                .setMessage(finalMessage.toString())
                .setPositiveButton("Retry Quiz", (dialog, which) -> {
                    loadQuestionsForCategory(null);
                })
                .setNegativeButton("Close", (dialog, which) -> finish())
                .setCancelable(false);
        if (signedIn) summary.setNeutralButton("View history", (dialog, which) -> loadQuizHistory());
        summary.show();
    }

    private void loadQuizHistory() {
        ApiClient.getRequest(this,ApiService.QUIZ_HISTORY,new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray rows=new JSONArray(response); String[] labels=new String[rows.length()];
                    for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);labels[i]=row.optString("completedAt","")+" — "+row.optInt("score")+"/"+row.optInt("totalQuestions");}
                    if(labels.length==0) new AlertDialog.Builder(QuizActivity.this).setTitle("Quiz history").setMessage("No completed quizzes yet.").setPositiveButton("Close",null).show();
                    else new AlertDialog.Builder(QuizActivity.this).setTitle("Quiz history").setItems(labels,(dialog,which)->loadQuizAnswers(rows.optJSONObject(which))).setPositiveButton("Close",null).show();
                } catch(Exception e){Toast.makeText(QuizActivity.this,"Quiz history could not be read",Toast.LENGTH_SHORT).show();}
            }
            @Override public void onError(String message){Toast.makeText(QuizActivity.this,"Quiz history unavailable: "+message,Toast.LENGTH_LONG).show();}
        });
    }

    private void loadQuizAnswers(JSONObject attempt) {
        if (attempt == null) return;
        long id = attempt.optLong("id", -1);
        if (id <= 0) return;
        ApiClient.getRequest(this, ApiService.QUIZ_ANSWERS + id + "/answers", new ApiClient.ApiCallback<String>() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray rows = new JSONArray(response); StringBuilder details = new StringBuilder();
                    for (int i=0; i<rows.length(); i++) { JSONObject row=rows.getJSONObject(i); details.append(i+1).append(". ").append(row.optString("questionText")).append("\nYour answer: ").append(row.optString("selectedAnswer")).append(row.optBoolean("correct")?" (correct)":" (incorrect)").append("\n\n"); }
                    new AlertDialog.Builder(QuizActivity.this).setTitle("Answers").setMessage(details.length()==0?"No individual answers were stored for this attempt.":details.toString()).setPositiveButton("Close",null).show();
                } catch(Exception e){Toast.makeText(QuizActivity.this,"Answers could not be read",Toast.LENGTH_SHORT).show();}
            }
            @Override public void onError(String message){Toast.makeText(QuizActivity.this,"Answers unavailable: "+message,Toast.LENGTH_LONG).show();}
        });
    }

    private void submitQuizProgress() {
        try {
            org.json.JSONObject body = new org.json.JSONObject();
            body.put("category", "General Awareness");
            body.put("difficulty", "MIXED");
            body.put("score", score);
            body.put("total", questions.size());
            org.json.JSONArray ids = new org.json.JSONArray();
            for (QuizQuestionDTO q : questions) if (q.getId() != null) ids.put(q.getId());
            body.put("questionIds", ids);
            org.json.JSONArray answerRows = new org.json.JSONArray();
            for (JSONObject answer : submittedAnswers) answerRows.put(answer);
            body.put("answers", answerRows);
            ApiClient.postRequest(this, ApiService.QUIZ_SUBMIT, body, new ApiClient.ApiCallback<String>() {
                @Override public void onSuccess(String result) { }
                @Override public void onError(String message) { Toast.makeText(QuizActivity.this, "Quiz score could not be saved.", Toast.LENGTH_SHORT).show(); }
            });
        } catch (org.json.JSONException e) {
            Toast.makeText(this, "Quiz score could not be saved.", Toast.LENGTH_SHORT).show();
        }
    }
}
