package tw.kurocore.kurogram.skin.editor.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import tw.kurocore.kurogram.skin.KuroSkinManager;
import tw.kurocore.kurogram.skin.SkinSpec;
import tw.kurocore.kurogram.skin.editor.BuilderText;
import tw.kurocore.kurogram.skin.editor.Catalog;
import tw.kurocore.kurogram.skin.editor.ColorCodec;
import tw.kurocore.kurogram.skin.editor.CustomTabs;
import tw.kurocore.kurogram.skin.editor.Contrast;
import tw.kurocore.kurogram.skin.editor.EditorSession;
import tw.kurocore.kurogram.skin.editor.Json;
import tw.kurocore.kurogram.skin.editor.Rule;
import tw.kurocore.kurogram.skin.editor.SkinCompleter;
import tw.kurocore.kurogram.skin.editor.RuleSet;
import tw.kurocore.kurogram.skin.editor.StudioModel;
import tw.kurocore.kurogram.skin.editor.StyleSet;
import tw.kurocore.kurogram.skin.editor.ThemeDraft;
import tw.kurocore.kurogram.stickerstore.ThemePublisher;

/**
 * The no-code Theme Builder. A simulated preview at the top (tap a part to select it), the settings of the selected part
 * below, undo/redo, Basic/Advanced, English/Burmese. The draft is the skin JSON itself ({@link ThemeDraft}); the engine's own
 * parser has the last word before anything is applied or uploaded. A real-app preview exists but is always temporary
 * ({@link tw.kurocore.kurogram.skin.editor.PreviewSession}). Phase 1: colours, gradient, light/dark, name.
 */
public class ThemeBuilderActivity extends BaseFragment {
    private static final String PREFS = "kuro_theme_builder";
    private static final String KEY_DRAFT = "draft";
    private static final String KEY_STYLES = "styles";
    private static final String TEMPLATE = "{\"schemaVersion\":2,\"meta\":{\"id\":\"my-theme\",\"name\":\"My Theme\"},\"tokens\":{\"colors\":{\"accent\":\"#3390EC\"}}}";

    /** A blank theme: what "start from scratch" opens. */
    public static String blankTheme() {
        return TEMPLATE;
    }

