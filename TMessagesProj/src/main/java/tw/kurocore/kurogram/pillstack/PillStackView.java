package tw.kurocore.kurogram.pillstack;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.ProxyListActivity;
import org.telegram.ui.CacheControlActivity;

import java.util.List;

/** One pill in the search bar; a tap shows the next one, a long press opens what the pill is about. */
public class PillStackView extends View {

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private List<String> ids;
    private int index;
    private int previousIndex = -1;
    private float transition = 1f;
    private ValueAnimator animator;

    public PillStackView(Context context) {
        super(context);
        labelPaint.setTextSize(dp(11));
        valuePaint.setTextSize(dp(12));
        valuePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        reload();
        setOnClickListener(v -> next());
        setOnLongClickListener(v -> openCurrent());
    }

    public void reload() {
        ids = PillStack.enabled();
        index = Math.min(index, Math.max(0, ids.size() - 1));
        setVisibility(ids.isEmpty() ? GONE : VISIBLE);
        requestLayout();
        invalidate();
    }

    private void next() {
        if (ids.size() < 2) {
            return;
        }
        previousIndex = index;
        index = (index + 1) % ids.size();
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(220);
        animator.addUpdateListener(a -> {
            transition = (float) a.getAnimatedValue();
            requestLayout();
            invalidate();
        });
        animator.start();
    }

    private boolean openCurrent() {
        if (ids.isEmpty()) {
            return false;
        }
        final BaseFragment fragment = LaunchActivity.getSafeLastFragment();
        if (fragment == null) {
            return false;
        }
        final String id = ids.get(index);
        if (PillStack.CACHE.equals(id)) {
            fragment.presentFragment(new CacheControlActivity());
            return true;
        }
        if (PillStack.PROXY.equals(id)) {
            fragment.presentFragment(new ProxyListActivity());
            return true;
        }
        return false;
    }

    private String valueOf(int i) {
        if (i < 0 || i >= ids.size()) {
            return "";
        }
        return PillStack.text(ids.get(i), this::postInvalidate);
    }

    private String labelOf(int i) {
        return i < 0 || i >= ids.size() ? "" : PillStack.title(ids.get(i));
    }

    private float widthOf(int i) {
        return dp(20) + labelPaint.measureText(labelOf(i)) + dp(6) + valuePaint.measureText(valueOf(i));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float width = 0;
        if (!ids.isEmpty()) {
            final float current = widthOf(index);
            width = previousIndex >= 0 && transition < 1f ? AndroidUtilities.lerp(widthOf(previousIndex), current, transition) : current;
        }
        setMeasuredDimension((int) Math.ceil(width) + dp(4), MeasureSpec.getSize(heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (ids.isEmpty()) {
            return;
        }
        final int text = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        backgroundPaint.setColor(Theme.multAlpha(text, 0.08f));
        final float h = dp(26);
        final float top = (getMeasuredHeight() - h) / 2f;
        rect.set(dp(2), top, getMeasuredWidth() - dp(2), top + h);
        canvas.drawRoundRect(rect, h / 2f, h / 2f, backgroundPaint);
        canvas.save();
        canvas.clipRect(rect);
        if (previousIndex >= 0 && transition < 1f) {
            drawPill(canvas, previousIndex, text, 1f - transition, -transition * dp(10), top, h);
            drawPill(canvas, index, text, transition, (1f - transition) * dp(10), top, h);
        } else {
            drawPill(canvas, index, text, 1f, 0, top, h);
        }
        canvas.restore();
    }

    private void drawPill(Canvas canvas, int i, int color, float alpha, float dx, float top, float h) {
        final String label = labelOf(i);
        final String value = valueOf(i);
        final float baseline = top + h / 2f + dp(4);
        final float total = labelPaint.measureText(label) + dp(6) + valuePaint.measureText(value);
        float x = (getMeasuredWidth() - total) / 2f + dx;
        labelPaint.setColor(Theme.multAlpha(color, 0.55f * alpha));
        valuePaint.setColor(Theme.multAlpha(color, alpha));
        canvas.drawText(label, x, baseline, labelPaint);
        x += labelPaint.measureText(label) + dp(6);
        canvas.drawText(value, x, baseline, valuePaint);
    }
}
