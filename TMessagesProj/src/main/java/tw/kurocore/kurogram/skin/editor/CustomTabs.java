package tw.kurocore.kurogram.skin.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The bottom bar as a free list of tabs: each tab has its own name and the screen it opens
 * (layout key bottomTabs.tabs = [{"label": "...", "target": "<screen>"}]). Pure Java: the validation here is the
 * one the layout parser, the editor and the tests all use (and the backend mirrors it in layout_rules.py).
 *
 * At most {@link #BAR_MAX} tabs are shown in the bar; with more, the first five are shown and the rest sit
 * behind a "More" tab.
 */
public final class CustomTabs {

    public static final int LABEL_MAX = 14;
    public static final int BAR_MAX = 6;
    public static final int MIN = 2;
    public static final int MAX = 12;

    /** Every screen a tab may open. Must equal the target list of the bottomTabs.tabs rule. */
    public static final List<String> TARGETS = Arrays.asList(
            "chats", "contacts", "settings", "profile", "unread", "calls", "saved", "archive",
            "kuroTheme", "kuroSettings", "numberFinder", "specialContacts", "onlineContacts", "contactChanges",
            "chatSettings", "privacy", "notifications", "data", "folders", "devices", "power", "language");

    /**
     * Icons a tab may name (layout key "icon", optional). Only tabs that open a screen on top can change their icon: the four
     * swipeable pages keep the app's own animated icons. Must stay equal to the backend's list (layout_rules.py).
     */
    public static final List<String> ICONS = Arrays.asList(
            "chats", "contacts", "calls", "settings", "checklist", "colors", "files", "gallery", "gift", "location",
            "sticker", "emoji", "models", "music", "poll", "symbols", "replies", "wallet", "link", "article");

    /** Targets that are swipeable pages of the main tabs; every other target opens on top of them. */
    private static final Set<String> PAGES = new LinkedHashSet<>(Arrays.asList(
            "chats", "contacts", "settings", "profile"));

    public static final class Tab {
        public final String label;
        public final String target;
        /** One of {@link #ICONS}, or null for the screen's own icon. */
        public final String icon;

        public Tab(String label, String target) {
            this(label, target, null);
        }

        public Tab(String label, String target, String icon) {
            this.label = label;
            this.target = target;
            this.icon = icon;
        }

        public Tab withLabel(String l) {
            return new Tab(l, target, icon);
        }

        public Tab withIcon(String i) {
            return new Tab(label, target, i);
        }

        public boolean isPage() {
            return PAGES.contains(target);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Tab && ((Tab) o).label.equals(label) && ((Tab) o).target.equals(target)
                    && java.util.Objects.equals(((Tab) o).icon, icon);
        }

        @Override
        public int hashCode() {
            return (label.hashCode() * 31 + target.hashCode()) * 31 + java.util.Objects.hashCode(icon);
        }
    }

    private CustomTabs() {
    }

    /** 1..14 characters, no leading/trailing space, no control characters. */
    public static boolean labelOk(Object label) {
        if (!(label instanceof String)) {
            return false;
        }
        String s = (String) label;
        if (!s.equals(s.trim())) {
            return false;
        }
        int n = s.codePointCount(0, s.length());
        if (n < 1 || n > LABEL_MAX) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 32 || c == 127) {
                return false;
            }
        }
        return true;
    }

    /** Null when the value is a valid tab list (count min..max, known targets, each at most once); otherwise why not. */
    public static String validate(Object v, int min, int max, List<String> targets) {
        if (!(v instanceof List)) {
            return "must be a list";
        }
        List<?> l = (List<?>) v;
        if (l.size() < min || l.size() > max) {
            return "needs " + min + "-" + max + " tabs";
        }
        Set<String> seen = new LinkedHashSet<>();
        for (Object o : l) {
            if (!(o instanceof Map)) {
                return "contains a tab that is not an object";
            }
            Map<?, ?> m = (Map<?, ?>) o;
            boolean hasIcon = m.containsKey("icon");
            if (m.size() != (hasIcon ? 3 : 2) || !m.containsKey("label") || !m.containsKey("target")) {
                return "a tab has a label, a target and optionally an icon";
            }
            if (hasIcon && (!(m.get("icon") instanceof String) || !ICONS.contains(m.get("icon")))) {
                return "a tab names an icon that does not exist";
            }
            if (!labelOk(m.get("label"))) {
                return "a tab name must be 1-" + LABEL_MAX + " characters";
            }
            Object t = m.get("target");
            if (!(t instanceof String) || !targets.contains(t)) {
                return "a tab opens a screen that does not exist: " + t;
            }
            if (!seen.add((String) t)) {
                return "two tabs open the same screen: " + t;
            }
        }
        return null;
    }

    /** The list for a value that already passed {@link #validate}. */
    public static List<Tab> parse(Object v) {
        List<Tab> out = new ArrayList<>();
        if (v instanceof List) {
            for (Object o : (List<?>) v) {
                Map<?, ?> m = (Map<?, ?>) o;
                out.add(new Tab((String) m.get("label"), (String) m.get("target"), (String) m.get("icon")));
            }
        }
        return out;
    }

    /** The JSON form (what is stored in a theme). */
    public static List<Object> toJson(List<Tab> tabs) {
        List<Object> out = new ArrayList<>();
        for (Tab t : tabs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", t.label);
            m.put("target", t.target);
            if (t.icon != null) {
                m.put("icon", t.icon);
            }
            out.add(m);
        }
        return out;
    }

    /** What Telegram's own bar shows with nothing customised. */
    public static List<Tab> defaults() {
        return new ArrayList<>(Arrays.asList(
                new Tab("Chats", "chats"), new Tab("Contacts", "contacts"),
                new Tab("Settings", "settings"), new Tab("Profile", "profile")));
    }

    /** The tabs drawn in the bar: all of them up to six, otherwise the first five (the rest are behind "More"). */
    public static List<Tab> bar(List<Tab> all) {
        return all.size() <= BAR_MAX ? new ArrayList<>(all) : new ArrayList<>(all.subList(0, BAR_MAX - 1));
    }

    /** The tabs behind the "More" tab (empty when everything fits). */
    public static List<Tab> more(List<Tab> all) {
        return all.size() <= BAR_MAX ? new ArrayList<Tab>() : new ArrayList<>(all.subList(BAR_MAX - 1, all.size()));
    }

    /** The icon a screen has when the theme names none (what the bar draws and the picker starts on). */
    public static String defaultIcon(String target) {
        switch (target) {
            case "calls": return "calls";
            case "unread": return "replies";
            case "saved": return "link";
            case "archive": return "files";
            case "kuroTheme": return "colors";
            case "kuroSettings": return "settings";
            case "numberFinder": return "location";
            case "specialContacts": return "gift";
            case "onlineContacts": return "contacts";
            case "contactChanges": return "checklist";
            case "chatSettings": return "chats";
            case "privacy": return "symbols";
            case "notifications": return "poll";
            case "data": return "gallery";
            case "folders": return "article";
            case "devices": return "models";
            case "power": return "wallet";
            case "language": return "emoji";
            default: return "music";
        }
    }

    /** A short English name to start from when a screen is picked. */
    public static String defaultLabel(String target) {
        switch (target) {
            case "chats": return "Chats";
            case "contacts": return "Contacts";
            case "settings": return "Settings";
            case "profile": return "Profile";
            case "unread": return "Unread";
            case "calls": return "Calls";
            case "saved": return "Saved";
            case "archive": return "Archive";
            case "kuroTheme": return "Themes";
            case "kuroSettings": return "Kuro";
            case "numberFinder": return "Finder";
            case "specialContacts": return "Special";
            case "onlineContacts": return "Online";
            case "contactChanges": return "Changes";
            case "chatSettings": return "Chat";
            case "privacy": return "Privacy";
            case "notifications": return "Alerts";
            case "data": return "Data";
            case "folders": return "Folders";
            case "devices": return "Devices";
            case "power": return "Power";
            case "language": return "Language";
            default: return target;
        }
    }
}
