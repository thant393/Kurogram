package tw.kurocore.kurogram.skin;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.ActionBar.Theme;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Holds the active skin. Screens read values from get() when they build views and listen to
 * NotificationCenter.kuroSkinChanged to re-apply them live. A bad skin is rejected whole and
 * the previous one stays active.
 */
public final class KuroSkinManager {

    private static final String PREFS = "kuro_skin";
    private static final String KEY_JSON = "active_json";
    private static final KuroSkinManager INSTANCE = new KuroSkinManager();

    private volatile SkinSpec active = SkinSpec.defaults();
    /** A theme shown temporarily (never saved, no Telegram settings touched); null when not previewing. */
    private volatile SkinSpec preview;
    private volatile boolean loaded;

    private KuroSkinManager() {
    }

    public static KuroSkinManager get() {
        return INSTANCE;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public SkinSpec spec() {
        SkinSpec p = preview;
        if (p == null) {
            p = loaded ? active : load(); // hot path (Theme.getColor): no locking once loaded
        }
        return p.forMode(dark());
    }

    /** Day/Night the preview was asked to show, or null to follow the phone. Only meaningful while a preview is active. */
    private volatile Boolean previewNight;

    /** The mode the active look is shown in: the preview's own choice while previewing, else the phone's. */
    private boolean dark() {
        Boolean n = preview != null ? previewNight : null;
        return n != null ? n : isDark();
    }

    private static boolean isDark() {
        try {
            return Theme.getActiveTheme() != null && Theme.isCurrentThemeDark();
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean observerAdded;
    private boolean lastDark;

    /** Telegram's day/night switch must refresh a skin that follows it. */
    private void ensureDayNightObserver() {
        if (observerAdded || ApplicationLoader.applicationContext == null) {
            return;
        }
        observerAdded = true;
        AndroidUtilities.runOnUIThread(() -> {
            lastDark = isDark();
            NotificationCenter.getGlobalInstance().addObserver((id, account, args) -> {
                boolean dark = isDark();
                if (dark != lastDark) {
                    lastDark = dark;
                    SkinSpec base = preview != null ? preview : active;
                    if (base.followsDayNight() || base.forMode(true) != base.forMode(false)) {
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.kuroSkinChanged);
                    }
                }
            }, NotificationCenter.didSetNewTheme);
        });
    }

    private SkinTokens tokens;
    private SkinSpec tokensSource;
    private int tokensVersion;

    /**
     * The active skin as typed fields (cached; rebuilt only when a different skin becomes
     * active, which also bumps SkinTokens.version).
     */
    public synchronized SkinTokens tokens() {
        SkinSpec s = spec();
        if (tokens == null || tokensSource != s) {
            tokensSource = s;
            tokens = new SkinTokens(s, ++tokensVersion);
        }
        return tokens;
    }

    /** The applied skin file as saved, or null while the built-in look is in use (a temporary preview is never in here). */
    public String activeJson() {
        try {
            return prefs().getString(KEY_JSON, null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private synchronized SkinSpec load() {
        if (!loaded) {
            if (ApplicationLoader.applicationContext == null) {
                return active; // too early to read preferences: defaults for now, try again later
            }
            try {
                String json = prefs().getString(KEY_JSON, null);
                if (json != null) {
                    active = SkinSpec.parse(json);
                }
            } catch (Exception ignore) {
                active = SkinSpec.defaults();
            }
            loaded = true;
            ensureDayNightObserver();
        }
        return active;
    }

    /** Like radiusPx, but scaled by the skin's dialog radius (dialogs and sheets). */
    public int dialogRadiusPx(float baseDp) {
        return AndroidUtilities.dp(baseDp * spec().dialogRadiusDp / (float) SkinSpec.defaults().dialogRadiusDp);
    }

    /** The skin's accent colour, or the theme's own accent when the skin doesn't set one. */
    public int accent() {
        int override = spec().accentColor;
        return override != 0 ? override : org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_featuredStickers_addButton);
    }

    /**
     * Validates, persists and applies a skin given as JSON as one transaction. Throws
     * IllegalArgumentException when the skin is invalid (nothing changes), or IllegalStateException
     * when applying failed and the previous look was restored (or, if even that failed, reset).
     */
    public void apply(String json) {
        final SkinSpec parsed = SkinSpec.parse(json);
        runOnMain(() -> transact(parsed, json));
    }

    public boolean isPreviewing() {
        return preview != null;
    }

    /**
     * Shows a skin on screen without saving it or touching any Telegram setting (so bubble size,
     * text size and glass/blur flags are not previewed). Ends on endPreview(), apply(), reset() or
     * the next app start. Throws IllegalArgumentException for an invalid skin; nothing changes then.
     */
    public void preview(String json) {
        final SkinSpec parsed = SkinSpec.parse(json);
        runOnMain(() -> {
            preview = parsed;
            refreshAfterPreviewChange();
        });
    }

    public void endPreview() {
        runOnMain(() -> {
            if (preview != null) {
                preview = null;
                refreshAfterPreviewChange();
            }
        });
    }

    /**
     * The Theme Studio's preview: like preview(), but it only swaps the colour table (Theme.refreshThemeColors) and does NOT
     * run notifyChanged(): no rebuildAllFragments, no reloadInterface, no kuroSkinChanged, no SkinAware dispatch. The caller
     * refreshes the screens it hosts itself. Memory only; apply() and reset() still end it.
     */
    public void previewQuiet(String json, boolean night) {
        final SkinSpec parsed = SkinSpec.parse(json);
        runOnMain(() -> {
            preview = parsed;
            previewNight = night;
            refreshColorsOnly();
        });
    }

    /** Ends previewQuiet() with the same guarantees (no rebuild of the app). */
    public void endPreviewQuiet() {
        runOnMain(() -> {
            if (preview != null) {
                preview = null;
                previewNight = null;
                refreshColorsOnly();
            }
        });
    }

    private void refreshColorsOnly() {
        try {
            Theme.refreshThemeColors(false, true);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    /** Colour for a Theme key from the APPLIED skin only (a preview is ignored), else 0. For screens that must not follow a preview. */
    public int appliedColorOverride(int themeKey) {
        SkinSpec a = loaded ? active : load();
        return a.forMode(isDark()).keyOverrides().get(themeKey, 0);
    }

    /** The applied skin's accent (a preview is ignored), or the theme's own accent when it sets none. */
    public int appliedAccent() {
        SkinSpec a = loaded ? active : load();
        int override = a.forMode(isDark()).accentColor;
        return override != 0 ? override : org.telegram.ui.ActionBar.Theme.getColorWithoutSkin(org.telegram.ui.ActionBar.Theme.key_featuredStickers_addButton);
    }

    private void refreshAfterPreviewChange() {
        try {
            Theme.refreshThemeColors(false, true);
        } catch (Throwable t) {
            FileLog.e(t);
        }
        notifyChanged();
    }

    public void reset() {
        runOnMain(() -> transact(SkinSpec.defaults(), null));
    }

    /** Callers are on the UI thread, so the transaction finishes before apply() returns. */
    private void runOnMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    r.run();
                } catch (Throwable t) {
                    FileLog.e(t);
                }
            });
        }
    }

    private void transact(SkinSpec next, String json) {
        preview = null; // applying or resetting always ends a preview
        final SkinSpec prevSpec = loaded ? active : load();
        final String prevJson = prefs().getString(KEY_JSON, null);
        final SkinNative.Snapshot snapshot = SkinNative.snapshot();
        try {
            synchronized (this) {
                loaded = true;
                active = next;
                write(json);
            }
            SkinNative.apply(next);
            Theme.refreshThemeColors(false, true);
        } catch (Throwable t) {
            FileLog.e(t);
            try {
                synchronized (this) {
                    active = prevSpec;
                    write(prevJson);
                }
                SkinNative.restore(snapshot);
                Theme.refreshThemeColors(false, true);
            } catch (Throwable undoFailed) {
                FileLog.e(undoFailed);
                synchronized (this) {
                    active = SkinSpec.defaults();
                    write(null);
                }
                notifyChanged();
                throw new IllegalStateException("Couldn't apply the theme and couldn't fully undo it. Tap \"Reset to default\".");
            }
            notifyChanged();
            throw new IllegalStateException("Couldn't apply the theme; your previous look was kept.");
        }
        notifyChanged();
    }

    private void write(String json) {
        SharedPreferences.Editor e = prefs().edit();
        if (json == null) {
            e.remove(KEY_JSON);
        } else {
            e.putString(KEY_JSON, json);
        }
        e.commit();
    }

    /** Reads manifest.json out of a skin zip (nothing is extracted to disk) and applies it. */
    public void applyZip(File zip) throws Exception {
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                if (!"manifest.json".equals(entry.getName())) {
                    continue;
                }
                apply(readLimited(in));
                return;
            }
        }
        throw new IllegalArgumentException("manifest.json not found in the skin");
    }

    private static String readLimited(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > SkinSpec.MAX_JSON_BYTES) {
                throw new IllegalArgumentException("Skin file is too large");
            }
        }
        return out.toString("UTF-8");
    }

    /** A corner radius designed as baseDp for the default skin, scaled to the active skin, in px. */
    public int radiusPx(float baseDp) {
        return AndroidUtilities.dp(baseDp * spec().cardRadiusDp / (float) SkinSpec.defaults().cardRadiusDp);
    }

    /** The skin's accent when it sets one, otherwise 0 (keep the theme's own colour). */
    public int accentOverride() {
        return spec().accentColor;
    }

    /** A skin colour field (e.g. "components.bottomNavigation.background") or the fallback when the skin has none. */
    public int colorOr(String path, int fallback) {
        int c = spec().colorValue(path);
        return c != 0 ? c : fallback;
    }

    /** Colour for a Theme key if the active skin overrides it, else 0. */
    public int colorOverride(int themeKey) {
        return spec().keyOverrides().get(themeKey, 0);
    }

    private final java.util.ArrayList<java.lang.ref.WeakReference<SkinAware>> listeners = new java.util.ArrayList<>();

    /** UI thread only. Safe to call twice for the same object. */
    public void register(SkinAware a) {
        for (int i = listeners.size() - 1; i >= 0; i--) {
            SkinAware x = listeners.get(i).get();
            if (x == null) {
                listeners.remove(i);
            } else if (x == a) {
                return;
            }
        }
        listeners.add(new java.lang.ref.WeakReference<>(a));
    }

    public void unregister(SkinAware a) {
        for (int i = listeners.size() - 1; i >= 0; i--) {
            SkinAware x = listeners.get(i).get();
            if (x == null || x == a) {
                listeners.remove(i);
            }
        }
    }

    private void dispatchToListeners() {
        SkinTokens t = tokens();
        // copy: a listener may (un)register while being notified
        java.util.ArrayList<SkinAware> copy = new java.util.ArrayList<>();
        for (int i = listeners.size() - 1; i >= 0; i--) {
            SkinAware x = listeners.get(i).get();
            if (x == null) {
                listeners.remove(i);
            } else {
                copy.add(x);
            }
        }
        for (SkinAware x : copy) {
            try {
                x.onSkinChanged(t);
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
    }

    private static boolean restylesInPlace(Object fragment) {
        return fragment instanceof SkinAware && ((SkinAware) fragment).restylesInPlace();
    }

    private boolean notifyPending;

    /** One notification + one interface rebuild, however many changes arrive in the same tick. */
    private void notifyChanged() {
        if (notifyPending) {
            return;
        }
        notifyPending = true;
        AndroidUtilities.runOnUIThread(() -> {
            notifyPending = false;
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.kuroSkinChanged);
            dispatchToListeners();
            // Rebuild every open Telegram screen so the new colours / radii show everywhere now.
            // Telegram's reloadInterface leaves the top screen alone; when that screen is one of ours
            // (store, theme detail, profile) it would keep the old look until reopened, so rebuild it too.
            org.telegram.ui.ActionBar.BaseFragment top = org.telegram.ui.LaunchActivity.getLastFragment();
            if (top != null && top.getClass().getName().startsWith("tw.kurocore.kurogram.") && !restylesInPlace(top) && org.telegram.ui.LaunchActivity.instance != null) {
                org.telegram.ui.LaunchActivity.instance.rebuildAllFragments(true);
            } else {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
            }
        });
    }
}
