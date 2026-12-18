/*
 * Based on the Material Components for Android LoadingIndicator
 * (com.google.android.material.loadingindicator, version 1.14.0),
 * Copyright (C) 2024 The Android Open Source Project, Apache License 2.0.
 * Rewritten to be time driven (no Animator or SpringAnimation) so it can be drawn from any
 * Canvas without a host view: the shape morph, rotation and spring timing are the same.
 */
package tw.kurocore.kurogram.material;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;

import androidx.graphics.shapes.Morph;
import androidx.graphics.shapes.RoundedPolygon;
import androidx.graphics.shapes.Shapes_androidKt;

/** The Material 3 loading indicator: a shape that morphs through seven shapes while it turns. */
public final class Material3LoadingDrawable {

    private static final int DURATION_PER_SHAPE_MS = 650;
    private static final float CONSTANT_ROTATION_PER_SHAPE = 50f;
    private static final float EXTRA_ROTATION_PER_SHAPE = 90f;
    private static final double STIFFNESS = 200.0;
    private static final double DAMPING_RATIO = 0.6;

    private static Morph[] sequence;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private final long startTime = SystemClock.uptimeMillis();

    private static synchronized Morph[] sequence() {
        if (sequence == null) {
            final RectF bounds = new RectF(-1, -1, 1, 1);
            final RoundedPolygon[] shapes = new RoundedPolygon[]{
                    MaterialShapes.normalize(MaterialShapes.SOFT_BURST, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.COOKIE_9, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.PENTAGON, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.PILL, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.SUNNY, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.COOKIE_4, true, bounds),
                    MaterialShapes.normalize(MaterialShapes.OVAL, true, bounds)
            };
            final Morph[] result = new Morph[shapes.length];
            for (int i = 0; i < shapes.length; i++) {
                result[i] = new Morph(shapes[i], shapes[(i + 1) % shapes.length]);
            }
            sequence = result;
        }
        return sequence;
    }

    /** Step response of the underdamped spring used by the original animation, 0 to about 1. */
    private static float spring(float seconds) {
        final double omega = Math.sqrt(STIFFNESS);
        final double zeta = DAMPING_RATIO;
        final double damped = omega * Math.sqrt(1 - zeta * zeta);
        final double decay = Math.exp(-zeta * omega * seconds);
        return (float) (1 - decay * (Math.cos(damped * seconds) + zeta / Math.sqrt(1 - zeta * zeta) * Math.sin(damped * seconds)));
    }

    /** Draws the indicator centred in the square cx, cy, with the given shape size in pixels. */
    public void draw(Canvas canvas, float cx, float cy, float size, int color) {
        final Morph[] morphs = sequence();
        final long elapsed = SystemClock.uptimeMillis() - startTime;
        final int shapeIndex = (int) (elapsed / DURATION_PER_SHAPE_MS);
        final float timeFraction = (elapsed % DURATION_PER_SHAPE_MS) / (float) DURATION_PER_SHAPE_MS;
        final float spring = spring(timeFraction * DURATION_PER_SHAPE_MS / 1000f);
        final float morphFactor = shapeIndex + spring;

        final float rotation = ((CONSTANT_ROTATION_PER_SHAPE + EXTRA_ROTATION_PER_SHAPE) * shapeIndex
                + CONSTANT_ROTATION_PER_SHAPE * timeFraction
                + EXTRA_ROTATION_PER_SHAPE * spring) % 360f;

        final int whole = (int) Math.floor(morphFactor);
        final int index = ((whole % morphs.length) + morphs.length) % morphs.length;
        path.rewind();
        Shapes_androidKt.toPath(morphs[index], morphFactor - whole, path);
        matrix.setScale(size / 2f, size / 2f);
        path.transform(matrix);

        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(-90f + rotation);
        canvas.drawPath(path, paint);
        canvas.restore();
    }
}
