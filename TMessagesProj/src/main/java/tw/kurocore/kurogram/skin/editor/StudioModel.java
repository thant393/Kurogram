package tw.kurocore.kurogram.skin.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Theme Studio's logic that has no Android in it, so it is tested on a plain JVM: which inspector section a setting belongs
 * to, the layer tree of a screen, resetting one component, copying and pasting a style, and finding the component that owns a
 * readability warning. Everything works on the existing draft through {@link EditorSession}; nothing here writes JSON itself.
 */
public final class StudioModel {
    private StudioModel() {
    }

    public enum Section {
        APPEARANCE, LAYOUT, TYPOGRAPHY, ADVANCED
    }

    /** Words of the section tabs live in {@link BuilderText} as "section.*". */
    public static String sectionKey(Section s) {
        return "section." + s.name().toLowerCase(java.util.Locale.US);
    }

    /**
     * Colours, gradients, shadows and see-through values are Appearance; sizes, spacing, shapes and ordered lists are Layout;
     * font settings are Typography; everything else (switches, modes, animations, assets) is Advanced.
     */
    public static Section sectionOf(Catalog.Entry e, Rule rule) {
        String p = e.path.toLowerCase(java.util.Locale.US);
        if (p.contains("typography") || p.contains("font") || p.contains("textsize") || p.contains("linespacing")
                || p.contains("letterspacing") || p.contains("textalign") || p.contains("bold") || e.group.equals("typography")) {
            return Section.TYPOGRAPHY;
        }
        if (rule == null) {
            return Section.ADVANCED;
        }
        switch (rule.kind) {
            case COLOR:
            case ARGB:
                return Section.APPEARANCE;
            case LIST:
                return Section.LAYOUT;
            case INT:
            case FLOAT:
                if (p.contains("blur") || p.contains("opacity") || p.contains("alpha") || p.contains("elevation") || p.contains("shadow")
                        || p.contains("stroke") || p.contains("border") || e.group.equals("elevation") || e.group.equals("gradient")) {
                    return Section.APPEARANCE;
                }
                return Section.LAYOUT;
            default:
                if (e.group.equals("gradient") || e.group.equals("elevation") || e.group.equals("colors")) {
                    return Section.APPEARANCE;
                }
                if (e.group.startsWith("layout.") || e.group.equals("shapes") || e.group.equals("spacing")) {
                    return Section.LAYOUT;
                }
                return Section.ADVANCED;
        }
    }

    /** The four blocks (Surfaces, Texts, Icons, Options) the whole-app colours are shown in, in order (catalog groups). */
    public static final String[] COLOR_BLOCKS = {"colors.surfaces", "colors.text", "colors.icons", "colors.options"};

    /** Whether a setting belongs to one of the whole-app colour blocks. */
    public static boolean isColorBlock(Catalog.Entry e) {
        return java.util.Arrays.asList(COLOR_BLOCKS).contains(e.group);
    }

    /** The entries of one block, in the order the catalog sets for it (entries it does not name come last). */
    public static List<Catalog.Entry> blockEntries(Catalog cat, List<Catalog.Entry> all, String block) {
        final List<String> order = cat.groupOrder(block);
        List<Catalog.Entry> out = new ArrayList<>();
        for (Catalog.Entry e : all) {
            if (block.equals(e.group)) {
                out.add(e);
            }
        }
        java.util.Collections.sort(out, (a, b) -> {
            int ia = order.indexOf(a.path), ib = order.indexOf(b.path);
            return Integer.compare(ia < 0 ? Integer.MAX_VALUE : ia, ib < 0 ? Integer.MAX_VALUE : ib);
        });
        return out;
    }

    /**
     * The Switch colours are four settings but two things to a person: the switch when it is on and when it is off. This only
     * groups them for display: each stays its own setting. Returns the partner of a switch track (its thumb), or null.
     */
    public static String switchThumbOf(String path) {
        if ("components.switch.trackOn".equals(path)) {
            return "components.switch.thumbOn";
        }
        if ("components.switch.trackOff".equals(path)) {
            return "components.switch.thumbOff";
        }
        return null;
    }

