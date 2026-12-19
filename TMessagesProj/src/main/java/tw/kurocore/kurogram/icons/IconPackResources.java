/*
 * The idea (a Resources wrapper that swaps drawables by id) and the icon pairing lists follow
 * exteraGram's icon packs (https://github.com/exteraSquad/exteraGram, GPL v3 or later with
 * ADDITIONAL_TERMS.md). The Solar icons are by 480 Design (CC BY 4.0), the Remix icons by
 * Remix Design (Apache 2.0). This wrapper is an independent, smaller implementation.
 */
package tw.kurocore.kurogram.icons;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.util.SparseIntArray;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import tw.kurocore.kurogram.KuroConfig;

/** Hands out the drawable of the chosen icon pack (Solar or Remix) when one exists for the requested id. */
@SuppressWarnings("deprecation")
public class IconPackResources extends Resources {

    private static final String[] FILES = {null, "iconpacks/solar.txt", "iconpacks/remix.txt"};
    private static final SparseIntArray[] MAPS = new SparseIntArray[FILES.length];

    private final Resources base;
    private final AssetManager sourceAssets;

    public IconPackResources(Resources base) {
        super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
        this.base = base;
        this.sourceAssets = base.getAssets();
    }

    public AssetManager getSourceAssets() {
        return sourceAssets;
    }

    private static synchronized SparseIntArray map(Resources resources, int pack) {
        if (pack <= 0 || pack >= FILES.length) {
            return null;
        }
        if (MAPS[pack] == null) {
            final SparseIntArray result = new SparseIntArray();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resources.getAssets().open(FILES[pack])))) {
                final String packageName = ApplicationLoader.applicationContext.getPackageName();
                String line;
                while ((line = reader.readLine()) != null) {
                    final int eq = line.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    final int from = resources.getIdentifier(line.substring(0, eq), "drawable", packageName);
                    final int to = resources.getIdentifier(line.substring(eq + 1), "drawable", packageName);
                    if (from != 0 && to != 0) {
                        result.put(from, to);
                    }
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
            MAPS[pack] = result;
        }
        return MAPS[pack];
    }

    @Override
    public Drawable getDrawableForDensity(int id, int density, Theme theme) {
        final int pack = KuroConfig.iconPack;
        if (pack != 0) {
            try {
                final SparseIntArray map = map(base, pack);
                final int replacement = map == null ? 0 : map.get(id, 0);
                if (replacement != 0) {
                    final Drawable drawable = base.getDrawableForDensity(replacement, density, theme);
                    if (drawable != null) {
                        return drawable;
                    }
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        return base.getDrawableForDensity(id, density, theme);
    }
}
