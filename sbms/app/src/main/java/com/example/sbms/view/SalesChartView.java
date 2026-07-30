package com.example.sbms.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import com.example.sbms.R;

public class SalesChartView extends View {
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect textBounds = new Rect();
    private List<Float> points = new ArrayList<>();
    private List<String> labels = new ArrayList<>();

    public SalesChartView(Context context) { super(context); init(); }
    public SalesChartView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(); }
    public SalesChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); init(); }

    private void init() {
        axisPaint.setColor(ContextCompat.getColor(getContext(), R.color.text_hint));
        axisPaint.setStrokeWidth(2f);
        gridPaint.setColor(Color.parseColor("#33000000"));
        gridPaint.setStrokeWidth(1f);
        linePaint.setColor(ContextCompat.getColor(getContext(), R.color.primary));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(5f);

        fillPaint.setColor(linePaint.getColor());
        fillPaint.setAlpha(35);
        fillPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.text_hint));
        textPaint.setTextSize(getResources().getDisplayMetrics().density * 12f);
    }

    public void setData(List<Float> values, List<String> xLabels) {
        this.points = values != null ? values : new ArrayList<>();
        this.labels = xLabels != null ? xLabels : new ArrayList<>();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (density * 14);
        int labelPadBottom = (int) (textPaint.getTextSize() + density * 6);

        int left = pad;
        int right = w - pad;
        int top = pad;
        int bottom = h - pad - labelPadBottom;

        if (right <= left || bottom <= top) return;

        // axes
        canvas.drawLine(left, bottom, right, bottom, axisPaint);
        canvas.drawLine(left, top, left, bottom, axisPaint);

        if (points == null || points.isEmpty()) return;
        float maxVal = 0f;
        for (Float v : points) if (v != null && v > maxVal) maxVal = v;
        if (maxVal <= 0f) maxVal = 1f;

        int n = points.size();
        float dx = n > 1 ? (right - left) * 1f / (n - 1) : 0f;

        // grid lines
        int yTicks = 4;
        for (int i = 1; i <= yTicks; i++) {
            float y = bottom - (bottom - top) * (i / (float) yTicks);
            canvas.drawLine(left, y, right, y, gridPaint);

            // y labels
            float tickVal = maxVal * (1f - i / (float) yTicks);
            String tickText = String.format(java.util.Locale.getDefault(), "%.0f", tickVal);
            textPaint.getTextBounds(tickText, 0, tickText.length(), textBounds);
            float textX = left - textBounds.width() - density * 6;
            float textY = y + textBounds.height() / 2f;
            if (textX > 0) canvas.drawText(tickText, textX, textY, textPaint);
        }

        Path path = new Path();
        for (int i = 0; i < n; i++) {
            float v = points.get(i) != null ? points.get(i) : 0f;
            float x = left + dx * i;
            float y = bottom - (v / maxVal) * (bottom - top);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }

        // Fill under line (premium look)
        Path fillPath = new Path(path);
        fillPath.lineTo(right, bottom);
        fillPath.lineTo(left, bottom);
        fillPath.close();
        canvas.drawPath(fillPath, fillPaint);

        // Draw line on top
        canvas.drawPath(path, linePaint);

        // Dots + x labels
        float dotRadius = density * 3.2f;
        int labelCount = labels != null ? labels.size() : 0;
        int step = n > 1 ? Math.max(1, n / 6) : 1; // avoid clutter
        for (int i = 0; i < n; i++) {
            float v = points.get(i) != null ? points.get(i) : 0f;
            float x = left + dx * i;
            float y = bottom - (v / maxVal) * (bottom - top);

            canvas.drawCircle(x, y, dotRadius, linePaint);

            if (labels != null && i < labelCount && i % step == 0) {
                String label = labels.get(i);
                if (label != null && !label.isEmpty()) {
                    textPaint.getTextBounds(label, 0, label.length(), textBounds);
                    float textX = x - textBounds.width() / 2f;
                    float textY = bottom + labelPadBottom - density * 4;
                    canvas.drawText(label, textX, textY, textPaint);
                }
            }
        }
    }
}


