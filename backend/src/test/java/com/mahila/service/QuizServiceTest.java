package com.mahila.service;

import com.mahila.model.User;
import com.mahila.model.UserQuizProgress;
import com.mahila.repository.UserQuizProgressRepository;
import com.mahila.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private UserQuizProgressRepository progressRepository;
    @InjectMocks private QuizService quizService;

    @Test
    void quizScoreIsWrittenForAuthenticatedAccountAndHistoryIsScopedToIt() {
        User account = User.builder().id(7L).email("owner@example.com").name("Owner").passwordHash("hash").build();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(account));
        when(progressRepository.save(any(UserQuizProgress.class))).thenAnswer(call -> {
            UserQuizProgress progress = call.getArgument(0);
            progress.setId(9L);
            progress.setCompletedAt(LocalDateTime.of(2026, 10, 28, 12, 0));
            return progress;
        });

        quizService.saveQuizScore("owner@example.com", "Menstrual Basics", "BEGINNER", 8, 10);

        verify(progressRepository).save(argThat(progress -> progress.getUser().getId().equals(7L)
                && progress.getScore() == 8 && progress.getTotalQuestions() == 10));
        UserQuizProgress stored = UserQuizProgress.builder().id(9L).user(account).category("Menstrual Basics")
                .difficulty("BEGINNER").score(8).totalQuestions(10)
                .completedAt(LocalDateTime.of(2026, 10, 28, 12, 0)).build();
        when(progressRepository.findByUserIdOrderByCompletedAtDesc(7L)).thenReturn(List.of(stored));

        var history = quizService.getQuizProgress("owner@example.com");
        assertEquals(1, history.size());
        assertEquals(8, history.get(0).getScore());
        verify(progressRepository).findByUserIdOrderByCompletedAtDesc(7L);
    }
}
