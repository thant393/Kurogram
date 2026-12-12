package tw.kurocore.kurogram.skin;

import android.util.SparseIntArray;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashMap;
import java.util.Map;

/**
 * A skin: nothing but validated values that pick between looks the app already contains. A skin
 * file never carries code or layout XML. Anything a skin leaves out keeps the original UI, so an
 * empty skin is exactly the stock app.
 *
 * schemaVersion 2 (current), five layers:
 *   1 tokens      colors, typography, spacing, shapes, elevation   (app-wide values)
 *   2 components  appBar, navigationBar, bottomNavigation, card, button, input, dialog
 *   3 screens     chats, contacts, profile, settings, themeStore   (+ the chat screen: "chat")
 *   4 assets & effects   assets (wallpaper/font/iconPack, reserved: must be null), effects
 *   5 meta        id, name, author, license, tags (store/runtime bookkeeping)
 * schemaVersion 1 (flat: layout/colors/chat/list/surface) is still read and converted.
 *
 * Every known field is validated. Fields the app can validate but has no UI path for yet are
 * accepted and ignored (see SUPPORT in docs / reply); a JSON field is never proof of a feature.
 */
public final class SkinSpec {

    public static final int SCHEMA_VERSION = 2;
    /** What this build of the app understands; a theme whose min_app_version is higher is refused. */
    public static final int ENGINE_LEVEL = 1;
    /**
     * Highest schemaMinor this build knows. Minor 1 only ADDS optional keys; an older app ignores them, so a
     * document may carry them without raising min_app_version. A higher minor is applied anyway (NEWER_MINOR warning).
     */
    public static final int SCHEMA_MINOR = 1;
    public static final int MAX_JSON_BYTES = 64 * 1024;

    public static final String LIST_CARD = "card";
    public static final String LIST_FLAT = "flat";

    public final String id;
    public final String name;
    public final int schemaVersion;
    public final int cardRadiusDp;
    public final int dialogRadiusDp;
    public final int gridColumns;
    public final String listStyle;
    /** Accent override, 0xAARRGGBB, or 0 to keep the theme's own accent. */
    public final int accentColor;
    /** semantic colour name -> 0xFFRRGGBB */
    public final Map<String, Integer> colors;
    /** null = leave the app's own setting alone. */
    public final Integer bubbleRadius;
    public final Integer fontSize;
    public final Boolean threeLines;
    public final Boolean liquidGlass;
    public final Boolean blur;
    /** Every validated v2 field by its dotted path (Integer, Double, Boolean or String). */
    private final Map<String, Object> values;

    private SparseIntArray keyOverrides;

    private SkinSpec(String id, String name, int schemaVersion, int cardRadiusDp, int dialogRadiusDp, int gridColumns, String listStyle,
                     Map<String, Integer> colors, Integer bubbleRadius, Integer fontSize, Boolean threeLines, Boolean liquidGlass, Boolean blur, Map<String, Object> values) {
        this.id = id;
        this.name = name;
        this.schemaVersion = schemaVersion;
        this.cardRadiusDp = cardRadiusDp;
        this.dialogRadiusDp = dialogRadiusDp;
        this.gridColumns = gridColumns;
        this.listStyle = listStyle;
        this.colors = colors;
        Integer accent = colors.get("accent");
        this.accentColor = accent != null ? accent : 0;
        this.bubbleRadius = bubbleRadius;
        this.fontSize = fontSize;
        this.threeLines = threeLines;
        this.liquidGlass = liquidGlass;
        this.blur = blur;
        this.values = values;
    }

    /** Integer field by path (e.g. "components.button.heightDp"), or the default when the skin leaves it out. */
    public int intValue(String path, int def) {
        Object v = values.get(path);
        return v instanceof Integer ? (Integer) v : def;
    }

    public float floatValue(String path, float def) {
        Object v = values.get(path);
        return v instanceof Number ? ((Number) v).floatValue() : def;
    }

    public boolean boolValue(String path, boolean def) {
        Object v = values.get(path);
        return v instanceof Boolean ? (Boolean) v : def;
    }

    public String stringValue(String path, String def) {
        Object v = values.get(path);
        return v instanceof String ? (String) v : def;
    }

    /** Colour field as 0xAARRGGBB (#RRGGBB becomes opaque), or 0 when the skin leaves it out. */
    public int colorValue(String path) {
        Object v = values.get(path);
        if (!(v instanceof String)) {
            return 0;
        }
        // overlay and scrim are Android-style #AARRGGBB; every other colour is CSS-style #RRGGBBAA
        return (path.endsWith(".scrim") || path.endsWith(".overlay") || path.endsWith(".pressedColor") || path.endsWith(".pinnedBackground")) ? parseArgb((String) v) : parseRgba((String) v);
    }

    /** #RRGGBB (opaque) or #RRGGBBAA to an Android ARGB int. */
    static int parseRgba(String hex) {
        long c = Long.parseLong(hex.substring(1), 16);
        if (hex.length() == 7) {
            return (int) (0xFF000000L | c);
        }
        return (int) (((c & 0xFF) << 24) | (c >>> 8));
    }

    /** #RRGGBB (opaque) or #AARRGGBB to an Android ARGB int. */
    static int parseArgb(String hex) {
        long c = Long.parseLong(hex.substring(1), 16);
        return hex.length() == 7 ? (int) (0xFF000000L | c) : (int) c;
    }

    public boolean has(String path) {
        return values.containsKey(path);
    }


    public static SkinSpec defaults() {
        return new SkinSpec("default", "Default", SCHEMA_VERSION, 22, 22, 2, LIST_CARD, new HashMap<>(), null, null, null, null, null, new HashMap<>());
    }

    // ---- semantic colour -> Telegram colour keys (later entries win over earlier ones) ----

