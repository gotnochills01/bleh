package com.mahila.service;

import com.mahila.model.Period;
import com.mahila.model.User;
import com.mahila.repository.MoodRepository;
import com.mahila.repository.PeriodRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {
    @Mock private PeriodRepository periodRepository;
    @Mock private SymptomRepository symptomRepository;
    @Mock private MoodRepository moodRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private AnalyticsService analyticsService;

    @Test
    void analyticsUsesSavedIntervalsIncludingShortLongAndOutlyingLengths() {
        User owner = User.builder().id(8L).email("owner@example.com").name("Owner").passwordHash("hash").build();
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(periodRepository.findByUserIdOrderByStartDateDesc(8L)).thenReturn(List.of(
                period("2026-10-28"), period("2026-10-08"), period("2026-08-24"), period("2026-07-25")));
        when(symptomRepository.findByUserIdOrderByLoggedDateDesc(8L)).thenReturn(List.of());
        when(moodRepository.findByUserIdOrderByLoggedDateDesc(8L)).thenReturn(List.of());

        var result = analyticsService.getAnalytics(owner.getEmail());

        assertEquals(3, result.getTotalCyclesTracked());
        assertEquals(List.of(30, 45, 20), result.getCycleLengthHistory());
        assertEquals(30.0, result.getAverageCycleLength(), 0.001);
        assertNull(result.getAveragePeriodDuration());
        assertTrue(result.getCycleRegularity().contains("vary"));
    }

    @Test
    void emptyHistoryDoesNotReturnInventedCycleOrBleedingDuration() {
        User owner = User.builder().id(8L).email("owner@example.com").name("Owner").passwordHash("hash").build();
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(periodRepository.findByUserIdOrderByStartDateDesc(8L)).thenReturn(List.of());
        when(symptomRepository.findByUserIdOrderByLoggedDateDesc(8L)).thenReturn(List.of());
        when(moodRepository.findByUserIdOrderByLoggedDateDesc(8L)).thenReturn(List.of());

        var result = analyticsService.getAnalytics(owner.getEmail());

        assertNull(result.getAverageCycleLength());
        assertNull(result.getAveragePeriodDuration());
        assertEquals(0, result.getTotalCyclesTracked());
        assertEquals("INSUFFICIENT", result.getDataCompletenessStatus());
    }

    private static Period period(String date) {
        return Period.builder().startDate(LocalDate.parse(date)).build();
    }
}