    /** Whether a setting is a switch thumb, shown inside its Switch (On/Off) control instead of by itself. */
    public static boolean isSwitchThumb(String path) {
        return "components.switch.thumbOn".equals(path) || "components.switch.thumbOff".equals(path);
    }

    /** What a part is made of decides which settings make sense for it: an icon has no font, an avatar has no text weight. */
    public enum Kind {
        TEXT, ICON, AVATAR, BADGE, CONTAINER
    }

    public static Kind kindOf(String component) {
        String c = component == null ? "" : component.toLowerCase(java.util.Locale.US);
        String last = c.substring(c.lastIndexOf('.') + 1);
        if (last.contains("badge")) {
            return Kind.BADGE;
        }
        if (last.contains("avatar") || last.contains("storycreate") || last.contains("ring")) {
            return Kind.AVATAR;
        }
        if (last.equals("pin") || last.equals("mute") || last.equals("checks") || last.equals("onlinedot") || last.equals("camera")
                || last.contains("icon") || last.equals("fab")) {
            return Kind.ICON;
        }
        if (last.equals("title") || last.equals("preview") || last.equals("time") || last.contains("label") || last.equals("subtitle")
                || last.equals("name") || last.equals("text") || last.equals("hint")) {
            return Kind.TEXT;
        }
        return Kind.CONTAINER;
    }

    /** Whether a setting is shown for a part of that kind (icons and avatars never get font settings). */
    public static boolean allowed(Kind kind, Catalog.Entry e, Rule rule) {
        if (kind == Kind.ICON || kind == Kind.AVATAR) {
            return sectionOf(e, rule) != Section.TYPOGRAPHY;
        }
        return true;
    }

