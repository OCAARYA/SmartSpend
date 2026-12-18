package com.example.smartspend;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/**
 * Interactive 7-day spending trend bar chart supporting Light and Dark Mode.
 */
public class WeeklyBarChartView extends View {

    public interface OnDaySelectedListener {
        void onDaySelected(int index);
    }

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final Path barPath = new Path();

    private String[] labels = new String[0];
    private long[] amounts = new long[0];
    private int selectedIndex = -1;
    private OnDaySelectedListener listener;

    private int activeColor;
    private int inactiveColor;
    private int activeLabelColor;
    private int inactiveLabelColor;

    public WeeklyBarChartView(Context context) {
        super(context);
        init(context);
    }

    public WeeklyBarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        activeColor = ContextCompat.getColor(context, R.color.brand_mint);
        inactiveColor = ContextCompat.getColor(context, R.color.stroke_input);
        activeLabelColor = ContextCompat.getColor(context, R.color.brand_mint);
        inactiveLabelColor = ContextCompat.getColor(context, R.color.text_muted);

        float density = context.getResources().getDisplayMetrics().density;
        labelPaint.setTextSize(11f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        Typeface bold = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_bold);
        if (bold != null) labelPaint.setTypeface(bold);
    }

    public void setOnDaySelectedListener(OnDaySelectedListener listener) {
        this.listener = listener;
    }

    public void setData(String[] labels, long[] amounts, int selectedIndex) {
        this.labels = labels == null ? new String[0] : labels;
        this.amounts = amounts == null ? new long[0] : amounts;
        this.selectedIndex = selectedIndex;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (labels.length == 0) return super.onTouchEvent(event);
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float colWidth = (float) getWidth() / labels.length;
            int idx = Math.max(0, Math.min(labels.length - 1, (int) (event.getX() / colWidth)));
            selectedIndex = idx;
            invalidate();
            if (listener != null) listener.onDaySelected(idx);
            performClick();
            return true;
        }
        return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int count = Math.min(labels.length, amounts.length);
        if (count == 0) return;

        float density = getResources().getDisplayMetrics().density;
        float width = getWidth();
        float height = getHeight();
        float labelSpace = 24f * density;
        float topPad = 8f * density;
        float maxBarHeight = Math.max(12f * density, height - labelSpace - topPad);
        float colWidth = width / count;
        float barWidth = Math.min(26f * density, colWidth * 0.54f);
        float corner = 7f * density;
        float minBarHeight = 8f * density;

        long maxVal = 100_000L;
        for (int i = 0; i < count; i++) {
            if (amounts[i] > maxVal) maxVal = amounts[i];
        }

        float[] radii = new float[]{
                corner, corner, corner, corner,
                0f, 0f, 0f, 0f
        };

        for (int i = 0; i < count; i++) {
            float cx = colWidth * i + colWidth / 2f;
            float ratio = (float) amounts[i] / (float) maxVal;
            float barH = Math.max(minBarHeight, ratio * maxBarHeight);
            float bottom = height - labelSpace;
            float top = bottom - barH;

            barRect.set(cx - barWidth / 2f, top, cx + barWidth / 2f, bottom);
            barPath.reset();
            barPath.addRoundRect(barRect, radii, Path.Direction.CW);

            boolean isSelected = i == selectedIndex;
            barPaint.setColor(isSelected ? activeColor : inactiveColor);
            canvas.drawPath(barPath, barPaint);

            labelPaint.setColor(isSelected ? activeLabelColor : inactiveLabelColor);
            canvas.drawText(labels[i], cx, height - 6f * density, labelPaint);
        }
    }
}