    /** Theme colour key -> colour, for every key this skin overrides (empty if none). Built once. */
    public synchronized SparseIntArray keyOverrides() {
        if (keyOverrides == null) {
            SparseIntArray o = new SparseIntArray();
            // tokens first, then components, so a component can refine a token.
            put(o, "accent", Theme.key_windowBackgroundWhiteBlueText, Theme.key_windowBackgroundWhiteBlueText2,
                    Theme.key_windowBackgroundWhiteBlueText3, Theme.key_windowBackgroundWhiteBlueText4,
                    Theme.key_windowBackgroundWhiteBlueText5, Theme.key_windowBackgroundWhiteBlueText6,
                    Theme.key_windowBackgroundWhiteBlueText7, Theme.key_windowBackgroundWhiteBlueIcon,
                    Theme.key_windowBackgroundWhiteBlueHeader, Theme.key_windowBackgroundWhiteLinkText,
                    Theme.key_dialogTextBlue, Theme.key_dialogTextBlue2, Theme.key_dialogButton,
                    Theme.key_switchTrackChecked, Theme.key_radioBackgroundChecked, Theme.key_checkbox,
                    Theme.key_chats_unreadCounter, Theme.key_chats_actionBackground, Theme.key_featuredStickers_addButton,
                    Theme.key_chats_tabUnreadActiveBackground, Theme.key_actionBarTabActiveText, Theme.key_actionBarTabLine,
                    Theme.key_chat_topPanelLine, Theme.key_chat_goDownButtonCounterBackground,
                    Theme.key_telegram_color_dialogsLogo);
            put(o, "onAccent", Theme.key_featuredStickers_buttonText, Theme.key_chats_unreadCounterText, Theme.key_chats_actionIcon);
            put(o, "background", Theme.key_windowBackgroundGray, Theme.key_dialogBackgroundGray);
            put(o, "surface", Theme.key_windowBackgroundWhite, Theme.key_chat_goDownButton);
            put(o, "surfaceElevated", Theme.key_dialogBackground, Theme.key_actionBarDefaultSubmenuBackground,
                    Theme.key_chats_tabUnreadUnactiveBackground);
            put(o, "textPrimary", Theme.key_windowBackgroundWhiteBlackText, Theme.key_dialogTextBlack, Theme.key_chats_name,
                    Theme.key_actionBarDefaultSubmenuItem, Theme.key_chat_messagePanelText, Theme.key_glass_defaultText,
                    Theme.key_chat_topPanelTitle);
            put(o, "textSecondary", Theme.key_windowBackgroundWhiteGrayText, Theme.key_windowBackgroundWhiteGrayText2,
                    Theme.key_windowBackgroundWhiteGrayText3, Theme.key_windowBackgroundWhiteGrayText4,
                    Theme.key_windowBackgroundWhiteGrayText5, Theme.key_windowBackgroundWhiteGrayText6,
                    Theme.key_windowBackgroundWhiteGrayText7, Theme.key_windowBackgroundWhiteGrayText8,
                    Theme.key_chats_message, Theme.key_dialogTextGray, Theme.key_chat_topPanelMessage,
                    Theme.key_actionBarTabUnactiveText);
            put(o, "divider", Theme.key_divider, Theme.key_dialogGrayLine);
            put(o, "icon", Theme.key_windowBackgroundWhiteGrayIcon, Theme.key_chat_messagePanelIcons, Theme.key_glass_defaultIcon);
            put(o, "error", Theme.key_text_RedBold, Theme.key_text_RedRegular);
            put(o, "success", Theme.key_windowBackgroundWhiteGreenText, Theme.key_color_green);
            // components
            put(o, "card", Theme.key_windowBackgroundWhite);
            // Telegram's glass panels (chat list folder tabs, profile tabs, chat header/pinned/bottom bars)
            // are built from these; left alone they keep the base theme's light colours.
            put(o, "appBar", Theme.key_actionBarDefault, Theme.key_chat_topPanelBackground, Theme.key_glass_targetMainTopPanel);
            put(o, "appBarText", Theme.key_actionBarDefaultTitle, Theme.key_actionBarDefaultIcon, Theme.key_actionBarDefaultSubtitle);
            put(o, "button", Theme.key_featuredStickers_addButton);
            put(o, "buttonText", Theme.key_featuredStickers_buttonText);
            put(o, "input", Theme.key_windowBackgroundWhiteInputField, Theme.key_chat_messagePanelBackground);
            put(o, "inputText", Theme.key_chat_messagePanelText);
            put(o, "inputHint", Theme.key_windowBackgroundWhiteHintText, Theme.key_chat_messagePanelHint);
            // bottom tab bar (Telegram's glass tabs)
            put(o, "navSelected", Theme.key_glass_tabSelected, Theme.key_glass_tabSelectedText);
            put(o, "navUnselected", Theme.key_glass_tabUnselected);
            put(o, "navBackground", Theme.key_glass_targetMainTabs);
            put(o, "dialog", Theme.key_dialogBackground);
            // chat screen
            put(o, "bubbleIn", Theme.key_chat_inBubble);
            put(o, "bubbleOut", Theme.key_chat_outBubble);
            put(o, "bubbleInText", Theme.key_chat_messageTextIn);
            put(o, "bubbleOutText", Theme.key_chat_messageTextOut);
            put(o, "sendButton", Theme.key_chat_messagePanelSend);
            put(o, "dateBackground", Theme.key_chat_serviceBackground);
            put(o, "dateText", Theme.key_chat_serviceText);
            // fine-grained colours: each refines the broader colour above for exactly the Telegram keys named
            put(o, "appBarIcon", Theme.key_actionBarDefaultIcon);
            put(o, "appBarTitle", Theme.key_actionBarDefaultTitle);
            put(o, "appBarSubtitle", Theme.key_actionBarDefaultSubtitle);
            put(o, "appBarSelector", Theme.key_actionBarDefaultSelector);
            put(o, "chatDate", Theme.key_chats_date);
            put(o, "chatBadge", Theme.key_chats_unreadCounter);
            put(o, "chatBadgeText", Theme.key_chats_unreadCounterText);
            put(o, "chatOnline", Theme.key_chats_onlineCircle);
            put(o, "pressed", Theme.key_listSelector);
            put(o, "linkIn", Theme.key_chat_messageLinkIn);
            put(o, "linkOut", Theme.key_chat_messageLinkOut);
            put(o, "timeIn", Theme.key_chat_inTimeText);
            put(o, "timeOut", Theme.key_chat_outTimeText);
            put(o, "selectedBg", Theme.key_chat_selectedBackground);
            put(o, "goDown", Theme.key_chat_goDownButton);
            put(o, "fabBg", Theme.key_chats_actionBackground);
            put(o, "fabPressed", Theme.key_chats_actionPressedBackground);
            put(o, "sliderTrack", Theme.key_player_progressBackground);
            put(o, "sliderProgress", Theme.key_player_progress);
            put(o, "cellValue", Theme.key_windowBackgroundWhiteValueText);
            put(o, "profileActionIcon", Theme.key_profile_actionIcon);
            put(o, "link", Theme.key_windowBackgroundWhiteLinkText, Theme.key_dialogTextLink);
            // chat text selection (TextSelectionHelper); other fields use the system highlight and are not themed
            put(o, "selectionHighlight", Theme.key_chat_inTextSelectionHighlight, Theme.key_chat_outTextSelectionHighlight);
            // chat list row states (DialogCell) and the popup menu item icon (ActionBarMenuSubItem); each key has one consumer role
            put(o, "pinnedRowBg", Theme.key_chats_pinnedOverlay);
            put(o, "pinIcon", Theme.key_chats_pinnedIcon);
            put(o, "mutedBadge", Theme.key_chats_unreadCounterMuted);
            put(o, "verifiedBg", Theme.key_chats_verifiedBackground);
            put(o, "verifiedCheck", Theme.key_chats_verifiedCheck);
            put(o, "secretIcon", Theme.key_chats_secretIcon);
            put(o, "secretName", Theme.key_chats_secretName);
            put(o, "archivePull", Theme.key_chats_archivePullDownBackground);
            put(o, "menuIcon", Theme.key_actionBarDefaultSubmenuItemIcon);
            put(o, "typing", Theme.key_chats_actionMessage, Theme.key_chat_status);
            // The page colour every ordinary screen paints behind its white cards. screens.settings.background,
            // when the skin gives one, wins so all screens share the Settings page colour.
            int pageBg = colorValue("screens.settings.background");
            if (pageBg != 0) {
                int solidBg = solid(pageBg);
                o.put(Theme.key_windowBackgroundGray, solidBg);
                o.put(Theme.key_dialogBackgroundGray, solidBg);
            }
            keyOverrides = o;
        }
        return keyOverrides;
    }

