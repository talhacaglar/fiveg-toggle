package com.clar.fivegtoggle;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class RadioDialView extends View {

    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint primaryTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF sweepRect = new RectF();

    private NetworkMode mode = NetworkMode.UNKNOWN;
    private boolean connected = false;
    private boolean busy = false;
    private float sweepAngle = 0f;
    private float pressScale = 1f;
    private ValueAnimator spinner;

    public RadioDialView(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.BUTT);

        ringPaint.setStyle(Paint.Style.STROKE);

        discPaint.setStyle(Paint.Style.FILL);

        sweepPaint.setStyle(Paint.Style.STROKE);
        sweepPaint.setColor(Color.WHITE);
        sweepPaint.setStrokeCap(Paint.Cap.ROUND);

        primaryTextPaint.setTextAlign(Paint.Align.CENTER);
        primaryTextPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        subTextPaint.setTextAlign(Paint.Align.CENTER);
        subTextPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        tagTextPaint.setTextAlign(Paint.Align.CENTER);
        tagTextPaint.setTypeface(Typeface.MONOSPACE);
    }

    public void setState(NetworkMode mode, boolean connected, boolean busy) {
        this.mode = mode != null ? mode : NetworkMode.UNKNOWN;
        this.connected = connected;
        this.busy = busy;
        updateSpinner();
        invalidate();
    }

    private void updateSpinner() {
        if (busy && ValueAnimator.areAnimatorsEnabled()) {
            if (spinner == null) {
                spinner = ValueAnimator.ofFloat(0f, 360f);
                spinner.setDuration(900);
                spinner.setRepeatCount(ValueAnimator.INFINITE);
                spinner.setInterpolator(new LinearInterpolator());
                spinner.addUpdateListener(a -> {
                    sweepAngle = (float) a.getAnimatedValue();
                    invalidate();
                });
            }
            if (!spinner.isStarted()) {
                spinner.start();
            }
        } else if (spinner != null) {
            spinner.cancel();
            sweepAngle = 0f;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (spinner != null) {
            spinner.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animateScale(0.96f);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animateScale(1f);
                break;
        }
        return super.onTouchEvent(event);
    }

    private void animateScale(float target) {
        pressScale = target;
        if (ValueAnimator.areAnimatorsEnabled()) {
            animate().scaleX(target).scaleY(target).setDuration(90).start();
        } else {
            setScaleX(target);
            setScaleY(target);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = dp(208);
        int w = resolveSize(size, widthMeasureSpec);
        int h = resolveSize(size, heightMeasureSpec);
        int side = Math.min(w, h);
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float maxR = Math.min(w, h) / 2f - dp(4);

        boolean locked = connected && mode.isFiveGLocked();

        // 1. Precision 60-tick radial perimeter ring
        float outerTickR = maxR;
        float minorInnerR = maxR - dp(7);
        float majorInnerR = maxR - dp(12);
        for (int i = 0; i < 60; i++) {
            boolean major = (i % 5 == 0);
            boolean cardinal = (i % 15 == 0);
            double rad = Math.toRadians(i * 6.0 - 90.0);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);

            float r0 = major ? majorInnerR : minorInnerR;
            tickPaint.setStrokeWidth(cardinal ? dp(2f) : (major ? dp(1.4f) : dp(0.9f)));
            if (locked) {
                tickPaint.setColor(major ? Color.WHITE : Color.parseColor("#8A8A8A"));
            } else if (connected) {
                tickPaint.setColor(cardinal ? Color.WHITE : (major ? Color.parseColor("#666666") : Color.parseColor("#2B2B2B")));
            } else {
                tickPaint.setColor(major ? Color.parseColor("#3B3B3B") : Color.parseColor("#1E1E1E"));
            }
            canvas.drawLine(cx + cos * r0, cy + sin * r0, cx + cos * outerTickR, cy + sin * outerTickR, tickPaint);
        }

        // 2. Inner guide ring
        float trackR = maxR - dp(19);
        ringPaint.setStrokeWidth(dp(1f));
        ringPaint.setColor(locked ? Color.parseColor("#525252") : Color.parseColor("#262626"));
        canvas.drawCircle(cx, cy, trackR, ringPaint);

        // 3. Busy sweep arc
        if (busy) {
            sweepPaint.setStrokeWidth(dp(2.5f));
            sweepRect.set(cx - trackR, cy - trackR, cx + trackR, cy + trackR);
            canvas.drawArc(sweepRect, sweepAngle - 90f, 95f, false, sweepPaint);
        }

        // 4. Center tactile disc
        float discR = maxR - dp(27);
        if (locked) {
            discPaint.setColor(Color.WHITE);
            canvas.drawCircle(cx, cy, discR, discPaint);
        } else {
            discPaint.setColor(Color.parseColor("#0A0A0A"));
            canvas.drawCircle(cx, cy, discR, discPaint);
            ringPaint.setStrokeWidth(dp(1.6f));
            ringPaint.setColor(connected ? Color.WHITE : Color.parseColor("#4D4D4D"));
            canvas.drawCircle(cx, cy, discR, ringPaint);
        }

        // 5. Center typography
        int fgPrimary = locked ? Color.BLACK : Color.WHITE;
        int fgSub = locked ? Color.parseColor("#222222") : Color.parseColor("#B0B0B0");
        int fgTag = locked ? Color.parseColor("#444444") : Color.parseColor("#7A7A7A");

        String big;
        String mid;
        String bottom;

        if (busy) {
            big = "···";
            mid = "GEÇİLİYOR";
            bottom = "";
        } else if (!connected) {
            big = "—";
            mid = "SHIZUKU";
            bottom = "BAĞLI DEĞİL";
        } else if (mode == NetworkMode.NR_LTE) {
            big = "5G";
            mid = "+ 4.5G";
            bottom = "KİLİTLİ";
        } else if (mode == NetworkMode.NR_ONLY) {
            big = "5G";
            mid = "SA ONLY";
            bottom = "KİLİTLİ";
        } else if (mode == NetworkMode.AUTO) {
            big = "OTO";
            mid = "2G – 5G";
            bottom = "DOKUN · AÇ";
        } else {
            big = "?";
            mid = "MODEM";
            bottom = "YENİLE";
        }

        primaryTextPaint.setColor(fgPrimary);
        primaryTextPaint.setTextSize(sp(big.length() <= 2 ? 42 : 34));
        subTextPaint.setColor(fgSub);
        subTextPaint.setTextSize(sp(13));
        tagTextPaint.setColor(fgTag);
        tagTextPaint.setTextSize(sp(10));
        tagTextPaint.setLetterSpacing(0.14f);

        float bigY = cy + dp(11);
        canvas.drawText(big, cx, bigY, primaryTextPaint);
        canvas.drawText(mid, cx, cy + dp(34), subTextPaint);
        if (!bottom.isEmpty()) {
            canvas.drawText(bottom, cx, cy - dp(34), tagTextPaint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
