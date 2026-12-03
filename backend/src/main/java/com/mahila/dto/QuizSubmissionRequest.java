package com.mahila.dto;

import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter @Setter
public class QuizSubmissionRequest {
    private String category;
    private String difficulty;
    private Integer score;
    private Integer total;
    private List<Long> questionIds;
    private List<Answer> answers;

    @Getter @Setter
    public static class Answer {
        private Long questionId;
        private Integer selectedOptionIndex;
    }
}
