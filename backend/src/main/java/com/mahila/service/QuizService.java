package com.mahila.service;

import com.mahila.dto.QuizQuestionDTO;
import com.mahila.dto.QuizSubmissionRequest;
import com.mahila.dto.QuizProgressDTO;
import com.mahila.dto.QuizAnswerDTO;
import com.mahila.model.*;
import com.mahila.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class QuizService {
    private static final int QUIZ_SIZE = 10;
    private static final int RECENT_DAYS = 30;
    private final UserQuizProgressRepository progressRepository;
    private final UserQuizQuestionHistoryRepository historyRepository;
    private final QuizQuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final UserQuizAnswerRepository answerRepository;

    public QuizService(UserQuizProgressRepository progressRepository,
                       UserQuizQuestionHistoryRepository historyRepository,
                       QuizQuestionRepository questionRepository,
                       UserRepository userRepository,
                       UserQuizAnswerRepository answerRepository) {
        this.progressRepository = progressRepository;
        this.historyRepository = historyRepository;
        this.questionRepository = questionRepository;
        this.userRepository = userRepository;
        this.answerRepository = answerRepository;
    }

    @Transactional(readOnly = true)
    public List<QuizQuestionDTO> getQuestions(String email, String category, String difficulty) {
        User user = email == null || email.isBlank() ? null
                : userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
        List<QuizQuestion> pool = questionRepository.findByActiveTrue().stream()
                .filter(q -> category == null || category.isBlank() || "all".equalsIgnoreCase(category) || q.getCategory().equalsIgnoreCase(category))
                .filter(q -> difficulty == null || difficulty.isBlank() || "all".equalsIgnoreCase(difficulty) || q.getDifficulty().equalsIgnoreCase(difficulty))
                .collect(Collectors.toList());
        Set<Long> recentlyAnswered = user == null ? Collections.emptySet()
                : new HashSet<>(historyRepository.findRecentlyAnsweredQuestionIds(user.getId(), LocalDateTime.now().minusDays(RECENT_DAYS)));
        List<QuizQuestion> fresh = pool.stream().filter(q -> !recentlyAnswered.contains(q.getId())).collect(Collectors.toList());
        Collections.shuffle(fresh);
        List<QuizQuestion> selection = new ArrayList<>(fresh.subList(0, Math.min(QUIZ_SIZE, fresh.size())));
        // Fill from older questions if fewer than ten unseen questions remain, without duplicates.
        if (selection.size() < QUIZ_SIZE) {
            List<QuizQuestion> older = pool.stream().filter(q -> !selection.contains(q)).collect(Collectors.toList());
            Collections.shuffle(older);
            selection.addAll(older.subList(0, Math.min(QUIZ_SIZE - selection.size(), older.size())));
        }
        return selection.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional
    public void saveQuizScore(String email, QuizSubmissionRequest submission) {
        if (submission == null || submission.getScore() == null || submission.getTotal() == null
                || submission.getScore() < 0 || submission.getTotal() < 0 || submission.getScore() > submission.getTotal()) {
            throw new IllegalArgumentException("Invalid quiz score");
        }
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
        List<Long> ids = submission.getQuestionIds() == null ? Collections.emptyList() : submission.getQuestionIds().stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.size() > submission.getTotal()) throw new IllegalArgumentException("Question count exceeds quiz total");
        List<UserQuizAnswer> answerRows = new ArrayList<>();
        List<QuizSubmissionRequest.Answer> answers = submission.getAnswers();
        if (answers != null && !answers.isEmpty()) {
            Map<Long, QuizSubmissionRequest.Answer> answerById = new LinkedHashMap<>();
            for (QuizSubmissionRequest.Answer answer : answers) {
                if (answer == null || answer.getQuestionId() == null || answer.getSelectedOptionIndex() == null
                        || answer.getSelectedOptionIndex() < 0 || answer.getSelectedOptionIndex() > 3
                        || answerById.put(answer.getQuestionId(), answer) != null) {
                    throw new IllegalArgumentException("Quiz answers contain an invalid or duplicate entry");
                }
            }
            if (answerById.size() != submission.getTotal()) throw new IllegalArgumentException("An answer is required for every quiz question");
            List<QuizQuestion> questions = questionRepository.findAllById(answerById.keySet());
            if (questions.size() != answerById.size()) throw new IllegalArgumentException("Unknown quiz question");
            Map<Long,QuizQuestion> questionById=questions.stream().collect(Collectors.toMap(QuizQuestion::getId,q->q));
            int calculatedScore = 0;
            for (Map.Entry<Long,QuizSubmissionRequest.Answer> entry : answerById.entrySet()) {
                QuizQuestion question=questionById.get(entry.getKey());
                Integer selected = entry.getValue().getSelectedOptionIndex();
                boolean correct = selected.equals(question.getCorrectOptionIndex());
                if (correct) calculatedScore++;
                historyRepository.recordAnswer(user.getId(), question.getId());
                answerRows.add(UserQuizAnswer.builder().user(user).question(question)
                        .selectedOptionIndex(selected).isCorrect(correct).build());
            }
            submission.setScore(calculatedScore);
            ids = new ArrayList<>(answerById.keySet());
        } else if (!ids.isEmpty()) {
            Set<Long> knownIds = questionRepository.findAllById(ids).stream().map(QuizQuestion::getId).collect(Collectors.toSet());
            if (knownIds.size() != ids.size()) throw new IllegalArgumentException("Unknown quiz question");
            ids.forEach(id -> historyRepository.recordAnswer(user.getId(), id));
        }
        UserQuizProgress progress = progressRepository.save(UserQuizProgress.builder().user(user)
                .category(submission.getCategory() == null ? "General" : submission.getCategory())
                .difficulty(submission.getDifficulty() == null ? "BEGINNER" : submission.getDifficulty())
                .score(submission.getScore()).totalQuestions(submission.getTotal()).build());
        if (!answerRows.isEmpty()) {
            answerRows.forEach(answer -> answer.setProgress(progress));
            answerRepository.saveAll(answerRows);
        }
    }

    @Transactional(readOnly = true)
    public List<QuizProgressDTO> getQuizHistory(String email) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new IllegalArgumentException("User not found"));
        return progressRepository.findByUserIdOrderByCompletedAtDesc(user.getId()).stream().limit(100)
                .map(p->QuizProgressDTO.builder().id(p.getId()).category(p.getCategory()).difficulty(p.getDifficulty())
                        .score(p.getScore()).totalQuestions(p.getTotalQuestions()).completedAt(p.getCompletedAt()).build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<QuizAnswerDTO> getAnswers(String email, Long progressId) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new IllegalArgumentException("User not found"));
        UserQuizProgress progress=progressRepository.findById(progressId).filter(p->p.getUser().getId().equals(user.getId())).orElseThrow(()->new IllegalArgumentException("Quiz attempt not found"));
        return answerRepository.findByUserIdAndProgressIdOrderByIdAsc(user.getId(),progress.getId()).stream().map(a->{
            List<String> options=List.of(a.getQuestion().getOptionA(),a.getQuestion().getOptionB(),a.getQuestion().getOptionC(),a.getQuestion().getOptionD());
            int selected=a.getSelectedOptionIndex();
            return QuizAnswerDTO.builder().questionId(a.getQuestion().getId()).questionText(a.getQuestion().getQuestionText()).selectedOptionIndex(selected).selectedAnswer(selected>=0&&selected<options.size()?options.get(selected):"").correct(a.getIsCorrect()).answeredAt(a.getAnsweredAt()).build();
        }).collect(Collectors.toList());
    }

    private QuizQuestionDTO toDto(QuizQuestion q) {
        return QuizQuestionDTO.builder().id(q.getId()).category(q.getCategory()).difficulty(q.getDifficulty())
                .questionText(q.getQuestionText()).options(Arrays.asList(q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD()))
                .correctOptionIndex(q.getCorrectOptionIndex()).explanation(q.getExplanation()).build();
    }
}
