package com.example.sbms.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

public class SalesChartView extends View {
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Float> points = new ArrayList<>();
    private List<String> labels = new ArrayList<>();

    public SalesChartView(Context context) { super(context); init(); }
    public SalesChartView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(); }
    public SalesChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); init(); }

    private void init() {
        axisPaint.setColor(0xFF888888);
        axisPaint.setStrokeWidth(2f);
        gridPaint.setColor(0x22888888);
        gridPaint.setStrokeWidth(1f);
        linePaint.setColor(0xFF3F51B5);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(6f);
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
        int pad = (int) (getResources().getDisplayMetrics().density * 16);
        int left = pad, right = w - pad, top = pad, bottom = h - pad;

        // axes
        canvas.drawLine(left, bottom, right, bottom, axisPaint);
        canvas.drawLine(left, top, left, bottom, axisPaint);

        if (points == null || points.isEmpty()) return;
        float max = 0f;
        for (Float v : points) if (v != null && v > max) max = v;
        if (max <= 0f) max = 1f;

        int n = points.size();
        float dx = n > 1 ? (right - left) * 1f / (n - 1) : 0f;

        // grid lines
        for (int i = 1; i <= 4; i++) {
            float y = bottom - (bottom - top) * (i / 4f);
            canvas.drawLine(left, y, right, y, gridPaint);
        }

        Path path = new Path();
        for (int i = 0; i < n; i++) {
            float v = points.get(i) != null ? points.get(i) : 0f;
            float x = left + dx * i;
            float y = bottom - (v / max) * (bottom - top);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        canvas.drawPath(path, linePaint);
    }
}


