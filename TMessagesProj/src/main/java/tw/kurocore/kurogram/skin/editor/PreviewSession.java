package tw.kurocore.kurogram.skin.editor;

/**
 * The one coordinator of a Theme Studio preview. It keeps a draft on screen in MEMORY ONLY: the skin through
 * {@link Backend#showSkin}, the layout through {@link Backend#showLayout}, then refreshes only the screens the Studio hosts.
 *
 * Rules this class enforces (and the tests check):
 * <ul>
 *   <li>{@link Backend} has no apply/save method, so a preview cannot persist anything through it.</li>
 *   <li>Skin and layout are shown together; if either fails nothing stays shown (no half preview).</li>
 *   <li>{@link #end()} is idempotent, ends both, and is safe from pause, destroy, cancel and error paths.</li>
 *   <li>Refreshing is limited to the registered host refresher; the real app and the Studio are never rebuilt from here.</li>
 * </ul>
 * No Android types here on purpose: the Android side lives in {@code skin.editor.ui.PreviewBackend}.
 */
public final class PreviewSession {

    /** What a preview can do to the real app. Deliberately without any apply/persist method. */
    public interface Backend {
        /** Shows the skin in Day or Night (memory only). Throws for an invalid skin; nothing may change then. */
        void showSkin(String skinJson, boolean night) throws Exception;

        /** Shows the layout section of that skin (none = Telegram's own layout), memory only. Throws for an invalid layout. */
        void showLayout(String skinJson) throws Exception;

        void endSkin();

        void endLayout();
    }

    private final Backend backend;
    private Runnable hostRefresher;
    private boolean active;

    public PreviewSession(Backend backend) {
        this.backend = backend;
    }

    public boolean isActive() {
        return active;
    }

    /** The screens the Studio hosts refresh through this (rebuilding only the hosted layout). Null when nothing is hosted. */
    public void setHostRefresher(Runnable refresher) {
        this.hostRefresher = refresher;
    }

    /** Shows (or updates) the preview. Returns null on success, otherwise why it could not be shown (and nothing is left shown). */
    public String show(String skinJson, boolean night) {
        try {
            backend.showSkin(skinJson, night);
            active = true;
            backend.showLayout(skinJson);
        } catch (Throwable t) {
            endQuietly();
            return t.getMessage() == null ? t.toString() : t.getMessage();
        }
        refreshHost();
        return null;
    }

    /** Idempotent. Ends the layout and the skin preview; the previously applied configuration is what the app uses again. */
    public void end() {
        if (!active) {
            return;
        }
        endQuietly();
        refreshHost();
    }

    private void endQuietly() {
        boolean was = active;
        active = false;
        if (!was) {
            return;
        }
        try {
            backend.endLayout();
        } catch (Throwable ignored) {
            // keep going: the skin must still be ended
        }
        try {
            backend.endSkin();
        } catch (Throwable ignored) {
        }
    }

    private void refreshHost() {
        Runnable r = hostRefresher;
        if (r != null) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // a hosted screen that fails to rebuild must not break the preview or leave it on
            }
        }
    }
}
