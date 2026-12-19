package tw.kurocore.kurogram.settings;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;

import tw.kurocore.kurogram.KuroConfig;
import tw.kurocore.kurogram.helpers.EmojiHelper;

public class KuroAppearanceSettingsActivity extends BaseKuroSettingsActivity {

    private final int emojiSetsRow = rowId++;
    private final int predictiveBackAnimationRow = rowId++;
    private final int gooeyAvatarAnimationRow = rowId++;
    private final int formatTimeWithSecondsRow = rowId++;
    private final int disableNumberRoundingRow = rowId++;
    private final int hideBottomNavigationBarRow = rowId++;
    private final int tabletModeRow = rowId++;

    private final int hideStoriesRow = rowId++;
    private final int hideFloatingButtonRow = rowId++;
    private final int hideSearchBarRow = rowId++;
    private final int forceSnowRow = rowId++;
    private final int centerTitleRow = rowId++;
    private final int titleTextRow = rowId++;
    private final int tabCounterRow = rowId++;
    private final int md3SwitchRow = rowId++;
    private final int md3LoadingRow = rowId++;
    private final int md3SliderRow = rowId++;
    private final int md3FabRow = rowId++;
    private final int md3PlayerRow = rowId++;
    private final int md3BottomBarRow = rowId++;
    private final int md3ChatHeaderRow = rowId++;
    private final int md3ProfileButtonsRow = rowId++;
    private final int fabShapeRow = rowId++;
    private final int transitionAnimationRow = rowId++;
    private final int glassOutlineRow = rowId++;
    private final int headerBlurRow = rowId++;
    private final int glassMenuRow = rowId++;
    private final int customChatThemesRow = rowId++;
    private final int separateHeadersRow = rowId++;
    private final int dividerStyleRow = rowId++;
    private final int hideStatusRow = rowId++;
    private final int appNavigationRow = rowId++;
    private final int pillStackRow = rowId++;
    private final int iconPackRow = rowId++;
    private final int hideNavigationBarLabelsRow = rowId++;
    private final int mediaPreviewRow = rowId++;
    private final int miniSenderAvatarRow = rowId++;

    private final int hideAllTabRow = rowId++;
    private final int tabsTitleTypeRow = rowId++;
    private final int tabsPositionRow = rowId++;

