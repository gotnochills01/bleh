package com.example.mahila.dto;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

public class QuizQuestionDTO {
    private Long id;
    private String category;
    private String difficulty;
    private String questionText;
    private List<String> options;
    private Integer correctOptionIndex;
    private String explanation;
    // Maps each displayed choice position back to the database's original choice position.
    private List<Integer> originalOptionIndexes = new ArrayList<>();

    public QuizQuestionDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }

    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options; }

    public void shuffleOptions(Random random) {
        if (options == null) return;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) order.add(i);
        Collections.shuffle(order, random);
        List<String> shuffled = new ArrayList<>();
        int shuffledCorrectIndex = -1;
        for (int i = 0; i < order.size(); i++) {
            int originalIndex = order.get(i);
            shuffled.add(options.get(originalIndex));
            if (correctOptionIndex != null && originalIndex == correctOptionIndex) shuffledCorrectIndex = i;
        }
        options = shuffled;
        originalOptionIndexes = order;
        if (shuffledCorrectIndex >= 0) correctOptionIndex = shuffledCorrectIndex;
    }

    public int getOriginalOptionIndex(int displayedIndex) {
        return originalOptionIndexes != null && displayedIndex >= 0 && displayedIndex < originalOptionIndexes.size()
                ? originalOptionIndexes.get(displayedIndex) : displayedIndex;
    }

    public Integer getCorrectOptionIndex() { return correctOptionIndex; }
    public void setCorrectOptionIndex(Integer correctOptionIndex) { this.correctOptionIndex = correctOptionIndex; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}
