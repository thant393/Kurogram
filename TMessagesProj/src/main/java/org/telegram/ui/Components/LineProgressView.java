/*
 * This is the source code of Telegram for Android v. 2.0.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.Log;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.voip.CellFlickerDrawable;

public class LineProgressView extends View {

    private long lastUpdateTime;
    private float currentProgress;
    private float animationProgressStart;
    private long currentProgressTime;
    private float animatedProgressValue;
    private float animatedAlphaValue = 1.0f;

    private int backColor;
    private int progressColor;

    private static DecelerateInterpolator decelerateInterpolator;
    private static Paint progressPaint;

    private RectF rect = new RectF();

    CellFlickerDrawable cellFlickerDrawable;

    public LineProgressView(Context context) {
        super(context);

        if (decelerateInterpolator == null) {
            decelerateInterpolator = new DecelerateInterpolator();
            progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            progressPaint.setStrokeCap(Paint.Cap.ROUND);
            progressPaint.setStrokeWidth(AndroidUtilities.dp(2));
        }
    }

    private void updateAnimation() {
        long newTime = System.currentTimeMillis();
        long dt = newTime - lastUpdateTime;
        lastUpdateTime = newTime;

        if (animatedProgressValue != 1 && animatedProgressValue != currentProgress) {
            float progressDiff = currentProgress - animationProgressStart;
            if (progressDiff > 0) {
                currentProgressTime += dt;
                if (currentProgressTime >= 300) {
                    animatedProgressValue = currentProgress;
                    animationProgressStart = currentProgress;
                    currentProgressTime = 0;
                } else {
                    animatedProgressValue = animationProgressStart + progressDiff * decelerateInterpolator.getInterpolation(currentProgressTime / 300.0f);
                }
            }
            invalidate();
        }
        if (animatedProgressValue >= 1 && animatedProgressValue == 1 && animatedAlphaValue != 0) {
            animatedAlphaValue -= dt / 200.0f;
            if (animatedAlphaValue <= 0) {
                animatedAlphaValue = 0.0f;
            }
            invalidate();
        }
    }

    public void setProgressColor(int color) {
        progressColor = color;
    }

    public void setBackColor(int color) {
        backColor = color;
    }

    public void setProgress(float value, boolean animated) {
        if (!animated) {
            animatedProgressValue = value;
            animationProgressStart = value;
        } else {
            animationProgressStart = animatedProgressValue;
        }
        if (value != 1) {
            animatedAlphaValue = 1;
        }
        currentProgress = value;
        currentProgressTime = 0;

        lastUpdateTime = System.currentTimeMillis();
        invalidate();
    }

    public float getCurrentProgress() {
        return currentProgress;
    }

    public void onDraw(Canvas canvas) {
        if (tw.kurocore.kurogram.KuroConfig.md3Loading) {
            drawWavy(canvas);
            updateAnimation();
            if (animatedProgressValue != currentProgress || animatedAlphaValue > 0) {
                invalidate();
            }
            return;
        }
        if (backColor != 0 && animatedProgressValue != 1) {
            progressPaint.setColor(backColor);
            progressPaint.setAlpha((int) (255 * animatedAlphaValue));
            int start = (int) (getWidth() * animatedProgressValue);
            rect.set(0, 0, getWidth(), getHeight());
            canvas.drawRoundRect(rect, getHeight() / 2f, getHeight() / 2f, progressPaint);
        }

        progressPaint.setColor(progressColor);
        progressPaint.setAlpha((int) (255 * animatedAlphaValue));
        rect.set(0, 0, getWidth() * animatedProgressValue, getHeight());
        canvas.drawRoundRect(rect, getHeight() / 2f, getHeight() / 2f, progressPaint);

        if (animatedAlphaValue > 0) {
            if (cellFlickerDrawable == null) {
                cellFlickerDrawable = new CellFlickerDrawable(160, 0);
                cellFlickerDrawable.drawFrame = false;
                cellFlickerDrawable.animationSpeedScale = 0.8f;
                cellFlickerDrawable.repeatProgress = 1.2f;
            }
            cellFlickerDrawable.setParentWidth(getMeasuredWidth());
            cellFlickerDrawable.draw(canvas, rect, getHeight() / 2f, null);
            invalidate();
        }

        updateAnimation();
    }

    private Path wavePath;

    // Appearance > Material Design 3 > Loading: the finished part of the bar is a moving wave, the rest a flat
    // track with a small gap. Drawn directly on the canvas (no extra library).
    private void drawWavy(Canvas canvas) {
        final float h = getHeight();
        final float w = getWidth();
        if (w <= 0 || h <= 0) {
            return;
        }
        final float stroke = Math.max(AndroidUtilities.dp(2), h / 2f);
        final float amplitude = Math.max(0, (h - stroke) / 2f);
        final float gap = AndroidUtilities.dp(2);
        final float cy = h / 2f;
        final float end = w * animatedProgressValue;
        final int alpha = (int) (255 * animatedAlphaValue);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setStrokeWidth(stroke);

        if (backColor != 0 && animatedProgressValue < 1f) {
            progressPaint.setColor(backColor);
            progressPaint.setAlpha(alpha);
            final float from = Math.min(w, end + gap + stroke / 2f);
            if (from < w - stroke / 2f) {
                canvas.drawLine(from + stroke / 2f, cy, w - stroke / 2f, cy, progressPaint);
            }
        }

        if (end > 0) {
            if (wavePath == null) {
                wavePath = new Path();
            }
            wavePath.reset();
            final float wavelength = AndroidUtilities.dp(40);
            final float phase = (System.currentTimeMillis() % 2500L) / 2500f * (float) (2 * Math.PI);
            final float left = stroke / 2f;
            final float right = Math.max(left, end - stroke / 2f);
            final float ramp = Math.min(1f, Math.max(0.05f, animatedProgressValue) / 0.1f);
            final float amp = amplitude * ramp;
            wavePath.moveTo(left, cy + (float) Math.sin(-phase) * amp);
            for (float x = left + 2; x <= right; x += 2) {
                wavePath.lineTo(x, cy + (float) Math.sin(x / wavelength * 2 * Math.PI - phase) * amp);
            }
            progressPaint.setColor(progressColor);
            progressPaint.setAlpha(alpha);
            canvas.drawPath(wavePath, progressPaint);
        }
        progressPaint.setStyle(Paint.Style.FILL);
        progressPaint.setStrokeWidth(AndroidUtilities.dp(2));
    }
}
