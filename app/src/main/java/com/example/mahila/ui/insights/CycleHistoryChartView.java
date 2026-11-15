package com.example.mahila.ui.insights;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.example.mahila.utils.AnalyticsEngine;
import com.google.android.material.color.MaterialColors;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Bar marks show observed interval values only; no values are interpolated or fabricated. */
public class CycleHistoryChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<AnalyticsEngine.CycleInterval> intervals;
    private int accent, textColor, gridColor;
    private float density;

    public CycleHistoryChartView(Context context) { this(context, null); }
    public CycleHistoryChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        accent = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
        textColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        gridColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant);
        setContentDescription("Recorded cycle interval chart");
    }
    public void setIntervals(List<AnalyticsEngine.CycleInterval> value) { intervals = value; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = 38 * density, right = getWidth() - 10 * density;
        float top = 16 * density, bottom = getHeight() - 42 * density;
        if (intervals == null || intervals.isEmpty()) return;
        int max = 0;
        for (AnalyticsEngine.CycleInterval i : intervals) max = Math.max(max, i.lengthDays);
        int upper = Math.max(7, ((max + 6) / 7) * 7);
        paint.setStrokeWidth(density);
        paint.setColor(gridColor);
        paint.setTextSize(10 * density);
        paint.setStyle(Paint.Style.STROKE);
        for (int tick = 0; tick <= upper; tick += Math.max(7, upper / 4)) {
            float y = bottom - (bottom - top) * tick / upper;
            canvas.drawLine(left, y, right, y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(textColor);
            canvas.drawText(String.valueOf(tick), 2 * density, y + 3 * density, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(gridColor);
        }
        float slot = (right - left) / intervals.size();
        paint.setColor(accent);
        paint.setStrokeWidth(Math.min(18 * density, slot * .42f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        paint.setTextSize(11 * density);
        for (int n = 0; n < intervals.size(); n++) {
            AnalyticsEngine.CycleInterval interval = intervals.get(n);
            float x = left + slot * (n + .5f);
            float y = bottom - (bottom - top) * interval.lengthDays / upper;
            canvas.drawLine(x, bottom, x, y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(interval.lengthDays + "d", x, y - 6 * density, paint);
            paint.setColor(textColor);
            canvas.drawText(formatDay(interval.endDay), x, getHeight() - 10 * density, paint);
            paint.setColor(accent);
            paint.setStyle(Paint.Style.STROKE);
        }
    }
    private String formatDay(long epochDay) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear(); c.setTimeInMillis(epochDay * 86400000L);
        return new SimpleDateFormat("MMM d", Locale.getDefault()).format(c.getTime());
    }
}
