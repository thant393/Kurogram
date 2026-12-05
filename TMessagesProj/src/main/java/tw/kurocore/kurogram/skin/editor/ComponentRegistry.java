package tw.kurocore.kurogram.skin.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Maps a view the user tapped inside the real app screen to the Studio's stable component id (the ids the Catalog
 * already uses, so the inspector needs nothing new). Pure Java: the Android side only describes the tapped views as
 * {@link Node}s and draws the answer, so every rule here is testable on a plain JVM.
 *
 * A tap is resolved from the deepest view up: the first view with a rule wins; if none has one the screen background
 * is chosen. A rule may cut the view into zones (a chat row has avatar / title / preview / time / badge).
 */
public final class ComponentRegistry {
    private ComponentRegistry() {
    }

    /** One view on the path from the screen down to the tapped view. All sizes and offsets are in pixels. */
    public static final class Node {
        /** Class names of the view and its superclasses (anonymous classes skipped), most specific first. */
        public final List<String> types;
        public final float width, height;
        /** Where the tap landed, relative to this view. */
        public final float x, y;
        /** Per-type extra: an outgoing message bubble, or the archive folder row of the chat list. */
        public final boolean flag;

        public Node(List<String> types, float width, float height, float x, float y, boolean flag) {
            this.types = types;
            this.width = width;
            this.height = height;
            this.x = x;
            this.y = y;
            this.flag = flag;
        }

        public Node(String type, float width, float height, float x, float y, boolean flag) {
            this(Collections.singletonList(type), width, height, x, y, flag);
        }

        boolean is(String type) {
            return types.contains(type);
        }
    }

    /** The answer: the component, which node of the path it is drawn on, and its rectangle inside that node. */
    public static final class Zone {
        public final String id;
        public final int anchor; // index in the path given to resolve()
        public final float left, top, right, bottom;

        Zone(String id, int anchor, float l, float t, float r, float b) {
            this.id = id;
            this.anchor = anchor;
            this.left = l;
            this.top = t;
            this.right = r;
            this.bottom = b;
        }
    }

    public static final String FALLBACK = "screenBackground";

    /** @param path tapped view first, the screen's root last. */
    public static Zone resolve(String scene, List<Node> path, float density) {
        for (int i = 0; i < path.size(); i++) {
            Node n = path.get(i);
            // the bottom tab bar: one of its items when a view inside it was tapped, else the bar itself
            if (n.is("MainTabsLayout")) {
                if (i > 0) {
                    Node item = path.get(i - 1);
                    return new Zone("bottomTabs.item", i - 1, 0, 0, item.width, item.height);
                }
                return new Zone("bottomTabs", i, 0, 0, n.width, n.height);
            }
            String id = idFor(scene, n, density);
            if (id != null) {
                float[] r = rectFor(id, n, density);
                return new Zone(id, i, r[0], r[1], r[2], r[3]);
            }
        }
        Node root = path.isEmpty() ? null : path.get(path.size() - 1);
        return new Zone(FALLBACK, Math.max(0, path.size() - 1), 0, 0, root == null ? 0 : root.width, root == null ? 0 : root.height);
    }

    private static String idFor(String scene, Node n, float d) {
        if (n.is("ActionBar")) {
            return "chats".equals(scene) ? "chatList.header" : "chat".equals(scene) ? "chatHeader" : "appBar";
        }
        if (n.is("FilterTabsView")) {
            return "chatList.folders";
        }
        if (n.is("DialogStoriesCell")) {
            return n.x < create(n) ? "chatList.storyCreate" : "chatList.storyAvatar";
        }
        if (n.is("DialogCell")) {
            if (n.flag) {
                return "chatList.archiveRow";
            }
            boolean top = n.y < n.height / 2f;
            if (n.x < 68 * d) {
                return "chatRow.avatar";
            }
            if (top) {
                return n.x > n.width - 72 * d ? "chatRow.time" : "chatRow.title";
            }
            return n.x > n.width - 56 * d ? "chatRow.badge" : "chatRow.preview";
        }
        if (n.is("UserCell") || n.is("UserCell2") || n.is("ProfileSearchCell")) {
            return "contacts".equals(scene) ? "contactRow" : "cell";
        }
        if (n.is("TextCell") || n.is("TextSettingsCell") || n.is("TextDetailSettingsCell") || n.is("TextCheckCell") || n.is("NotificationsCheckCell")) {
            return "settings".equals(scene) ? "settingsRow" : "cell";
        }
        if (n.is("HeaderCell")) {
            return "section";
        }
        if (n.is("ChatMessageCell")) {
            return n.flag ? "bubble.out" : "bubble.in";
        }
        if (n.is("ChatActionCell")) {
            return "datePill";
        }
        if (n.is("ChatActivityEnterView")) {
            return "chatInput";
        }
        if (n.is("FloatingButton") || n.is("FloatingActionButton")) {
            return "fab";
        }
        return null;
    }

