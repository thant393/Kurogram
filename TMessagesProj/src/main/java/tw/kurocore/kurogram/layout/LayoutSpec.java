package tw.kurocore.kurogram.layout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A layout pack: declarative JSON that positions Telegram's own screens (never code). Parsed and
 * validated whole; an invalid known key rejects the layout (the app then keeps "classic").
 * RULES is kept identical to RULES_LAYOUT in the backend (app/schemas/layout_rules.py).
 */
public final class LayoutSpec {

    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_JSON_BYTES = 64 * 1024;

    public final String id;
    public final String name;
    private final Map<String, Object> values;

    private LayoutSpec(String id, String name, Map<String, Object> values) {
        this.id = id;
        this.name = name;
        this.values = values;
    }

    /** Telegram's own layout: no values set, so every screen uses its built-in design. */
    public static LayoutSpec classic() {
        return new LayoutSpec("classic", "Classic", new HashMap<>());
    }

    public boolean isClassic() {
        return values.isEmpty();
    }

    public boolean has(String path) {
        return values.containsKey(path);
    }

    public int intValue(String path, int def) {
        Object v = values.get(path);
        return v instanceof Integer ? (Integer) v : def;
    }

    public boolean boolValue(String path, boolean def) {
        Object v = values.get(path);
        return v instanceof Boolean ? (Boolean) v : def;
    }

    public String stringValue(String path, String def) {
        Object v = values.get(path);
        return v instanceof String ? (String) v : def;
    }

    @SuppressWarnings("unchecked")
    public List<String> listValue(String path, List<String> def) {
        Object v = values.get(path);
        return v instanceof List ? (List<String>) v : def;
    }

    // path | kind: bool, int:lo:hi, enum:a,b,c, list:a,b,c:min:max
    private static final String[] RULES = {
            "settings.header|enum:centered,cover", "settings.accounts|enum:list,collapsible", "settings.items|list:profile,settings,contacts,calls,saved,archive,kuroTheme,kuroSettings,numberFinder,specialContacts,onlineContacts,contactChanges,account,chatSettings,privacy,notifications,data,folders,devices,power,language,premium,stars,ton,business,gift,askQuestion,faq,features,privacyPolicy:1:40",
            "contacts.mode|enum:list,grid", "contacts.grid.columns|int:2:5", "contacts.grid.avatarDp|int:48:96", "contacts.row.avatarSizeDp|int:32:64",
            "contacts.row.heightDp|int:48:80", "contacts.row.status|bool", "contacts.sort|enum:name,time",
            "chatList.mode|enum:list,grid", "chatList.grid.columns|int:2:5", "chatList.grid.avatarDp|int:40:96", "chatList.grid.showName|bool", "chatList.grid.showBadge|bool",
            "chatList.row.preview.show|bool",
            "chatList.row.heightDp|int:56:96",
            "chatList.row.avatar.sizeDp|int:32:72", "chatList.row.avatar.shape|enum:circle,rounded",
            "chatList.row.avatar.onlineDot.sizeDp|int:6:20", "chatList.row.avatar.onlineDot.color|enum:success,accent",
            "chatList.row.avatar.lastActive|enum:none,badge",
            "chatList.row.title.weight|enum:normal,medium,bold", "chatList.row.title.sizeSp|int:12:22",
            "chatList.row.title.unreadWeight|enum:normal,medium,bold",
            "chatList.row.preview.lines|int:1:3", "chatList.row.preview.sizeSp|int:11:20",
            "chatList.row.preview.color|enum:textPrimary,textSecondary",
            "chatList.row.preview.unreadColor|enum:textPrimary,textSecondary",
            "chatList.row.meta.time|enum:top-right,bottom-right,hidden",
            "chatList.row.meta.seenAvatar|enum:none,bottom-right", "chatList.row.meta.unreadDot|enum:none,right",
            "chatList.row.pinned|enum:none,icon-left-of-time", "chatList.row.dividers|bool", "chatList.row.divider.inset|enum:text,full", "chatList.row.meta.checks|bool", "chatList.row.unreadTint|bool", "chatList.row.badge.shape|enum:pill,rounded,square", "chatList.row.badges.mute|bool", "chatList.row.avatar.unreadRing|bool", "chatList.fab.position|enum:right,left", "chatList.fab.camera|bool",
            "chatList.header.collapse|enum:scroll,pinned", "chatList.header.left|list:menu,compose,search:0:2", "chatList.header.right|list:menu,compose,search:0:3",
            "chatList.storyRail.enabled|bool", "chatList.storyRail.avatarSizeDp|int:40:80", "chatList.storyRail.showCreate|bool",
            "chatList.folders.style|enum:chips,tabs,none", "chatList.folders.position|enum:below-header,below-rail",
            "chatList.folders.collapsible|bool",
            "chatList.specialRows.archive|enum:row,hidden",
            "drawer.content|enum:settings,list", "drawer.enabled|bool", "chatList.searchBar|bool", "drawer.items|list:profile,settings,contacts,calls,saved,archive,kuroTheme,kuroSettings,numberFinder,specialContacts,onlineContacts,contactChanges,account,chatSettings,privacy,notifications,data,folders,devices,power,language,premium,stars,ton,business,gift,askQuestion,faq,features,privacyPolicy:1:40",
            "bottomTabs.items|list:chats,contacts,settings,profile,unread:2:5", "bottomTabs.tabs|tabs:2:12:chats,contacts,settings,profile,unread,calls,saved,archive,kuroTheme,kuroSettings,numberFinder,specialContacts,onlineContacts,contactChanges,chatSettings,privacy,notifications,data,folders,devices,power,language", "bottomTabs.labels|bool", "bottomTabs.labelSizeSp|int:9:14", "bottomTabs.indicator|enum:none,pill", "bottomTabs.border|bool", "bottomTabs.style|enum:flat,glass",
            "chat.header.avatarLeft|bool", "chat.header.actions|list:call,video,more,search:0:4",
            "chat.input.style|enum:classic,pill", "chat.input.leading|list:plus,attach,emoji:0:2",
            "chat.input.trailing|list:emoji,mic,attach:0:3",
            "settings.mode|enum:list,grid", "settings.grid.columns|int:2:4",
            "themeStore.mode|enum:grid,list", "themeStore.meta.creator|bool", "themeStore.meta.downloads|bool", "themeStore.meta.position|enum:below,overlay",
            "themeStore.chips|enum:on,off", "themeStore.search|enum:on,off",
            "notifications.hiddenRows|list:reactions,callsVibrate,callsRingtone,inappSound,inappVibrate,inappPreview,inchatSound,inappPriority,contactJoined,pinnedMessage,notificationsService,notificationsServiceConnection,repeat:0:13", "profile.hiddenRows|list:phone,bio,username,birthday,bizHours,bizLocation,note:0:7", "privacy.hiddenRows|list:phoneNumber,lastSeen,profilePhoto,forwards,calls,voices,noncontacts,birthday,gifts,bio,music,groups,paymentsClear,contactsDelete,contactsSync,contactsSuggest,secretMap,secretWebpage:0:18", "dataStorage.hiddenRows|list:storageUsage,dataUsage,saveToGalleryPeer,saveToGalleryGroups,saveToGalleryChannels,useLessDataForCalls,proxy,clearDrafts:0:8",
    };

