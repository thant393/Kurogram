package tw.kurocore.kurogram.settings;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import android.widget.EditText;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import tw.kurocore.kurogram.stickerstore.KuroBarStyle;
import tw.kurocore.kurogram.stickerstore.ProfileTabView;
import tw.kurocore.kurogram.stickerstore.StoreLook;
import tw.kurocore.kurogram.stickerstore.StickersTabView;
import tw.kurocore.kurogram.stickerstore.ThemesTabView;

public class KuroThemeActivity extends BaseFragment implements tw.kurocore.kurogram.skin.SkinAware {

    private static final int TAB_THEMES = 0;
    private static final int TAB_STICKERS = 1;
    private static final int TAB_PROFILE = 2;

    // iOS-style floating tab bar: a rounded, translucent pill inset from the screen edges.
    // The look (fill, border, sizes) lives in KuroBarStyle so every Kuro floating bar
    // matches, and every tab's content runs underneath it.

    private FrameLayout contentFrame;
    private FrameLayout rootLayout;
    private View scrimView;
    private LinearLayout tabBarView;
    private View[] tabContents = new View[3];
    private TabButton[] tabButtons = new TabButton[3];
    private int selectedTab = TAB_THEMES;
    private final int initialTab;
    // system bar sizes (edge to edge, with the header on glass): the tabs sit below the header and above the bar
    private int insetTop;
    private int insetBottom;

    public KuroThemeActivity() {
        this(TAB_THEMES);
    }

    /** Opens on a given tab (TAB_PROFILE = the signed-in user's own profile). */
    public KuroThemeActivity(int initialTab) {
        this.initialTab = initialTab;
    }

    public static KuroThemeActivity openOnProfile() {
        return new KuroThemeActivity(TAB_PROFILE);
    }
    private ActionBarMenuItem searchItem;
    // One query per searchable tab, so each list keeps its own filter.
    private final String[] tabQueries = {"", "", ""};

    private static class TabButton extends LinearLayout {
        ImageView icon;
        TextView label;

        TabButton(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);

            icon = new ImageView(context);
            addView(icon, LayoutHelper.createLinear(24, 24, Gravity.CENTER_HORIZONTAL, 0, 6, 0, 2));

            label = new TextView(context);
            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        }

