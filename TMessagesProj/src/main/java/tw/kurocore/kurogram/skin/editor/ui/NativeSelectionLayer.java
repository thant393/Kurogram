package tw.kurocore.kurogram.skin.editor.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import org.telegram.messenger.AndroidUtilities;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import tw.kurocore.kurogram.skin.editor.ComponentRegistry;

/**
 * Sits above the real screen inside the phone, never takes a touch, and outlines the selected component. It follows the
 * view it was anchored on (so it moves with scrolling and disappears when that view is gone). The decision of WHICH
 * component a tap means is {@link ComponentRegistry}'s; this class only describes views to it and draws the answer.
 */
final class NativeSelectionLayer extends View {
    /** What a tap found: the registry's answer and the real view it is drawn on. */
    static final class Pick {
        final ComponentRegistry.Zone zone;
        final View anchor;
        final ComponentRegistry.Node node;

        Pick(ComponentRegistry.Zone zone, View anchor, ComponentRegistry.Node node) {
            this.zone = zone;
            this.anchor = anchor;
            this.node = node;
        }
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density = AndroidUtilities.density;

    private View host;
    private WeakReference<View> anchor;
    private ComponentRegistry.Node anchorNode;
    private String id, label;
    private final ViewTreeObserver.OnPreDrawListener follow = () -> {
        if (anchor != null) {
            invalidate(); // the anchor may have scrolled or been laid out again
        }
        return true;
    };

    NativeSelectionLayer(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
        fill.setColor(0x262F7DF6);
        stroke.setColor(0xFF2F7DF6);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(2, density * 1.6f));
        tagBg.setColor(0xFF2F7DF6);
        tagText.setColor(0xFFFFFFFF);
        tagText.setTextSize(density * 10f);
        tagText.setFakeBoldText(true);
    }

    void attachTo(View host) {
        detach();
        this.host = host;
        host.getViewTreeObserver().addOnPreDrawListener(follow);
    }

    void detach() {
        if (host != null && host.getViewTreeObserver().isAlive()) {
            host.getViewTreeObserver().removeOnPreDrawListener(follow);
        }
        host = null;
        clear();
    }

    void clear() {
        anchor = null;
        anchorNode = null;
        id = null;
        invalidate();
    }

    String selectedId() {
        return id;
    }

    void select(Pick pick, String label) {
        this.anchor = new WeakReference<>(pick.anchor);
        this.anchorNode = pick.node;
        this.id = pick.zone.id;
        this.label = label;
        invalidate();
    }

    /** Selecting from the list or the inspector instead of by tapping: find the component's view again. Returns whether it was found. */
    boolean locate(String scene, String componentId, String componentLabel) {
        if (host == null) {
            return false;
        }
        List<String> types = ComponentRegistry.typesFor(scene, componentId);
        if (types.isEmpty()) {
            clear();
            return false;
        }
        View v = find((ViewGroup) host, types, new RectF(0, 0, host.getWidth(), host.getHeight()));
        if (v == null) {
            clear();
            return false;
        }
        ComponentRegistry.Node n = describe(v, 0, 0);
        this.anchor = new WeakReference<>(v);
        this.anchorNode = n;
        this.id = componentId;
        this.label = componentLabel;
        invalidate();
        return true;
    }