    /** Colours Telegram paints as solid fills and sometimes forces opaque (setAlphaComponent(c, 255), solveSrcColor). */
    private static final java.util.Set<String> SOLID = new java.util.HashSet<>(java.util.Arrays.asList(
            "background", "surface", "surfaceElevated", "card", "appBar", "input", "dialog", "navBackground"));

    private void put(SparseIntArray target, String name, int... keys) {
        Integer c = colors.get(name);
        if (c != null) {
            int value = SOLID.contains(name) ? solid(c) : c;
            for (int k : keys) {
                target.put(k, value);
            }
        }
    }

    /**
     * A skin may give translucent surfaces (e.g. white at 7%) for a glass look. Telegram forces many
     * of its panel colours opaque, which turns "white at 7%" into pure white. So a solid-fill colour is
     * composited onto the skin's backdrop first: what the glass would look like, as an opaque colour.
     */
    private int solid(int color) {
        if ((color >>> 24) == 0xFF) {
            return color;
        }
        return androidx.core.graphics.ColorUtils.compositeColors(color, backdrop());
    }

    /** The skin's own background colour (opaque), else black for a skin with light text or white for dark text. */
    private int backdrop() {
        Integer bg = colors.get("background");
        if (bg != null && (bg >>> 24) == 0xFF) {
            return bg;
        }
        Integer text = colors.get("textPrimary");
        boolean lightText = text != null && androidx.core.graphics.ColorUtils.calculateLuminance(text | 0xFF000000) > 0.5;
        return lightText ? 0xFF000000 : 0xFFFFFFFF;
    }

    // ---- validation rules (the backend's _validate_skin mirrors this table exactly) ----

    private static final String C6 = "c6";          // #RRGGBB
    private static final String C68 = "c68";        // #RRGGBB or #AARRGGBB
    private static final String NULL = "null";      // reserved: must be absent or null
    private static final String BOOL = "bool";

