package com.example.smartspend;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

/**
 * Theme-aware donut chart view for category spending breakdown.
 */
public class PieChartView extends View {

    private final Paint slicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();

    private float[] values = new float[0];
    private int[] colors = new int[0];

    public PieChartView(Context context) {
        super(context);
        init(context);
    }

    public PieChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        holePaint.setColor(ContextCompat.getColor(context, R.color.bg_surface));
        trackPaint.setColor(ContextCompat.getColor(context, R.color.track_subtle));
    }

    public void setData(float[] values, int[] colors) {
        this.values = values == null ? new float[0] : values;
        this.colors = colors == null ? new int[0] : colors;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        bounds.set(left, top, left + size, top + size);

        float total = 0;
        for (float v : values) total += v;

        if (total <= 0) {
            canvas.drawArc(bounds, 0f, 360f, true, trackPaint);
            canvas.drawCircle(bounds.centerX(), bounds.centerY(), size * 0.34f, holePaint);
            return;
        }

        float start = -90f;
        for (int i = 0; i < values.length && i < colors.length; i++) {
            float sweep = values[i] / total * 360f;
            slicePaint.setColor(colors[i]);
            canvas.drawArc(bounds, start, sweep, true, slicePaint);
            start += sweep;
        }

        canvas.drawCircle(bounds.centerX(), bounds.centerY(), size * 0.34f, holePaint);
    }
}