    /** The sections that have something to show, in tab order. */
    public static List<Section> sectionsOf(EditorSession s, List<Catalog.Entry> entries) {
        Set<Section> found = new LinkedHashSet<>();
        for (Catalog.Entry e : entries) {
            RuleSet.Ref ref = s.rules.find(e.path);
            found.add(sectionOf(e, ref == null ? null : ref.rule));
        }
        List<Section> out = new ArrayList<>();
        for (Section k : Section.values()) {
            if (found.contains(k)) {
                out.add(k);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ layers

    public static final class Node {
        public final String id;
        public final List<Node> kids = new ArrayList<>();
        public boolean editable;

        Node(String id) {
            this.id = id;
        }
    }

    /**
     * The layer tree of a screen from the components its preview shows (their stable ids). A dotted id ("chatRow.avatar") is the
     * child of the nearest shown ancestor; everything else hangs under the screen background. A layer is editable when it has at
     * least one setting in the current mode; the others are listed but cannot be edited.
     */
    public static Node layers(EditorSession s, List<String> shown) {
        Map<String, Node> byId = new LinkedHashMap<>();
        Node root = new Node("screenBackground");
        root.editable = !s.settingsFor("screenBackground").isEmpty();
        byId.put(root.id, root);
        for (String id : shown) {
            if (!byId.containsKey(id)) {
                Node n = new Node(id);
                n.editable = !s.settingsFor(id).isEmpty();
                byId.put(id, n);
            }
        }
        for (Node n : byId.values()) {
            if (n == root) {
                continue;
            }
            Node parent = root;
            String id = n.id;
            int dot;
            while ((dot = id.lastIndexOf('.')) > 0) {
                id = id.substring(0, dot);
                if (byId.containsKey(id)) {
                    parent = byId.get(id);
                    break;
                }
            }
            parent.kids.add(n);
        }
        return root;
    }

    // ------------------------------------------------------------------ reset, copy, paste

    private static List<Catalog.Entry> editable(EditorSession s, String component) {
        List<Catalog.Entry> out = new ArrayList<>();
        for (Catalog.Entry e : s.catalog.forComponent(component)) {
            if (e.phase <= EditorSession.BUILT_PHASE && s.isSupported(e) && s.rules.find(e.path) != null
                    && !"schemaVersion".equals(e.path) && !"schemaMinor".equals(e.path) && !e.group.equals("structure")) {
                out.add(e);
            }
        }
        return out;
    }

    /**
     * Removes the values this component's own settings have in the layer being edited, as one undo step. A setting shared with
     * other components (an accent colour) is shared on purpose: resetting it from here resets it there too, which is why the caller
     * asks first; settings of other components are never touched. Returns how many values were removed.
     */
    public static int resetComponent(final EditorSession s, final String component, final Section only) {
        final int[] n = {0};
        s.active().group(new Runnable() {
            @Override
            public void run() {
                for (Catalog.Entry e : editable(s, component)) {
                    RuleSet.Ref ref = s.rules.find(e.path);
                    if (only != null && sectionOf(e, ref.rule) != only) {
                        continue;
                    }
                    if (s.ownValue(e.path) != null && s.unsetValue(e.path) == null) {
                        n[0]++;
                    }
                }
            }
        });
        return n[0];
    }

    /** Values of this component's settings that are set in the layer being edited, by path. */
    public static Map<String, Object> copyStyle(EditorSession s, String component) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Catalog.Entry e : editable(s, component)) {
            Object v = s.ownValue(e.path);
            if (v != null && !(e.group.startsWith("layout."))) {
                out.put(e.path, v);
            }
        }
        return out;
    }

    /**
     * Applies copied values to another component, but only those settings the target really has; the rule checks of the draft
     * still apply. Returns how many were applied (0 = nothing in common).
     */
    public static int pasteStyle(final EditorSession s, final String component, final Map<String, Object> style) {
        final Set<String> mine = new LinkedHashSet<>();
        for (Catalog.Entry e : editable(s, component)) {
            mine.add(e.path);
        }
        final int[] n = {0};
        s.active().group(new Runnable() {
            @Override
            public void run() {
                for (Map.Entry<String, Object> kv : style.entrySet()) {
                    if (mine.contains(kv.getKey()) && s.setValue(kv.getKey(), kv.getValue()) == null) {
                        n[0]++;
                    }
                }
            }
        });
        return n[0];
    }

    // ------------------------------------------------------------------ warnings

    /** The component whose inspector holds this setting: the first target of its catalog entry, or the whole app. */
    public static String componentOfPath(Catalog c, String path) {
        Catalog.Entry e = c.entry(path);
        return e == null || e.targets.isEmpty() ? "global" : e.targets.get(0);
    }

    /** Black or white text, whichever reads better on this background (a suggestion; the person decides). */
    public static int suggestText(int background) {
        return Contrast.ratio(0xFF000000, background) >= Contrast.ratio(0xFFFFFFFF, background) ? 0xFF000000 : 0xFFFFFFFF;
    }

    /** The order the Chats screen draws its parts in; a hidden part is listed at its place in this order. */
    public static final java.util.List<String> CHATS_ORDER = java.util.Arrays.asList(
            "chatList.header", "chatList.storyRail", "chatList.storyAvatar", "chatList.storyCreate",
            "chatList.search", "chatList.folders", "chatList.archiveRow", "chatList.grid");

    /**
     * Where a hidden part goes in the list of parts on screen: before the first part that is drawn after it, else right after the
     * last part that is drawn before it (so folder tabs hidden never fall to the bottom behind the chat rows), else at the end.
     * A part that is not in CHATS_ORDER (a chat row, say) is skipped over when comparing.
     */
    public static int insertionIndex(java.util.List<String> shown, String id) {
        int rank = CHATS_ORDER.indexOf(id);
        if (rank < 0) {
            for (int i = shown.size() - 1; i >= 0; i--) {
                if (shown.get(i).startsWith("chatRow")) {
                    return i + 1;
                }
            }
            return shown.size();
        }
        for (int i = 0; i < shown.size(); i++) {
            if (CHATS_ORDER.indexOf(shown.get(i)) > rank) {
                return i;
            }
        }
        for (int i = shown.size() - 1; i >= 0; i--) {
            int r = CHATS_ORDER.indexOf(shown.get(i));
            if (r >= 0 && r < rank) {
                return i + 1;
            }
        }
        return shown.size();
    }

    /** {path, off value ("false" for a yes/no rule), kind: b = yes/no, t = text} of the rule that shows or hides a part, else null. */
    private static String[] toggleOf(String id) {
        switch (id) {
            case "chatList.storyRail":
                return new String[]{"layout.chatList.storyRail.enabled", "false", "b"};
            case "chatList.search":
                return new String[]{"layout.chatList.searchBar", "false", "b"};
            case "chatList.folders":
                return new String[]{"layout.chatList.folders.style", "none", "t"};
            // no eye for the archive row: the real chat list does not read chatList.specialRows.archive yet (its scroll code counts the row)
            case "chatRow.mute":
                return new String[]{"layout.chatList.row.badges.mute", "false", "b"};
            case "chatRow.checks":
                return new String[]{"layout.chatList.row.meta.checks", "false", "b"};
            default:
                return null;
        }
    }

    /** Whether the part has its own show/hide rule (it gets an eye in the component list). */
    public static boolean hasToggle(String id) {
        return toggleOf(id) != null;
    }

    /** Whether the draft has this part switched off by its own rule. */
    public static boolean isOff(EditorSession session, String id) {
        String[] t = toggleOf(id);
        if (t == null) {
            return false;
        }
        return "b".equals(t[2]) ? !session.bool(t[0], true) : t[1].equals(session.text(t[0], ""));
    }

    /** True when the part, or the part it sits in (a story avatar in the story row), is switched off. */
    public static boolean isDim(EditorSession session, String id) {
        return isOff(session, id) || (id.startsWith("chatList.story") && isOff(session, "chatList.storyRail"));
    }

    /** Switch the part off, or back on (the rule goes back to its default). Returns the refusal, or null. */
    public static String toggle(EditorSession session, String id) {
        String[] t = toggleOf(id);
        if (t == null) {
            return null;
        }
        if (isOff(session, id)) {
            String refused = session.unsetValue(t[0]);
            // the part can be off because the theme underneath says so; dropping the draft's own rule then changes nothing,
            // so write an explicit "on" for a yes/no rule
            if (refused == null && "b".equals(t[2]) && isOff(session, id)) {
                return session.setValue(t[0], Boolean.TRUE);
            }
            return refused;
        }
        return session.setValue(t[0], "b".equals(t[2]) ? (Object) Boolean.FALSE : t[1]);
    }

    /** Ids of every part with its own rule that the draft has switched off. */
    public static java.util.List<String> switchedOff(EditorSession session) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String id : new String[]{"chatList.storyRail", "chatList.search", "chatList.folders", "chatRow.mute", "chatRow.checks"}) {
            if (isOff(session, id)) {
                out.add(id);
                if ("chatList.storyRail".equals(id)) {
                    out.add("chatList.storyAvatar");
                    out.add("chatList.storyCreate");
                }
            }
        }
        return out;
    }

    /** Where a setting's value comes from in the variant being edited. */
    public enum ValueState { DEFAULT, OVERRIDDEN, INHERITED }

    /**
     * OVERRIDDEN: this layer sets it. INHERITED: night only, not set at night but the day layer sets it, so night shows the day
     * value. DEFAULT: neither layer sets it, so the schema / app default applies.
     */
    public static ValueState stateOf(EditorSession s, String path) {
        if (s.ownValue(path) != null) {
            return ValueState.OVERRIDDEN;
        }
        return s.night() && s.raw(path) != null ? ValueState.INHERITED : ValueState.DEFAULT;
    }

    /** The settings among these that the layer being edited sets itself (the only ones a reset has anything to do for). */
    public static List<String> overriddenPaths(EditorSession s, List<Catalog.Entry> entries) {
        List<String> out = new ArrayList<>();
        for (Catalog.Entry e : entries) {
            if (s.ownValue(e.path) != null) {
                out.add(e.path);
            }
        }
        return out;
    }

    /**
     * Resets settings in the layer being edited by removing them: at day the setting falls back to its default, at night it is
     * removed from the night layer so it follows day again. Nothing is ever written, so no explicit night value appears.
     * Returns how many were reset.
     */
    public static int reset(EditorSession s, List<String> paths) {
        int n = 0;
        for (String path : paths) {
            if (s.ownValue(path) != null && s.unsetValue(path) == null) {
                n++;
            }
        }
        return n;
    }
}