    /** path | kind. kind is col (#RRGGBB or #RRGGBBAA), argb (#RRGGBB or #AARRGGBB; overlay/scrim only), bool, null, int:lo:hi, float:lo:hi or enum:a,b,c */
    private static final String[] RULES_V2 = {
            "tokens.colors.accent|col", "tokens.colors.onAccent|col", "tokens.colors.background|col", "tokens.colors.surface|col",
            "tokens.colors.surfaceElevated|col", "tokens.colors.textPrimary|col", "tokens.colors.textSecondary|col",
            "tokens.colors.divider|col", "tokens.colors.icon|col", "tokens.colors.error|col", "tokens.colors.success|col",
            "tokens.colors.overlay|argb",
            "tokens.gradient.top|col", "tokens.gradient.middle|col", "tokens.gradient.bottom|col",
            "tokens.gradient.direction|enum:vertical,diagonal,horizontal",
            "tokens.typography.fontFamily|enum:default", "tokens.typography.bodySizeSp|int:12:30",
            "tokens.typography.titleSizeSp|int:14:40", "tokens.typography.captionSizeSp|int:8:20",
            "tokens.typography.fontWeight|enum:normal,medium,bold", "tokens.typography.lineHeightMultiplier|float:1:2",
            "tokens.spacing.xs|int:0:64", "tokens.spacing.sm|int:0:64", "tokens.spacing.md|int:0:64",
            "tokens.spacing.lg|int:0:64", "tokens.spacing.xl|int:0:64",
            "tokens.shapes.cardRadiusDp|int:0:32", "tokens.shapes.buttonRadiusDp|int:0:32",
            "tokens.shapes.inputRadiusDp|int:0:32", "tokens.shapes.dialogRadiusDp|int:0:32", "tokens.shapes.bubbleRadiusDp|int:0:17",
            "tokens.elevation.cardDp|int:0:24", "tokens.elevation.dialogDp|int:0:24",
            "components.appBar.background|col", "components.appBar.foreground|col", "components.appBar.heightDp|int:40:72",
            "components.navigationBar.background|col", "components.navigationBar.selected|col", "components.navigationBar.unselected|col",
            "components.bottomNavigation.background|col", "components.bottomNavigation.selectedBackground|col",
            "components.bottomNavigation.iconSizeDp|int:16:40",
            "components.card.background|col", "components.card.borderColor|col", "components.card.borderWidthDp|int:0:4",
            "components.button.background|col", "components.button.foreground|col", "components.button.heightDp|int:36:64",
            "components.input.background|col", "components.input.foreground|col", "components.input.hint|col",
            "components.dialog.background|col", "components.dialog.scrim|argb",
            "screens.chats.layout|enum:classic", "screens.chats.background|col", "screens.chats.listStyle|enum:card,flat,glass", "screens.chats.avatarSizeDp|int:32:72",
            "screens.chats.showDividers|bool", "screens.chats.threeLines|bool",
            "screens.contacts.background|col", "screens.contacts.sectionStyle|enum:card,flat,glass", "screens.contacts.avatarSizeDp|int:32:72",
            "screens.profile.background|col", "screens.profile.headerStyle|enum:centered,left,glass",
            "screens.profile.avatarSizeDp|int:64:160", "screens.profile.cardRadiusDp|int:0:32",
            "screens.settings.background|col", "screens.settings.groupStyle|enum:card,flat,glass",
            "screens.settings.iconStyle|enum:rounded,square,plain", "screens.settings.showDescriptions|bool",
            "screens.themeStore.background|col", "screens.themeStore.gridColumns|int:2:3", "screens.themeStore.previewRadiusDp|int:0:32",
            "chat.bubbleIn|col", "chat.bubbleOut|col", "chat.bubbleInText|col", "chat.bubbleOutText|col",
            "chat.bubbleRadiusDp|int:0:17", "chat.fontSizeSp|int:12:30",
            "assets.wallpaper|null", "assets.font|null", "assets.iconPack|null",
            "effects.blur|bool", "effects.glass|bool", "effects.animations|bool", "effects.reducedMotion|bool",
    };

    /**
     * schemaMinor 1: optional keys added after RULES_V2. Never required, validated only when present, and kept
     * in a separate list so documents published before them stay complete. Kept identical to RULES_V2_MINOR1 in
     * the backend (app/schemas/theme.py) and to docs/skin-rules.manifest.json (Tools/check_rules.py checks all three).
     * Phase 1 only recognises and validates them: no screen reads them yet, so they change nothing on screen.
     */
    private static final String[] RULES_V2_MINOR1 = {
            "schemaMinor|int:0:99", "screens.settings.iconPack|enum:default,outline,solid",
            "screens.kuroSettings.background|col", "screens.numberFinder.background|col", "screens.specialContacts.background|col", "screens.onlineContacts.background|col", "screens.contactChanges.background|col", "screens.chatSettings.background|col", "screens.folders.background|col", "screens.powerSaving.background|col", "screens.language.background|col",
            "components.cell.heightDp|int:40:80", "components.cell.twoLineHeightDp|int:56:96", "components.cell.paddingStartDp|int:8:32",
            "components.cell.titleSizeSp|int:12:22", "components.cell.valueSizeSp|int:11:18",
            "components.cell.titleWeight|enum:regular,medium,bold", "components.cell.iconSizeDp|int:16:32",
            "components.cell.dividerVisible|bool", "components.cell.dividerInsetDp|int:0:96",
            "components.cell.dividerColor|col", "components.cell.pressedColor|argb",
            "components.section.style|enum:flat,card", "components.section.radiusDp|int:0:32", "components.section.gapDp|int:0:32",
            "components.section.headerSizeSp|int:11:18", "components.section.headerWeight|enum:regular,medium,bold",
            "components.section.headerColor|col", "components.section.infoSizeSp|int:11:16",
            "components.switch.trackOn|col", "components.switch.trackOff|col", "components.switch.thumbOn|col", "components.switch.thumbOff|col",
            "components.search.background|col", "components.search.radiusDp|int:0:32", "components.search.hintColor|col", "components.search.iconColor|col",
            "components.fab.sizeDp|int:40:72", "components.fab.radiusDp|int:0:36",
            "components.session.avatarRadiusDp|int:0:32", "components.session.nameSizeSp|int:12:20",
            "screens.privacy.background|col", "screens.notifications.background|col",
            "screens.dataStorage.background|col", "screens.devices.background|col",
            "ux.transition|enum:default,fade,slide,none", "ux.ripple|bool", "ux.animationScale|float:0:2",
            "screens.themeStore.previewAspect|enum:square,portrait,tall", "screens.themeStore.cardRadiusDp|int:0:32",
            "screens.themeStore.cardGapDp|int:4:20", "screens.themeStore.titleSizeSp|int:12:20", "components.button.style|enum:filled,outlined,text",
            "chat.sendButton|col", "chat.dateBackground|col", "chat.dateText|col",
            "components.appBar.iconColor|col", "components.appBar.titleColor|col", "components.appBar.subtitleColor|col", "components.appBar.selectorColor|col", "components.chatRow.dateColor|col", "components.chatRow.badgeColor|col", "components.chatRow.badgeTextColor|col", "components.chatRow.onlineColor|col", "tokens.colors.pressed|col", "chat.linkInColor|col", "chat.linkOutColor|col", "chat.timeInColor|col", "chat.timeOutColor|col", "chat.selectedBackground|col", "chat.goDownButton|col", "components.fab.background|col", "components.fab.pressedColor|col", "components.slider.track|col", "components.slider.progress|col", "components.cell.valueColor|col", "screens.profile.actionIconColor|col", "tokens.colors.link|col", "tokens.colors.typing|col", "components.statusBar.background|col", "components.statusBar.iconAppearance|enum:light,dark", "tokens.colors.selectionHighlight|col", "components.chatRow.pinnedBackground|argb", "components.chatRow.pinIconColor|col", "components.chatRow.mutedBadgeColor|col", "components.chatRow.verifiedColor|col", "components.chatRow.verifiedCheckColor|col", "components.chatRow.secretIconColor|col", "components.chatRow.secretNameColor|col", "components.chatRow.archivePullColor|col", "components.menu.iconColor|col",
            "chat.headerRadiusDp|int:0:30", "chat.inputRadiusDp|int:0:30", "chat.panelRadiusDp|int:0:30", "chat.buttonRadiusDp|int:0:30", "chat.dateRadiusDp|int:0:30",
            "chat.wallpaperColor|col", "chat.wallpaperColor2|col", "chat.wallpaperAngle|int:0:359",
            "chat.menuRadiusDp|int:0:30", "chat.reactionRadiusDp|int:0:30",
            "screens.chats.tabsRadiusDp|int:0:30",
            "screens.profile.avatarRadiusDp|int:0:50",
            "screens.profile.actionsStyle|enum:buttons,row",
            "screens.profile.photoStyle|enum:avatar,card",
    };

