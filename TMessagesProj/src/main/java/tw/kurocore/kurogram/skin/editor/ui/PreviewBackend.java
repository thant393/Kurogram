package tw.kurocore.kurogram.skin.editor.ui;

import tw.kurocore.kurogram.layout.LayoutManager;
import tw.kurocore.kurogram.layout.LayoutSpec;
import tw.kurocore.kurogram.skin.KuroSkinManager;
import tw.kurocore.kurogram.skin.editor.PreviewSession;

/**
 * The Android side of {@link PreviewSession}: memory-only preview of the skin and layout, with no persistence and no
 * rebuild of the real app or the Studio. There is intentionally no apply/save call in this class.
 */
public final class PreviewBackend implements PreviewSession.Backend {
    @Override
    public void showSkin(String skinJson, boolean night) {
        KuroSkinManager.get().previewQuiet(skinJson, night);
    }

    @Override
    public void showLayout(String skinJson) {
        // no embedded layout section = Telegram's own layout while previewing
        LayoutManager.get().previewLayout(LayoutSpec.embeddedJson(skinJson, "preview"));
    }

    @Override
    public void endSkin() {
        KuroSkinManager.get().endPreviewQuiet();
    }

    @Override
    public void endLayout() {
        LayoutManager.get().endPreviewLayout();
    }
}
