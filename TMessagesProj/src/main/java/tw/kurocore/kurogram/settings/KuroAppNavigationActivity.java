package tw.kurocore.kurogram.settings;

import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.List;

import tw.kurocore.kurogram.KuroConfig;
import tw.kurocore.kurogram.layout.KuroDrawer;

/**
 * Appearance, App Navigation: the side drawer switch and the list of its items (show, hide, order).
 * The drawer itself is KuroDrawer, the same one a theme's layout can ask for; a person's choice here wins over the theme.
 */
public class KuroAppNavigationActivity extends BaseKuroSettingsActivity {

    private static final int DRAWER_ROW = 1;
    private static final int BAR_STYLE_ROW = 2;
    private static final int IMMERSIVE_ROW = 3;
    private static final int ITEM_BASE = 100;

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.AppNavigation);
    }

    /** Shown items first, in the person's order, then the hidden ones in their usual order. */
    private List<String> ordered() {
        List<String> shown = KuroDrawer.userItems();
        List<String> all = new ArrayList<>(shown);
        for (String id : KuroDrawer.ALL_ITEMS) {
            if (!all.contains(id)) {
                all.add(id);
            }
        }
        return all;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final int[] names = {R.string.BottomBarStyleTheme, R.string.BottomBarStyleFlat, R.string.BottomBarStyleFloating};
        items.add(UItem.asButton(BAR_STYLE_ROW, LocaleController.getString(R.string.BottomBarStyle), LocaleController.getString(names[KuroConfig.bottomBarStyle])));
        items.add(UItem.asCheck(DRAWER_ROW, LocaleController.getString(R.string.NavigationDrawer), LocaleController.getString(R.string.NavigationDrawerInfo)).setChecked(KuroConfig.navigationDrawer));
        items.add(UItem.asShadow(null));
        if (KuroConfig.navigationDrawer) {
            items.add(UItem.asCheck(IMMERSIVE_ROW, LocaleController.getString(R.string.DrawerImmersive)).setChecked(KuroConfig.immersiveDrawer));
            items.add(UItem.asShadow(null));
            items.add(UItem.asHeader(LocaleController.getString(R.string.MenuItems)));
            List<String> shown = KuroDrawer.userItems();
            List<String> all = ordered();
            for (int i = 0; i < all.size(); i++) {
                String id = all.get(i);
                items.add(UItem.asButton(ITEM_BASE + i, KuroDrawer.titleOf(id), LocaleController.getString(shown.contains(id) ? R.string.MenuItemShown : R.string.MenuItemHidden)));
            }
            items.add(UItem.asShadow(LocaleController.getString(R.string.MenuItemsInfo)));
        }
    }

    private void save(List<String> shown) {
        KuroConfig.setDrawerItems(String.join(",", shown));
        listView.adapter.update(true);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        int id = item.id;
        if (id == IMMERSIVE_ROW) {
            KuroConfig.toggleImmersiveDrawer();
            listView.adapter.update(true);
            return;
        }
        if (id == BAR_STYLE_ROW) {
            final ArrayList<String> styles = new ArrayList<>();
            styles.add(LocaleController.getString(R.string.BottomBarStyleTheme));
            styles.add(LocaleController.getString(R.string.BottomBarStyleFlat));
            styles.add(LocaleController.getString(R.string.BottomBarStyleFloating));
            showPopup(styles, KuroConfig.bottomBarStyle, item, view, i -> {
                KuroConfig.setBottomBarStyle(i);
                parentLayout.rebuildAllFragmentViews(false, false);
                listView.adapter.update(true);
            });
            return;
        }
        if (id == DRAWER_ROW) {
            KuroConfig.toggleNavigationDrawer();
            parentLayout.rebuildAllFragmentViews(false, false);
            listView.adapter.update(true);
            return;
        }
        if (id < ITEM_BASE) {
            return;
        }
        final List<String> all = ordered();
        final int index = id - ITEM_BASE;
        if (index < 0 || index >= all.size()) {
            return;
        }
        final String itemId = all.get(index);
        final List<String> shown = new ArrayList<>(KuroDrawer.userItems());
        final boolean isShown = shown.contains(itemId);
        final ArrayList<String> choices = new ArrayList<>();
        choices.add(LocaleController.getString(isShown ? R.string.MenuItemHide : R.string.MenuItemShow));
        if (isShown) {
            choices.add(LocaleController.getString(R.string.MenuItemMoveUp));
            choices.add(LocaleController.getString(R.string.MenuItemMoveDown));
        }
        showPopup(choices, -1, item, view, i -> {
            int at = shown.indexOf(itemId);
            if (i == 0) {
                if (isShown) {
                    shown.remove(itemId);
                } else {
                    shown.add(itemId);
                }
            } else if (i == 1 && at > 0) {
                shown.remove(at);
                shown.add(at - 1, itemId);
            } else if (i == 2 && at >= 0 && at < shown.size() - 1) {
                shown.remove(at);
                shown.add(at + 1, itemId);
            }
            save(shown);
        });
    }
}