    /**
     * Top-level keys that are not rule paths. Kept identical to STRUCTURE in the backend and the manifest.
     * leaf = a value checked elsewhere, open = anything below is allowed, overlay = same shape as the root,
     * layout = checked against the layout rules (LayoutSpec).
     */
    private static final String[] STRUCTURE = {
            "leaf:schemaVersion", "leaf:appearance", "open:meta", "overlay:night", "layout:layout",
    };

    /** Layout keys (inside a skin's "layout") that are valid but that no screen reads yet. */
    private static final String[] LAYOUT_NOT_YET = {
            // Rules exist (and the Theme Store preview draws them), but ChatActivity does not read them yet.
            "chat.header.avatarLeft", "chat.header.actions", "chat.input.style", "chat.input.leading", "chat.input.trailing",
    };

    /**
     * Minor-1 paths that at least one screen already reads (Phase 2: TextSettingsCell, TextCheckCell, HeaderCell,
     * TextInfoPrivacyCell and Switch on the Privacy screen). Every other minor-1 key present raises RECOGNIZED_NOT_YET_SUPPORTED. Kept identical to
     * IMPLEMENTED_MINOR1 in the backend and to the manifest.
     */
    private static final String[] IMPLEMENTED_MINOR1 = {
            "screens.settings.iconPack",
            "screens.kuroSettings.background", "screens.numberFinder.background", "screens.specialContacts.background", "screens.onlineContacts.background", "screens.contactChanges.background", "screens.chatSettings.background", "screens.folders.background", "screens.powerSaving.background", "screens.language.background",
            "components.cell.heightDp", "components.cell.twoLineHeightDp", "components.cell.titleSizeSp", "components.cell.valueSizeSp", "components.cell.titleWeight",
            "components.cell.dividerVisible", "components.cell.dividerInsetDp", "components.cell.dividerColor",
            "components.section.headerSizeSp", "components.section.headerWeight", "components.section.headerColor", "components.section.infoSizeSp",
            "components.section.style", "components.section.radiusDp", "components.section.gapDp",
            "components.session.avatarRadiusDp", "components.session.nameSizeSp",
            "screens.privacy.background", "screens.notifications.background", "screens.dataStorage.background", "screens.devices.background",
            "components.switch.trackOn", "components.switch.trackOff", "components.switch.thumbOn", "components.switch.thumbOff",
            "components.cell.paddingStartDp", "components.cell.iconSizeDp", "components.cell.pressedColor",
            "components.search.background", "components.search.radiusDp", "components.search.hintColor", "components.search.iconColor",
            "components.fab.sizeDp", "components.fab.radiusDp", "ux.ripple", "ux.animationScale", "ux.transition",
            "screens.themeStore.previewAspect", "screens.themeStore.cardRadiusDp", "screens.themeStore.cardGapDp", "screens.themeStore.titleSizeSp", "components.button.style",
            "chat.sendButton", "chat.dateBackground", "chat.dateText",
            "components.appBar.iconColor", "components.appBar.titleColor", "components.appBar.subtitleColor", "components.appBar.selectorColor", "components.chatRow.dateColor", "components.chatRow.badgeColor", "components.chatRow.badgeTextColor", "components.chatRow.onlineColor", "tokens.colors.pressed", "chat.linkInColor", "chat.linkOutColor", "chat.timeInColor", "chat.timeOutColor", "chat.selectedBackground", "chat.goDownButton", "components.fab.background", "components.fab.pressedColor", "components.slider.track", "components.slider.progress", "components.cell.valueColor", "screens.profile.actionIconColor", "tokens.colors.link", "tokens.colors.typing", "components.statusBar.background", "components.statusBar.iconAppearance", "tokens.colors.selectionHighlight", "components.chatRow.pinnedBackground", "components.chatRow.pinIconColor", "components.chatRow.mutedBadgeColor", "components.chatRow.verifiedColor", "components.chatRow.verifiedCheckColor", "components.chatRow.secretIconColor", "components.chatRow.secretNameColor", "components.chatRow.archivePullColor", "components.menu.iconColor",
            "chat.headerRadiusDp", "chat.inputRadiusDp", "chat.panelRadiusDp", "chat.buttonRadiusDp", "chat.dateRadiusDp",
            "chat.wallpaperColor", "chat.wallpaperColor2", "chat.wallpaperAngle",
            "chat.menuRadiusDp", "chat.reactionRadiusDp",
            "screens.chats.tabsRadiusDp",
            "screens.profile.avatarRadiusDp",
            "screens.profile.actionsStyle",
            "screens.profile.photoStyle",
    };