    private View find(ViewGroup g, List<String> types, RectF viewport) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE || c.getWidth() == 0 || c.getHeight() == 0) {
                continue;
            }
            if (matches(c, types) && boundsIn(c, new RectF()) && intersects(c, viewport)) {
                return c;
            }
            if (c instanceof ViewGroup) {
                View r = find((ViewGroup) c, types, viewport);
                if (r != null) {
                    return r;
                }
            }
        }
        return null;
    }

    private boolean intersects(View c, RectF viewport) {
        RectF r = new RectF();
        return boundsIn(c, r) && RectF.intersects(r, viewport);
    }

    private boolean matches(View v, List<String> types) {
        for (String t : classNames(v)) {
            if (types.contains(t)) {
                return true;
            }
        }
        return false;
    }

    /** The view's rectangle in the host's coordinates; false when it is not inside the host. */
    private boolean boundsIn(View v, RectF out) {
        float x = 0, y = 0;
        View cur = v;
        while (cur != host) {
            x += cur.getLeft() + cur.getTranslationX();
            y += cur.getTop() + cur.getTranslationY();
            if (!(cur.getParent() instanceof View)) {
                return false;
            }
            View p = (View) cur.getParent();
            x -= p.getScrollX();
            y -= p.getScrollY();
            cur = p;
        }
        out.set(x, y, x + v.getWidth(), y + v.getHeight());
        return true;
    }

    /** The selected component's rectangle in the phone's coordinates, or null when it is not on screen. */
    android.graphics.RectF currentRect() {
        View a = anchor == null ? null : anchor.get();
        if (a == null || id == null || host == null || !a.isAttachedToWindow() || a.getVisibility() != View.VISIBLE) {
            return null;
        }
        RectF b = new RectF();
        if (!boundsIn(a, b)) {
            return null;
        }
        ComponentRegistry.Node n = anchorNode;
        float[] z = ComponentRegistry.rectFor(id, new ComponentRegistry.Node(n.types, a.getWidth(), a.getHeight(), 0, 0, n.flag), density);
        // the host is moved up by the status bar height inside the phone; this layer is in phone coordinates
        float dy = host.getTranslationY();
        return new RectF(b.left + z[0], b.top + z[1] + dy, b.left + z[2], b.top + z[3] + dy);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        RectF cur = currentRect();
        if (cur == null) {
            return;
        }
        rect.set(cur);
        if (rect.bottom < 0 || rect.top > getHeight()) {
            return;
        }
        float r = density * 6;
        canvas.drawRoundRect(rect, r, r, fill);
        canvas.drawRoundRect(rect, r, r, stroke);
        if (label != null && !label.isEmpty()) {
            float tw = tagText.measureText(label);
            float th = density * 16;
            float tx = rect.left;
            float ty = Math.max(0, rect.top - th);
            canvas.drawRoundRect(tx, ty, tx + tw + density * 10, ty + th, density * 4, density * 4, tagBg);
            canvas.drawText(label, tx + density * 5, ty + th - density * 4.5f, tagText);
        }
    }

    // ---------------------------------------------------------------- hit testing

    /** The views under a point, tapped view first and the screen root last, described for the registry. */
    static Pick pick(String scene, ViewGroup root, float x, float y) {
        List<View> views = new ArrayList<>();
        List<ComponentRegistry.Node> nodes = new ArrayList<>();
        View cur = root;
        float cx = x, cy = y;
        while (true) {
            views.add(cur);
            nodes.add(describe(cur, cx, cy));
            if (!(cur instanceof ViewGroup)) {
                break;
            }
            ViewGroup g = (ViewGroup) cur;
            View hit = null;
            float hx = 0, hy = 0;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View c = g.getChildAt(i);
                if (c.getVisibility() != View.VISIBLE || c.getAlpha() == 0f) {
                    continue;
                }
                float px = cx + g.getScrollX() - c.getLeft() - c.getTranslationX();
                float py = cy + g.getScrollY() - c.getTop() - c.getTranslationY();
                if (px >= 0 && py >= 0 && px < c.getWidth() && py < c.getHeight()) {
                    hit = c;
                    hx = px;
                    hy = py;
                    break;
                }
            }
            if (hit == null) {
                break;
            }
            cur = hit;
            cx = hx;
            cy = hy;
        }
        java.util.Collections.reverse(views);
        java.util.Collections.reverse(nodes);
        ComponentRegistry.Zone z = ComponentRegistry.resolve(scene, nodes, AndroidUtilities.density);
        return new Pick(z, views.get(z.anchor), nodes.get(z.anchor));
    }

    private static ComponentRegistry.Node describe(View v, float x, float y) {
        return new ComponentRegistry.Node(classNames(v), v.getWidth(), v.getHeight(), x, y, flagOf(v));
    }

    /**
     * The registry's names for a view. They come from the classes themselves, not from {@code getSimpleName()}: release builds
     * rename classes, which would turn every tap into the screen background.
     */
    private static final Object[][] KNOWN = {
            {org.telegram.ui.ActionBar.ActionBar.class, "ActionBar"},
            {org.telegram.ui.MainTabsLayout.class, "MainTabsLayout"},
            {org.telegram.ui.Components.FilterTabsView.class, "FilterTabsView"},
            {org.telegram.ui.Stories.DialogStoriesCell.class, "DialogStoriesCell"},
            {org.telegram.ui.Cells.DialogCell.class, "DialogCell"},
            {org.telegram.ui.Cells.UserCell.class, "UserCell"},
            {org.telegram.ui.Cells.UserCell2.class, "UserCell2"},
            {org.telegram.ui.Cells.ProfileSearchCell.class, "ProfileSearchCell"},
            {org.telegram.ui.Cells.TextCell.class, "TextCell"},
            {org.telegram.ui.Cells.TextSettingsCell.class, "TextSettingsCell"},
            {org.telegram.ui.Cells.TextDetailSettingsCell.class, "TextDetailSettingsCell"},
            {org.telegram.ui.Cells.TextCheckCell.class, "TextCheckCell"},
            {org.telegram.ui.Cells.NotificationsCheckCell.class, "NotificationsCheckCell"},
            {org.telegram.ui.Cells.HeaderCell.class, "HeaderCell"},
            {org.telegram.ui.Cells.ChatMessageCell.class, "ChatMessageCell"},
            {org.telegram.ui.Cells.ChatActionCell.class, "ChatActionCell"},
            {org.telegram.ui.Components.ChatActivityEnterView.class, "ChatActivityEnterView"},
    };

    private static List<String> classNames(View v) {
        List<String> out = new ArrayList<>();
        for (Object[] k : KNOWN) {
            if (((Class<?>) k[0]).isInstance(v)) {
                out.add((String) k[1]);
            }
        }
        return out;
    }

    /** Outgoing message bubble / archive folder row, for the two kinds of cell where that changes the component. */
    private static boolean flagOf(View v) {
        try {
            if (v instanceof org.telegram.ui.Cells.ChatMessageCell) {
                org.telegram.messenger.MessageObject m = ((org.telegram.ui.Cells.ChatMessageCell) v).getMessageObject();
                return m != null && m.isOutOwner();
            }
            if (v instanceof org.telegram.ui.Cells.DialogCell) {
                return ((org.telegram.ui.Cells.DialogCell) v).isFolderCell();
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