    /** Width of the story row's first slot (the "My story" avatar); the rest are other people's stories. */
    private static float create(Node n) {
        return n.height * 0.9f;
    }

    /** The rectangle of a component inside the view it is drawn on (the whole view unless the component is a zone of it). */
    public static float[] rectFor(String id, Node n, float d) {
        float w = n.width, h = n.height;
        switch (id) {
            case "chatRow.avatar":
                return new float[]{0, 0, Math.min(w, 68 * d), h};
            case "chatRow.time":
                return new float[]{Math.max(0, w - 72 * d), 0, w, h / 2f};
            case "chatRow.title":
                return new float[]{Math.min(w, 68 * d), 0, Math.max(0, w - 72 * d), h / 2f};
            case "chatRow.badge":
                return new float[]{Math.max(0, w - 56 * d), h / 2f, w, h};
            case "chatRow.preview":
                return new float[]{Math.min(w, 68 * d), h / 2f, Math.max(0, w - 56 * d), h};
            case "chatList.storyCreate":
                return new float[]{0, 0, Math.min(w, create(n)), h};
            case "chatList.storyAvatar":
                return new float[]{Math.min(w, create(n)), 0, w, h};
            default:
                return new float[]{0, 0, w, h};
        }
    }

    /** View class names that can be drawn as this component, for finding it again after the screen is rebuilt. */
    public static List<String> typesFor(String scene, String id) {
        Set<String> out = new LinkedHashSet<>();
        switch (id) {
            case "bottomTabs":
            case "bottomTabs.item":
                out.add("MainTabsLayout");
                break;
            case "appBar":
            case "chatList.header":
            case "chatHeader":
                out.add("ActionBar");
                break;
            case "chatList.folders":
                out.add("FilterTabsView");
                break;
            case "chatList.storyRail":
            case "chatList.storyAvatar":
            case "chatList.storyCreate":
                out.add("DialogStoriesCell");
                break;
            case "chatList.archiveRow":
            case "chatRow":
            case "chatRow.avatar":
            case "chatRow.title":
            case "chatRow.preview":
            case "chatRow.time":
            case "chatRow.badge":
                out.add("DialogCell");
                break;
            case "contactRow":
                out.addAll(Arrays.asList("UserCell", "UserCell2", "ProfileSearchCell"));
                break;
            case "settingsRow":
            case "cell":
                out.addAll(Arrays.asList("TextCell", "TextSettingsCell", "TextDetailSettingsCell", "TextCheckCell", "NotificationsCheckCell"));
                break;
            case "section":
                out.add("HeaderCell");
                break;
            case "bubble.in":
            case "bubble.out":
                out.add("ChatMessageCell");
                break;
            case "datePill":
                out.add("ChatActionCell");
                break;
            case "chatInput":
                out.add("ChatActivityEnterView");
                break;
            case "fab":
                out.addAll(Arrays.asList("FloatingButton", "FloatingActionButton"));
                break;
            default:
        }
        return new ArrayList<>(out);
    }

    /** Every component id this registry can answer with (the tests check each exists in the Catalog). */
    public static List<String> knownIds() {
        return Arrays.asList("bottomTabs", "bottomTabs.item", "chatList.header", "chatHeader", "appBar", "chatList.folders",
                "chatList.storyCreate", "chatList.storyAvatar", "chatList.storyRail", "chatList.archiveRow", "chatRow.avatar",
                "chatRow.time", "chatRow.title", "chatRow.badge", "chatRow.preview", "contactRow", "cell", "settingsRow", "section",
                "bubble.out", "bubble.in", "datePill", "chatInput", "fab", FALLBACK);
    }
}