    private static SkinGrammar grammar;

    private static synchronized SkinGrammar grammar() {
        if (grammar == null) {
            SkinGrammar g = new SkinGrammar().addRules(RULES_V2).addRules(RULES_V2_MINOR1);
            SkinGrammar layout = new SkinGrammar().addRules(tw.kurocore.kurogram.layout.LayoutSpec.rules());
            for (String entry : STRUCTURE) {
                int colon = entry.indexOf(':');
                String kind = entry.substring(0, colon);
                String name = entry.substring(colon + 1);
                switch (kind) {
                    case "leaf":
                        g.leaf(name);
                        break;
                    case "open":
                        g.open(name);
                        break;
                    case "overlay":
                        g.root.children.put(name, g.root);
                        break;
                    case "layout":
                        layout.leaf("schemaVersion").open("meta");
                        g.root.children.put(name, layout.root);
                        break;
                    default:
                        break;
                }
            }
            grammar = g;
        }
        return grammar;
    }

    /** Non-fatal findings of this file (never null). Collected at parse time; does not affect how the skin is applied. */
    public SkinWarnings warnings() {
        return warnings;
    }

    private SkinWarnings warnings = SkinWarnings.NONE;

    /** Never throws: a failure here must not stop a valid skin from being applied. */
    private static SkinWarnings collectWarnings(JSONObject root) {
        SkinWarnings w = new SkinWarnings();
        try {
            if (root.optInt("schemaMinor", 0) > SCHEMA_MINOR) {
                w.add(SkinWarnings.NEWER_MINOR, "schemaMinor");
            }
            SkinGrammar.scan(root, grammar().root, "", w);
            JSONObject night = root.optJSONObject("night");
            for (String rule : RULES_V2_MINOR1) {
                String path = rule.substring(0, rule.indexOf('|'));
                if (path.equals("schemaMinor") || java.util.Arrays.asList(IMPLEMENTED_MINOR1).contains(path)) {
                    continue;
                }
                if (get(root, path) != null) {
                    w.add(SkinWarnings.RECOGNIZED_NOT_YET_SUPPORTED, path);
                }
                if (night != null && get(night, path) != null) {
                    w.add(SkinWarnings.RECOGNIZED_NOT_YET_SUPPORTED, "night." + path);
                }
            }
            JSONObject layout = root.optJSONObject("layout");
            if (layout != null) {
                for (String path : LAYOUT_NOT_YET) {
                    if (get(layout, path) != null) {
                        w.add(SkinWarnings.RECOGNIZED_NOT_YET_SUPPORTED, "layout." + path);
                    }
                }
            }
        } catch (Exception ignore) {
        }
        return w;
    }

    /** Parses and validates; throws IllegalArgumentException with a readable reason on any problem. */
    // ---- day / night ----
    private static final SkinSpec NEUTRAL = defaults();
    /** "auto" (follow Telegram's day/night), "light" or "dark" (the theme pins one palette). */
    private String appearance = "auto";
    /** The theme's own night palette (day merged with the night section), or null when it has none. */
    private SkinSpec nightSpec;

    /**
     * The skin to use for Telegram's current day/night state. A theme without a night section does not
     * recolour Telegram's night mode (Telegram's own night colours show); one with a night section uses
     * it; "light"/"dark" pin the palette whatever Telegram does.
     */
    public SkinSpec forMode(boolean dark) {
        if ("light".equals(appearance)) {
            return this;
        }
        if ("dark".equals(appearance)) {
            return nightSpec != null ? nightSpec : this;
        }
        if (!dark) {
            return this;
        }
        return nightSpec != null ? nightSpec : NEUTRAL;
    }

    /** True when day and night can differ (so a day/night switch must refresh the skin). */
    public boolean followsDayNight() {
        return "auto".equals(appearance);
    }