    /** True when an unfinished draft from an earlier session is saved on this phone. */
    public static boolean hasDraft() {
        try {
            return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DRAFT, null) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private final String startJson; // an existing theme to edit, or null
    private final tw.kurocore.kurogram.stickerstore.ThemeInfo editing; // its store entry when editing
    private final String startStyles; // the styles of a theme being edited (JSON list) or null
    private final tw.kurocore.kurogram.skin.editor.PreviewSession guard = new tw.kurocore.kurogram.skin.editor.PreviewSession(new PreviewBackend());
    private EditorSession session;
    private BuilderPreviewView preview;
    private FrameLayout screenClip;
    private LinearLayout compBox, tileRow, rowTarget;
    private HorizontalScrollView tileScroll;
    private ScrollView tileVScroll;
    private final List<View> gridTiles = new java.util.ArrayList<>();
    private static final int COMP_DP = 104;
    private RealScreenHost realHost;
    private String realScene;
    private static final int PANEL_DP = 340;
    private static final int INK = 0xFF1F2328;
    private static final int SOFT = 0xFF6B7280;
    private static final int PAGE = 0xFFF4F5F7;
    private static final int LINE = 0xFFE5E7EB;
    private static final int BLUE = 0xFF2F80ED;
    private static final int BLUE_SOFT = 0xFFEAF2FF;

    private boolean wide;
    // The Edit/Preview split is retired: the phone is always the editor. Kept as a constant until the drawn canvas is retired (Phase 5).
    private final boolean editMode = true;
    private FrameLayout root;
    private LinearLayout col, sheet, sectionRow, list;
    private FrameLayout canvasArea;
    private ScrollView inspScroll;
    private HorizontalScrollView sectionScroll;
    private TextView dayBtn, warnChip, stateChip, simpleChip, hint, sheetTitle, sheetPlace, screensTab;
    private org.telegram.ui.ActionBar.ActionBarMenuItem undoItem, redoItem;
    private LinearLayout idleBar, pill;
    private FrameLayout canvasFrame;
    private LinearLayout phoneHolder;
    private android.widget.HorizontalScrollView kidsScroll;
    private LinearLayout kidsRow;
    private String kidsFor = "";
    private FrameLayout phone;
    private boolean inspecting;   // a part (or the global colours) is open in the inspector; otherwise the 3-tab bar shows
    private boolean globalPanel;  // the inspector shows only the quick global colours
    private static final String[] GLOBAL_COLORS = {"tokens.colors.accent", "tokens.colors.background", "tokens.colors.surface", "tokens.colors.textPrimary"};
    private String failedScene;              // a scene whose real preview could not be shown (or has none); it is drawn instead, only as a safety net
    private NativeSelectionLayer nativeLayer;
    private TextView readItem, lookItem; // entries of the three-dots menu whose words change
    private int sheetState; // 0 collapsed, 1 expanded
    private android.animation.ValueAnimator sheetAnim;
    private StudioModel.Section section = StudioModel.Section.APPEARANCE;
    private String focusPath; // a setting to mark when the inspector opens on it
    private View focusRow;
    private java.util.Map<String, Object> styleClip;
    private final java.util.Set<String> collapsedLayers = new java.util.HashSet<>();
    private boolean publishing;
    private boolean live;
    private final Runnable autosave = this::saveDraft;

    public ThemeBuilderActivity() {
        this(null, null);
    }

    public ThemeBuilderActivity(String existingThemeJson, tw.kurocore.kurogram.stickerstore.ThemeInfo editing) {
        this(existingThemeJson, editing, null);
    }

    public ThemeBuilderActivity(String existingThemeJson, tw.kurocore.kurogram.stickerstore.ThemeInfo editing, String stylesJson) {
        this.startJson = existingThemeJson;
        this.editing = editing;
        this.startStyles = stylesJson;
        // the Studio's own chrome follows the APPLIED skin, never the draft being previewed
        this.resourceProvider = APPLIED_ONLY;
    }

    private static final Theme.ResourcesProvider APPLIED_ONLY = key -> {
        int o = KuroSkinManager.get().appliedColorOverride(key);
        return o != 0 ? o : Theme.getColorWithoutSkin(key);
    };

    // ------------------------------------------------------------------ setup

    private static String readAsset(String name) throws Exception {
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }


    /** The inspector is open for editing, or for a part picked on the real app screen. */
    private boolean sheetAllowed() {
        return true; // one phone: the inspector is always available
    }

    private SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public boolean onFragmentCreate() {
        try {
            RuleSet rules = RuleSet.fromManifest(readAsset("kuro/skin-rules.manifest.json"));
            Catalog catalog = Catalog.fromJson(readAsset("kuro/skin-editor.catalog.json"));
            String json = startJson;
            if (json == null) {
                json = prefs().getString(KEY_DRAFT, null);
            }
            ThemeDraft draft;
            try {
                draft = ThemeDraft.fromJson(json == null ? TEMPLATE : json, rules);
            } catch (RuntimeException bad) { // a damaged saved draft must not lock the Builder
                draft = ThemeDraft.fromJson(TEMPLATE, rules);
            }
            StyleSet styleSet;
            try {
                String sj = startJson != null ? startStyles : prefs().getString(KEY_STYLES, null);
                styleSet = StyleSet.fromJson(sj, rules);
            } catch (RuntimeException bad) {
                styleSet = new StyleSet(rules);
            }
            session = new EditorSession(rules, catalog, draft, styleSet);
            return super.onFragmentCreate();
        } catch (Throwable t) {
            FileLog.e(t);
            return false;
        }
    }

    private String tr(String key) {
        return BuilderText.get(session.lang(), key);
    }

    @Override
    public void onFragmentDestroy() {
        dropReal();
        endLive();
        saveDraft();
        super.onFragmentDestroy();
    }

    @Override
    public void onPause() {
        // app to background: the real-app preview must not outlive the Builder being on screen
        endLive();
        saveDraft();
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (fragmentView != null && session != null) {
            syncReal(); // the preview comes back with the Studio
        }
    }

    // ------------------------------------------------------------------ the studio shell

    @Override
    public View createView(Context context) {
        wide = AndroidUtilities.displaySize.x >= AndroidUtilities.dp(840);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitleActionRunnable(this::renameDialog);
        org.telegram.ui.ActionBar.ActionBarMenu menu = actionBar.createMenu();
        undoItem = menu.addItem(3, "\u21B6");
        redoItem = menu.addItem(4, "\u21B7");
        menu.addItem(1, tr("next"));
        org.telegram.ui.ActionBar.ActionBarMenuItem more = menu.addItem(2, R.drawable.ic_ab_other);
        more.addSubItem(12, tr("rename"));
        readItem = more.addSubItem(16, tr("contrast.title"));
        more.addSubItem(18, tr("use"));
        more.addSubItem(19, tr("startOver"));
        if (editing != null) {
            more.addSubItem(20, tr("removeStore"));
        }
        lookItem = more.addSubItem(21, tr("look"));
        more.addSubItem(23, tr("sidemenu"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                switch (id) {
                    case -1:
                        confirmLeave();
                        break;
                    case 1:
                        next();
                        break;
                    case 3:
                        session.active().undo();
                        changed(false);
                        break;
                    case 4:
                        session.active().redo();
                        changed(false);
                        break;
                    case 11:
                        searchDialog();
                        break;
                    case 12:
                        renameDialog();
                        break;
                    case 13:
                        deviceDialog();
                        break;
                    case 16:
                        warningsDialog();
                        break;
                    case 18:
                        useOnPhone();
                        break;
                    case 19:
                        startOver();
                        break;
                    case 20:
                        removeFromStore();
                        break;
                    case 21:
                        lookDialog();
                        break;
                    case 23:
                        // the side menu belongs to Chats: look at it from there and come back
                        session.setScene("drawer".equals(session.scene()) ? "chats" : "drawer");
                        inspecting = false;
                        globalPanel = false;
                        applySheet(false);
                        refreshAll();
                        break;
                    case 24:
                        // Chats states: at the top / scrolled (stories fold into the top bar) / every kind of unread badge
                        if (!"chats".equals(session.scene())) {
                            session.setScene("chats");
                        }
                        if (preview != null) {
                            preview.setChatsState((preview.chatsState() + 1) % 4);
                            android.widget.Toast.makeText(context, tr("chatsState." + preview.chatsState()), android.widget.Toast.LENGTH_SHORT).show();
                        }
                        inspecting = false;
                        globalPanel = false;
                        applySheet(false);
                        refreshAll();
                        break;
                    default:
                        break;
                }
            }
        });

        root = new FrameLayout(context);
        root.setBackgroundColor(PAGE);
        fragmentView = root;
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot) {
                applySheet(false);
            }
        });
        col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.START, 0, 0, wide ? PANEL_DP : 0, 0));

        // the canvas: a phone frame that is scaled / shifted so the selected part is never under the sheet
        canvasArea = new FrameLayout(context);
        canvasArea.setClipChildren(true);
        phoneHolder = new LinearLayout(context);
        phoneHolder.setOrientation(LinearLayout.VERTICAL);
        phoneHolder.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        phone = new FrameLayout(context);
        phone.setBackground(shape(0xFF1F2328, 30, 0));
        phone.setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6));
        phone.setElevation(AndroidUtilities.dp(6));
        phone.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot || r - l != or - ol) {
                fitCanvas(false);
            }
        });
        // The phone is as big as the drawn screen. The real screen is measured to exactly that size, so it can never stretch the phone.
        screenClip = new FrameLayout(context) {
            @Override
            protected void onMeasure(int wSpec, int hSpec) {
                if (preview != null && preview.getParent() == this) {
                    measureChild(preview, wSpec, hSpec);
                    int w = preview.getMeasuredWidth(), h = preview.getMeasuredHeight();
                    setMeasuredDimension(w, h);
                    // The app's screens reserve room for the system status bar. The phone has none, so the screen is made taller
                    // by that much and moved up behind the clip, which puts its header where the real app has it.
                    for (int i = 0; i < getChildCount(); i++) {
                        View c = getChildAt(i);
                        if (c instanceof RealScreenHost) {
                            // the phone now has its own (native, live) status bar in that strip, so the screen is not shifted up
                            c.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                            c.setTranslationY(0);
                        } else if (c != preview) {
                            c.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                        }
                    }
                } else {
                    super.onMeasure(wSpec, hSpec);
                }
            }
        };
        screenClip.setBackground(shape(0xFFFFFFFF, 24, 0));
        screenClip.setClipToOutline(true);
        preview = new BuilderPreviewView(context, session);
        preview.setListener(this::onPicked);
        preview.setNavigatedListener(this::refreshAll);
        screenClip.addView(preview, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        phone.addView(screenClip, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        phoneHolder.addView(phone, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 52, 0, 0));
        canvasArea.addView(phoneHolder, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, COMP_DP + 4, 0, 0, 0));
        // small strip over the phone: the screens that open from inside the screen being edited (only when there are any)
        kidsScroll = new android.widget.HorizontalScrollView(context);
        kidsScroll.setHorizontalScrollBarEnabled(false);
        kidsScroll.setVisibility(View.GONE);
        kidsRow = new LinearLayout(context);
        kidsRow.setOrientation(LinearLayout.HORIZONTAL);
        kidsScroll.addView(kidsRow);
        canvasArea.addView(kidsScroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44, Gravity.TOP, COMP_DP + 10, 4, 6, 0));
        // left panel, like Sketchware: the parts of the screen being edited
        ScrollView compScroll = new ScrollView(context);
        compScroll.setVerticalScrollBarEnabled(false);
        compScroll.setBackground(shape(0xFFFFFFFF, 12, LINE));
        compBox = new LinearLayout(context);
        compBox.setOrientation(LinearLayout.VERTICAL);
        compBox.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(6), AndroidUtilities.dp(4), AndroidUtilities.dp(6));
        compScroll.addView(compBox);
        canvasArea.addView(compScroll, LayoutHelper.createFrame(COMP_DP, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.TOP, 6, 52, 0, 8));
        canvasArea.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot || r - l != or - ol) {
                fitCanvas(false);
            }
        });
        col.addView(canvasArea, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        // floating pill over the canvas: Day/Night and Edit | Preview
        pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(shape(0xFFFFFFFF, 22, LINE));
        pill.setElevation(AndroidUtilities.dp(4));
        pill.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4));
        dayBtn = pillButton(context, "\u2600", tr("variant.day"), v -> {
            String keep = session.selected();
            session.setNight(!session.night());
            session.select(keep);
            refreshAll();
            scheduleLive(); // the real screen follows Day / Night too
        });
        View divider = new View(context);
        divider.setBackgroundColor(LINE);
        // a small note, top right, while the phone shows the drawn picture instead of the app's own screen
        simpleChip = new TextView(context);
        simpleChip.setTextSize(12);
        simpleChip.setTypeface(AndroidUtilities.bold());
        simpleChip.setTextColor(0xFF6B7280);
        simpleChip.setGravity(Gravity.CENTER);
        simpleChip.setText(tr("simplified"));
        simpleChip.setBackground(shape(0xFFFFFFFF, 15, 0xFFD5DAE3));
        simpleChip.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
        root.addView(simpleChip, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 30, Gravity.TOP | Gravity.END, 0, 10, 12 + (wide ? PANEL_DP : 0), 0));

        // a small badge instead of a banner: it opens the details only when tapped
        warnChip = new TextView(context);
        warnChip.setTextSize(13);
        warnChip.setTypeface(AndroidUtilities.bold());
        warnChip.setTextColor(0xFF8A5A00);
        warnChip.setGravity(Gravity.CENTER);
        warnChip.setBackground(shape(0xFFFFF0D6, 18, 0xFFF2C46B));
        warnChip.setElevation(AndroidUtilities.dp(3));
        warnChip.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
        warnChip.setOnClickListener(v -> warningsDialog());
        root.addView(warnChip, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.START, 12, 10, 0, 0));
        stateChip = new TextView(context);
        stateChip.setTextSize(13);
        stateChip.setTypeface(AndroidUtilities.bold());
        stateChip.setTextColor(0xFF1F2A44);
        stateChip.setGravity(Gravity.CENTER);
        stateChip.setBackground(shape(0xFFFFFFFF, 18, 0xFFD5DAE3));
        stateChip.setElevation(AndroidUtilities.dp(3));
        stateChip.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
        stateChip.setOnClickListener(v -> {
            if (preview != null) {
                boolean botScene = "chat.bot".equals(session.scene());
                preview.setChatsState(botScene ? (preview.chatsState() == 1 ? 0 : 1) : (preview.chatsState() + 1) % 4);
                refreshAll();
            }
        });
        root.addView(stateChip, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.START, 12, 10, 0, 0));

        hint = new TextView(context);
        hint.setTextSize(12);
        hint.setTextColor(SOFT);
        hint.setGravity(Gravity.CENTER);
        hint.setBackground(shape(0xE6FFFFFF, 14, 0));
        hint.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(5), AndroidUtilities.dp(12), AndroidUtilities.dp(5));
        FrameLayout.LayoutParams hp = LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, wide ? PANEL_DP : 0, 14);
        canvasArea.addView(hint, hp);

        buildSheet(context);
        buildIdleBar(context);
        refreshAll();
        applySheet(false);
        return fragmentView;
    }

    private TextView pillButton(Context context, String glyph, String description, View.OnClickListener l) {
        TextView t = new TextView(context);
        t.setText(glyph);
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(description);
        t.setOnClickListener(l);
        return t;
    }

    /** What shows while nothing is selected: quick global colours, the screen switcher, and the layers. */
    private void buildIdleBar(Context context) {
        idleBar = new LinearLayout(context);
        idleBar.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        float r = AndroidUtilities.dp(22);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        idleBar.setBackground(bg);
        idleBar.setElevation(AndroidUtilities.dp(10));
        idleBar.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(6), AndroidUtilities.dp(8), AndroidUtilities.dp(6));
        idleBar.setGravity(Gravity.CENTER_VERTICAL);
        // like Sketchware's bottom bar: the screen picker on the left, the colours and the run button on the right
        screensTab = new TextView(context);
        screensTab.setTextSize(15);
        screensTab.setTextColor(INK);
        screensTab.setGravity(Gravity.CENTER_VERTICAL);
        screensTab.setSingleLine(true);
        screensTab.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(8), 0);
        screensTab.setBackground(shape(0xFFF3F4F6, 22, 0));
        screensTab.setOnClickListener(v -> screensDialog());
        idleBar.addView(screensTab, LayoutHelper.createLinear(0, 44, 1f, 4, 0, 8, 0));
        dayBtn.setTextSize(18);
        idleBar.addView(dayBtn, LayoutHelper.createLinear(44, 44, 0, 0, 8, 0));
        TextView colours = new TextView(context);
        colours.setText("\uD83C\uDFA8  " + tr("chip.colours"));
        colours.setTextSize(14);
        colours.setTextColor(INK);
        colours.setGravity(Gravity.CENTER);
        colours.setBackground(shape(0xFFF3F4F6, 22, 0));
        colours.setPadding(AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14), 0);
        colours.setOnClickListener(v -> openGlobalColors());
        idleBar.addView(colours, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 44, 0, 0, 8, 0));
        root.addView(idleBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, IDLE_DP, Gravity.BOTTOM, 0, 0, wide ? PANEL_DP : 0, 0));
    }

    private TextView idleTab(Context context, String glyph, String label, View.OnClickListener l) {
        TextView t = new TextView(context);
        t.setText(glyph + "\n" + label);
        t.setTextSize(12);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(INK);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setOnClickListener(l);
        return t;
    }

    /** The Colours button: the five main colours as tiles. */
    private void openGlobalColors() {
        session.select("global");
        inspecting = true;
        globalPanel = true;
        quickPath = null;
        preview.setHighlight(null);
        applySheet(true);
        refreshPanel();
        preview.invalidate();
    }

    /** Sketchware-style property tiles for the selected part (or the main colours): tap a tile to change that one thing. */
    private void buildTiles(boolean quick) {
        tileRow.removeAllViews();
        final Context context = tileRow.getContext();
        String sel = session.selected();
        List<Catalog.Entry> entries = new java.util.ArrayList<>();
        {
            if (quick) {
                sheetTitle.setText(tr("globalColors"));
                sheetPlace.setText(tr("chipHelp"));
            }
            List<Catalog.Entry> all = new java.util.ArrayList<>();
            StudioModel.Kind kind = StudioModel.kindOf(sel);
            for (Catalog.Entry e : session.settings()) {
                if (e.path.equals("appearance") || e.path.equals("meta") || e.path.equals("night") || e.path.equals("layout")) {
                    continue;
                }
                RuleSet.Ref ref = session.rules.find(e.path);
                if (ref != null && StudioModel.allowed(kind, e, ref.rule) && (!quick || StudioModel.isColorBlock(e))) {
                    all.add(e); // the Colours button lists only the whole-app colours, in their three blocks
                }
            }
            // the groups, like Sketchware's Basic / Recent / Event: only the ones this part has something in
            List<String> groups = new java.util.ArrayList<>();
            final boolean wholeApp = "global".equals(sel); // day and night show the same three blocks
            boolean blocksAdded = false;
            for (StudioModel.Section sec : StudioModel.sectionsOf(session, all)) {
                if (wholeApp) {
                    // the whole-app colours get one chip per block, once; a section only gets its own chip for what is outside them
                    if (!blocksAdded && sectionHasBlockEntry(all, sec)) {
                        for (String block : StudioModel.COLOR_BLOCKS) {
                            if (!StudioModel.blockEntries(session.catalog, all, block).isEmpty()) {
                                groups.add(block);
                            }
                        }
                        blocksAdded = true;
                    }
                    if (sectionHasOther(all, sec)) {
                        groups.add(sec.name());
                    }
                    continue;
                }
                groups.add(sec.name());
            }
            List<Catalog.Entry> recent = new java.util.ArrayList<>();
            for (String path : session.recent) {
                for (Catalog.Entry e : all) {
                    if (e.path.equals(path)) {
                        recent.add(e);
                    }
                }
            }
            if (!recent.isEmpty()) {
                groups.add("RECENT");
            }
            if (group == null || !groups.contains(group)) {
                group = groups.isEmpty() ? null : groups.get(0);
            }
            sectionRow.removeAllViews();
            final List<TextView> chipViews = new java.util.ArrayList<>();
            for (final String g : groups) {
                boolean on = g.equals(group);
                TextView chipView = new TextView(context);
                chipView.setText(g.equals("RECENT") ? tr("section.recent") : g.startsWith("colors.") ? session.catalog.groupLabel(g, session.lang())
                        : tr(StudioModel.sectionKey(StudioModel.Section.valueOf(g))));
                chipView.setTextSize(13);
                chipView.setSingleLine(true);
                chipView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chipView.setGravity(Gravity.CENTER);
                chipView.setTextColor(on ? BLUE : INK);
                chipView.setTypeface(on ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
                chipView.setBackground(shape(on ? BLUE_SOFT : 0xFFF3F4F6, 16, 0));
                chipView.setPadding(AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14), 0);
                chipView.setOnClickListener(v -> {
                    group = g;
                    buildTiles(quick);
                });
                chipViews.add(chipView);
            }
            // one row: the chips share the width when they fit, and the row scrolls sideways when they do not
            sectionScroll.setFillViewport(true);
            for (int i = 0; i < chipViews.size(); i++) {
                sectionRow.addView(chipViews.get(i), LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34, 1f, 0, 0, i == chipViews.size() - 1 ? 0 : 8, 0));
            }
            sectionScroll.setVisibility(groups.size() > 1 ? View.VISIBLE : View.GONE);
            if ("RECENT".equals(group)) {
                entries.addAll(recent);
            } else {
                for (Catalog.Entry e : all) {
                    if (group == null) {
                        continue;
                    }
                    if (group.startsWith("colors.")) {
                        if (group.equals(e.group)) {
                            entries.add(e);
                        }
                    } else if (StudioModel.sectionOf(e, session.rules.find(e.path).rule).name().equals(group)
                            && !(wholeApp && StudioModel.isColorBlock(e))) {
                        entries.add(e);
                    }
                }
            }
        }
        gridTiles.clear();
        if (entries.isEmpty()) {
            tileRow.addView(text(context, tr("sheet.none"), 14, false), LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 8, 16, 8, 0));
            return;
        }
        for (final Catalog.Entry e : entries) {
            if (switchPartnerShown(e, entries)) {
                continue; // a switch thumb is edited inside its Switch (On / Off) tile
            }
            final Rule rule = session.rules.find(e.path).rule;
            int chip = quick ? java.util.Arrays.asList(CHIP_PATHS).indexOf(e.path) : -1;
            Catalog.Entry thumb = switchThumb(e, entries);
            View tile = thumb != null ? switchTile(context, e, thumb) : tile(context, e, rule, chip);
            gridTiles.add(tile);
        }
        layoutTileGrid(entries, context);
    }

    /** About three and a half tiles show on any width (the half hints that the row scrolls); never narrower than 96dp or wider than 124dp. */
    private int tileWidthPx() {
        float screenDp = AndroidUtilities.displaySize.x / AndroidUtilities.density;
        return AndroidUtilities.dp(Math.max(96f, Math.min(124f, (screenDp - 20f) / 3.5f)));
    }


    private List<Catalog.Entry> gridEntries = new java.util.ArrayList<>();

    /**
     * One row of tiles that scrolls sideways when the phone's layout leaves less room than the tiles need. Each tile is wide
     * enough for its full label (it wraps), so nothing is cut off.
     */
    private void layoutTileGrid(List<Catalog.Entry> entries, Context context) {
        if (entries != null) {
            gridEntries = entries;
        }
        Context c = tileRow.getContext();
        tileRow.removeAllViews();
        View groupReset = groupResetRow(c, gridEntries);
        if (groupReset != null) {
            tileRow.addView(groupReset, new LinearLayout.LayoutParams(tileWidthPx() - AndroidUtilities.dp(16), LinearLayout.LayoutParams.MATCH_PARENT));
            ((LinearLayout.LayoutParams) groupReset.getLayoutParams()).rightMargin = AndroidUtilities.dp(8);
        }
        for (View t : gridTiles) {
            if (t.getParent() instanceof ViewGroup) {
                ((ViewGroup) t.getParent()).removeView(t);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileWidthPx(), LinearLayout.LayoutParams.MATCH_PARENT);
            lp.rightMargin = AndroidUtilities.dp(8);
            tileRow.addView(t, lp); // all tiles take the height of the tallest, so the row looks even
        }
        tileRow.post(this::fitSheetToTiles);
    }

    /** Collapsed is as tall as the header, the group chips and one whole row of tiles need (so no tile is cut off), within reason. */
    private int sheetChromePx() {
        int h = 0;
        if (sheet == null) {
            return 0;
        }
        for (int i = 0; i < sheet.getChildCount(); i++) {
            View c = sheet.getChildAt(i);
            if (c != tileVScroll && c.getVisibility() == View.VISIBLE) {
                ViewGroup.MarginLayoutParams m = c.getLayoutParams() instanceof ViewGroup.MarginLayoutParams ? (ViewGroup.MarginLayoutParams) c.getLayoutParams() : null;
                h += c.getHeight() + (m != null ? m.topMargin + m.bottomMargin : 0);
            }
        }
        return h;
    }

    private int tilesNeededPx() {
        if (tileRow == null || tileRow.getChildCount() == 0) {
            return 0;
        }
        tileRow.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return tileRow.getMeasuredHeight();
    }

    private void fitSheetToTiles() {
        if (wide || sheet == null || sheetState != 0 || sheet.getVisibility() != View.VISIBLE || sheet.getLayoutParams().height <= 0) {
            return;
        }
        int want = sheetHeightFor(0);
        if (Math.abs(want - sheet.getLayoutParams().height) > AndroidUtilities.dp(6)) {
            setSheetHeight(want);
            fitCanvas(false);
        }
    }

    /** "Reset group (n)": only when this group has something the layer being edited sets. Asks before it does anything. */
    private View groupResetRow(final Context context, final List<Catalog.Entry> entries) {
        final List<String> own = StudioModel.overriddenPaths(session, entries);
        if (own.isEmpty()) {
            return null;
        }
        TextView b = text(context, "\u21BA " + tr("resetGroup") + " (" + own.size() + ")", 12, true);
        b.setTextColor(BLUE);
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(BLUE_SOFT, 14, 0));
        b.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(9), AndroidUtilities.dp(8), AndroidUtilities.dp(9));
        b.setOnClickListener(v -> new AlertDialog.Builder(getParentActivity())
                .setTitle(tr("resetGroupTitle") + " (" + own.size() + ")")
                .setMessage(tr(session.night() ? "resetGroupNight" : "resetGroupDay"))
                .setPositiveButton(tr("resetOne"), (d, w) -> {
                    StudioModel.reset(session, own);
                    changed(true);
                    buildTiles(globalPanel);
                })
                .setNegativeButton(tr("cancel2"), null).show());
        return b;
    }

    /**
     * The small print under a tile: where its value comes from (default / custom / night override / from Day), a low-contrast
     * warning with the ratio, and a reset that removes the value this layer sets.
     */
    private void addTileFooter(final Context context, LinearLayout t, final List<String> paths) {
        boolean own = false, inherited = false;
        for (String p : paths) {
            StudioModel.ValueState st = StudioModel.stateOf(session, p);
            own |= st == StudioModel.ValueState.OVERRIDDEN;
            inherited |= st == StudioModel.ValueState.INHERITED;
        }
        String state = own ? tr(session.night() ? "stNightCustom" : "stCustom") : inherited ? tr("stInherited") : tr("stDefault");
        TextView st = text(context, state, 10, own);
        st.setGravity(Gravity.CENTER);
        st.setSingleLine(true);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
        st.setIncludeFontPadding(false);
        st.setTextColor(own ? BLUE : inherited ? 0xFF9A6B00 : SOFT);
        t.addView(st, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
        for (String p : paths) {
            List<EditorSession.Readability> low = session.readabilityFor(p);
            if (!low.isEmpty()) {
                TextView w = text(context, "\u26A0 " + tr("contrastLow") + " " + Contrast.format(low.get(0).ratio), 10, true);
                w.setGravity(Gravity.CENTER);
                w.setSingleLine(true);
                w.setEllipsize(android.text.TextUtils.TruncateAt.END);
                w.setIncludeFontPadding(false);
                w.setTextColor(0xFFB26A00);
                t.addView(w, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
                break; // a warning only; the colour is never blocked or changed
            }
        }
        if (own) {
            final List<String> mine = new java.util.ArrayList<>(paths);
            TextView r = text(context, "\u21BA " + tr("resetOne"), 11, true);
            r.setGravity(Gravity.CENTER);
            r.setTextColor(BLUE);
            r.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(2));
            r.setOnClickListener(v -> {
                StudioModel.reset(session, mine);
                changed(true);
                buildTiles(globalPanel);
            });
            t.addView(r, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
        }
    }

    /** The thumb entry of a switch track when both are listed, else null (then the track is an ordinary colour). */
    private Catalog.Entry switchThumb(Catalog.Entry track, List<Catalog.Entry> listed) {
        String thumb = StudioModel.switchThumbOf(track.path);
        if (thumb == null) {
            return null;
        }
        for (Catalog.Entry e : listed) {
            if (e.path.equals(thumb) && session.rules.find(thumb) != null) {
                return e;
            }
        }
        return null;
    }

    /** Whether this entry is a switch thumb that is shown inside its track's tile. */
    private boolean switchPartnerShown(Catalog.Entry e, List<Catalog.Entry> listed) {
        if (!StudioModel.isSwitchThumb(e.path)) {
            return false;
        }
        for (Catalog.Entry t : listed) {
            if (e.path.equals(StudioModel.switchThumbOf(t.path))) {
                return true;
            }
        }
        return false;
    }

    private int switchColor(Catalog.Entry e) {
        Object shown = session.ownValue(e.path) != null ? session.ownValue(e.path) : session.raw(e.path);
        return shown instanceof String ? ColorCodec.parse((String) shown, session.rules.find(e.path).rule.kind) : 0;
    }

    /**
     * Switch (On) / Switch (Off): the track and the thumb colour as one control. Only the way they are shown is joined; each
     * colour is still its own setting and is edited on its own in the panel this opens.
     */
    private View switchTile(final Context context, final Catalog.Entry track, final Catalog.Entry thumb) {
        final boolean on = track.path.endsWith("trackOn");
        final String label = tr(on ? "switchOn" : "switchOff");
        final boolean edited = session.ownValue(track.path) != null || session.ownValue(thumb.path) != null;
        LinearLayout t = new LinearLayout(context);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        t.setBackground(shape(edited ? BLUE_SOFT : 0xFFF3F4F6, 14, edited ? BLUE : 0));
        FrameLayout pic = new FrameLayout(context);
        View pill = new View(context);
        GradientDrawable pd = new GradientDrawable();
        pd.setCornerRadius(AndroidUtilities.dp(12));
        pd.setColor(switchColor(track));
        pd.setStroke(AndroidUtilities.dp(1.5f), 0xFFD5D8DD);
        pill.setBackground(pd);
        pic.addView(pill, LayoutHelper.createFrame(44, 24, Gravity.CENTER));
        View knob = new View(context);
        GradientDrawable kd = new GradientDrawable();
        kd.setShape(GradientDrawable.OVAL);
        kd.setColor(switchColor(thumb));
        kd.setStroke(AndroidUtilities.dp(1), 0xFFD5D8DD);
        knob.setBackground(kd);
        pic.addView(knob, LayoutHelper.createFrame(18, 18, Gravity.CENTER_VERTICAL | (on ? Gravity.END : Gravity.START), on ? 0 : 8, 0, on ? 8 : 0, 0));
        t.addView(pic, LayoutHelper.createLinear(54, 34));
        TextView lab = text(context, label, 12, false);
        lab.setGravity(Gravity.CENTER);
        lab.setMaxLines(3);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lab.setLineSpacing(0, 1.05f);
        lab.setIncludeFontPadding(false);
        t.addView(lab, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));
        addTileFooter(context, t, java.util.Arrays.asList(track.path, thumb.path));
        if (!session.isSupported(track) && !session.isSupported(thumb)) {
            t.setAlpha(0.45f);
            return t;
        }
        t.setOnClickListener(v -> {
            final LinearLayout tmp = new LinearLayout(context);
            tmp.setOrientation(LinearLayout.VERTICAL);
            final Runnable fill = () -> {
                tmp.removeAllViews();
                TextView head = text(context, label, 15, true);
                tmp.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 8, 20, 4));
                rowTarget = tmp;
                addRuleRow(context, track, session.rules.find(track.path).rule); // each colour stays its own setting
                addRuleRow(context, thumb, session.rules.find(thumb.path).rule);
                rowTarget = null;
            };
            fill.run();
            pickerRefresh = fill;
            Dialog pdlg = panel(tmp, 0f);
            pdlg.setOnDismissListener(di -> pickerRefresh = null);
            pdlg.show();
        });
        return t;
    }

    private boolean sectionHasBlockEntry(List<Catalog.Entry> all, StudioModel.Section sec) {
        for (Catalog.Entry e : all) {
            if (StudioModel.isColorBlock(e) && StudioModel.sectionOf(e, session.rules.find(e.path).rule) == sec) {
                return true;
            }
        }
        return false;
    }

    private boolean sectionHasOther(List<Catalog.Entry> all, StudioModel.Section sec) {
        for (Catalog.Entry e : all) {
            if (!StudioModel.isColorBlock(e) && StudioModel.sectionOf(e, session.rules.find(e.path).rule) == sec) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNonBlockAppearance(List<Catalog.Entry> all) {
        for (Catalog.Entry e : all) {
            if (!StudioModel.isColorBlock(e) && StudioModel.sectionOf(e, session.rules.find(e.path).rule) == StudioModel.Section.APPEARANCE) {
                return true;
            }
        }
        return false;
    }

    private View tile(final Context context, final Catalog.Entry e, final Rule rule, final int chip) {
        final String label = e.label.get(session.lang(), e.path);
        final boolean supported = session.isSupported(e);
        final Object cur = session.ownValue(e.path);
        final Object eff = session.raw(e.path);
        Object shown = cur != null ? cur : eff;
        LinearLayout t = new LinearLayout(context);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        t.setBackground(shape(cur != null ? BLUE_SOFT : 0xFFF3F4F6, 14, cur != null ? BLUE : 0));
        View top;
        if (rule.kind == Rule.Kind.COLOR || rule.kind == Rule.Kind.ARGB) {
            View sw = new View(context);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(shown instanceof String ? ColorCodec.parse((String) shown, rule.kind) : 0);
            d.setStroke(AndroidUtilities.dp(1.5f), 0xFFD5D8DD);
            sw.setBackground(d);
            top = sw;
            t.addView(top, LayoutHelper.createLinear(34, 34));
        } else {
            String v;
            if (!supported) {
                v = "\u2014";
            } else if (rule.kind == Rule.Kind.BOOL) {
                v = Boolean.TRUE.equals(shown) ? "ON" : "OFF";
            } else if (rule.kind == Rule.Kind.LIST || rule.kind == Rule.Kind.TABS) {
                v = "\u2630";
            } else {
                v = shown == null ? "auto" : String.valueOf(shown);
            }
            TextView tv = text(context, v, 15, true);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (rule.kind == Rule.Kind.BOOL && Boolean.TRUE.equals(shown)) {
                tv.setTextColor(BLUE);
            }
            t.addView(tv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34));
        }
        TextView lab = text(context, label, 12, false);
        lab.setGravity(Gravity.CENTER); // wraps to at most 3 lines, then ends in "..."; the tile is wide enough for most names whole
        lab.setMaxLines(3);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lab.setLineSpacing(0, 1.05f);
        lab.setIncludeFontPadding(false);
        t.addView(lab, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));
        if (supported) {
            addTileFooter(context, t, java.util.Collections.singletonList(e.path));
        }
        if (!supported) {
            t.setAlpha(0.45f);
            return t;
        }
        t.setOnClickListener(v -> {
            if (chip >= 0) {
                preview.setHighlight(CHIP_PARTS[chip]);
            }
            if (rule.kind == Rule.Kind.COLOR || rule.kind == Rule.Kind.ARGB) {
                colorDialog(e, rule, label);
            } else if (rule.kind == Rule.Kind.BOOL) {
                report(session.setValue(e.path, !Boolean.TRUE.equals(eff)));
                changed(true);
            } else if (rule.kind == Rule.Kind.TABS) {
                tabsDialog(e, rule, label);
            } else if (rule.kind == Rule.Kind.LIST) {
                listDialog(e, rule, label);
            } else if (rule.kind == Rule.Kind.ENUM && rule.options.size() > 4) {
                final List<String> opts = rule.options;
                new AlertDialog.Builder(getParentActivity()).setTitle(label)
                        .setItems(opts.toArray(new String[0]), (d, i) -> {
                            report(session.setValue(e.path, opts.get(i)));
                            changed(true);
                        }).show();
            } else {
                final LinearLayout tmp = new LinearLayout(context);
                tmp.setOrientation(LinearLayout.VERTICAL);
                final Runnable fill = () -> {
                    tmp.removeAllViews();
                    rowTarget = tmp;
                    addRuleRow(context, e, rule);
                    rowTarget = null;
                };
                fill.run();
                pickerRefresh = fill;
                // no dimming: the phone stays fully visible and follows every tap
                Dialog pd = panel(tmp, 0f);
                pd.setOnDismissListener(di -> pickerRefresh = null);
                pd.show();
            }
        });
        return t;
    }

    /** Deselects: the inspector closes and the 3-tab bar comes back. */
    private void closeInspector() {
        group = null;
        inspecting = false;
        globalPanel = false;
        quickPath = null;
        preview.setHighlight(null);
        session.select("global");
        applySheet(true);
        refreshPanel();
        preview.invalidate();
        fitCanvas(true);
    }

    private static GradientDrawable shape(int fill, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(AndroidUtilities.dp(radiusDp));
        if (stroke != 0) {
            d.setStroke(AndroidUtilities.dp(1), stroke);
        }
        return d;
    }

    /** A row of options inside a soft rounded box; the chosen one is lifted. */
    private LinearLayout segmented(Context context, String[] labels, int selected, final IntCallback cb) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setBackground(shape(0xFFEEF0F3, 12, 0));
        box.setPadding(AndroidUtilities.dp(3), AndroidUtilities.dp(3), AndroidUtilities.dp(3), AndroidUtilities.dp(3));
        for (int i = 0; i < labels.length; i++) {
            final int at = i;
            TextView t = new TextView(context);
            t.setText(labels[i]);
            t.setTextSize(13);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            t.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
            boolean on = i == selected;
            t.setTextColor(on ? INK : SOFT);
            t.setTypeface(on ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
            if (on) {
                t.setBackground(shape(0xFFFFFFFF, 10, 0));
                t.setElevation(AndroidUtilities.dp(1));
            }
            t.setOnClickListener(v -> cb.picked(at));
            box.addView(t, LayoutHelper.createLinear(0, 34, 1f));
        }
        return box;
    }

    private interface IntCallback {
        void picked(int index);
    }

    // ------------------------------------------------------------------ the inspector sheet

    private void buildSheet(Context context) {
        sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        float top = wide ? 0 : AndroidUtilities.dp(22);
        bg.setCornerRadii(new float[]{top, top, top, top, 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setElevation(AndroidUtilities.dp(10));

        // header: drag handle, name and place of the selected part, a menu for reset / copy / paste
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(6));
        View handle = new View(context);
        handle.setBackground(shape(0xFFD5D8DD, 2, 0));
        if (!wide) {
            header.addView(handle, LayoutHelper.createLinear(36, 4, Gravity.CENTER_HORIZONTAL, 0, 0, 10, 0));
        }
        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(context);
        names.setOrientation(LinearLayout.VERTICAL);
        sheetTitle = new TextView(context);
        sheetTitle.setTextSize(17);
        sheetTitle.setTextColor(INK);
        sheetTitle.setTypeface(AndroidUtilities.bold());
        sheetTitle.setSingleLine(true);
        sheetTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sheetPlace = new TextView(context);
        sheetPlace.setTextSize(12);
        sheetPlace.setTextColor(SOFT);
        sheetPlace.setSingleLine(true);
        sheetPlace.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(sheetTitle);
        names.addView(sheetPlace);
        titleRow.addView(names, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        TextView menuBtn = new TextView(context);
        menuBtn.setText("⋯");
        menuBtn.setTextSize(22);
        menuBtn.setTextColor(INK);
        menuBtn.setGravity(Gravity.CENTER);
        menuBtn.setContentDescription(tr("more"));
        menuBtn.setOnClickListener(v -> partMenu(v));
        titleRow.addView(menuBtn, LayoutHelper.createLinear(44, 44));
        TextView closeBtn = new TextView(context);
        closeBtn.setText("\u2715");
        closeBtn.setTextSize(17);
        closeBtn.setTextColor(INK);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setContentDescription(tr("close"));
        closeBtn.setBackground(shape(0xFFF1F2F4, 18, 0));
        closeBtn.setOnClickListener(v -> closeInspector());
        titleRow.addView(closeBtn, LayoutHelper.createLinear(36, 36, 4, 0, 6, 0));
        header.addView(titleRow);
        sheet.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        attachSheetDrag(handle);
        // the drag target is the handle's whole top strip, not the 4dp pill
        if (!wide) {
            handle.setPadding(0, AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14));
        }
        sectionScroll = new HorizontalScrollView(context);
        sectionScroll.setHorizontalScrollBarEnabled(false);
        sectionRow = new LinearLayout(context);
        sectionRow.setOrientation(LinearLayout.HORIZONTAL);
        sectionScroll.addView(sectionRow);
        sheet.addView(sectionScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 14, 0, 14, 6));

        inspScroll = new ScrollView(context);
        inspScroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, AndroidUtilities.dp(32));
        inspScroll.addView(list, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        sheet.addView(inspScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));
        // phone layout: Sketchware-style row of property tiles instead of the long list
        tileScroll = new HorizontalScrollView(context);
        tileScroll.setHorizontalScrollBarEnabled(false);
        tileScroll.setFillViewport(true);
        tileRow = new LinearLayout(context);
        tileRow.setOrientation(LinearLayout.HORIZONTAL);
        tileRow.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(4), AndroidUtilities.dp(10), AndroidUtilities.dp(14));
        tileScroll.addView(tileRow, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        // sideways for the row, and a vertical scroll around it as a safety net when a very small window cannot show a whole tile
        tileVScroll = new ScrollView(context);
        tileVScroll.setVerticalScrollBarEnabled(false);
        tileVScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        tileVScroll.addView(tileScroll, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        sheet.addView(tileVScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));
        if (!wide) {
            inspScroll.setVisibility(View.GONE);
        } else {
            tileVScroll.setVisibility(View.GONE);
        }

        if (!wide) {
            // keyboard / rotation: the window gets shorter, so the sheet height is worked out again from what is left
            root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (b - t != ob - ot && sheet != null && sheet.getVisibility() == View.VISIBLE && inspecting) {
                    setSheetHeight(sheetHeightFor(sheetState));
                }
            });
        }
        if (wide) {
            root.addView(sheet, LayoutHelper.createFrame(PANEL_DP, LayoutHelper.MATCH_PARENT, Gravity.END | Gravity.TOP));
        } else {
            root.addView(sheet, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.BOTTOM));
        }
    }

    private static final int IDLE_DP = 72;
    /** Collapsed keeps the phone in view (header, group chips and one row of tiles); expanded gives room for every control. */
    private static final int SHEET_DP = 204;
    private static final float EXPANDED_FRACTION = 0.62f;
    /** The five colours a beginner changes, what each one touches in the app, and the parts of the phone to light up. */
    private static final String[] CHIP_PATHS = {"tokens.colors.accent", "tokens.colors.background", "tokens.colors.surface", "tokens.colors.textPrimary", "components.appBar.background"};
    private static final String[][] CHIP_PARTS = {
            {"fab", "bottomTabs.item", "chatRow.badge", "button", "switch"},
            {"screenBackground"},
            {"chatRow", "settingsRow", "card", "section", "infoCard", "themeCard", "contactRow"},
            {"chatRow.title"},
            {"appBar"}};
    private String quickPath;
    private String group; // the inspector group chip that is open: a StudioModel.Section name or "RECENT"

    /** The room the sheet may use: what is left of the screen, so an open keyboard (the window resizes) never pushes it off. */
    private int roomPx() {
        int h = root != null && root.getHeight() > 0 ? root.getHeight() : AndroidUtilities.displaySize.y;
        return h;
    }

    private int collapsedPx() {
        int base = Math.min(AndroidUtilities.dp(SHEET_DP), (int) (roomPx() * 0.55f));
        int chrome = sheetChromePx(), tiles = tilesNeededPx();
        if (chrome > 0 && tiles > 0) {
            // whole tiles, but never more than half the window, so the phone stays in view
            return Math.max(base, Math.min(chrome + tiles, (int) (roomPx() * 0.5f)));
        }
        return base;
    }

    private int expandedPx() {
        int wanted = Math.max((int) (roomPx() * EXPANDED_FRACTION), AndroidUtilities.dp(SHEET_DP + 120));
        return Math.max(collapsedPx(), Math.min(wanted, (int) (roomPx() * 0.9f)));
    }

    private int sheetHeightFor(int state) {
        return state >= 1 ? expandedPx() : collapsedPx();
    }

    /** Drags the handle area between the collapsed and expanded heights; a tap on it toggles. */
    private void attachSheetDrag(View handleArea) {
        final int slop = android.view.ViewConfiguration.get(handleArea.getContext()).getScaledTouchSlop();
        handleArea.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private int downHeight;
            private boolean dragged;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent ev) {
                if (wide || sheet == null) {
                    return false;
                }
                switch (ev.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        if (sheetAnim != null) {
                            sheetAnim.cancel();
                        }
                        downY = ev.getRawY();
                        downHeight = sheet.getLayoutParams().height;
                        dragged = false;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dy = downY - ev.getRawY();
                        if (!dragged && Math.abs(dy) > slop) {
                            dragged = true;
                        }
                        if (dragged) {
                            setSheetHeight(Math.max(collapsedPx(), Math.min(expandedPx(), downHeight + Math.round(dy))));
                        }
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        int now = sheet.getLayoutParams().height;
                        int target;
                        if (!dragged) {
                            target = sheetState >= 1 ? 0 : 1; // a tap toggles
                        } else {
                            int moved = now - downHeight;
                            target = Math.abs(moved) > slop * 3 ? (moved > 0 ? 1 : 0) : (now > (collapsedPx() + expandedPx()) / 2 ? 1 : 0);
                        }
                        setSheetState(target, true);
                        return true;
                    }
                    default:
                        return false;
                }
            }
        });
    }

    private void setSheetHeight(int px) {
        if (wide || sheet == null) {
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheet.getLayoutParams();
        lp.height = px;
        sheet.setLayoutParams(lp);
        LinearLayout.LayoutParams cp = (LinearLayout.LayoutParams) canvasArea.getLayoutParams();
        cp.bottomMargin = sheetAllowed() && inspecting ? px : editMode ? AndroidUtilities.dp(IDLE_DP) : 0;
        canvasArea.setLayoutParams(cp);
    }

    private void setSheetState(int state, boolean animate) {
        sheetState = state;
        if (wide) {
            return;
        }
        final int target = sheetHeightFor(state);
        if (sheetAnim != null) {
            sheetAnim.cancel();
        }
        if (!animate || sheet.getLayoutParams().height <= 0) {
            setSheetHeight(target);
            return;
        }
        sheetAnim = android.animation.ValueAnimator.ofInt(sheet.getLayoutParams().height, target);
        sheetAnim.setDuration(180);
        sheetAnim.addUpdateListener(a -> setSheetHeight((Integer) a.getAnimatedValue()));
        sheetAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                fitCanvas(false); // the phone is fitted above the sheet at its final height
            }
        });
        sheetAnim.start();
    }

    /** Shows the right bottom element: nothing in Preview mode, the 3-tab bar when idle, the inspector when a part is open. */
    private void applySheet(boolean animate) {
        if (sheet == null) {
            return;
        }
        boolean showSheet = sheetAllowed() && (inspecting || wide);
        if (nativeLayer != null && !inspecting) {
            nativeLayer.clear();
        }
        sheet.setVisibility(showSheet ? View.VISIBLE : View.GONE);
        idleBar.setVisibility(editMode && !inspecting ? View.VISIBLE : View.GONE);
        if (!wide) {
            if (inspecting) {
                setSheetState(Math.max(sheetState, 0), animate);
            } else {
                setSheetHeight(sheetHeightFor(0)); // keeps the canvas margin right for the idle bar
            }
        } else {
            LinearLayout.LayoutParams cp = (LinearLayout.LayoutParams) canvasArea.getLayoutParams();
            cp.bottomMargin = editMode && !inspecting ? AndroidUtilities.dp(IDLE_DP) : 0;
            canvasArea.setLayoutParams(cp);
        }
        fitCanvas(animate);
    }

    /**
     * Keeps what matters in view: the whole phone when nothing is selected, or the selected part when the inspector is open.
     * The phone is shifted up first and shrunk only when the part is taller than the room left above the sheet.
     */
    private void fitCanvas(boolean animate) {
        if (phone == null || canvasArea.getHeight() == 0 || phone.getHeight() == 0) {
            return;
        }
        final float top = AndroidUtilities.dp(52);          // the pill's room, where the phone starts
        float avail = canvasArea.getHeight() - top - AndroidUtilities.dp(10);
        float phoneH = phone.getHeight();
        float a = 0, b = phoneH;
        android.graphics.RectF sel = wide && sheetAllowed() && inspecting && !"global".equals(session.selected()) && !"screenBackground".equals(session.selected())
                ? (nativeLayer != null ? nativeLayer.currentRect() : preview.selectedBounds()) : null;
        if (sel != null) {
            float pad = AndroidUtilities.dp(6);
            a = pad + sel.top - AndroidUtilities.dp(8);
            b = pad + sel.bottom + AndroidUtilities.dp(8);
        }
        float s = 1f, ty = 0f;
        float widthFit = Math.min(1f, (canvasArea.getWidth() - AndroidUtilities.dp(COMP_DP + 12)) / (float) phone.getWidth());
        if (sel == null) {
            s = Math.min(widthFit, avail / phoneH);
        } else if (b > avail) {
            if (b - a <= avail) {
                ty = avail - b;
            } else {
                s = Math.max(0.5f, avail / (b - a));
                ty = Math.min(0f, avail - b * s);
            }
        }
        if (sel != null) {
            s = Math.min(s, widthFit);
            ty *= s;
        }
        phone.setPivotX(phone.getWidth() / 2f);
        phone.setPivotY(0f);
        if (animate) {
            phone.animate().scaleX(s).scaleY(s).translationY(ty).setDuration(180).start();
        } else {
            phone.animate().cancel();
            phone.setScaleX(s);
            phone.setScaleY(s);
            phone.setTranslationY(ty);
        }
    }

    // ------------------------------------------------------------------ refresh

    private void refreshAll() {
        refreshKids();
        refreshToolbar();
        refreshPanel();
        preview.invalidate();
        preview.post(this::buildComponents);
        if (phone != null) {
            phone.post(() -> fitCanvas(false));
        }
    }

    /** The strip of screens that open from the current one: shown only for screens that have some, one chip per screen with a tiny picture. */
    private void refreshKids() {
        if (kidsScroll == null) {
            return;
        }
        String scene = session.scene();
        String parent = tw.kurocore.kurogram.skin.editor.PreviewScreens.parentOf(scene);
        if (parent == null) {
            kidsScroll.setVisibility(View.GONE);
            kidsFor = "";
            return;
        }
        kidsScroll.setVisibility(View.VISIBLE);
        if (parent.equals(kidsFor)) {
            for (int i = 0; i < kidsRow.getChildCount(); i++) {
                View chip = kidsRow.getChildAt(i);
                boolean cur = scene.equals(chip.getTag());
                chip.setBackground(shape(cur ? BLUE_SOFT : 0xFFFFFFFF, 12, cur ? BLUE : LINE));
            }
            return;
        }
        kidsFor = parent;
        kidsRow.removeAllViews();
        Context context = kidsRow.getContext();
        String[] kids = tw.kurocore.kurogram.skin.editor.PreviewScreens.children(scene);
        java.util.List<String> ids = new java.util.ArrayList<>();
        ids.addAll(java.util.Arrays.asList(kids));
        for (final String id : ids) {
            LinearLayout chip = new LinearLayout(context);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setTag(id);
            boolean cur = id.equals(scene);
            chip.setBackground(shape(cur ? BLUE_SOFT : 0xFFFFFFFF, 12, cur ? BLUE : LINE));
            chip.setPadding(AndroidUtilities.dp(5), AndroidUtilities.dp(3), AndroidUtilities.dp(10), AndroidUtilities.dp(3));
            android.graphics.Bitmap bmp = preview.thumbnail(id, AndroidUtilities.dp(40));
            if (bmp != null) {
                android.widget.ImageView iv = new android.widget.ImageView(context);
                iv.setImageBitmap(bmp);
                iv.setAdjustViewBounds(true);
                iv.setBackground(shape(0xFFFFFFFF, 4, LINE));
                iv.setClipToOutline(true);
                chip.addView(iv, LayoutHelper.createLinear(22, 36));
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_START);
            }
            String lbl = tr("strip." + id);
            if (lbl.equals("strip." + id)) {
                lbl = tr("scene." + id);
            }
            TextView name = text(context, lbl, 12, cur);
            name.setSingleLine(true);
            chip.addView(name, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 6, 0, 0, 0));
            chip.setOnClickListener(v -> {
                session.setScene(id);
                inspecting = false;
                globalPanel = false;
                applySheet(false);
                refreshAll();
            });
            kidsRow.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 40, 0, 0, 6, 0));
        }
    }

    private void refreshToolbar() {
        syncReal(); // first: the chips below depend on whether the real screen is shown

        actionBar.setTitle(themeName());
        actionBar.setSubtitle(tr(editing != null ? "draft.published" : "draft.saved") + (session.onBase() ? "" : "  \u00B7  " + lookName()));
        dayBtn.setText(session.night() ? "\uD83C\uDF19" : "\u2600");
        dayBtn.setContentDescription(tr(session.night() ? "variant.night" : "variant.day"));
        dayBtn.setBackground(shape(session.night() ? 0xFF1F2328 : 0xFFF3F4F6, 22, 0));
        dayBtn.setTextColor(session.night() ? 0xFFFFFFFF : INK);
        undoItem.setAlpha(session.active().canUndo() ? 1f : 0.35f);
        redoItem.setAlpha(session.active().canRedo() ? 1f : 0.35f);
        int issues = session.readability().size();
        warnChip.setVisibility(issues > 0 && editMode ? View.VISIBLE : View.GONE);
        warnChip.setText("\u26A0 " + issues);
        warnChip.setContentDescription(tr("contrast.low"));
        final boolean botScene = "chat.bot".equals(session.scene());
        stateChip.setVisibility(("chats".equals(session.scene()) || botScene) && realHost == null ? View.VISIBLE : View.GONE);
        simpleChip.setVisibility(realHost == null ? View.VISIBLE : View.GONE);
        int st = preview == null ? 0 : preview.chatsState();
        stateChip.setText(botScene ? tr("botState." + (st == 1 ? 1 : 0)) : tr("chatsState." + Math.min(st, 3)));
        FrameLayout.LayoutParams slp = (FrameLayout.LayoutParams) stateChip.getLayoutParams();
        slp.leftMargin = AndroidUtilities.dp(warnChip.getVisibility() == View.VISIBLE ? 76 : 12);
        stateChip.setLayoutParams(slp);
        if (readItem != null) {
            readItem.setText(tr("contrast.title") + (issues > 0 ? "  \u26A0 " + issues : "  \u2713"));
            lookItem.setText(tr("look") + ": " + lookName());
        }
        screensTab.setText("\u25A6   " + tr("scene." + session.scene()) + "  \u25BE");
        hint.setText(tr("tapHint"));
        hint.setVisibility(!inspecting ? View.VISIBLE : View.GONE);
    }

    private String themeName() {
        Object n = session.draft.get("meta.name");
        return n == null || String.valueOf(n).isEmpty() ? tr("title") : String.valueOf(n);
    }

    private TextView text(Context context, String s, int sp, boolean bold) {
        TextView t = new TextView(context);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(bold ? INK : SOFT);
        if (bold) {
            t.setTypeface(AndroidUtilities.bold());
        }
        return t;
    }

    private void onPicked(String id) {
        session.select(id);
        focusPath = null;
        inspecting = true;
        globalPanel = false;
        quickPath = null;
        preview.setHighlight(null);
        applySheet(true); // the sheet keeps the height the person left it at (collapsed at first, so the phone stays in view)
        refreshPanel();
        refreshToolbar();
        preview.invalidate();
        buildComponents();
        if (nativeLayer != null && !id.equals(nativeLayer.selectedId())) {
            relocateNative(); // picked from the list: outline it on the real screen too
        }
        if (phone != null) {
            phone.post(() -> fitCanvas(true));
        }
    }

    /** Where the selected part is: screen, then its parent part when it has one. */
    private String placeOf(String id) {
        String lang = session.lang();
        String place = tr("scene." + session.scene());
        int dot = id.lastIndexOf('.');
        if (dot > 0 && session.catalog.hasComponent(id.substring(0, dot))) {
            place += "  ›  " + session.catalog.componentLabel(id.substring(0, dot), lang);
        }
        return place;
    }

    private void refreshPanel() {
        final int keepScroll = inspScroll.getScrollY();
        list.removeAllViews();
        sectionRow.removeAllViews();
        Context context = list.getContext();
        String lang = session.lang();
        String sel = session.selected();
        final boolean quick = globalPanel || (wide && !inspecting);
        sheetTitle.setText(quick ? tr("globalColors") : session.catalog.componentLabel(sel, lang));
        sheetPlace.setText(quick ? tr("scene." + session.scene()) : placeOf(sel));
        if (!wide) {
            buildTiles(quick);
            return;
        }
        if (quick) {
            focusRow = null;
            sectionRow.removeAllViews();
            String[] paths = quickPath != null ? new String[]{quickPath} : GLOBAL_COLORS;
            if (quickPath != null) {
                int ci = java.util.Arrays.asList(CHIP_PATHS).indexOf(quickPath);
                sheetTitle.setText(tr("chip." + ci));
                sheetPlace.setText(tr("chipAbout." + ci));
            }
            for (String path : paths) {
                Catalog.Entry e = session.catalog.entry(path);
                RuleSet.Ref ref = session.rules.find(path);
                if (e != null && ref != null) {
                    addRuleRow(context, e, ref.rule);
                }
            }
            LinearLayout moreBox = rowBox(context);
            headLine(context, moreBox, tr("moreGlobal"), null);
            moreBox.setOnClickListener(v -> {
                globalPanel = false;
                inspecting = true;
                session.select("global");
                refreshAll();
            });
            return;
        }

        final boolean globalRows = "global".equals(sel) && !session.night();
        final boolean blocks = "global".equals(sel); // the three colour blocks are the same in day and night
        List<Catalog.Entry> entries = new java.util.ArrayList<>();
        for (Catalog.Entry e : session.settings()) {
            if (e.path.equals("appearance") || e.path.equals("meta") || e.path.equals("night") || e.path.equals("layout")) {
                continue; // handled by their own rows
            }
            if (session.rules.find(e.path) != null) {
                entries.add(e);
            }
        }
        List<StudioModel.Section> sections = StudioModel.sectionsOf(session, entries);
        if (globalRows && !sections.contains(StudioModel.Section.APPEARANCE)) {
            sections.add(0, StudioModel.Section.APPEARANCE);
        }
        if (sections.isEmpty()) {
            list.addView(text(context, tr("sheet.none"), 14, false), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 12, 20, 8));
            return;
        }
        if (!sections.contains(section)) {
            section = sections.get(0);
        }
        // Sketchware style: every property of the selected part in one list, grouped under small headings
        focusRow = null;
        for (StudioModel.Section sec : sections) {
            if (sections.size() > 1) {
                TextView h = text(context, tr(StudioModel.sectionKey(sec)).toUpperCase(), 11, true);
                h.setTextColor(SOFT);
                list.addView(h, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 12, 18, 2));
            }
            if (globalRows && sec == StudioModel.Section.APPEARANCE) {
                addAppearanceRow(context);
                addNameRow(context);
            }
            if (blocks && sec == StudioModel.Section.APPEARANCE) {
                // the whole-app colours in three blocks: surfaces, text, icons and controls
                for (String block : StudioModel.COLOR_BLOCKS) {
                    List<Catalog.Entry> inBlock = StudioModel.blockEntries(session.catalog, entries, block);
                    if (inBlock.isEmpty()) {
                        continue;
                    }
                    TextView bh = text(context, session.catalog.groupLabel(block, session.lang()), 13, true);
                    bh.setTextColor(BLUE);
                    list.addView(bh, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 10, 18, 2));
                    for (Catalog.Entry e : inBlock) {
                        Catalog.Entry thumbOf = switchThumb(e, inBlock);
                        if (switchPartnerShown(e, inBlock)) {
                            continue; // listed under its Switch (On / Off) heading
                        }
                        if (thumbOf != null) { // Switch (On) / Switch (Off): the track and the thumb together, each still its own setting
                            TextView sh = text(context, tr(e.path.endsWith("trackOn") ? "switchOn" : "switchOff"), 14, true);
                            list.addView(sh, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 8, 18, 0));
                            addRuleRow(context, e, session.rules.find(e.path).rule);
                            addRuleRow(context, thumbOf, session.rules.find(thumbOf.path).rule);
                            continue;
                        }
                        addRuleRow(context, e, session.rules.find(e.path).rule);
                    }
                }
            }
            for (Catalog.Entry e : entries) {
                RuleSet.Ref ref = session.rules.find(e.path);
                if (StudioModel.sectionOf(e, ref.rule) == sec && !(blocks && StudioModel.isColorBlock(e))) {
                    addRuleRow(context, e, ref.rule);
                }
            }
        }
        if (focusRow != null) {
            final View target = focusRow;
            inspScroll.post(() -> inspScroll.scrollTo(0, Math.max(0, target.getTop() - AndroidUtilities.dp(40))));
        } else {
            inspScroll.post(() -> inspScroll.scrollTo(0, keepScroll));
        }
    }

    /** The left panel: every part drawn on this screen, tap one to select it (same as tapping it on the phone). */
    private void buildComponents() {
        if (compBox == null) {
            return;
        }
        compBox.removeAllViews();
        Context context = compBox.getContext();
        String lang = session.lang();
        TextView head = text(context, tr("scene." + session.scene()).toUpperCase(), 10, true);
        head.setTextColor(SOFT);
        compBox.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 6, 2, 4, 4));
        for (final String id : preview.visibleComponents()) {
            if (!session.catalog.hasComponent(id)) {
                continue;
            }
            int depth = id.length() - id.replace(".", "").length();
            boolean on = id.equals(session.selected()) && inspecting && !globalPanel;
            final boolean dim = StudioModel.isDim(session, id);
            TextView label = text(context, session.catalog.componentLabel(id, lang), 12, on);
            label.setTextColor(on ? 0xFFFFFFFF : dim ? 0xFFA0A6B0 : INK);
            label.setPadding(AndroidUtilities.dp(6 + depth * 8), AndroidUtilities.dp(7), AndroidUtilities.dp(4), AndroidUtilities.dp(7));
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(on ? shape(BLUE, 8, 0) : null);
            row.setOnClickListener(v -> onPicked(id));
            row.addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
            if (StudioModel.hasToggle(id)) { // an eye, like the one on a password field: open = shown, crossed = hidden
                final boolean off = StudioModel.isOff(session, id);
                EyeView eye = new EyeView(context, off, on ? 0xFFFFFFFF : off ? 0xFFA0A6B0 : SOFT);
                eye.setOnClickListener(v -> {
                    StudioModel.toggle(session, id);
                    changed(true);
                    preview.post(this::buildComponents);
                });
                row.addView(eye, LayoutHelper.createLinear(30, 30, 0, 0, 2, 0));
            }
            compBox.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
    }

    /** A small eye (crossed out when the part is hidden), drawn here so it needs no icon file. */
    private static final class EyeView extends View {
        private final boolean off;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        EyeView(Context context, boolean off, int color) {
            super(context);
            this.off = off;
            p.setColor(color);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(AndroidUtilities.dp(1.6f));
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, w = AndroidUtilities.dp(8.5f), h = AndroidUtilities.dp(5.5f);
            android.graphics.Path eyeShape = new android.graphics.Path();
            eyeShape.moveTo(cx - w, cy);
            eyeShape.quadTo(cx, cy - h * 2, cx + w, cy);
            eyeShape.quadTo(cx, cy + h * 2, cx - w, cy);
            c.drawPath(eyeShape, p);
            if (off) {
                c.drawLine(cx - w + AndroidUtilities.dp(2), cy + h + AndroidUtilities.dp(1), cx + w - AndroidUtilities.dp(2), cy - h - AndroidUtilities.dp(1), p);
            } else {
                p.setStyle(android.graphics.Paint.Style.FILL);
                c.drawCircle(cx, cy, AndroidUtilities.dp(2.3f), p);
                p.setStyle(android.graphics.Paint.Style.STROKE);
            }
        }
    }

    @Override
    public boolean isSwipeBackEnabled(android.view.MotionEvent event) {
        return false; // a swipe from the edge must not close the Studio by accident; Back is the arrow
    }

    private LinearLayout rowBox(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        box.setMinimumHeight(AndroidUtilities.dp(56));
        LinearLayout into = rowTarget != null ? rowTarget : list;
        into.addView(box, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        View line = new View(context);
        line.setBackgroundColor(0xFFEEF0F3);
        into.addView(line, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 1, 18, 0, 0, 0));
        return box;
    }

    /** The first line of a row: the name (with a small note under it) on the left, whatever controls it on the right. */
    private LinearLayout headLine(Context context, LinearLayout box, String label, String note) {
        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(context, label, 15, true));
        if (note != null && !note.isEmpty()) {
            words.addView(text(context, note, 12, false));
        }
        head.addView(words, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        box.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return head;
    }

    private void addAppearanceRow(Context context) {
        LinearLayout box = rowBox(context);
        headLine(context, box, tr("appearance"), null);
        final String[] keys = {"auto", "light", "dark"};
        int at = 0;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(session.appearance())) {
                at = i;
            }
        }
        box.addView(segmented(context, new String[]{tr("auto"), tr("light"), tr("dark")}, at, i -> {
            report(session.draft.setStructure("appearance", keys[i]));
            changed(true);
        }), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 6, 0));
    }

    private void addNameRow(Context context) {
        LinearLayout box = rowBox(context);
        headLine(context, box, tr("name"), themeName());
        box.setOnClickListener(v -> renameDialog());
    }

    private void renameDialog() {
        final Object n = session.draft.get("meta.name");
        final android.widget.EditText input = new android.widget.EditText(getParentActivity());
        input.setText(n == null ? "" : String.valueOf(n));
        input.setSingleLine(true);
        new AlertDialog.Builder(getParentActivity()).setTitle(tr("name")).setView(input)
                .setPositiveButton(tr("done"), (d, w) -> {
                    report(session.draft.setStructure("meta.name", input.getText().toString().trim()));
                    changed(true);
                }).setNegativeButton(tr("cancel"), null).show();
    }

    private void addRuleRow(Context context, final Catalog.Entry e, final Rule rule) {
        final String label = e.label.get(session.lang(), e.path);
        LinearLayout box = rowBox(context);
        if (e.path.equals(focusPath)) {
            box.setBackgroundColor(BLUE_SOFT);
            focusRow = box;
        }
        if (!session.isSupported(e)) {
            headLine(context, box, label, tr("unsupported"));
            box.setAlpha(0.45f);
            return;
        }
        final Object cur = session.ownValue(e.path);
        Object eff = session.raw(e.path);
        String note = cur != null ? null : eff != null && session.night() ? tr("inherited") + ": " + eff : tr("notSet");
        if (rule.kind == Rule.Kind.LIST && cur == null) {
            note = tr("notSet");
        }
        LinearLayout head = headLine(context, box, label, note);
        if (rule.kind == Rule.Kind.COLOR || rule.kind == Rule.Kind.ARGB) {
            View sw = new View(context);
            Object shownColour = cur != null ? cur : eff;
            int c = shownColour instanceof String ? ColorCodec.parse((String) shownColour, rule.kind) : 0;
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(c);
            d.setStroke(AndroidUtilities.dp(1), 0xFFD5D8DD);
            sw.setBackground(d);
            head.addView(sw, LayoutHelper.createLinear(30, 30, 8, 0, 6, 0));
            box.setOnClickListener(v -> colorDialog(e, rule, label));
        } else if (rule.kind == Rule.Kind.ENUM) {
            final List<String> opts = rule.options;
            if (opts.size() <= 4) {
                int at = opts.indexOf(cur != null ? cur : eff);
                box.addView(segmented(context, optionLabels(e.path, opts), at, i -> {
                    report(session.setValue(e.path, opts.get(i)));
                    changed(true);
                }), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 6, 0));
            } else {
                head.addView(text(context, optionLabel(e.path, String.valueOf(cur != null ? cur : eff == null ? "" : eff)) + "  ›", 13, false));
                box.setOnClickListener(v -> new AlertDialog.Builder(getParentActivity())
                        .setItems(optionLabels(e.path, opts), (d, i) -> {
                            report(session.setValue(e.path, opts.get(i)));
                            changed(true);
                        }).show());
            }
        } else if (rule.kind == Rule.Kind.TABS) {
            if (cur instanceof List) {
                StringBuilder names = new StringBuilder();
                for (CustomTabs.Tab t : CustomTabs.parse(cur)) {
                    names.append(names.length() > 0 ? ", " : "").append(t.label);
                }
                TextView sum = text(context, names.toString(), 12, false);
                sum.setSingleLine(true);
                sum.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sum.setMaxWidth(AndroidUtilities.dp(130));
                head.addView(sum);
            }
            head.addView(text(context, "  \u203a", 16, false));
            box.setOnClickListener(v -> tabsDialog(e, rule, label));
        } else if (rule.kind == Rule.Kind.LIST) {
            if (cur instanceof List) {
                TextView sum = text(context, listSummary(cur), 12, false);
                sum.setSingleLine(true);
                sum.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sum.setMaxWidth(AndroidUtilities.dp(130));
                head.addView(sum);
            }
            head.addView(text(context, "  ›", 16, false));
            box.setOnClickListener(v -> listDialog(e, rule, label));
        } else if (rule.kind == Rule.Kind.INT || rule.kind == Rule.Kind.FLOAT) {
            TextView value = text(context, cur != null ? String.valueOf(cur) : eff != null ? String.valueOf(eff) : "", 13, true);
            head.addView(value);
            addSlider(context, box, value, e, rule, cur != null ? cur : eff);
        } else if (rule.kind == Rule.Kind.BOOL) {
            final android.widget.Switch sw = new android.widget.Switch(context);
            sw.setChecked(Boolean.TRUE.equals(eff));
            sw.setOnCheckedChangeListener((b, on) -> {
                report(session.setValue(e.path, on));
                changed(true);
            });
            head.addView(sw);
        }
        if (cur != null) {
            TextView x = text(context, "\u21BA " + tr("reset"), 13, true);
            x.setTextColor(BLUE);
            x.setContentDescription(tr("reset"));
            x.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6));
            x.setOnClickListener(v -> {
                report(session.unsetValue(e.path));
                changed(true);
            });
            head.addView(x);
        }
    }

    /** INT and FLOAT rules: a slider under the name. A whole drag is one undo step; the rule's own range limits it. */
    private void addSlider(Context context, LinearLayout box, final TextView value, final Catalog.Entry e, final Rule rule, Object cur) {
        final boolean isInt = rule.kind == Rule.Kind.INT;
        final double min = rule.min, max = rule.max;
        final int steps = isInt ? (int) (max - min) : 100;
        double start = cur instanceof Number ? ((Number) cur).doubleValue() : min;
        SeekBar sb = new SeekBar(context);
        sb.setMax(steps);
        sb.setProgress((int) Math.round((start - min) / (max - min) * steps));
        final boolean[] fresh = {true};
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                double real = min + (max - min) * v / steps;
                Object val = isInt ? (Object) Long.valueOf(Math.round(real)) : (Object) Double.valueOf(Math.round(real * 100) / 100.0);
                String err = session.setValue(e.path, val, !fresh[0]);
                fresh[0] = false;
                if (err == null) {
                    value.setText(String.valueOf(val));
                    preview.invalidate();
                    refreshToolbar();
                    scheduleLive();
                    AndroidUtilities.cancelRunOnUIThread(autosave);
                    AndroidUtilities.runOnUIThread(autosave, 800);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                fresh[0] = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                fresh[0] = true;
                refreshPanel(); // show the reset arrow now that the value is set
            }
        });
        box.addView(sb, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 6, 0));
    }

    // ------------------------------------------------------------------ part menu: copy, paste, reset

    private void partMenu(View anchor) {
        final String sel = session.selected();
        android.widget.PopupMenu pm = new android.widget.PopupMenu(getParentActivity(), anchor);
        pm.getMenu().add(0, 1, 0, tr("copyStyle"));
        pm.getMenu().add(0, 2, 1, tr("pasteStyle")).setEnabled(styleClip != null);
        pm.getMenu().add(0, 3, 2, tr("resetSection"));
        pm.getMenu().add(0, 4, 3, tr("resetComponent"));
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: {
                    java.util.Map<String, Object> copied = StudioModel.copyStyle(session, sel);
                    if (copied.isEmpty()) {
                        Toast.makeText(getParentActivity(), tr("nothingToCopy"), Toast.LENGTH_SHORT).show();
                    } else {
                        styleClip = copied;
                        Toast.makeText(getParentActivity(), tr("copied"), Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                case 2: {
                    int n = StudioModel.pasteStyle(session, sel, styleClip);
                    Toast.makeText(getParentActivity(), n == 0 ? tr("nothingCommon") : tr("pasted"), Toast.LENGTH_SHORT).show();
                    if (n > 0) {
                        changed(true);
                    }
                    return true;
                }
                case 3:
                    confirmReset(sel, section);
                    return true;
                case 4:
                    confirmReset(sel, null);
                    return true;
                default:
                    return false;
            }
        });
        pm.show();
    }

    private void confirmReset(final String component, final StudioModel.Section only) {
        new AlertDialog.Builder(getParentActivity()).setMessage(tr("resetAsk"))
                .setPositiveButton(tr("done"), (d, w) -> {
                    int n = StudioModel.resetComponent(session, component, only);
                    Toast.makeText(getParentActivity(), tr("resetDone") + " (" + n + ")", Toast.LENGTH_SHORT).show();
                    changed(true);
                }).setNegativeButton(tr("cancel"), null).show();
    }

    // ------------------------------------------------------------------ bottom panels: screens, layers, search, warnings, size

    /** A panel that rises from the bottom and covers at most most of the screen. */
    private Dialog panel(View content) {
        return panel(content, 0.35f);
    }

    private Dialog panel(View content, float dim) {
        Context context = getParentActivity();
        Dialog dlg = new Dialog(context);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        FrameLayout wrap = new FrameLayout(context);
        wrap.setBackground(shape(0xFFFFFFFF, 22, 0));
        wrap.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        wrap.addView(content, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        dlg.setContentView(wrap);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(dim);
            if (dim <= 0f) {
                w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            }
        }
        return dlg;
    }

    /** The app's own screens, in the order of the real app. Screens opened from inside one of these are the strip over the phone. */
    private static final String[] MAIN_SCREENS = {"chats", "chat", "contacts", "profile", "settings", "themeStore"};
    /** Screens that open from inside Settings (each is its own activity in the app); listed under the main ones without a heading. */
    private static final String[] SETTINGS_SCREENS = {"kuroSettings", "numberFinder", "specialContacts", "onlineContacts", "contactChanges", "rows.profile",
            "chatSettings", "rows.privacy", "rows.notifications", "rows.dataStorage", "folders", "devices", "powerSaving", "language"};
    /** Screens made for Kuro themes only. */
    private static final String[] SUB_SCREENS = {"controls"};

    private void screensDialog() {
        boolean sub = java.util.Arrays.asList(SUB_SCREENS).contains(session.scene());
        screensDialog(sub ? 1 : 0);
    }

    /** Two tabs of thumbnails, drawn from the same draft, so each shows what that screen looks like with the theme as it is now. */
    private void screensDialog(final int tab) {
        Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(6), AndroidUtilities.dp(14), AndroidUtilities.dp(10));
        final Dialog[] dlg = new Dialog[1];
        box.addView(segmented(context, new String[]{tr("screens.main"), tr("screens.sub")}, tab, i -> {
            if (i != tab) {
                Dialog old = dlg[0];
                screensDialog(i);
                old.dismiss();
            }
        }), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 12));
        if (tab == 0) {
            sceneGrid(context, box, MAIN_SCREENS, dlg);
            sceneGrid(context, box, SETTINGS_SCREENS, dlg);
        } else {
            sceneGrid(context, box, SUB_SCREENS, dlg);
        }
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        dlg[0] = panel(sv);
        dlg[0].show();
        preview.invalidate();
    }

    private void sceneGrid(Context context, LinearLayout box, String[] ids, Dialog[] dlg) {
        int cols = wide ? 5 : 3;
        int thumbW = AndroidUtilities.dp(wide ? 110 : 96);
        LinearLayout rowLayout = null;
        for (int i = 0; i < ids.length; i++) {
            if (i % cols == 0) {
                rowLayout = new LinearLayout(context);
                rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                box.addView(rowLayout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 10));
            }
            final String id = ids[i];
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            boolean current = id.equals(session.scene());
            card.setBackground(shape(current ? BLUE_SOFT : 0xFFF4F5F7, 14, current ? BLUE : 0));
            card.setPadding(AndroidUtilities.dp(5), AndroidUtilities.dp(5), AndroidUtilities.dp(5), AndroidUtilities.dp(6));
            android.graphics.Bitmap bmp = preview.thumbnail(id, thumbW);
            if (bmp != null) {
                android.widget.ImageView iv = new android.widget.ImageView(context);
                iv.setImageBitmap(bmp);
                iv.setBackground(shape(0xFFFFFFFF, 8, LINE));
                iv.setAdjustViewBounds(true);
                iv.setClipToOutline(true);
                card.addView(iv, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            }
            TextView name = text(context, tr("scene." + id), 11, current);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            card.addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
            card.setOnClickListener(v -> {
                session.setScene(id);
                inspecting = false;
                globalPanel = false;
                dlg[0].dismiss();
                applySheet(false);
                refreshAll();
            });
            rowLayout.addView(card, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 3, 0, 3, 0));
        }
    }

    private void layersDialog() {
        Context context = getParentActivity();
        final StudioModel.Node tree = StudioModel.layers(session, preview.visibleComponents());
        final LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(14));
        final Dialog[] dlg = new Dialog[1];
        final Runnable[] fill = new Runnable[1];
        final boolean[] lockedOpen = {false};
        fill[0] = () -> {
            box.removeAllViews();
            box.addView(text(context, tr("scene." + session.scene()) + "  \u00B7  " + tr("layers"), 17, true),
                    LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 8, 0, 8, 8));
            java.util.List<String> locked = new java.util.ArrayList<>();
            addLayer(context, box, tree, 0, dlg, fill, locked);
            if (!locked.isEmpty()) { // parts that cannot be edited stay out of the way, folded at the bottom
                TextView head = text(context, (lockedOpen[0] ? "\u25BE " : "\u25B8 ") + tr("locked") + " (" + locked.size() + ")", 13, false);
                head.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(14), AndroidUtilities.dp(10), AndroidUtilities.dp(8));
                head.setOnClickListener(v -> {
                    lockedOpen[0] = !lockedOpen[0];
                    fill[0].run();
                });
                box.addView(head);
                if (lockedOpen[0]) {
                    for (String id : locked) {
                        TextView t = text(context, session.catalog.componentLabel(id, session.lang()), 14, false);
                        t.setTextColor(0xFFA4A9B3);
                        t.setPadding(AndroidUtilities.dp(26), AndroidUtilities.dp(8), AndroidUtilities.dp(10), AndroidUtilities.dp(8));
                        box.addView(t);
                    }
                }
            }
        };
        fill[0].run();
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        dlg[0] = panel(sv);
        dlg[0].show();
    }

    /** Whether this layer or anything under it can be edited. */
    private static boolean hasEditable(StudioModel.Node n) {
        if (n.editable) {
            return true;
        }
        for (StudioModel.Node k : n.kids) {
            if (hasEditable(k)) {
                return true;
            }
        }
        return false;
    }

    private void addLayer(final Context context, LinearLayout box, final StudioModel.Node n, int depth, final Dialog[] dlg, final Runnable[] fill, java.util.List<String> locked) {
        if (!hasEditable(n)) {
            collectIds(n, locked);
            return;
        }
        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        boolean current = n.id.equals(session.selected()) && inspecting;
        line.setBackground(current ? shape(BLUE_SOFT, 10, 0) : null);
        line.setPadding(AndroidUtilities.dp(8 + depth * 18), 0, AndroidUtilities.dp(8), 0);
        boolean hasKids = false;
        for (StudioModel.Node k : n.kids) {
            hasKids |= hasEditable(k);
        }
        TextView arrow = text(context, !hasKids ? "" : collapsedLayers.contains(n.id) ? "\u25B8" : "\u25BE", 16, false);
        arrow.setGravity(Gravity.CENTER);
        if (hasKids) {
            arrow.setOnClickListener(v -> {
                if (!collapsedLayers.remove(n.id)) {
                    collapsedLayers.add(n.id);
                }
                fill[0].run();
            });
        }
        line.addView(arrow, LayoutHelper.createLinear(28, 44));
        TextView name = text(context, session.catalog.componentLabel(n.id, session.lang()), 15, n.editable);
        name.setTextColor(n.editable ? INK : 0xFFA4A9B3);
        line.addView(name, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        if (n.editable) {
            line.setOnClickListener(v -> {
                dlg[0].dismiss();
                onPicked(n.id);
            });
        }
        box.addView(line, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        if (!collapsedLayers.contains(n.id)) {
            for (StudioModel.Node k : n.kids) {
                addLayer(context, box, k, depth + 1, dlg, fill, locked);
            }
        }
    }

    private static void collectIds(StudioModel.Node n, java.util.List<String> out) {
        out.add(n.id);
        for (StudioModel.Node k : n.kids) {
            collectIds(k, out);
        }
    }

    private void searchDialog() {
        final Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(6), AndroidUtilities.dp(14), AndroidUtilities.dp(12));
        final android.widget.EditText input = new android.widget.EditText(context);
        input.setHint(tr("search.hint"));
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setTextColor(INK);
        input.setBackground(shape(0xFFF1F2F4, 14, 0));
        input.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(10), AndroidUtilities.dp(14), AndroidUtilities.dp(10));
        box.addView(input, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
        final LinearLayout results = new LinearLayout(context);
        results.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(context);
        sv.addView(results);
        box.addView(sv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 260));
        final Dialog[] dlg = new Dialog[1];
        final java.util.List<String> onScreen = preview.visibleComponents();
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            results.removeAllViews();
            String q = input.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            int shown = 0;
            for (String id : session.browsableComponents()) {
                String label = session.catalog.componentLabel(id, session.lang());
                if (!q.isEmpty() && !label.toLowerCase(java.util.Locale.ROOT).contains(q) && !id.toLowerCase(java.util.Locale.ROOT).contains(q)) {
                    continue;
                }
                TextView t = text(context, label + (onScreen.contains(id) ? "" : "   ·   " + tr("search.other")), 15, onScreen.contains(id));
                t.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12));
                final String pick = id;
                t.setOnClickListener(v -> {
                    dlg[0].dismiss();
                    onPicked(pick);
                    setSheetState(Math.max(sheetState, 1), true);
                });
                results.addView(t);
                shown++;
            }
            if (shown == 0) {
                results.addView(text(context, tr("search.none"), 14, false), LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 8, 12, 8, 0));
            }
        };
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                fill[0].run();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });
        fill[0].run();
        dlg[0] = panel(box);
        dlg[0].show();
    }

    private void deviceDialog() {
        final int[] sizes = {320, 360, 412};
        String[] names = new String[sizes.length];
        for (int i = 0; i < sizes.length; i++) {
            names[i] = tr("device." + sizes[i]) + (sizes[i] == preview.deviceWidthDp() ? "  ✓" : "");
        }
        new AlertDialog.Builder(getParentActivity()).setTitle(tr("device")).setMessage(tr("device.note"))
                .setItems(names, (d, i) -> {
                    preview.setDeviceWidthDp(sizes[i]);
                    preview.invalidate();
                }).show();
    }

    /** Every readability problem, each with the part to fix, what is wrong, a suggestion, and a way straight to the setting. */
    private void warningsDialog() {
        final Context context = getParentActivity();
        final List<EditorSession.Readability> issues = session.readability();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(6), AndroidUtilities.dp(16), AndroidUtilities.dp(14));
        box.addView(text(context, tr("contrast.title"), 17, true), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
        final Dialog[] dlg = new Dialog[1];
        if (issues.isEmpty()) {
            box.addView(text(context, tr("contrast.ok"), 14, false));
        }
        for (final EditorSession.Readability r : issues) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(shape(0xFFF7F8FA, 14, 0));
            card.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(10), AndroidUtilities.dp(14), AndroidUtilities.dp(10));
            String line = (r.night ? "🌙 " : "☀ ") + session.catalog.entryLabel(r.textPath, session.lang()) + " " + tr("warn.line") + " "
                    + session.catalog.entryLabel(r.backgroundPath, session.lang());
            card.addView(text(context, line, 14, true));
            card.addView(text(context, String.format(java.util.Locale.US, "%.1f : 1  (≥ %.1f)", r.ratio, r.minimum), 12, false));
            final int bg = backgroundOf(r);
            final int suggested = StudioModel.suggestText(bg);
            LinearLayout actions = new LinearLayout(context);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            TextView go = text(context, tr("warn.fix"), 13, true);
            go.setTextColor(BLUE);
            go.setPadding(0, AndroidUtilities.dp(10), AndroidUtilities.dp(18), 0);
            go.setOnClickListener(v -> {
                dlg[0].dismiss();
                goToSetting(r.night, r.textPath);
            });
            TextView use = text(context, tr("warn.suggest") + "  " + String.format("#%06X", suggested & 0xFFFFFF), 13, true);
            use.setTextColor(BLUE);
            use.setPadding(0, AndroidUtilities.dp(10), 0, 0);
            use.setOnClickListener(v -> {
                dlg[0].dismiss();
                boolean was = session.night();
                session.setNight(r.night);
                report(session.setColor(r.textPath, suggested, false));
                session.setNight(was);
                changed(true);
            });
            actions.addView(go);
            actions.addView(use);
            card.addView(actions);
            box.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
        }
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        dlg[0] = panel(sv);
        dlg[0].show();
    }

    /** The colour behind a warned text colour, in the variant the warning is about. */
    private int backgroundOf(EditorSession.Readability r) {
        boolean was = session.night();
        session.setNight(r.night);
        try {
            int def = r.backgroundPath.endsWith("accent") ? 0xFF3390EC
                    : r.backgroundPath.endsWith("background") ? (r.night ? 0xFF0F0F10 : 0xFFF2F2F7) : (r.night ? 0xFF1C1C2E : 0xFFFFFFFF);
            return session.color(r.backgroundPath, def);
        } finally {
            session.setNight(was);
        }
    }

    /** Opens the inspector on the setting itself: right variant, right part, right tab, the row marked. */
    private void goToSetting(boolean night, String path) {
        session.setNight(night);
        Catalog.Entry e = session.catalog.entry(path);
        if (e != null && !e.isBasic()) {
            session.setAdvanced(true);
        }
        session.select(StudioModel.componentOfPath(session.catalog, path));
        RuleSet.Ref ref = session.rules.find(path);
        if (e != null && ref != null) {
            section = StudioModel.sectionOf(e, ref.rule);
        }
        focusPath = path;
        inspecting = true;
        globalPanel = false;
        setSheetState(2, true);
        applySheet(true);
        refreshAll();
    }

    private String listSummary(Object list) {
        StringBuilder sb = new StringBuilder();
        for (Object o : (List<?>) list) {
            sb.append(sb.length() == 0 ? "" : ", ").append(session.catalog.itemLabel(String.valueOf(o), session.lang()));
        }
        return sb.length() == 0 ? tr("none") : sb.toString();
    }

    /**
     * Ordered list settings (tabs, menu items, header buttons, hidden rows): up/down to reorder, ✕ to remove, + to add from the
     * allowed items. Every change goes through the draft, so the rule's own limits (minimum/maximum count, allowed items) apply.
     */
    /**
     * The bottom bar's tabs: each has its own name and the screen it opens. Up to six are drawn in the bar; with
     * more, the first five are drawn and the rest sit behind a "More" tab.
     */
    private void tabsDialog(Catalog.Entry e, Rule rule, String label) {
        Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), 0);
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(context).setTitle(label).setView(sv)
                .setPositiveButton(tr("done"), (d, w) -> changed(true)).setOnCancelListener(d -> changed(true)).create();
        final Runnable[] fill = new Runnable[1];
        // the tabs being edited; written to the draft after every valid change
        final java.util.ArrayList<CustomTabs.Tab> tabs = new java.util.ArrayList<>(
                session.raw(e.path) instanceof List ? CustomTabs.parse(session.raw(e.path)) : CustomTabs.defaults());
        final Runnable save = () -> {
            report(session.setValue(e.path, CustomTabs.toJson(tabs), true));
            preview.invalidate();
            refreshToolbar();
            scheduleLive();
        };
        fill[0] = () -> {
            box.removeAllViews();
            box.addView(text(context, tabs.size() > CustomTabs.BAR_MAX ? tr("tabsMore") : tr("tabsHint"), 12, false));
            for (int i = 0; i < tabs.size(); i++) {
                final int at = i;
                final CustomTabs.Tab tab = tabs.get(i);
                LinearLayout line = new LinearLayout(context);
                line.setGravity(Gravity.CENTER_VERTICAL);
                final android.widget.EditText name = new android.widget.EditText(context);
                name.setText(tab.label);
                name.setSingleLine(true);
                name.setTextSize(15);
                name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(CustomTabs.LABEL_MAX * 2)});
                name.addTextChangedListener(new android.text.TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
                    @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
                    @Override public void afterTextChanged(android.text.Editable ed) {
                        String t = ed.toString().trim();
                        if (CustomTabs.labelOk(t) && !t.equals(tabs.get(at).label)) {
                            tabs.set(at, tabs.get(at).withLabel(t));
                            save.run();
                        }
                    }
                });
                line.addView(name, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
                TextView target = text(context, CustomTabs.defaultLabel(tab.target) + " \u25be", 13, true);
                target.setTextColor(KuroSkinManager.get().appliedAccent());
                target.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
                target.setOnClickListener(v -> {
                    final java.util.ArrayList<String> free = new java.util.ArrayList<>();
                    for (String t : CustomTabs.TARGETS) {
                        boolean used = false;
                        for (CustomTabs.Tab other : tabs) {
                            used |= other.target.equals(t) && !t.equals(tabs.get(at).target);
                        }
                        if (!used) free.add(t);
                    }
                    String[] names = new String[free.size()];
                    for (int k = 0; k < names.length; k++) names[k] = CustomTabs.defaultLabel(free.get(k));
                    new AlertDialog.Builder(getParentActivity()).setTitle(tr("tabsScreen")).setItems(names, (d2, k) -> {
                        tabs.set(at, new CustomTabs.Tab(tabs.get(at).label, free.get(k))); // a new screen starts on its own icon
                        save.run();
                        fill[0].run();
                    }).show();
                });
                line.addView(target);
                if (!tab.isPage()) { // the four swipeable pages keep the app's own animated icons
                    TextView icon = text(context, "\u25c9 \u25be", 13, true);
                    icon.setTextColor(KuroSkinManager.get().appliedAccent());
                    icon.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
                    icon.setOnClickListener(v -> {
                        final java.util.ArrayList<String> keys = new java.util.ArrayList<>();
                        keys.add(null);
                        keys.addAll(CustomTabs.ICONS);
                        String[] names = new String[keys.size()];
                        for (int k = 0; k < names.length; k++) {
                            String key = keys.get(k) == null ? CustomTabs.defaultIcon(tabs.get(at).target) : keys.get(k);
                            names[k] = (keys.get(k) == null ? tr("tabsIconDefault") + " (" + key + ")" : key)
                                    + (java.util.Objects.equals(keys.get(k), tabs.get(at).icon) ? "  \u2713" : "");
                        }
                        new AlertDialog.Builder(getParentActivity()).setTitle(tr("tabsIcon")).setItems(names, (d2, k) -> {
                            tabs.set(at, tabs.get(at).withIcon(keys.get(k)));
                            save.run();
                            fill[0].run();
                        }).show();
                    });
                    line.addView(icon);
                }
                for (String[] a : new String[][]{{"\u25b2", "up"}, {"\u25bc", "down"}, {"\u2715", "del"}}) {
                    TextView b = text(context, a[0], 18, true);
                    b.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
                    b.setOnClickListener(v -> {
                        if ("up".equals(a[1]) && at > 0) {
                            java.util.Collections.swap(tabs, at, at - 1);
                        } else if ("down".equals(a[1]) && at < tabs.size() - 1) {
                            java.util.Collections.swap(tabs, at, at + 1);
                        } else if ("del".equals(a[1])) {
                            if (tabs.size() <= CustomTabs.MIN || "chats".equals(tabs.get(at).target)) {
                                report(tr("tabsKeep"));
                                return;
                            }
                            tabs.remove(at);
                        } else {
                            return;
                        }
                        save.run();
                        fill[0].run();
                    });
                    line.addView(b);
                }
                box.addView(line);
            }
            if (tabs.size() < CustomTabs.MAX) {
                TextView add = text(context, "\uff0b " + tr("tabsAdd"), 14, true);
                add.setTextColor(KuroSkinManager.get().appliedAccent());
                add.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(8));
                add.setOnClickListener(v -> {
                    java.util.ArrayList<String> free = new java.util.ArrayList<>();
                    for (String t : CustomTabs.TARGETS) {
                        boolean used = false;
                        for (CustomTabs.Tab other : tabs) used |= other.target.equals(t);
                        if (!used) free.add(t);
                    }
                    if (free.isEmpty()) return;
                    String[] names = new String[free.size()];
                    for (int k = 0; k < names.length; k++) names[k] = CustomTabs.defaultLabel(free.get(k));
                    new AlertDialog.Builder(getParentActivity()).setTitle(tr("tabsScreen")).setItems(names, (d2, k) -> {
                        tabs.add(new CustomTabs.Tab(CustomTabs.defaultLabel(free.get(k)), free.get(k)));
                        save.run();
                        fill[0].run();
                    }).show();
                });
                box.addView(add);
            }
            TextView back = text(context, tr("reset"), 13, true);
            back.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(8));
            back.setOnClickListener(v -> {
                report(session.unsetValue(e.path));
                tabs.clear();
                tabs.addAll(CustomTabs.defaults());
                fill[0].run();
                preview.invalidate();
                refreshToolbar();
                scheduleLive();
            });
            box.addView(back);
        };
        fill[0].run();
        dialog.show();
    }

    private void listDialog(Catalog.Entry e, Rule rule, String label) {
        Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), 0);
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(context).setTitle(label).setView(sv)
                .setPositiveButton(tr("done"), (d, w) -> changed(true)).setOnCancelListener(d -> changed(true)).create();
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            if (!(session.active().get(session.writePath(e.path)) instanceof List)) { // not customised yet: first change writes the defaults
                TextView first = text(context, tr("customize"), 14, true);
                first.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
                first.setOnClickListener(v -> {
                    report(session.setValue(e.path, new java.util.ArrayList<Object>(session.listOrDefault(e.path))));
                    fill[0].run();
                    preview.invalidate();
                });
                box.addView(first);
                return;
            }
            final List<String> items = session.listOrDefault(e.path);
            for (int i = 0; i < items.size(); i++) {
                final int at = i;
                LinearLayout line = new LinearLayout(context);
                line.setGravity(Gravity.CENTER_VERTICAL);
                TextView name = text(context, session.catalog.itemLabel(items.get(i), session.lang()), 15, false);
                name.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
                line.addView(name, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
                for (String[] a : new String[][]{{"▲", "up"}, {"▼", "down"}, {"✕", "del"}}) {
                    TextView b = text(context, a[0], 18, true);
                    b.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
                    b.setOnClickListener(v -> {
                        String err = "up".equals(a[1]) ? (at > 0 ? session.active().listMove(e.path, at, at - 1) : null)
                                : "down".equals(a[1]) ? (at < items.size() - 1 ? session.active().listMove(e.path, at, at + 1) : null)
                                : session.active().listRemove(e.path, items.get(at));
                        report(err);
                        fill[0].run();
                        preview.invalidate();
                        refreshToolbar();
                        scheduleLive();
                    });
                    line.addView(b);
                }
                box.addView(line);
            }
            for (String opt : session.listAvailable(e.path)) {
                TextView add = text(context, "＋ " + session.catalog.itemLabel(opt, session.lang()), 14, false);
                add.setTextColor(KuroSkinManager.get().appliedAccent());
                add.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
                add.setOnClickListener(v -> {
                    report(session.active().listAdd(e.path, opt, session.listOrDefault(e.path).size()));
                    if ("layout.bottomTabs.items".equals(e.path)) {
                        // the real bar has one slot for Profile or Unread, not both
                        String other = "unread".equals(opt) ? "profile" : "profile".equals(opt) ? "unread" : null;
                        if (other != null && session.listOrDefault(e.path).contains(other)) {
                            session.active().listRemove(e.path, other);
                        }
                    }
                    fill[0].run();
                    preview.invalidate();
                    refreshToolbar();
                    scheduleLive();
                });
                box.addView(add);
            }
            TextView back = text(context, tr("reset"), 13, true);
            back.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(8));
            back.setOnClickListener(v -> {
                report(session.unsetValue(e.path));
                fill[0].run();
                preview.invalidate();
                refreshToolbar();
                scheduleLive();
            });
            box.addView(back);
        };
        fill[0].run();
        dialog.show();
    }

    private String lookName() {
        if (session.onBase()) {
            return tr("look.base");
        }
        StyleSet.Style s = session.styles.style(session.styleId());
        if (s == null) {
            return tr("look.base");
        }
        StyleSet.Way w = session.wayId() == null ? null : session.styles.way(s.id, session.wayId());
        return w == null ? s.name : s.name + " / " + w.name;
    }

    /** Plain words for a few values whose stored name says little (the stored value does not change). */
    private static String optionLabel(String path, String value) {
        if ("layout.bottomTabs.style".equals(path)) {
            return "glass".equals(value) ? "Floating" : "flat".equals(value) ? "Attached to the bottom" : value;
        }
        return value;
    }

    private static String[] optionLabels(String path, List<String> opts) {
        String[] out = new String[opts.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = optionLabel(path, opts.get(i));
        }
        return out;
    }

    /**
     * Styles and colourways: the theme's own file is the base look; a style changes parts of it (shapes, layout…), a colourway
     * changes a style's colours. Choosing one makes every edit go to that look only; everything else is inherited.
     */
    private void lookDialog() {
        Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), 0);
        ScrollView sv = new ScrollView(context);
        sv.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(context).setTitle(tr("look")).setView(sv)
                .setPositiveButton(tr("done"), null).create();
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            addLookRow(box, tr("look.base"), null, null, dialog, fill);
            for (StyleSet.Style s : session.styles.styles()) {
                addLookRow(box, "◆ " + s.name, s.id, null, dialog, fill);
                for (StyleSet.Way w : s.ways) {
                    addLookRow(box, "      ● " + w.name, s.id, w.id, dialog, fill);
                }
                TextView addWay = text(context, "      ＋ " + tr("look.newWay"), 13, false);
                addWay.setTextColor(KuroSkinManager.get().appliedAccent());
                addWay.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
                addWay.setOnClickListener(v -> askName(tr("look.newWay"), "", n -> {
                    String id = session.styles.addColorway(s.id, n);
                    if (id == null) {
                        report(tr("look.limit"));
                    } else {
                        session.setTarget(s.id, id);
                        changed(true);
                        refreshAll();
                    }
                    fill[0].run();
                }));
                box.addView(addWay);
            }
            TextView add = text(context, "＋ " + tr("look.newStyle"), 14, true);
            add.setTextColor(KuroSkinManager.get().appliedAccent());
            add.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(8));
            add.setOnClickListener(v -> askName(tr("look.newStyle"), "", n -> {
                String id = session.styles.addStyle(n);
                if (id == null) {
                    report(tr("look.limit"));
                } else {
                    session.setTarget(id, null);
                    changed(true);
                    refreshAll();
                }
                fill[0].run();
            }));
            box.addView(add);
        };
        fill[0].run();
        dialog.show();
    }

    private void addLookRow(LinearLayout box, String label, String sid, String wid, AlertDialog dialog, Runnable[] fill) {
        Context context = box.getContext();
        LinearLayout line = new LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        boolean current = java.util.Objects.equals(sid, session.styleId()) && java.util.Objects.equals(wid, session.wayId());
        TextView name = text(context, (current ? "✓ " : "") + label, 15, current);
        name.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        name.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
        name.setOnClickListener(v -> {
            session.setTarget(sid, wid);
            dialog.dismiss();
            changed(true);
            refreshAll();
            scheduleLive();
        });
        line.addView(name, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        if (sid != null) {
            TextView ren = text(context, "✎", 18, true);
            ren.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
            ren.setOnClickListener(v -> askName(tr("name"), label.replace("◆ ", "").replace("      ● ", ""), n -> {
                session.styles.rename(sid, wid, n);
                changed(true);
                fill[0].run();
            }));
            TextView del = text(context, "✕", 18, true);
            del.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(4), 0);
            del.setOnClickListener(v -> {
                if (java.util.Objects.equals(sid, session.styleId())) {
                    session.setTarget(null, null);
                }
                session.styles.remove(sid, wid);
                changed(true);
                refreshAll();
                fill[0].run();
            });
            line.addView(ren);
            line.addView(del);
        }
        box.addView(line);
    }

    private interface NameCallback {
        void got(String name);
    }

    private void askName(String title, String initial, NameCallback cb) {
        final android.widget.EditText input = new android.widget.EditText(getParentActivity());
        input.setText(initial);
        input.setSingleLine(true);
        new AlertDialog.Builder(getParentActivity()).setTitle(title).setView(input)
                .setPositiveButton(tr("done"), (d, w) -> cb.got(input.getText().toString().trim()))
                .setNegativeButton(tr("cancel"), null).show();
    }

    // ------------------------------------------------------------------ colour dialog

    private void colorDialog(Catalog.Entry e, Rule rule, String label) {
        Context context = getParentActivity();
        int start = session.color(e.path, rule.kind == Rule.Kind.ARGB ? 0x80000000 : 0xFF3390EC);
        final int[] argb = {start};
        final boolean[] first = {true};
        final boolean[] edited = {false};
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(12), AndroidUtilities.dp(20), 0);
        final View swatch = new View(context);
        box.addView(swatch, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 0, 0, 8));
        final TextView hex = text(context, "", 14, true);
        box.addView(hex);
        // contrast against the colour it is read on: recalculated on every change, only ever a warning
        final TextView warn = text(context, "", 12, true);
        warn.setTextColor(0xFFB26A00);
        box.addView(warn);
        final SeekBar[] bars = new SeekBar[4]; // only the alpha one (index 3) exists, and only for colours that may be see-through
        final Runnable[] sync = new Runnable[1];
        // twelve ready colours instead of three sliders: tap one, or type a code below
        final int[] palette = {0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00897B, 0xFF1E88E5,
                0xFF3949AB, 0xFF8E24AA, 0xFFD81B60, 0xFF757575, 0xFF000000, 0xFFFFFFFF};
        final View[] dots = new View[palette.length];
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER);
            for (int col = 0; col < 6; col++) {
                final int idx = row * 6 + col;
                View dot = new View(context);
                dots[idx] = dot;
                dot.setOnClickListener(v -> {
                    int a = rule.kind == Rule.Kind.ARGB ? Color.alpha(argb[0]) : 0xFF;
                    argb[0] = Color.argb(a, Color.red(palette[idx]), Color.green(palette[idx]), Color.blue(palette[idx]));
                    String err = session.setColor(e.path, argb[0], true);
                    edited[0] = true;
                    if (err == null) {
                        scheduleLive();
                    }
                    sync[0].run();
                    preview.invalidate();
                });
                line.addView(dot, LayoutHelper.createLinear(36, 36, 0f, 3, 3, 3, 3));
            }
            box.addView(line, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 4));
        }
        if (rule.kind == Rule.Kind.ARGB) {
            LinearLayout line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(text(context, "A", 13, true), LayoutHelper.createLinear(20, LayoutHelper.WRAP_CONTENT));
            SeekBar sb = new SeekBar(context);
            sb.setMax(255);
            bars[3] = sb;
            line.addView(sb, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
            box.addView(line);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                    if (!fromUser) {
                        return;
                    }
                    argb[0] = Color.argb(v, Color.red(argb[0]), Color.green(argb[0]), Color.blue(argb[0]));
                    String err = session.setColor(e.path, argb[0], !first[0]);
                    first[0] = false;
                    edited[0] = true;
                    if (err == null) {
                        scheduleLive();
                    }
                    sync[0].run();
                    preview.invalidate();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                    first[0] = true; // the next drag is its own undo step
                }
            });
        }
        sync[0] = () -> {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(AndroidUtilities.dp(8));
            d.setColor(argb[0]);
            d.setStroke(AndroidUtilities.dp(1), 0x55888888);
            swatch.setBackground(d);
            hex.setText(ColorCodec.format(argb[0], rule.kind));
            List<EditorSession.Readability> low = session.readabilityFor(e.path);
            if (low.isEmpty()) {
                warn.setVisibility(View.GONE);
            } else {
                EditorSession.Readability w = low.get(0);
                String other = w.textPath.equals(e.path) ? w.backgroundPath : w.textPath;
                warn.setText("\u26A0 " + tr("contrastLow") + " " + Contrast.format(w.ratio) + " (min " + Contrast.format(w.minimum)
                        + ") \u2014 " + (session.catalog.entry(other) != null ? session.catalog.entry(other).label.get(session.lang(), other) : other));
                warn.setVisibility(View.VISIBLE);
            }
            if (bars[3] != null) {
                bars[3].setProgress(Color.alpha(argb[0]));
            }
            for (int i = 0; i < dots.length; i++) {
                boolean on = (argb[0] & 0xFFFFFF) == (palette[i] & 0xFFFFFF);
                GradientDrawable dd = new GradientDrawable();
                dd.setShape(GradientDrawable.OVAL);
                dd.setColor(palette[i]);
                dd.setStroke(AndroidUtilities.dp(on ? 3 : 1), on ? 0xFF3390EC : 0x55888888);
                dots[i].setBackground(dd);
            }
        };
        sync[0].run();
        final android.widget.EditText hexInput = new android.widget.EditText(context);
        hexInput.setHint("#RRGGBB  /  #RRGGBBAA");
        hexInput.setSingleLine(true);
        hexInput.setTextSize(14);
        hexInput.setText(ColorCodec.format(argb[0], rule.kind));
        final boolean[] syncing = {false};
        final Runnable applyTyped = () -> {
            if (syncing[0]) {
                return;
            }
            String t = hexInput.getText().toString().trim();
            if (!t.startsWith("#")) {
                t = "#" + t; // the # is optional when typing
            }
            int c = ColorCodec.parse(t, rule.kind);
            if (c != 0 && c != argb[0]) {
                argb[0] = c;
                report(session.setColor(e.path, c, !first[0]));
                first[0] = false;
                edited[0] = true;
                scheduleLive();
                final Runnable s2 = sync[0];
                syncing[0] = true;
                try {
                    s2.run();
                } finally {
                    syncing[0] = false;
                }
                preview.invalidate();
            }
        };
        hexInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence cs, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable ed) {
                applyTyped.run(); // a valid code applies as soon as it is complete
            }
        });
        hexInput.setOnEditorActionListener((tv, action, ev) -> {
            applyTyped.run();
            return false;
        });
        box.addView(hexInput);
        final Runnable prevSync = sync[0];
        sync[0] = () -> {
            prevSync.run();
            if (!syncing[0]) {
                syncing[0] = true;
                String f = ColorCodec.format(argb[0], rule.kind);
                if (!f.equalsIgnoreCase(hexInput.getText().toString().trim())) {
                    hexInput.setText(f);
                }
                syncing[0] = false;
            }
        };
        final AlertDialog.Builder dlg = new AlertDialog.Builder(context).setTitle(label).setView(box)
                .setPositiveButton(tr("done"), (d, w) -> changed(true))
                .setNegativeButton(tr("cancel"), (d, w) -> {
                    if (edited[0]) {
                        session.draft.undo(); // a whole drag is one step; a typed value is one step
                    }
                    changed(true);
                })
                .setOnCancelListener(d -> changed(true));
        // back to what the theme gives without this override
        dlg.setNeutralButton("\u21BA  " + tr("reset"), (d, w) -> {
            report(session.unsetValue(e.path));
            changed(true);
        });
        dlg.show();
    }

    // ------------------------------------------------------------------ change handling

    private void report(String refusal) {
        if (refusal != null && getParentActivity() != null) {
            Toast.makeText(getParentActivity(), tr("refused") + refusal, Toast.LENGTH_SHORT).show();
        }
    }

    private Runnable pickerRefresh; // redraws the open picker so the chosen option is marked at once

    private void changed(boolean rebuildPanel) {
        if (pickerRefresh != null) {
            pickerRefresh.run();
        }
        refreshToolbar();
        refreshPanel();
        syncStatusBar();
        preview.invalidate();
        scheduleLive();
        AndroidUtilities.cancelRunOnUIThread(autosave);
        AndroidUtilities.runOnUIThread(autosave, 800);
    }

    private void saveDraft() {
        try {
            if (session != null && editing == null && session.isDirty()) { // only a new theme has a draft; a published one is saved by publishing
                prefs().edit().putString(KEY_DRAFT, session.draft.toJson()).putString(KEY_STYLES, session.styles.toJson()).apply();
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private void startOver() {
        new AlertDialog.Builder(getParentActivity()).setMessage(tr("startOver") + "?")
                .setPositiveButton(tr("done"), (d, w) -> {
                    prefs().edit().remove(KEY_DRAFT).remove(KEY_STYLES).apply();
                    endLive();
                    inspecting = false;
                    globalPanel = false;
                    session = new EditorSession(session.rules, session.catalog, ThemeDraft.fromJson(TEMPLATE, session.rules));
                    preview.setSession(session);
                    applySheet(false);
                    refreshAll();
                }).setNegativeButton(tr("cancel"), null).show();
    }

    // ------------------------------------------------------------------ real-app preview (always temporary)

    /** The phone shows the app's own screen wherever one can be hosted, unless the drawn preview was chosen or this scene failed. */
    private boolean wantNative() {
        return RealScreenHost.supports(session.scene()) && !session.scene().equals(failedScene) && getParentActivity() != null;
    }

    /**
     * Single place that decides what the phone shows. The preview (skin + layout, memory only) is on exactly while the real
     * screen is hosted, so nothing outside the Studio keeps the draft's look when it is not needed.
     */
    private void syncReal() {
        if (screenClip == null || session == null) {
            return;
        }
        if (failedScene != null && !failedScene.equals(session.scene())) {
            failedScene = null; // another scene gets its own chance at the real screen
        }
        boolean want = wantNative();
        if (want && !live) {
            live = true;
            pushLive();
            want = wantNative(); // a preview that could not be shown marks this scene as failed
        }
        if (!want) {
            endLive();
        }
        if (!want || (realHost != null && !session.scene().equals(realScene))) {
            dropReal();
        }
        if (want && realHost == null) {
            try {
                realHost = new RealScreenHost(getParentActivity(), session.scene());
                realScene = session.scene();
                screenClip.addView(realHost, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                final RealScreenHost host = realHost;
                syncStatusBar();
                guard.setHostRefresher(() -> {
                    host.refresh();
                    syncStatusBar();
                    host.post(this::relocateNative);
                });
                nativeLayer = new NativeSelectionLayer(getParentActivity());
                screenClip.addView(nativeLayer, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                nativeLayer.attachTo(host);
                host.setTapListener(this::onNativeTap);
            } catch (Throwable t) {
                dropReal();
                failedScene = session.scene();
                endLive();
                Toast.makeText(getParentActivity(), "Real screen preview isn't available here.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * The status bar of the phone follows the draft: components.statusBar.background (else the top bar's colour, which is what
     * runs under the status bar in the app) and components.statusBar.iconAppearance (else light or dark by what reads on it).
     */
    private void syncStatusBar() {
        if (realHost == null || session == null) {
            return;
        }
        int bar = session.color("components.statusBar.background", org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_actionBarDefault));
        Object icons = session.raw("components.statusBar.iconAppearance");
        boolean light = icons instanceof String ? "light".equals(icons) : StudioModel.suggestText(bar) == 0xFFFFFFFF;
        realHost.applyStatusBar(bar, light);
    }

    /** A tap on the real screen: the registry says which component it was, and the inspector opens on it like on the drawn phone. */
    private void onNativeTap(float x, float y) {
        if (realHost == null || nativeLayer == null) {
            return;
        }
        NativeSelectionLayer.Pick pick = NativeSelectionLayer.pick(session.scene(), realHost, x, y);
        String id = pick.zone.id;
        if (!session.catalog.hasComponent(id)) {
            id = tw.kurocore.kurogram.skin.editor.ComponentRegistry.FALLBACK;
        }
        nativeLayer.select(pick, session.catalog.componentLabel(id, session.lang()));
        onPicked(id);
    }

    /** After the real screen was rebuilt (an edit) or another part was chosen from the list: draw the outline on the same component again. */
    private void relocateNative() {
        if (nativeLayer == null || !inspecting || globalPanel || session.selected() == null) {
            return;
        }
        String id = session.selected();
        nativeLayer.locate(session.scene(), id, session.catalog.componentLabel(id, session.lang()));
    }

    private void dropReal() {
        guard.setHostRefresher(null);
        if (nativeLayer != null) {
            nativeLayer.detach();
            screenClip.removeView(nativeLayer);
            nativeLayer = null;
        }
        if (realHost != null) {
            realHost.setTapListener(null);
            screenClip.removeView(realHost);
            realHost.release();
            realHost = null;
            realScene = null;
        }
    }

    private void scheduleLive() {
        if (live) {
            AndroidUtilities.cancelRunOnUIThread(livePush);
            AndroidUtilities.runOnUIThread(livePush, 300);
        }
    }

    private final Runnable livePush = () -> {
        pushLive();
        if (!live) {
            syncReal(); // the push failed: the phone falls back to the drawn picture
            refreshToolbar();
        }
    };

    private void pushLive() {
        if (!live) {
            return;
        }
        String err = guard.show(session.effectiveJson(), session.night());
        if (err != null) {
            live = false;
            failedScene = session.scene(); // never leave a half-shown preview or a dead page: this scene is drawn instead
            if (getParentActivity() != null) {
                Toast.makeText(getParentActivity(), tr("invalid") + err, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void endLive() {
        live = false;
        AndroidUtilities.cancelRunOnUIThread(livePush);
        guard.end();
    }

    // ------------------------------------------------------------------ leave / use / publish

    private void confirmLeave() {
        if (!session.isDirty() || getParentActivity() == null) {
            finishFragment();
            return;
        }
        new AlertDialog.Builder(getParentActivity()).setMessage(tr("exit"))
                .setPositiveButton(tr("leave"), (d, w) -> {
                    endLive();
                    finishFragment();
                }).setNegativeButton(tr("stay"), null).show();
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (invoked && session != null && session.isDirty() && getParentActivity() != null) {
            confirmLeave();
            return false;
        }
        return super.onBackPressed(invoked);
    }

    /** The engine's own parser has the last word. Returns the JSON, or null after telling the person why not. */
    private String validated(String json, String what) {
        try {
            SkinSpec.parse(json);
            return json;
        } catch (IllegalArgumentException e) {
            Toast.makeText(getParentActivity(), tr("invalid") + (what == null ? "" : what + ": ") + e.getMessage(), Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private void useOnPhone() {
        final String json = validated(session.effectiveJson(), null);
        if (json == null) {
            return;
        }
        new AlertDialog.Builder(getParentActivity()).setMessage(tr("useConfirm"))
                .setPositiveButton(tr("done"), (d, w) -> {
                    endLive();
                    try {
                        KuroSkinManager.get().apply(json);
                        Toast.makeText(getParentActivity(), tr("applied"), Toast.LENGTH_SHORT).show();
                    } catch (RuntimeException e) {
                        Toast.makeText(getParentActivity(), tr("invalid") + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton(tr("cancel"), null).show();
    }

    private void next() {
        // the store wants one complete document: anything the draft leaves unset is filled in from its own colours
        final String json = validated(Json.writePretty(SkinCompleter.complete(Json.parseObject(session.draft.toJson()))), null);
        if (json == null) {
            return;
        }
        // every style and colourway must also make a valid skin on its own (the store checks the same on upload)
        for (StyleSet.Style s : session.styles.styles()) {
            if (validated(session.mergedJson(s.id, null), s.name) == null) {
                return;
            }
            for (StyleSet.Way w : s.ways) {
                if (validated(session.mergedJson(s.id, w.id), s.name + " / " + w.name) == null) {
                    return;
                }
            }
        }
        if (ThemePublisher.nameOf(json).isEmpty()) {
            session.select("global");
            refreshAll();
            Toast.makeText(getParentActivity(), tr("needName"), Toast.LENGTH_LONG).show();
            return;
        }
        endLive();
        session.refreshSwatches();
        saveDraft();
        final String stylesJson = !session.styles.isEmpty() || session.styles.isDirty() ? session.styles.toJson() : null;
        final String finalJson = json;
        new AlertDialog.Builder(getParentActivity())
                .setTitle(ThemePublisher.nameOf(json))
                .setMessage(tr(editing == null ? "publishAsk" : "updateAsk"))
                .setPositiveButton(tr(editing == null ? "publish" : "update"), (d, w) -> publish(finalJson, stylesJson))
                .setNegativeButton(tr("cancel"), null).show();
    }

    private AlertDialog busyDialog(String message) {
        AlertDialog dlg = new AlertDialog.Builder(getParentActivity()).setMessage(message).setCancelable(false).create();
        dlg.show();
        return dlg;
    }

    private void publish(String json, String stylesJson) {
        if (publishing) {
            return;
        }
        publishing = true;
        final AlertDialog dlg = busyDialog(tr("publishing"));
        ThemePublisher.publish(currentAccount, editing, json, stylesJson, new ThemePublisher.Callback() {
            @Override
            public void done(String warning) {
                publishing = false;
                dlg.dismiss();
                if (fragmentView == null) {
                    return;
                }
                if (warning != null) {
                    Toast.makeText(getParentActivity(), tr("stylesWarn") + warning, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(getParentActivity(), tr("published"), Toast.LENGTH_SHORT).show();
                }
                if (editing == null) {
                    prefs().edit().remove(KEY_DRAFT).remove(KEY_STYLES).apply(); // it is in the store now; the next new theme starts fresh
                }
                finishFragment();
            }

            @Override
            public void failed(String message) {
                publishing = false;
                dlg.dismiss();
                if (fragmentView != null) {
                    Toast.makeText(getParentActivity(), message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void removeFromStore() {
        new AlertDialog.Builder(getParentActivity()).setTitle(tr("removeStore")).setMessage(tr("removeAsk"))
                .setPositiveButton(tr("done"), (d, w) -> {
                    final AlertDialog dlg = busyDialog(tr("publishing"));
                    ThemePublisher.remove(currentAccount, editing, new ThemePublisher.Callback() {
                        @Override
                        public void done(String warning) {
                            dlg.dismiss();
                            if (fragmentView != null) {
                                Toast.makeText(getParentActivity(), tr("removed"), Toast.LENGTH_SHORT).show();
                                finishFragment();
                            }
                        }

                        @Override
                        public void failed(String message) {
                            dlg.dismiss();
                            if (fragmentView != null) {
                                Toast.makeText(getParentActivity(), message, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                }).setNegativeButton(tr("cancel"), null).show();
    }
}
