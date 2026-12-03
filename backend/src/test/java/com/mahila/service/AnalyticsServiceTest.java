package com.mahila.service;

import com.mahila.model.Period;
import com.mahila.model.User;
import com.mahila.repository.MoodRepository;
import com.mahila.repository.PeriodRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnalyticsServiceTest {
    @Test void eighteenAndFiftyDayIntervalsAreModerateAndNotAnEstablishedPattern() {
        var result = analyticsForPeriods("wide@example.com", 11L,
                LocalDate.now(), LocalDate.now().minusDays(18), LocalDate.now().minusDays(68));

        assertEquals(Arrays.asList(18, 50), result.getCycleLengthHistory());
        assertEquals(34.0, result.getAverageCycleLength(), 0.01);
        assertEquals("MODERATE", result.getDataCompletenessStatus());
        assertTrue(result.getCycleRegularity().startsWith("Not assessed"));
        assertTrue(result.getCompletenessExplanation().contains("early estimate"));
    }

    @Test void threeValidIntervalsAreRobustAndDescribeRecordedVariance() {
        var result = analyticsForPeriods("history@example.com", 12L,
                LocalDate.now(), LocalDate.now().minusDays(28), LocalDate.now().minusDays(45), LocalDate.now().minusDays(68));

        assertEquals(Arrays.asList(28, 17, 23), result.getCycleLengthHistory());
        assertEquals(22.67, result.getAverageCycleLength(), 0.02);
        assertEquals("ROBUST", result.getDataCompletenessStatus());
        assertTrue(result.getCycleRegularity().contains("Variable"));
        assertFalse(result.getCompletenessExplanation().contains("early estimate"));
    }

    @Test void twoIntervalsShowAnEarlyAverageWithoutClaimingRegularity() {
        PeriodRepository periods = mock(PeriodRepository.class);
        MoodRepository moods = mock(MoodRepository.class);
        SymptomRepository symptoms = mock(SymptomRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(9L).email("early@example.com").build();
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(periods.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(9L)).thenReturn(Arrays.asList(
                period(LocalDate.now()), period(LocalDate.now().minusDays(17)), period(LocalDate.now().minusDays(40))));
        when(moods.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(9L)).thenReturn(Collections.emptyList());
        when(symptoms.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(9L)).thenReturn(Collections.emptyList());

        AnalyticsService service = new AnalyticsService();
        ReflectionTestUtils.setField(service, "periodRepository", periods);
        ReflectionTestUtils.setField(service, "moodRepository", moods);
        ReflectionTestUtils.setField(service, "symptomRepository", symptoms);
        ReflectionTestUtils.setField(service, "userRepository", users);

        var result = service.getAnalytics(user.getEmail());
        assertEquals("MODERATE", result.getDataCompletenessStatus());
        assertEquals(20.0, result.getAverageCycleLength(), 0.01);
        assertTrue(result.getCycleRegularity().startsWith("Not assessed"));
        assertTrue(result.getCompletenessExplanation().contains("17 days, 23 days"));
    }

    @Test void doesNotTreatDailyBleedingRowsAsCyclesOrReturnShortEstimate() {
        PeriodRepository periods = mock(PeriodRepository.class);
        MoodRepository moods = mock(MoodRepository.class);
        SymptomRepository symptoms = mock(SymptomRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(7L).email("member@example.com").build();
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(periods.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(7L)).thenReturn(Arrays.asList(
                period(LocalDate.now()), period(LocalDate.now().minusDays(1)), period(LocalDate.now().minusDays(2))));
        when(moods.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(7L)).thenReturn(Collections.emptyList());
        when(symptoms.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(7L)).thenReturn(Collections.emptyList());

        AnalyticsService service = new AnalyticsService();
        ReflectionTestUtils.setField(service, "periodRepository", periods);
        ReflectionTestUtils.setField(service, "moodRepository", moods);
        ReflectionTestUtils.setField(service, "symptomRepository", symptoms);
        ReflectionTestUtils.setField(service, "userRepository", users);

        var result = service.getAnalytics(user.getEmail());
        assertEquals("INSUFFICIENT", result.getDataCompletenessStatus());
        assertEquals(0.0, result.getAverageCycleLength());
        assertEquals(1, result.getTotalCyclesTracked());
        assertTrue(result.getCycleLengthHistory().isEmpty());
    }

    @Test void ignoresFuturePeriodRowsWhenCalculatingCycleIntervals() {
        PeriodRepository periods = mock(PeriodRepository.class);
        MoodRepository moods = mock(MoodRepository.class);
        SymptomRepository symptoms = mock(SymptomRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(8L).email("future@example.com").build();
        LocalDate today = LocalDate.now();
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(periods.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(8L)).thenReturn(Arrays.asList(
                period(today.plusDays(30)), period(today.minusDays(10)),
                period(today.minusDays(38)), period(today.minusDays(66))));
        when(moods.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(8L)).thenReturn(Collections.emptyList());
        when(symptoms.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(8L)).thenReturn(Collections.emptyList());

        AnalyticsService service = new AnalyticsService();
        ReflectionTestUtils.setField(service, "periodRepository", periods);
        ReflectionTestUtils.setField(service, "moodRepository", moods);
        ReflectionTestUtils.setField(service, "symptomRepository", symptoms);
        ReflectionTestUtils.setField(service, "userRepository", users);

        var result = service.getAnalytics(user.getEmail());
        assertEquals(28.0, result.getAverageCycleLength(), 0.01);
        assertEquals(Arrays.asList(28, 28), result.getCycleLengthHistory());
        assertEquals(3, result.getTotalCyclesTracked());
    }

    private Period period(LocalDate start) {
        return Period.builder().startDate(start).build();
    }

    private com.mahila.dto.AnalyticsDTO analyticsForPeriods(String email, Long userId, LocalDate... dates) {
        PeriodRepository periods = mock(PeriodRepository.class);
        MoodRepository moods = mock(MoodRepository.class);
        SymptomRepository symptoms = mock(SymptomRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(userId).email(email).build();
        when(users.findByEmail(email)).thenReturn(Optional.of(user));
        List<Period> savedPeriods = new java.util.ArrayList<>();
        for (LocalDate date : dates) savedPeriods.add(period(date));
        when(periods.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(userId)).thenReturn(savedPeriods);
        when(moods.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(userId)).thenReturn(Collections.emptyList());
        when(symptoms.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(userId)).thenReturn(Collections.emptyList());

        AnalyticsService service = new AnalyticsService();
        ReflectionTestUtils.setField(service, "periodRepository", periods);
        ReflectionTestUtils.setField(service, "moodRepository", moods);
        ReflectionTestUtils.setField(service, "symptomRepository", symptoms);
        ReflectionTestUtils.setField(service, "userRepository", users);
        return service.getAnalytics(email);
    }
}