        void applySelected(boolean selected) {
            int accent = tw.kurocore.kurogram.skin.KuroSkinManager.get().accent();
            int tint = selected ? accent : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
            icon.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
            label.setTextColor(tint);
        }
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle("Kuro Theme");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ActionBarMenu menu = actionBar.createMenu();
        searchItem = menu.addItem(0, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchCollapse() {
                tabQueries[selectedTab] = "";
                applySearch(selectedTab);
            }

            @Override
            public void onTextChanged(EditText editText) {
                tabQueries[selectedTab] = editText.getText().toString();
                applySearch(selectedTab);
            }
        });
        searchItem.setSearchFieldHint("Search");

        // A rebuild (the skin changed) must not reuse tab views built with the old colours.
        tabContents = new View[3];
        rootLayout = new FrameLayout(context);
        fragmentView = rootLayout;
        tw.kurocore.kurogram.skin.KuroUi.applyPageBackground(rootLayout);

        // Content fills the whole screen and runs UNDER the translucent bar - each tab
        // leaves its own bottom inset (see createTabContent) so its last row can still be
        // scrolled fully above the bar.
        contentFrame = new FrameLayout(context);
        rootLayout.addView(contentFrame, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        // Full-width translucent layer behind the bar (fades out at its top); the bar itself
        // is a solid pill drawn above it.
        scrimView = KuroBarStyle.createBottomScrim(context);
        rootLayout.addView(scrimView,
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, KuroBarStyle.SCRIM_HEIGHT_DP, Gravity.BOTTOM));

        LinearLayout tabBar = new LinearLayout(context);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBarView = tabBar;
        tabBar.setBackground(KuroBarStyle.background());
        // Clip children (ripples/highlights) to the rounded outline; no elevation, since a
        // drop shadow would show through the translucent fill.
        tabBar.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        tabBar.setClipToOutline(true);

        rootLayout.addView(tabBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, KuroBarStyle.BAR_HEIGHT_DP, Gravity.BOTTOM,
                KuroBarStyle.SIDE_MARGIN_DP, 0, KuroBarStyle.SIDE_MARGIN_DP, KuroBarStyle.BOTTOM_MARGIN_DP));

        addTabButton(context, tabBar, TAB_THEMES, R.drawable.msg_theme, "Themes");
        addTabButton(context, tabBar, TAB_STICKERS, R.drawable.msg_sticker, "Stickers");
        addTabButton(context, tabBar, TAB_PROFILE, R.drawable.msg_contacts, "Profile");

        // The header is the app's glass header like every other native screen. The tab lists keep their own layout below it
        // (nothing scrolls under it), so there is nothing for the glass to capture.
        getBaseSimpleGlass().setViews(rootLayout, actionBar, resourceProvider);
        getBaseSimpleGlass().setCapture((canvas, position) -> { });
        applyInsets();

        selectTab(initialTab);

        // Keep the backend's copy of this user's profile current (only sends on change).
        tw.kurocore.kurogram.stickerstore.OwnerProfileSync.sync(currentAccount);

        return fragmentView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        insetTop = top;
        insetBottom = bottom;
        applyInsets();
    }

    private int bottomInsetPx() {
        return AndroidUtilities.dp(KuroBarStyle.CONTENT_INSET_DP) + insetBottom;
    }

    /** Places the content under the glass header and the floating bar above the navigation bar. */
    private void applyInsets() {
        if (rootLayout == null || contentFrame == null || tabBarView == null) {
            return;
        }
        FrameLayout.LayoutParams content = (FrameLayout.LayoutParams) contentFrame.getLayoutParams();
        content.topMargin = insetTop + ActionBar.getCurrentActionBarHeight();
        contentFrame.setLayoutParams(content);
        FrameLayout.LayoutParams bar = (FrameLayout.LayoutParams) tabBarView.getLayoutParams();
        bar.bottomMargin = AndroidUtilities.dp(KuroBarStyle.BOTTOM_MARGIN_DP) + insetBottom;
        tabBarView.setLayoutParams(bar);
        if (tabContents[TAB_THEMES] instanceof ThemesTabView) {
            ((ThemesTabView) tabContents[TAB_THEMES]).setBottomInset(bottomInsetPx());
        }
        if (tabContents[TAB_STICKERS] instanceof StickersTabView) {
            ((StickersTabView) tabContents[TAB_STICKERS]).setBottomInset(bottomInsetPx());
        }
        if (tabContents[TAB_PROFILE] instanceof ProfileTabView) {
            ((ProfileTabView) tabContents[TAB_PROFILE]).setBottomInset(bottomInsetPx());
        }
    }

    @Override
    public boolean restylesInPlace() {
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        tw.kurocore.kurogram.skin.KuroSkinManager.get().register(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        tw.kurocore.kurogram.skin.KuroSkinManager.get().unregister(this);
    }

    @Override
    public void onFragmentDestroy() {
        tw.kurocore.kurogram.skin.KuroSkinManager.get().unregister(this);
        super.onFragmentDestroy();
    }

    /** The skin changed: restyle everything here in place (tab, scroll position and loaded lists are kept). */
    @Override
    public void onSkinChanged(tw.kurocore.kurogram.skin.SkinTokens tokens) {
        if (rootLayout == null) {
            return;
        }
        tw.kurocore.kurogram.skin.KuroUi.applyPageBackground(rootLayout);
        if (scrimView != null) {
            scrimView.setBackground(KuroBarStyle.scrimDrawable());
        }
        if (tabBarView != null) {
            tabBarView.setBackground(KuroBarStyle.background());
        }
        for (int i = 0; i < tabButtons.length; i++) {
            if (tabButtons[i] != null) {
                tabButtons[i].applySelected(i == selectedTab);
            }
        }
        if (tabContents[TAB_THEMES] instanceof ThemesTabView) {
            ((ThemesTabView) tabContents[TAB_THEMES]).applySkin();
        }
        if (searchItem != null && selectedTab == TAB_THEMES) {
            searchItem.setVisibility(StoreLook.searchOn() ? View.VISIBLE : View.GONE);
        }
        if (tabContents[TAB_STICKERS] instanceof StickersTabView) {
            ((StickersTabView) tabContents[TAB_STICKERS]).applySkin();
        }
        // The Profile tab restyles itself (it listens for the skin change on its own).
        if (actionBar != null) {
            actionBar.setTitleColor(getThemedColor(Theme.key_actionBarDefaultTitle));
            actionBar.setItemsColor(getThemedColor(Theme.key_actionBarDefaultIcon), false);
            actionBar.setItemsBackgroundColor(getThemedColor(Theme.key_actionBarDefaultSelector), false);
            actionBar.updateColors();
        }
    }

    private void addTabButton(Context context, LinearLayout tabBar, int index, int iconRes, String text) {
        TabButton button = new TabButton(context);
        button.icon.setImageResource(iconRes);
        button.label.setText(text);
        button.setOnClickListener(v -> selectTab(index));
        tabBar.addView(button, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        tabButtons[index] = button;
    }

    /** Pushes the tab's query into its list. The Themes tab has no list yet, so there is
     *  nothing to filter there. */
    private void applySearch(int tab) {
        if (tab == TAB_THEMES && tabContents[TAB_THEMES] instanceof ThemesTabView) {
            ((ThemesTabView) tabContents[TAB_THEMES]).setSearchQuery(tabQueries[TAB_THEMES]);
        }
        if (tab == TAB_STICKERS && tabContents[TAB_STICKERS] instanceof StickersTabView) {
            ((StickersTabView) tabContents[TAB_STICKERS]).setSearchQuery(tabQueries[TAB_STICKERS]);
        }
    }

    private void selectTab(int index) {
        // Leaving a tab closes the search field and clears that tab's filter.
        if (searchItem != null && selectedTab != index && searchItem.isSearchFieldVisible()) {
            actionBar.closeSearchField();
        }
        if (searchItem != null) {
            // The Profile tab has nothing to search, so the search action is hidden there.
            searchItem.setVisibility(index == TAB_PROFILE || (index == TAB_THEMES && !StoreLook.searchOn()) ? View.GONE : View.VISIBLE);
        }
        if (selectedTab != index || tabContents[index] == null) {
            selectedTab = index;
            showTabContent(index);
        }
        for (int i = 0; i < tabButtons.length; i++) {
            if (tabButtons[i] != null) {
                tabButtons[i].applySelected(i == index);
            }
        }
    }

    private void showTabContent(int index) {
        contentFrame.removeAllViews();
        if (tabContents[index] == null) {
            tabContents[index] = createTabContent(index);
        }
        if (tabContents[index].getParent() instanceof FrameLayout) {
            ((FrameLayout) tabContents[index].getParent()).removeView(tabContents[index]);
        }
        contentFrame.addView(tabContents[index], LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
    }

    private View createTabContent(int index) {
        Context context = contentFrame.getContext();
        switch (index) {
            case TAB_STICKERS: {
                StickersTabView stickersTab = new StickersTabView(context, this);
                stickersTab.setBottomInset(bottomInsetPx());
                return stickersTab;
            }
            case TAB_PROFILE: {
                ProfileTabView profileTab = new ProfileTabView(context, this, currentAccount);
                profileTab.setBottomInset(bottomInsetPx());
                return profileTab;
            }
            case TAB_THEMES:
            default: {
                ThemesTabView themesTab = new ThemesTabView(context, this, 0, "No themes in the store yet");
                themesTab.setBottomInset(bottomInsetPx());
                return themesTab;
            }
        }
    }

    private View createComingSoonView(Context context) {
        FrameLayout frameLayout = new FrameLayout(context);
        tw.kurocore.kurogram.skin.KuroUi.applyPageBackground(frameLayout);

        TextView textView = new TextView(context);
        textView.setText("Coming soon");
        textView.setTextSize(16);
        textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        frameLayout.addView(textView, params);

        return frameLayout;
    }
}
