package tw.kurocore.kurogram.settings;

import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.List;

import tw.kurocore.kurogram.KuroConfig;
import tw.kurocore.kurogram.pillstack.PillStack;

/** Appearance, Pill Stack: which pills sit in the chat list search bar. A tap on the bar's pill shows the next one. */
public class KuroPillStackActivity extends BaseKuroSettingsActivity {

    private static final int ITEM_BASE = 100;

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.PillStack);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final List<String> enabled = PillStack.enabled();
        items.add(UItem.asHeader(LocaleController.getString(R.string.PillStackPills)));
        for (int i = 0; i < PillStack.ALL.length; i++) {
            final String id = PillStack.ALL[i];
            items.add(UItem.asCheck(ITEM_BASE + i, PillStack.title(id)).setChecked(enabled.contains(id)));
        }
        items.add(UItem.asShadow(LocaleController.getString(R.string.PillStackInfo)));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        final int index = item.id - ITEM_BASE;
        if (index < 0 || index >= PillStack.ALL.length) {
            return;
        }
        final String id = PillStack.ALL[index];
        final ArrayList<String> enabled = new ArrayList<>(PillStack.enabled());
        if (enabled.contains(id)) {
            enabled.remove(id);
        } else {
            enabled.add(id);
        }
        KuroConfig.setPillStack(String.join(",", enabled));
        listView.adapter.update(true);
        parentLayout.rebuildAllFragmentViews(false, false);
    }
}
