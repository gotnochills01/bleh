package com.mahila.service;

import com.mahila.dto.QuizSubmissionRequest;
import com.mahila.model.*;
import com.mahila.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QuizServiceTest {
    private QuizQuestionRepository questions;
    private UserQuizQuestionHistoryRepository history;
    private UserQuizProgressRepository progress;
    private UserRepository users;
    private QuizService service;
    private User user;

    @BeforeEach void setUp() {
        questions = mock(QuizQuestionRepository.class);
        history = mock(UserQuizQuestionHistoryRepository.class);
        progress = mock(UserQuizProgressRepository.class);
        users = mock(UserRepository.class);
        service = new QuizService(progress, history, questions, users, org.mockito.Mockito.mock(com.mahila.repository.UserQuizAnswerRepository.class));
        user = User.builder().id(7L).email("quiz@example.test").build();
        when(users.findByEmail("quiz@example.test")).thenReturn(Optional.of(user));
        when(history.findRecentlyAnsweredQuestionIds(eq(7L), any())).thenReturn(Collections.emptyList());
    }

    @Test void selectsAtMostTenDistinctQuestionsFromDatabase() {
        when(questions.findByActiveTrue()).thenReturn(questionBank(25));
        List<com.mahila.dto.QuizQuestionDTO> selected = service.getQuestions("quiz@example.test", null, null);
        assertEquals(10, selected.size());
        assertEquals(10, selected.stream().map(com.mahila.dto.QuizQuestionDTO::getId).distinct().count());
        assertTrue(selected.stream().allMatch(q -> q.getOptions().size() == 4));
    }

    @Test void randomSelectionCanProduceDifferentAttemptsFromSameBank() {
        when(questions.findByActiveTrue()).thenReturn(questionBank(30));
        Set<Set<Long>> attempts = new HashSet<>();
        for (int i = 0; i < 8; i++) {
            Set<Long> ids = new HashSet<>();
            service.getQuestions("quiz@example.test", null, null).forEach(q -> ids.add(q.getId()));
            attempts.add(ids);
        }
        assertTrue(attempts.size() > 1, "Repeated requests should be randomized from the available bank");
    }

    @Test void fillsTenQuestionsWithRecentItemsWhenFewerThanTenAreFresh() {
        when(questions.findByActiveTrue()).thenReturn(questionBank(12));
        when(history.findRecentlyAnsweredQuestionIds(eq(7L), any())).thenReturn(Arrays.asList(1L, 2L, 3L));
        List<com.mahila.dto.QuizQuestionDTO> selected = service.getQuestions("quiz@example.test", null, null);
        assertEquals(10, selected.size());
        assertEquals(10, selected.stream().map(com.mahila.dto.QuizQuestionDTO::getId).distinct().count());
        assertTrue(selected.stream().anyMatch(q -> Arrays.asList(1L, 2L, 3L).contains(q.getId())));
    }

    @Test void servesTenUniqueQuestionsToGuestWithoutReadingUserHistory() {
        when(questions.findByActiveTrue()).thenReturn(questionBank(15));
        List<com.mahila.dto.QuizQuestionDTO> selected = service.getQuestions(null, null, null);
        assertEquals(10, selected.size());
        assertEquals(10, selected.stream().map(com.mahila.dto.QuizQuestionDTO::getId).distinct().count());
        verifyNoInteractions(users, history);
    }

    @Test void returnsOlderQuestionsWhenAllHaveBeenAnsweredRecently() {
        when(questions.findByActiveTrue()).thenReturn(questionBank(5));
        when(history.findRecentlyAnsweredQuestionIds(eq(7L), any())).thenReturn(Arrays.asList(1L, 2L, 3L, 4L, 5L));
        assertEquals(5, service.getQuestions("quiz@example.test", null, null).size());
    }

    @Test void storesProgressAndDistinctQuestionHistoryWithoutChangingLegacyRows() {
        when(questions.findAllById(anyIterable())).thenReturn(questionBank(2));
        QuizSubmissionRequest submission = new QuizSubmissionRequest();
        submission.setCategory("General Awareness");
        submission.setDifficulty("MIXED");
        submission.setScore(1);
        submission.setTotal(2);
        submission.setQuestionIds(Arrays.asList(1L, 1L, 2L));
        service.saveQuizScore("quiz@example.test", submission);
        verify(history).recordAnswer(7L, 1L);
        verify(history).recordAnswer(7L, 2L);
        verify(progress).save(any(UserQuizProgress.class));
    }

    private List<QuizQuestion> questionBank(int count) {
        List<QuizQuestion> bank = new ArrayList<>();
        for (long id = 1; id <= count; id++) bank.add(QuizQuestion.builder().id(id).questionKey("q" + id)
                .category("Menstrual Basics").difficulty("BEGINNER").questionText("Question " + id)
                .optionA("A").optionB("B").optionC("C").optionD("D").correctOptionIndex(0)
                .explanation("Educational information").active(true).build());
        return bank;
    }
}