    private static void mergeInto(JSONObject target, JSONObject patch) throws JSONException {
        java.util.Iterator<String> keys = patch.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = patch.get(k);
            Object cur = target.opt(k);
            if (v instanceof JSONObject && cur instanceof JSONObject) {
                mergeInto((JSONObject) cur, (JSONObject) v);
            } else {
                target.put(k, v);
            }
        }
    }

    public static SkinSpec parse(String json) {
        if (json == null || json.getBytes().length > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Skin file is missing or too large");
        }
        try {
            JSONObject root = new JSONObject(json);
            int version = root.optInt("schemaVersion", 0);
            if (version == 1) {
                return parseV1(root);
            }
            if (version == 2) {
                SkinSpec day = parseV2(root);
                String appearance = root.optString("appearance", "auto");
                if (!"auto".equals(appearance) && !"light".equals(appearance) && !"dark".equals(appearance)) {
                    throw new IllegalArgumentException("appearance must be auto, light or dark");
                }
                day.appearance = appearance;
                day.warnings = collectWarnings(root);
                JSONObject night = root.optJSONObject("night");
                if (night != null && night.length() > 0) {
                    // The night section only lists what differs from day; everything else is inherited.
                    JSONObject merged = new JSONObject(root.toString());
                    merged.remove("night");
                    merged.remove("appearance");
                    mergeInto(merged, night);
                    day.nightSpec = parseV2(merged);
                }
                return day;
            }
            throw new IllegalArgumentException(version > SCHEMA_VERSION
                    ? "This theme needs a newer version of Kurogram" : "Unsupported skin schemaVersion");
        } catch (JSONException e) {
            throw new IllegalArgumentException("Skin file is not valid JSON");
        }
    }

    // ---- v2 ----

    private static SkinSpec parseV2(JSONObject root) throws JSONException {
        for (String rule : RULES_V2) {
            int bar = rule.indexOf('|');
            check(root, rule.substring(0, bar), rule.substring(bar + 1));
        }
        for (String rule : RULES_V2_MINOR1) {
            int bar = rule.indexOf('|');
            check(root, rule.substring(0, bar), rule.substring(bar + 1));
        }
        JSONObject meta = orEmpty(root.optJSONObject("meta"));
        String id = meta.optString("id", "");
        if (!id.matches("[A-Za-z0-9_.-]{1,48}")) {
            throw new IllegalArgumentException("meta.id is invalid");
        }
        String name = meta.optString("name", id);
        if (name.length() > 48 || meta.optString("author", "").length() > 48 || meta.optString("license", "").length() > 24) {
            throw new IllegalArgumentException("meta text is too long");
        }
        JSONArray tags = meta.optJSONArray("tags");
        if (tags != null) {
            if (tags.length() > 8) {
                throw new IllegalArgumentException("meta.tags: at most 8");
            }
            for (int i = 0; i < tags.length(); i++) {
                if (!tags.optString(i, "").matches("[A-Za-z0-9_\\- ]{1,24}")) {
                    throw new IllegalArgumentException("meta.tags has an invalid tag");
                }
            }
        }

        Map<String, Integer> colors = new HashMap<>();
        String[][] map = {
                {"accent", "tokens.colors.accent"}, {"onAccent", "tokens.colors.onAccent"}, {"background", "tokens.colors.background"},
                {"surface", "tokens.colors.surface"}, {"surfaceElevated", "tokens.colors.surfaceElevated"},
                {"textPrimary", "tokens.colors.textPrimary"}, {"textSecondary", "tokens.colors.textSecondary"},
                {"divider", "tokens.colors.divider"}, {"icon", "tokens.colors.icon"}, {"error", "tokens.colors.error"},
                {"success", "tokens.colors.success"},
                {"card", "components.card.background"}, {"appBar", "components.appBar.background"},
                {"appBarText", "components.appBar.foreground"}, {"button", "components.button.background"},
                {"buttonText", "components.button.foreground"}, {"input", "components.input.background"},
                {"inputHint", "components.input.hint"}, {"dialog", "components.dialog.background"},
                {"bubbleIn", "chat.bubbleIn"}, {"bubbleOut", "chat.bubbleOut"},
                {"bubbleInText", "chat.bubbleInText"}, {"bubbleOutText", "chat.bubbleOutText"},
                {"sendButton", "chat.sendButton"}, {"dateBackground", "chat.dateBackground"}, {"dateText", "chat.dateText"},
                {"navSelected", "components.navigationBar.selected"}, {"navUnselected", "components.navigationBar.unselected"},
                {"navBackground", "components.bottomNavigation.background"}, {"inputText", "components.input.foreground"},
                {"appBarIcon", "components.appBar.iconColor"}, {"appBarTitle", "components.appBar.titleColor"}, {"appBarSubtitle", "components.appBar.subtitleColor"}, {"appBarSelector", "components.appBar.selectorColor"}, {"chatDate", "components.chatRow.dateColor"}, {"chatBadge", "components.chatRow.badgeColor"}, {"chatBadgeText", "components.chatRow.badgeTextColor"}, {"chatOnline", "components.chatRow.onlineColor"}, {"pressed", "tokens.colors.pressed"}, {"link", "tokens.colors.link"}, {"typing", "tokens.colors.typing"}, {"selectionHighlight", "tokens.colors.selectionHighlight"}, {"pinnedRowBg", "components.chatRow.pinnedBackground"}, {"pinIcon", "components.chatRow.pinIconColor"}, {"mutedBadge", "components.chatRow.mutedBadgeColor"}, {"verifiedBg", "components.chatRow.verifiedColor"}, {"verifiedCheck", "components.chatRow.verifiedCheckColor"}, {"secretIcon", "components.chatRow.secretIconColor"}, {"secretName", "components.chatRow.secretNameColor"}, {"archivePull", "components.chatRow.archivePullColor"}, {"menuIcon", "components.menu.iconColor"}, {"linkIn", "chat.linkInColor"}, {"linkOut", "chat.linkOutColor"}, {"timeIn", "chat.timeInColor"}, {"timeOut", "chat.timeOutColor"}, {"selectedBg", "chat.selectedBackground"}, {"goDown", "chat.goDownButton"}, {"fabBg", "components.fab.background"}, {"fabPressed", "components.fab.pressedColor"}, {"sliderTrack", "components.slider.track"}, {"sliderProgress", "components.slider.progress"}, {"cellValue", "components.cell.valueColor"}, {"profileActionIcon", "screens.profile.actionIconColor"},
        };
        for (String[] m : map) {
            Object v = get(root, m[1]);
            if (v instanceof String) {
                colors.put(m[0], parseRgba((String) v));
            }
        }
        int card = intOr(root, "tokens.shapes.cardRadiusDp", 22);
        int dialog = intOr(root, "tokens.shapes.dialogRadiusDp", card);
        int columns = intOr(root, "screens.themeStore.gridColumns", 2);
        String listStyle = strOr(root, "screens.settings.groupStyle", strOr(root, "screens.chats.listStyle", LIST_CARD));
        Integer bubble = intOrNull(root, "chat.bubbleRadiusDp");
        if (bubble == null) bubble = intOrNull(root, "tokens.shapes.bubbleRadiusDp");
        Integer font = intOrNull(root, "chat.fontSizeSp");
        if (font == null) font = intOrNull(root, "tokens.typography.bodySizeSp");
        Map<String, Object> values = new HashMap<>();
        for (String rule : RULES_V2) {
            String path = rule.substring(0, rule.indexOf('|'));
            Object v = get(root, path);
            if (v != null) {
                values.put(path, v);
            }
        }
        for (String rule : RULES_V2_MINOR1) {
            String path = rule.substring(0, rule.indexOf('|'));
            Object v = get(root, path);
            if (v != null) {
                values.put(path, v);
            }
        }
        return new SkinSpec(id, name, 2, card, dialog, columns, listStyle, colors, bubble, font,
                boolOrNull(root, "screens.chats.threeLines"), boolOrNull(root, "effects.glass"), boolOrNull(root, "effects.blur"), values);
    }

    // ---- v1 (flat, kept so existing themes keep working) ----

    private static SkinSpec parseV1(JSONObject root) {
        String id = root.optString("id", "");
        if (!id.matches("[A-Za-z0-9_.-]{1,48}")) {
            throw new IllegalArgumentException("Invalid skin id");
        }
        String name = root.optString("name", id);
        if (name.length() > 48) {
            throw new IllegalArgumentException("Skin name too long");
        }
        JSONObject layout = orEmpty(root.optJSONObject("layout"));
        int radius = layout.optInt("cardRadiusDp", 22);
        if (radius < 0 || radius > 32) {
            throw new IllegalArgumentException("cardRadiusDp must be 0-32");
        }
        int columns = layout.optInt("gridColumns", 2);
        if (columns < 2 || columns > 3) {
            throw new IllegalArgumentException("gridColumns must be 2 or 3");
        }
        String listStyle = layout.optString("listStyle", LIST_CARD);
        if (!LIST_CARD.equals(listStyle) && !LIST_FLAT.equals(listStyle)) {
            throw new IllegalArgumentException("listStyle must be card or flat");
        }
        Map<String, Integer> colors = new HashMap<>();
        JSONObject c = root.optJSONObject("colors");
        if (c != null) {
            String[][] names = {{"accent", "accent"}, {"background", "background"}, {"surface", "surface"}, {"text", "textPrimary"},
                    {"textSecondary", "textSecondary"}, {"divider", "divider"}, {"actionBar", "appBar"}, {"actionBarText", "appBarText"},
                    {"bubbleIn", "bubbleIn"}, {"bubbleOut", "bubbleOut"}, {"bubbleInText", "bubbleInText"}, {"bubbleOutText", "bubbleOutText"}};
            for (String[] n : names) {
                if (c.has(n[0])) {
                    String hex = c.optString(n[0], "");
                    if (!hex.matches("#[0-9A-Fa-f]{6}")) {
                        throw new IllegalArgumentException(n[0] + " must look like #RRGGBB");
                    }
                    colors.put(n[1], 0xFF000000 | (int) Long.parseLong(hex.substring(1), 16));
                }
            }
        }
        JSONObject chat = orEmpty(root.optJSONObject("chat"));
        Integer bubbleRadius = chat.has("bubbleRadius") ? range(chat, "bubbleRadius", 0, 17) : null;
        Integer fontSize = chat.has("fontSize") ? range(chat, "fontSize", 12, 30) : null;
        JSONObject list = orEmpty(root.optJSONObject("list"));
        Boolean threeLines = list.has("threeLines") ? list.optBoolean("threeLines") : null;
        JSONObject surface = orEmpty(root.optJSONObject("surface"));
        Boolean liquidGlass = surface.has("liquidGlass") ? surface.optBoolean("liquidGlass") : null;
        Boolean blur = surface.has("blur") ? surface.optBoolean("blur") : null;
        return new SkinSpec(id, name, 1, radius, radius, columns, listStyle, colors, bubbleRadius, fontSize, threeLines, liquidGlass, blur, new HashMap<>());
    }

    // ---- helpers ----

    private static void check(JSONObject root, String path, String kind) {
        Object v = get(root, path);
        if (v == null) {
            return; // optional
        }
        boolean ok;
        String[] k = kind.split(":");
        switch (k[0]) {
            case "col":
            case "argb":
                ok = v instanceof String && ((String) v).matches("#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?");
                break;
            case "bool":
                ok = v instanceof Boolean;
                break;
            case "null":
                ok = false; // present and non-null
                break;
            case "int":
                ok = v instanceof Integer && (Integer) v >= Integer.parseInt(k[1]) && (Integer) v <= Integer.parseInt(k[2]);
                break;
            case "float":
                ok = v instanceof Number && ((Number) v).doubleValue() >= Double.parseDouble(k[1]) && ((Number) v).doubleValue() <= Double.parseDouble(k[2]);
                break;
            case "enum":
                ok = v instanceof String && java.util.Arrays.asList(k[1].split(",")).contains(v);
                break;
            default:
                ok = false;
        }
        if (!ok) {
            throw new IllegalArgumentException(path + (k[0].equals("null") ? " is not supported yet (leave it null)" : " has an invalid value"));
        }
    }

    /** Walks a dotted path; returns null when any step is missing or JSON null. */
    private static Object get(JSONObject root, String path) {
        Object cur = root;
        for (String part : path.split("\\.")) {
            if (!(cur instanceof JSONObject)) {
                return null;
            }
            cur = ((JSONObject) cur).opt(part);
            if (cur == null || cur == JSONObject.NULL) {
                return null;
            }
        }
        return cur;
    }

    private static int intOr(JSONObject r, String path, int d) {
        Object v = get(r, path);
        return v instanceof Integer ? (Integer) v : d;
    }

    private static Integer intOrNull(JSONObject r, String path) {
        Object v = get(r, path);
        return v instanceof Integer ? (Integer) v : null;
    }

    private static String strOr(JSONObject r, String path, String d) {
        Object v = get(r, path);
        return v instanceof String ? (String) v : d;
    }

    private static Boolean boolOrNull(JSONObject r, String path) {
        Object v = get(r, path);
        return v instanceof Boolean ? (Boolean) v : null;
    }

    private static JSONObject orEmpty(JSONObject o) {
        return o != null ? o : new JSONObject();
    }

    private static int range(JSONObject o, String key, int min, int max) {
        int v = o.optInt(key, Integer.MIN_VALUE);
        if (v < min || v > max) {
            throw new IllegalArgumentException(key + " must be " + min + "-" + max);
        }
        return v;
    }
}
