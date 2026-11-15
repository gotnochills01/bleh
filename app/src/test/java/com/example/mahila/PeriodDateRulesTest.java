package com.example.mahila;

import com.example.mahila.utils.PeriodDateRules;
import org.junit.Test;
import java.util.Calendar;
import static org.junit.Assert.*;

public class PeriodDateRulesTest {
    @Test public void rejectsInvalidAndFuturePeriodDates() {
        assertEquals(0, PeriodDateRules.parseStartDate("2026-02-30"));
        assertEquals(0, PeriodDateRules.parseStartDate("not-a-date"));
        Calendar future = Calendar.getInstance(); future.add(Calendar.DAY_OF_YEAR, 1);
        assertFalse(PeriodDateRules.isValidStartDate(future.getTimeInMillis()));
    }
    @Test public void recognizesDuplicateCalendarDatesEvenWhenTimesDiffer() {
        Calendar morning = Calendar.getInstance(); morning.set(Calendar.HOUR_OF_DAY, 8);
        Calendar evening = (Calendar) morning.clone(); evening.set(Calendar.HOUR_OF_DAY, 20);
        assertTrue(PeriodDateRules.sameCalendarDate(morning.getTimeInMillis(), evening.getTimeInMillis()));
    }
    @Test public void acceptsStrictDateAndNormalizesToStartOfDay() {
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        long parsed = PeriodDateRules.parseStartDate(today);
        assertTrue(parsed > 0);
        Calendar calendar = Calendar.getInstance(); calendar.setTimeInMillis(parsed);
        assertEquals(0, calendar.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, calendar.get(Calendar.MINUTE));
    }
}