    private final int strokeOnViewsRow = rowId++;

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.ChangeChannelNameColor2)));
        items.add(EmojiSetCellFactory.of(emojiSetsRow, LocaleController.getString(R.string.EmojiSets)).slug("emojiSets"));
        items.add(UItem.asCheck(predictiveBackAnimationRow, LocaleController.getString(R.string.PredictiveBackAnimation)).slug("predictiveBackAnimation").setChecked(KuroConfig.predictiveBackAnimation));
        if (android.os.Build.VERSION.SDK_INT >= 34 && KuroConfig.predictiveBackAnimation) {
            items.add(UItem.asHeader(LocaleController.getString(R.string.PredictiveBackIntensity)));
            final float[] steps = {0.5f, 1f, 1.5f, 2f};
            int chosen = 1;
            for (int k = 0; k < steps.length; k++) {
                if (Math.abs(steps[k] - KuroConfig.predictiveBackIntensity) < Math.abs(steps[chosen] - KuroConfig.predictiveBackIntensity)) {
                    chosen = k;
                }
            }
            items.add(UItem.asSlideView(new String[]{
                    LocaleController.getString(R.string.PredictiveBackIntensityLow),
                    LocaleController.getString(R.string.PredictiveBackIntensityDefault),
                    LocaleController.getString(R.string.PredictiveBackIntensityHigh),
                    LocaleController.getString(R.string.PredictiveBackIntensityMax)}, chosen, k -> KuroConfig.setPredictiveBackIntensity(steps[k])));
        }
        items.add(UItem.asHeader(LocaleController.getString(R.string.BlurOptions)));
        items.add(TextSettingsCellFactory.of(glassOutlineRow, LocaleController.getString(R.string.GlassOutlineStyle), new String[]{LocaleController.getString(R.string.GlassOutlineGlare), LocaleController.getString(R.string.GlassOutlineSolid), LocaleController.getString(R.string.GlassOutlineHidden)}[KuroConfig.glassOutline]).slug("glassOutlineStyle"));
        items.add(TextSettingsCellFactory.of(headerBlurRow, LocaleController.getString(R.string.HeaderBlurStyle), new String[]{LocaleController.getString(R.string.HeaderBlurDefault), LocaleController.getString(R.string.HeaderBlurProgressive), LocaleController.getString(R.string.HeaderBlurFade)}[KuroConfig.headerBlurStyle]).slug("headerBlurStyle"));
        items.add(UItem.asCheck(glassMenuRow, LocaleController.getString(R.string.GlassMessageMenu)).slug("glassMessageMenu").setChecked(KuroConfig.glassMessageMenu));
        items.add(UItem.asHeader(LocaleController.getString(R.string.MaterialDesign3)));
        items.add(UItem.asCheck(md3SwitchRow, LocaleController.getString(R.string.Md3Switch)).slug("md3Switch").setChecked(KuroConfig.md3Switch));
        items.add(UItem.asCheck(md3LoadingRow, LocaleController.getString(R.string.Md3Loading)).slug("md3Loading").setChecked(KuroConfig.md3Loading));
        items.add(UItem.asCheck(md3SliderRow, LocaleController.getString(R.string.Md3Slider)).slug("md3Slider").setChecked(KuroConfig.md3Slider));
        items.add(UItem.asCheck(md3FabRow, LocaleController.getString(R.string.Md3Fab)).slug("md3Fab").setChecked(KuroConfig.md3Fab));
        items.add(UItem.asCheck(md3PlayerRow, LocaleController.getString(R.string.Md3Player)).slug("md3Player").setChecked(KuroConfig.md3Player));
        items.add(UItem.asCheck(md3BottomBarRow, LocaleController.getString(R.string.Md3BottomBar)).slug("md3BottomBar").setChecked(KuroConfig.md3BottomBar));
        items.add(UItem.asCheck(md3ChatHeaderRow, LocaleController.getString(R.string.Md3ChatHeader)).slug("md3ChatHeader").setChecked(KuroConfig.md3ChatHeader));
        items.add(UItem.asCheck(md3ProfileButtonsRow, LocaleController.getString(R.string.Md3ProfileButtons)).slug("md3ProfileButtons").setChecked(KuroConfig.md3ProfileButtons));
        items.add(UItem.asHeader(LocaleController.getString(R.string.AvatarCorners)));
        final int[] cornerSteps = {28, 20, 14, 8, 4, 0};
        int cornerChosen = 0;
        for (int k = 0; k < cornerSteps.length; k++) {
            if (Math.abs(cornerSteps[k] - KuroConfig.avatarCorners) < Math.abs(cornerSteps[cornerChosen] - KuroConfig.avatarCorners)) {
                cornerChosen = k;
            }
        }
        items.add(UItem.asSlideView(new String[]{LocaleController.getString(R.string.AvatarCornersCircle), "20", "14", "8", "4", LocaleController.getString(R.string.AvatarCornersSquare)}, cornerChosen, k -> {
            KuroConfig.setAvatarCorners(cornerSteps[k]);
            parentLayout.rebuildAllFragmentViews(true, true);
        }));
        items.add(UItem.asHeader(LocaleController.getString(R.string.SectionRadius)));
        final int[] radiusSteps = {-1, 0, 8, 12, 16, 20, 28};
        int radiusChosen = 0;
        for (int k = 0; k < radiusSteps.length; k++) {
            if (radiusSteps[k] == KuroConfig.sectionRadiusDp) {
                radiusChosen = k;
            }
        }
        items.add(UItem.asSlideView(new String[]{LocaleController.getString(R.string.PredictiveBackIntensityDefault), "0", "8", "12", "16", "20", "28"}, radiusChosen, k -> {
            KuroConfig.setSectionRadiusDp(radiusSteps[k]);
            parentLayout.rebuildAllFragmentViews(false, false);
        }));
        items.add(UItem.asCheck(gooeyAvatarAnimationRow, LocaleController.getString(R.string.GooeyAvatarAnimation)).slug("gooeyAvatarAnimation").setChecked(KuroConfig.gooeyAvatarAnimation));
        items.add(UItem.asCheck(formatTimeWithSecondsRow, LocaleController.getString(R.string.FormatWithSeconds)).slug("formatTimeWithSeconds").setChecked(KuroConfig.formatTimeWithSeconds));
        items.add(UItem.asCheck(forceSnowRow, LocaleController.getString(R.string.ForceSnow), LocaleController.getString(R.string.ForceSnowInfo)).slug("forceSnow").setChecked(KuroConfig.forceSnow));
        items.add(UItem.asCheck(disableNumberRoundingRow, LocaleController.getString(R.string.DisableNumberRounding), "4.8K -> 4777").slug("disableNumberRounding").setChecked(KuroConfig.disableNumberRounding));
        items.add(UItem.asButton(appNavigationRow, LocaleController.getString(R.string.AppNavigation), LocaleController.getString(R.string.AppNavigationInfo)).slug("appNavigation"));
        items.add(UItem.asButton(pillStackRow, LocaleController.getString(R.string.PillStack), LocaleController.getString(R.string.PillStackShort)).slug("pillStack"));
        items.add(UItem.asButton(iconPackRow, LocaleController.getString(R.string.IconPack), new String[]{LocaleController.getString(R.string.IconPackDefault), LocaleController.getString(R.string.IconPackSolar), LocaleController.getString(R.string.IconPackRemix)}[KuroConfig.iconPack]).slug("iconPack"));
        items.add(UItem.asCheck(hideBottomNavigationBarRow, LocaleController.getString(R.string.HideBottomNavigationBar)).setChecked(KuroConfig.hideBottomNavigationBar).slug("hideBottomNavigationBar"));
        items.add(UItem.asCheck(hideNavigationBarLabelsRow, LocaleController.getString(R.string.HideNavigationBarLabels)).slug("hideNavigationBarLabels").setChecked(KuroConfig.hideNavigationBarLabels));
        items.add(TextSettingsCellFactory.of(tabletModeRow, LocaleController.getString(R.string.TabletMode), switch (KuroConfig.tabletMode) {
            case KuroConfig.TABLET_AUTO -> LocaleController.getString(R.string.TabletModeAuto);
            case KuroConfig.TABLET_ENABLE -> LocaleController.getString(R.string.Enable);
            default -> LocaleController.getString(R.string.Disable);
        }).slug("tabletMode"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.SavedDialogsTab)));
        items.add(UItem.asCheck(centerTitleRow, LocaleController.getString(R.string.CenterTitle)).slug("centerTitle").setChecked(KuroConfig.centerTitle));
        items.add(UItem.asCheck(hideStoriesRow, LocaleController.getString(R.string.HideStories)).slug("hideStories").setChecked(KuroConfig.hideStories));
        items.add(UItem.asCheck(hideFloatingButtonRow, LocaleController.getString(R.string.HideFloatingButton)).slug("hideFloatingButton").setChecked(KuroConfig.hideFloatingButton));
        items.add(UItem.asCheck(hideSearchBarRow, LocaleController.getString(R.string.HideSearchBar), LocaleController.getString(R.string.HideSearchBarInfo)).slug("hideSearchBar").setChecked(KuroConfig.hideSearchBar));
        items.add(TextSettingsCellFactory.of(titleTextRow, LocaleController.getString(R.string.TitleText), new String[]{LocaleController.getString(R.string.TitleTextApp), LocaleController.getString(R.string.TitleTextUsername), LocaleController.getString(R.string.TitleTextAccount), LocaleController.getString(R.string.TitleTextFolder)}[KuroConfig.titleText]).slug("titleText"));
        items.add(TextSettingsCellFactory.of(tabCounterRow, LocaleController.getString(R.string.TabCounter), new String[]{LocaleController.getString(R.string.TabCounterAll), LocaleController.getString(R.string.TabCounterUnmuted), LocaleController.getString(R.string.TabCounterOff)}[KuroConfig.tabCounterMode]).slug("tabCounter"));
        if (getUserConfig().isPremium()) {
            items.add(UItem.asCheck(hideStatusRow, LocaleController.getString(R.string.HideActionBarStatus)).slug("hideActionBarStatus").setChecked(KuroConfig.hideActionBarStatus));
        }
        items.add(UItem.asCheck(separateHeadersRow, LocaleController.getString(R.string.SeparateHeaders)).slug("separateHeaders").setChecked(KuroConfig.sectionsSeparatedHeaders));
        items.add(UItem.asCheck(customChatThemesRow, LocaleController.getString(R.string.CustomChatThemes), LocaleController.getString(R.string.CustomChatThemesInfo)).slug("customChatThemes").setChecked(KuroConfig.customChatThemes));
        items.add(TextSettingsCellFactory.of(fabShapeRow, LocaleController.getString(R.string.FabShape), new String[]{LocaleController.getString(R.string.BottomBarStyleTheme), LocaleController.getString(R.string.AvatarCornersCircle), LocaleController.getString(R.string.AvatarCornersSquare)}[KuroConfig.fabShape]).slug("fabShape"));
        items.add(TextSettingsCellFactory.of(transitionAnimationRow, LocaleController.getString(R.string.TransitionAnimation), new String[]{LocaleController.getString(R.string.BottomBarStyleTheme), LocaleController.getString(R.string.TransitionAnimationAosp), LocaleController.getString(R.string.TransitionAnimationSpring)}[KuroConfig.transitionAnimation]).slug("transitionAnimation"));
        items.add(TextSettingsCellFactory.of(dividerStyleRow, LocaleController.getString(R.string.DividerStyle), LocaleController.getString(KuroConfig.dividerStyle == 1 ? R.string.DividerStyleHidden : R.string.DividerStyleLine)).slug("dividerStyle"));
        items.add(UItem.asCheck(mediaPreviewRow, LocaleController.getString(R.string.MediaPreview)).slug("mediaPreview").setChecked(KuroConfig.mediaPreview));
        items.add(UItem.asCheck(miniSenderAvatarRow, LocaleController.getString(R.string.MiniSenderAvatar)).slug("miniSenderAvatar").setChecked(KuroConfig.miniSenderAvatar));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Filters)));
        items.add(UItem.asCheck(hideAllTabRow, LocaleController.getString(R.string.HideAllTab)).slug("hideAllTab").setChecked(KuroConfig.hideAllTab));
        items.add(TextSettingsCellFactory.of(tabsTitleTypeRow, LocaleController.getString(R.string.TabTitleType), switch (KuroConfig.tabsTitleType) {
            case KuroConfig.TITLE_TYPE_TEXT ->
                    LocaleController.getString(R.string.TabTitleTypeText);
            case KuroConfig.TITLE_TYPE_ICON ->
                    LocaleController.getString(R.string.TabTitleTypeIcon);
            default -> LocaleController.getString(R.string.TabTitleTypeMix);
        }).slug("tabsTitleType"));
        items.add(TextSettingsCellFactory.of(tabsPositionRow, LocaleController.getString(R.string.TabsPosition), LocaleController.getString(KuroConfig.bottomFilterTabs ? R.string.TabsPositionBottom : R.string.TabsPositionTop)).slug("tabsPosition"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.LiteOptionsBlur2)));
        items.add(UItem.asCheck(strokeOnViewsRow, LocaleController.getString(R.string.StrokeOnViews)).setChecked(KuroConfig.strokeOnViews).slug("strokeOnViews"));
        items.add(UItem.asShadow(null));

    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == tabletModeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabletModeAuto));
            types.add(KuroConfig.TABLET_AUTO);
            arrayList.add(LocaleController.getString(R.string.Enable));
            types.add(KuroConfig.TABLET_ENABLE);
            arrayList.add(LocaleController.getString(R.string.Disable));
            types.add(KuroConfig.TABLET_DISABLE);
            showPopup(arrayList, types.indexOf(KuroConfig.tabletMode), item, view, i -> {
                KuroConfig.setTabletMode(types.get(i));
                listView.adapter.notifyItemChanged(position, PARTIAL);
                AndroidUtilities.resetTabletFlag();
                if (getParentActivity() instanceof LaunchActivity) {
                    ((LaunchActivity) getParentActivity()).invalidateTabletMode();
                }
            });
        } else if (id == emojiSetsRow) {
            presentFragment(new KuroEmojiSettingsActivity());
        } else if (id == disableNumberRoundingRow) {
            KuroConfig.toggleDisableNumberRounding();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.disableNumberRounding);
            }
        } else if (id == mediaPreviewRow) {
            KuroConfig.toggleMediaPreview();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.mediaPreview);
            }
        } else if (id == hideStoriesRow) {
            KuroConfig.toggleHideStories();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.hideStories);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
        } else if (id == hideFloatingButtonRow || id == hideSearchBarRow || id == forceSnowRow) {
            if (id == hideFloatingButtonRow) {
                KuroConfig.toggleHideFloatingButton();
            } else if (id == hideSearchBarRow) {
                KuroConfig.toggleHideSearchBar();
            } else {
                KuroConfig.toggleForceSnow();
            }
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(id == hideFloatingButtonRow ? KuroConfig.hideFloatingButton : id == hideSearchBarRow ? KuroConfig.hideSearchBar : KuroConfig.forceSnow);
            }
            if (id == hideFloatingButtonRow) {
                getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == formatTimeWithSecondsRow) {
            KuroConfig.toggleFormatTimeWithSeconds();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.formatTimeWithSeconds);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == hideAllTabRow) {
            KuroConfig.toggleHideAllTab();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.hideAllTab);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
        } else if (id == tabsTitleTypeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeText));
            types.add(KuroConfig.TITLE_TYPE_TEXT);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeIcon));
            types.add(KuroConfig.TITLE_TYPE_ICON);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeMix));
            types.add(KuroConfig.TITLE_TYPE_MIX);
            showPopup(arrayList, types.indexOf(KuroConfig.tabsTitleType), item, view, i -> {
                KuroConfig.setTabsTitleType(types.get(i));
                listView.adapter.notifyItemChanged(position, PARTIAL);
                getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            });
        } else if (id == predictiveBackAnimationRow) {
            KuroConfig.togglePredictiveBackAnimation();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.predictiveBackAnimation);
            }
            showRestartBulletin();
        } else if (id == iconPackRow) {
            ArrayList<String> packs = new ArrayList<>();
            packs.add(LocaleController.getString(R.string.IconPackDefault));
            packs.add(LocaleController.getString(R.string.IconPackSolar));
            packs.add(LocaleController.getString(R.string.IconPackRemix));
            showPopup(packs, KuroConfig.iconPack, item, view, i -> {
                KuroConfig.setIconPack(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(true, true);
            });
        } else if (id == pillStackRow) {
            presentFragment(new KuroPillStackActivity());
        } else if (id == appNavigationRow) {
            presentFragment(new KuroAppNavigationActivity());
        } else if (id == titleTextRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TitleTextApp));
            arrayList.add(LocaleController.getString(R.string.TitleTextUsername));
            arrayList.add(LocaleController.getString(R.string.TitleTextAccount));
            arrayList.add(LocaleController.getString(R.string.TitleTextFolder));
            showPopup(arrayList, KuroConfig.titleText, item, view, i -> {
                KuroConfig.setTitleText(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(false, false);
            });
        } else if (id == hideStatusRow) {
            KuroConfig.toggleHideActionBarStatus();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.hideActionBarStatus);
            }
        } else if (id == customChatThemesRow) {
            KuroConfig.toggleCustomChatThemes();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.customChatThemes);
            }
        } else if (id == md3SwitchRow) {
            KuroConfig.toggleMd3Switch();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3Switch);
            }
        } else if (id == md3LoadingRow) {
            KuroConfig.toggleMd3Loading();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3Loading);
            }
        } else if (id == md3SliderRow) {
            KuroConfig.toggleMd3Slider();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3Slider);
            }
        } else if (id == md3FabRow) {
            KuroConfig.toggleMd3Fab();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3Fab);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
        } else if (id == md3ProfileButtonsRow) {
            KuroConfig.toggleMd3ProfileButtons();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3ProfileButtons);
            }
            parentLayout.rebuildAllFragmentViews(true, true);
        } else if (id == md3ChatHeaderRow) {
            KuroConfig.toggleMd3ChatHeader();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3ChatHeader);
            }
            parentLayout.rebuildAllFragmentViews(true, true);
        } else if (id == md3BottomBarRow) {
            KuroConfig.toggleMd3BottomBar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3BottomBar);
            }
            parentLayout.rebuildAllFragmentViews(true, true);
        } else if (id == md3PlayerRow) {
            KuroConfig.toggleMd3Player();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.md3Player);
            }
            parentLayout.rebuildAllFragmentViews(true, true);
        } else if (id == glassMenuRow) {
            KuroConfig.toggleGlassMessageMenu();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.glassMessageMenu);
            }
        } else if (id == headerBlurRow) {
            ArrayList<String> headerModes = new ArrayList<>();
            headerModes.add(LocaleController.getString(R.string.HeaderBlurDefault));
            headerModes.add(LocaleController.getString(R.string.HeaderBlurProgressive));
            headerModes.add(LocaleController.getString(R.string.HeaderBlurFade));
            showPopup(headerModes, KuroConfig.headerBlurStyle, item, view, i -> {
                KuroConfig.setHeaderBlurStyle(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(true, true);
            });
        } else if (id == glassOutlineRow) {
            ArrayList<String> outlineModes = new ArrayList<>();
            outlineModes.add(LocaleController.getString(R.string.GlassOutlineGlare));
            outlineModes.add(LocaleController.getString(R.string.GlassOutlineSolid));
            outlineModes.add(LocaleController.getString(R.string.GlassOutlineHidden));
            showPopup(outlineModes, KuroConfig.glassOutline, item, view, i -> {
                KuroConfig.setGlassOutline(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(true, true);
            });
        } else if (id == fabShapeRow) {
            ArrayList<String> fabModes = new ArrayList<>();
            fabModes.add(LocaleController.getString(R.string.BottomBarStyleTheme));
            fabModes.add(LocaleController.getString(R.string.AvatarCornersCircle));
            fabModes.add(LocaleController.getString(R.string.AvatarCornersSquare));
            showPopup(fabModes, KuroConfig.fabShape, item, view, i -> {
                KuroConfig.setFabShape(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
            });
        } else if (id == transitionAnimationRow) {
            ArrayList<String> transitionModes = new ArrayList<>();
            transitionModes.add(LocaleController.getString(R.string.BottomBarStyleTheme));
            transitionModes.add(LocaleController.getString(R.string.TransitionAnimationAosp));
            transitionModes.add(LocaleController.getString(R.string.TransitionAnimationSpring));
            showPopup(transitionModes, KuroConfig.transitionAnimation, item, view, i -> {
                KuroConfig.setTransitionAnimation(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
            });
        } else if (id == separateHeadersRow) {
            KuroConfig.toggleSectionsSeparatedHeaders();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.sectionsSeparatedHeaders);
            }
            parentLayout.rebuildAllFragmentViews(true, true);
        } else if (id == dividerStyleRow) {
            ArrayList<String> dividerModes = new ArrayList<>();
            dividerModes.add(LocaleController.getString(R.string.DividerStyleLine));
            dividerModes.add(LocaleController.getString(R.string.DividerStyleHidden));
            showPopup(dividerModes, KuroConfig.dividerStyle, item, view, i -> {
                KuroConfig.setDividerStyle(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(true, true);
            });
        } else if (id == tabCounterRow) {
            ArrayList<String> counterModes = new ArrayList<>();
            counterModes.add(LocaleController.getString(R.string.TabCounterAll));
            counterModes.add(LocaleController.getString(R.string.TabCounterUnmuted));
            counterModes.add(LocaleController.getString(R.string.TabCounterOff));
            showPopup(counterModes, KuroConfig.tabCounterMode, item, view, i -> {
                KuroConfig.setTabCounterMode(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
            });
        } else if (id == centerTitleRow) {
            KuroConfig.toggleCenterTitle();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.centerTitle);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == hideNavigationBarLabelsRow) {
            KuroConfig.toggleHideNavigationBarLabels();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.hideNavigationBarLabels);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == hideBottomNavigationBarRow) {
            KuroConfig.toggleHideBottomNavigationBar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.hideBottomNavigationBar);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == tabsPositionRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabsPositionTop));
            arrayList.add(LocaleController.getString(R.string.TabsPositionBottom));
            showPopup(arrayList, KuroConfig.bottomFilterTabs ? 1 : 0, item, view, i -> {
                KuroConfig.setBottomFilterTabs(i == 1);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(false, false);
            });
        } else if (id == strokeOnViewsRow) {
            KuroConfig.toggleStrokeOnViews();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.strokeOnViews);
            }
        } else if (id == gooeyAvatarAnimationRow) {
            KuroConfig.toggleGooeyAvatarAnimation();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.gooeyAvatarAnimation);
            }
        } else if (id == miniSenderAvatarRow) {
            KuroConfig.toggleMiniSenderAvatar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(KuroConfig.miniSenderAvatar);
            }
        }
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.ChangeChannelNameColor2);
    }

    @Override
    protected String getKey() {
        return "a";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView == null) return;
        notifyItemChanged(emojiSetsRow);
    }

    private static class EmojiSetCellFactory extends UItem.UItemFactory<EmojiSetCell> {
        static {
            setup(new EmojiSetCellFactory());
        }

        @Override
        public EmojiSetCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new EmojiSetCell(context, false, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            var cell = (EmojiSetCell) view;
            var pack = cell.getPack();
            var newPack = EmojiHelper.getInstance().getCurrentEmojiPackInfo();
            cell.setData(newPack, pack != null && !pack.getPackId().equals(newPack.getPackId()), divider);
        }

        public static UItem of(int id, String title) {
            var item = UItem.ofFactory(EmojiSetCellFactory.class);
            item.id = id;
            item.text = title;
            return item;
        }
    }
}
