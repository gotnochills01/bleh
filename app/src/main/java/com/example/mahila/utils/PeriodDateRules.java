package com.example.mahila.utils;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Date-only validation shared by period logging and storage. */
public final class PeriodDateRules {
    private PeriodDateRules() { }

    /** Returns local midnight milliseconds for yyyy-MM-dd, or 0 for invalid/future input. */
    public static long parseStartDate(String value) {
        if (value == null || value.trim().isEmpty()) return 0;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(value.trim(), position);
        if (parsed == null || position.getIndex() != value.trim().length()) return 0;
        Calendar date = Calendar.getInstance(); date.setTime(parsed);
        date.set(Calendar.HOUR_OF_DAY, 0); date.set(Calendar.MINUTE, 0); date.set(Calendar.SECOND, 0); date.set(Calendar.MILLISECOND, 0);
        long millis = date.getTimeInMillis();
        return isValidStartDate(millis) ? millis : 0;
    }
    public static boolean isValidStartDate(long millis) {
        if (millis <= 0) return false;
        Calendar value = Calendar.getInstance(); value.setTimeInMillis(millis);
        Calendar today = Calendar.getInstance(); today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0); today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0);
        value.set(Calendar.HOUR_OF_DAY, 0); value.set(Calendar.MINUTE, 0); value.set(Calendar.SECOND, 0); value.set(Calendar.MILLISECOND, 0);
        return !value.after(today);
    }
    public static boolean sameCalendarDate(long leftMillis, long rightMillis) {
        if (leftMillis <= 0 || rightMillis <= 0) return false;
        Calendar left = Calendar.getInstance(), right = Calendar.getInstance();
        left.setTimeInMillis(leftMillis); right.setTimeInMillis(rightMillis);
        return left.get(Calendar.YEAR) == right.get(Calendar.YEAR)
                && left.get(Calendar.DAY_OF_YEAR) == right.get(Calendar.DAY_OF_YEAR);
    }
}
