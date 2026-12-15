package tw.kurocore.kurogram.skin.editor.ui;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.UserConfig;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.ContactsActivity;
import org.telegram.ui.DataSettingsActivity;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.NotificationsSettingsActivity;
import org.telegram.ui.PrivacySettingsActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.SettingsActivity;
import org.telegram.ui.FiltersSetupActivity;
import org.telegram.ui.LanguageSelectActivity;
import org.telegram.ui.LiteModeSettingsActivity;
import org.telegram.ui.SessionsActivity;
import org.telegram.ui.ThemeActivity;
import tw.kurocore.kurogram.settings.ContactChangesActivity;
import tw.kurocore.kurogram.settings.KuroSettingsActivity;
import tw.kurocore.kurogram.settings.KuroThemeActivity;
import tw.kurocore.kurogram.settings.NumberFinderActivity;
import tw.kurocore.kurogram.settings.SpecialContactsActivity;
import tw.kurocore.kurogram.settings.OnlineContactsActivity;

import java.util.ArrayList;

/**
 * Shows one of the app's own screens inside the Studio's phone frame, in its own navigation layout, so it is drawn with
 * the real views and the theme being edited. Only scrolling gets through: a plain tap is turned into a cancel, so the
 * preview can never open a chat, change a setting or sign out.
 */
final class RealScreenHost extends FrameLayout {
    private final ActionBarLayout layout;
    private final int slop;
    private float downX, downY;
    private boolean moved;

    /** The scenes that have a real screen to show (the rest, e.g. Components, stay drawn). */
    static boolean supports(String scene) {
        switch (scene) {
            case "chats":
            case "chat":
            case "settings":
            case "drawer":
            case "contacts":
            case "profile":
            case "themeStore":
            case "themeStore.stickers":
            case "themeStore.profile":
            case "rows.privacy":
            case "rows.notifications":
            case "rows.dataStorage":
            case "kuroSettings":
            case "numberFinder":
            case "specialContacts":
            case "onlineContacts":
            case "contactChanges":
            case "chatSettings":
            case "folders":
            case "devices":
            case "powerSaving":
            case "language":
            case "rows.profile":
                return true;
            default:
                return false;
        }
    }