    /** The rule list ("path|kind"), for tools that derive the document shape from it. */
    public static String[] rules() {
        return RULES.clone();
    }

    /**
     * A skin may carry its own "layout" section (same keys as a layout pack, without schemaVersion/meta).
     * Returns that section as a standalone layout file, or null when the skin has none.
     */
    public static String embeddedJson(String skinJson, String slug) {
        try {
            JSONObject root = new JSONObject(skinJson);
            JSONObject section = root.optJSONObject("layout");
            // v1 skins use "layout" for something else; "classic" (or an empty section) means Telegram's own layout.
            if (root.optInt("schemaVersion", 1) < 2 || section == null || !hasValue(section)) {
                return null;
            }
            JSONObject wrapper = new JSONObject(section.toString());
            String id = ("skin." + (slug == null ? "x" : slug.replaceAll("[^A-Za-z0-9_.-]", "-")));
            JSONObject meta = new JSONObject();
            meta.put("id", id.length() > 48 ? id.substring(0, 48) : id);
            meta.put("name", "Skin layout");
            wrapper.put("schemaVersion", SCHEMA_VERSION);
            wrapper.put("meta", meta);
            return wrapper.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** True when the section holds at least one actual value; containers with nothing inside ({"chatList":{"folders":{}}}) are not a layout. */
    private static boolean hasValue(JSONObject o) {
        java.util.Iterator<String> keys = o.keys();
        while (keys.hasNext()) {
            Object v = o.opt(keys.next());
            if (v instanceof JSONObject ? hasValue((JSONObject) v) : v != null) {
                return true;
            }
        }
        return false;
    }

    public static LayoutSpec parse(String json) {
        if (json == null || json.getBytes().length > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Layout file is missing or too large");
        }
        try {
            JSONObject root = new JSONObject(json);
            int version = root.optInt("schemaVersion", 0);
            if (version > SCHEMA_VERSION) {
                throw new IllegalArgumentException("This layout needs a newer version of Kurogram");
            }
            if (version != SCHEMA_VERSION) {
                throw new IllegalArgumentException("Unsupported layout schemaVersion");
            }
            Map<String, Object> values = new HashMap<>();
            for (String rule : RULES) {
                int bar = rule.indexOf('|');
                String path = rule.substring(0, bar);
                Object v = get(root, path);
                if (v == null) {
                    continue;
                }
                values.put(path, check(path, rule.substring(bar + 1), v));
            }
            JSONObject meta = root.optJSONObject("meta");
            String id = meta == null ? "" : meta.optString("id", "");
            if (!id.matches("[A-Za-z0-9_.-]{1,48}")) {
                throw new IllegalArgumentException("meta.id is invalid");
            }
            String name = meta.optString("name", id);
            if (name.length() > 48) {
                throw new IllegalArgumentException("meta text is too long");
            }
            // a layout may not remove what is needed to use the app
            List<String> tabs = listOr(values, "bottomTabs.items");
            if (tabs != null && !tabs.contains("chats")) {
                throw new IllegalArgumentException("bottomTabs.items must include chats");
            }
            List<String> drawerItems = listOr(values, "drawer.items");
            if (tabs != null && !tabs.contains("settings") && drawerItems != null && !drawerItems.contains("settings")) {
                throw new IllegalArgumentException("Settings must stay reachable (bottomTabs.items or drawer.items)");
            }
            List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> custom = tabsOr(values, "bottomTabs.tabs");
            if (custom != null) {
                boolean chats = false, settings = false;
                for (tw.kurocore.kurogram.skin.editor.CustomTabs.Tab t : custom) {
                    chats |= "chats".equals(t.target);
                    settings |= "settings".equals(t.target);
                }
                if (!chats) {
                    throw new IllegalArgumentException("bottomTabs.tabs must include chats");
                }
                if (!settings && (drawerItems == null || !drawerItems.contains("settings"))) {
                    throw new IllegalArgumentException("Settings must stay reachable (bottomTabs.tabs or drawer.items)");
                }
            }
            if (get(root, "chatList.header") != null) {
                List<String> both = new ArrayList<>(listOr(values, "chatList.header.left") == null ? new ArrayList<String>() : listOr(values, "chatList.header.left"));
                List<String> right = listOr(values, "chatList.header.right");
                if (right != null) both.addAll(right);
                if (!both.contains("search")) {
                    throw new IllegalArgumentException("chatList.header must include search");
                }
            }
            List<String> trailing = listOr(values, "chat.input.trailing");
            List<String> leading = listOr(values, "chat.input.leading");
            if (trailing != null && !trailing.contains("mic") && (leading == null || !leading.contains("mic"))) {
                throw new IllegalArgumentException("chat.input must keep the mic");
            }
            if (values.isEmpty()) {
                throw new IllegalArgumentException("Layout sets nothing");
            }
            return new LayoutSpec(id, name, values);
        } catch (JSONException e) {
            throw new IllegalArgumentException("Layout file is not valid JSON");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> tabsOr(Map<String, Object> values, String path) {
        Object v = values.get(path);
        return v instanceof List ? (List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab>) v : null;
    }

    /** The custom bottom tabs (bottomTabs.tabs), or null when the layout has none. */
    public List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> tabsValue(String path) {
        return tabsOr(values, path);
    }

    @SuppressWarnings("unchecked")
    private static List<String> listOr(Map<String, Object> values, String path) {
        Object v = values.get(path);
        return v instanceof List ? (List<String>) v : null;
    }

    private static Object get(JSONObject root, String path) {
        Object cur = root;
        for (String part : path.split("\\.")) {
            if (!(cur instanceof JSONObject)) {
                return null;
            }
            JSONObject o = (JSONObject) cur;
            if (!o.has(part) || o.isNull(part)) {
                return null;
            }
            cur = o.opt(part);
        }
        return cur;
    }

    private static Object check(String path, String kind, Object v) {
        String[] k = kind.split(":");
        switch (k[0]) {
            case "bool":
                if (v instanceof Boolean) return v;
                break;
            case "int":
                if (v instanceof Integer) {
                    int n = (Integer) v;
                    if (n >= Integer.parseInt(k[1]) && n <= Integer.parseInt(k[2])) return v;
                }
                break;
            case "enum":
                if (v instanceof String && Arrays.asList(k[1].split(",")).contains(v)) return v;
                break;
            case "list":
                if (v instanceof JSONArray) {
                    JSONArray a = (JSONArray) v;
                    List<String> allowed = Arrays.asList(k[1].split(","));
                    List<String> out = new ArrayList<>();
                    boolean ok = a.length() >= Integer.parseInt(k[2]) && a.length() <= Integer.parseInt(k[3]);
                    for (int i = 0; ok && i < a.length(); i++) {
                        Object item = a.opt(i);
                        ok = item instanceof String && allowed.contains(item) && !out.contains(item);
                        if (ok) out.add((String) item);
                    }
                    if (ok) return out;
                }
                break;
            case "tabs":
                if (v instanceof JSONArray) {
                    List<Object> raw = new ArrayList<>();
                    JSONArray a = (JSONArray) v;
                    for (int i = 0; i < a.length(); i++) {
                        Object item = a.opt(i);
                        if (item instanceof JSONObject) {
                            JSONObject o = (JSONObject) item;
                            Map<String, Object> m = new java.util.LinkedHashMap<>();
                            java.util.Iterator<String> keys = o.keys();
                            while (keys.hasNext()) {
                                String key = keys.next();
                                m.put(key, o.opt(key));
                            }
                            raw.add(m);
                        } else {
                            raw.add(item);
                        }
                    }
                    if (tw.kurocore.kurogram.skin.editor.CustomTabs.validate(raw, Integer.parseInt(k[1]), Integer.parseInt(k[2]), Arrays.asList(k[3].split(","))) == null) {
                        return tw.kurocore.kurogram.skin.editor.CustomTabs.parse(raw);
                    }
                }
                break;
            default:
                break;
        }
        throw new IllegalArgumentException(path + " has an invalid value");
    }
}
