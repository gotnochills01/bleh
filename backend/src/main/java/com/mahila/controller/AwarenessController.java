package com.mahila.controller;

import com.mahila.dto.QuizQuestionDTO;
import com.mahila.dto.QuizSubmissionRequest;
import com.mahila.dto.QuizProgressDTO;
import com.mahila.service.QuizService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/awareness")
public class AwarenessController {

    @Autowired
    private QuizService quizService;

    @GetMapping("/quizzes")
    public ResponseEntity<List<QuizQuestionDTO>> getQuizzes(Authentication authentication,
                                                           @RequestParam(name = "category", required = false) String category,
                                                           @RequestParam(name = "difficulty", required = false) String difficulty) {
        String email = authentication == null || authentication instanceof AnonymousAuthenticationToken
                || "anonymousUser".equals(authentication.getName()) ? null : authentication.getName();
        return ResponseEntity.ok(quizService.getQuestions(email, category, difficulty));
    }

    @PostMapping("/quizzes/submit")
    public ResponseEntity<Void> submitQuiz(Authentication authentication, @RequestBody QuizSubmissionRequest submission) {
        quizService.saveQuizScore(authentication.getName(), submission);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/quizzes/history")
    public ResponseEntity<List<QuizProgressDTO>> getQuizHistory(Authentication authentication) {
        return ResponseEntity.ok(quizService.getQuizHistory(authentication.getName()));
    }

    @GetMapping("/quizzes/history/{progressId}/answers")
    public ResponseEntity<List<com.mahila.dto.QuizAnswerDTO>> getQuizAnswers(Authentication authentication,@PathVariable Long progressId) {
        return ResponseEntity.ok(quizService.getAnswers(authentication.getName(),progressId));
    }
}