    private static BaseFragment create(String scene) {
        // The account's own "Saved Messages" / profile: nothing here sends or changes anything (taps are blocked).
        long self = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
        Bundle b = new Bundle();
        switch (scene) {
            case "settings":
                // inside the app's own tabs (with its bottom bar), the way the real screen is shown
                return new org.telegram.ui.MainTabsActivity().startingAt(2);
            case "drawer":
                b.putBoolean("kuroDrawer", true);
                return new SettingsActivity(b);
            case "contacts":
                return new org.telegram.ui.MainTabsActivity().startingAt(1);
            case "chat":
                b.putLong("user_id", self);
                return new ChatActivity(b);
            case "profile":
                return new org.telegram.ui.MainTabsActivity().startingAt(3);
            case "themeStore":
                return new KuroThemeActivity();
            case "themeStore.stickers":
                return new KuroThemeActivity(1);
            case "themeStore.profile":
                return new KuroThemeActivity(2);
            case "rows.privacy":
                return new PrivacySettingsActivity();
            case "rows.notifications":
                return new NotificationsSettingsActivity();
            case "rows.dataStorage":
                return new DataSettingsActivity();
            case "kuroSettings":
                return new KuroSettingsActivity();
            case "numberFinder":
                return new NumberFinderActivity();
            case "specialContacts":
                return new SpecialContactsActivity();
            case "onlineContacts":
                return new OnlineContactsActivity(b);
            case "contactChanges":
                return new ContactChangesActivity();
            case "chatSettings":
                return new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC);
            case "folders":
                return new FiltersSetupActivity();
            case "devices":
                return new SessionsActivity(0);
            case "powerSaving":
                return new LiteModeSettingsActivity();
            case "language":
                return new LanguageSelectActivity();
            case "rows.profile":
                // the real "Edit profile" screen; its fields are read-only here because taps are picks
                return new org.telegram.ui.UserInfoActivity();
            default:
                return new org.telegram.ui.MainTabsActivity().startingAt(0);
        }
    }

    RealScreenHost(Context context, String scene) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        layout = new ActionBarLayout((Activity) context, false);
        layout.setFragmentStack(new ArrayList<>());
        addView(layout, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // A screen that is not in a window gets no system-bar insets, so its lists started under the header
        // (they pad themselves by the status bar). Give the hosted screens the same insets the real app has.
        try {
            androidx.core.graphics.Insets bars = androidx.core.graphics.Insets.of(0, org.telegram.messenger.AndroidUtilities.statusBarHeight, 0, org.telegram.messenger.AndroidUtilities.navigationBarHeight);
            androidx.core.view.WindowInsetsCompat insets = new androidx.core.view.WindowInsetsCompat.Builder()
                    .setInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars(), bars)
                    .setInsetsIgnoringVisibility(androidx.core.view.WindowInsetsCompat.Type.systemBars(), bars)
                    .build();
            androidx.core.view.ViewCompat.dispatchApplyWindowInsets(layout, insets);
        } catch (Throwable ignored) {
        }
        logGlass("host-create");
        try {
            layout.presentFragment(create(scene));
            layout.onResume();
        } catch (Throwable t) {
            // a host that fails to start is never released by the Studio: undo what it set before rethrowing
            clearGlassCap();
            try {
                layout.removeAllFragments();
            } catch (Throwable ignored) {
            }
            logGlass("host-create-failed");
            throw t;
        }
        // the phone's own status bar: native views over the strip the screens already leave free at the top
        statusBar = new StatusBarPreview(context);
        addView(statusBar, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, org.telegram.messenger.AndroidUtilities.statusBarHeight, android.view.Gravity.TOP));
    }

    private StatusBarPreview statusBar;

    /** The draft's status bar look (memory only, nothing outside this preview changes). */
    void applyStatusBar(int background, boolean lightIcons) {
        if (statusBar != null) {
            statusBar.apply(background, lightIcons);
        }
    }

    /** Rebuilds only this host's own screens (they read the colours and layout when their views are built). */
    void refresh() {
        try {
            layout.rebuildAllFragmentViews(true, true);
        } catch (Throwable ignored) {
        }
    }

    private boolean glassCapped;

    /** SPIKE: limits this preview's glass (memory only, can only switch blur / liquid glass off). Cleared by release(), a failed start and detach. */
    void setGlassCap(boolean blurAllowed, boolean liquidAllowed) {
        glassCapped = true;
        GlassEngine.setPreviewCap(new GlassSettings(blurAllowed, liquidAllowed));
        logGlass("cap-set blur=" + blurAllowed + " liquid=" + liquidAllowed);
    }

    /** SPIKE debug trigger: flips the preview cap (blur and liquid glass forced off for this preview only). Returns true when the cap is now on. */
    boolean toggleGlassCap() {
        if (glassCapped) {
            clearGlassCap();
            logGlass("cap-cleared-by-trigger");
            return false;
        }
        setGlassCap(false, false);
        return true;
    }

    private void clearGlassCap() {
        if (glassCapped) {
            glassCapped = false;
            GlassEngine.setPreviewCap(null);
        }
    }

    /** SPIKE diagnostics: the user's glass settings as the engine sees them, next to the raw LiteMode values. */
    private static void logGlass(String where) {
        try {
            GlassSettings g = GlassEngine.getCurrentGlassSettings();
            FileLog.d("[GlassSpike] " + where + " effective(blur=" + g.isBlurEnabled + ", liquid=" + g.isLiquidGlassEnabled
                    + ") litemode(blur=" + LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) + ", liquid=" + LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)
                    + ") capActive=" + GlassEngine.hasPreviewCap() + " sdk=" + android.os.Build.VERSION.SDK_INT);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        clearGlassCap(); // the Activity can go without the Studio releasing the host
    }

    void release() {
        clearGlassCap();
        logGlass("host-release");
        if (statusBar != null) {
            statusBar.release();
        }
        try {
            layout.onPause();
            layout.removeAllFragments();
        } catch (Throwable ignored) {
        }
    }

    /** Where a tap in the phone is reported when the Studio is picking parts on the real screen (host coordinates). */
    interface TapListener {
        void onTap(float x, float y);
    }

    private TapListener tapListener;
    private boolean swallowed;
    private final Runnable longPress = () -> {
        // a long press would start a selection or open a menu in the app: it is a pick like any other tap
        if (!moved && !swallowed && tapListener != null) {
            swallowed = true;
            cancelChildren(downX, downY);
            tapListener.onTap(downX, downY);
        }
    };

    /** Null = view-only like before (taps are cancelled). Set = every tap is a pick; scrolling up and down still works. */
    void setTapListener(TapListener l) {
        tapListener = l;
        removeCallbacks(longPress);
    }

    private void cancelChildren(float x, float y) {
        MotionEvent c = MotionEvent.obtain(android.os.SystemClock.uptimeMillis(), android.os.SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, x, y, 0);
        super.dispatchTouchEvent(c);
        c.recycle();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (tapListener == null) {
            return legacyDispatch(ev);
        }
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            swallowed = false;
            downX = ev.getX();
            downY = ev.getY();
            moved = false;
            removeCallbacks(longPress);
            postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
            lastY = downY;
            scroller = findScroller(this, downX, downY);
        } else if (swallowed) {
            return true; // the gesture was already turned into a pick or a cancel
        }
        switch (a) {
            case MotionEvent.ACTION_MOVE: {
                float dx = ev.getX() - downX, dy = ev.getY() - downY;
                // pulling the list down while it is already at its top would open the stories (or refresh): not in the phone
                boolean pullingDown = ev.getY() > lastY;
                lastY = ev.getY();
                if (pullingDown && Math.abs(dy) > slop && dy > 0 && scroller != null && !scroller.canScrollVertically(-1)) {
                    swallowed = true;
                    removeCallbacks(longPress);
                    cancelChildren(ev.getX(), ev.getY());
                    return true;
                }
                if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                    moved = true;
                    removeCallbacks(longPress);
                    if (Math.abs(dx) > Math.abs(dy)) {
                        // sideways would swipe between the app's tabs or open a drawer: not in the phone
                        swallowed = true;
                        cancelChildren(ev.getX(), ev.getY());
                        return true;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (!moved) {
                    ev.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(ev);
                    tapListener.onTap(downX, downY);
                    return true;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                break;
            default:
        }
        boolean handled = super.dispatchTouchEvent(ev);
        // always claim the gesture: a tap the app ignores must not fall through to the drawn picture underneath
        return handled || a == MotionEvent.ACTION_DOWN;
    }

    private float lastY;
    private View scroller;

    /** The innermost vertically scrolling list under the finger (the chat list, mostly), or null. */
    private static View findScroller(ViewGroup parent, float x, float y) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View c = parent.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) {
                continue;
            }
            float cx = x + parent.getScrollX() - c.getLeft(), cy = y + parent.getScrollY() - c.getTop();
            if (cx < 0 || cy < 0 || cx > c.getWidth() || cy > c.getHeight()) {
                continue;
            }
            if (c instanceof ViewGroup) {
                View inner = findScroller((ViewGroup) c, cx, cy);
                if (inner != null) {
                    return inner;
                }
            }
            if ((c instanceof androidx.recyclerview.widget.RecyclerView && ((androidx.recyclerview.widget.RecyclerView) c).getLayoutManager() != null
                    && ((androidx.recyclerview.widget.RecyclerView) c).getLayoutManager().canScrollVertically())
                    || c instanceof android.widget.AbsListView || c instanceof android.widget.ScrollView) {
                return c;
            }
        }
        return null;
    }

    private boolean legacyDispatch(MotionEvent ev) {

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                moved = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(ev.getX() - downX) > slop || Math.abs(ev.getY() - downY) > slop) {
                    moved = true;
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!moved) {
                    ev.setAction(MotionEvent.ACTION_CANCEL);
                }
                break;
            default:
        }
        return super.dispatchTouchEvent(ev);
    }
}
