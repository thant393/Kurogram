package tw.kurocore.kurogram.skin.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Studio's phone draws for the app's list-style screens (Kuro Settings, Number Finder, Privacy, Devices ...).
 * Pure data, no Android classes: the painter in BuilderPreviewView turns each row into pixels with the theme being edited.
 * All names, numbers and addresses are made up.
 */
public final class PreviewScreens {

    public enum Kind {
        HEADER, ROW, TOGGLE, RADIO, LINK, PERSON, DEVICE, SLIDER, INFO, HERO, FIELD, BUTTON, CARD_BUTTON, GAP,
        BUBBLES, SWATCHES, LIST_TILES, APP_ICONS, TEXT_ROW, LOGO, MODE_SLIDER, RESULT_CARD
    }

    public static final class Item {
        public final Kind kind;
        public final String title;
        public String sub, value, icon, hide;
        public boolean on, star, chevron, menu, plain, error, badge, accent, split, handle, lock;
        public String chipText;
        public int tile; // colour of an icon tile (0 = none)

        Item(Kind kind, String title) {
            this.kind = kind;
            this.title = title;
        }

        Item sub(String s) {
            sub = s;
            return this;
        }

        Item value(String s) {
            value = s;
            return this;
        }

        Item icon(String s) {
            icon = s;
            return this;
        }

        Item hide(String s) {
            hide = s;
            return this;
        }

        Item on(boolean b) {
            on = b;
            return this;
        }

        Item star() {
            star = true;
            return this;
        }

        Item chevron() {
            chevron = true;
            return this;
        }

        Item menu() {
            menu = true;
            return this;
        }

        Item error() {
            error = true;
            return this;
        }

        Item tile(int c) {
            tile = c;
            return this;
        }

        Item badge() {
            badge = true;
            return this;
        }

        Item plainCentered() {
            plain = true;
            return this;
        }

        Item accentTitle() {
            accent = true;
            return this;
        }

        Item split() {
            split = true;
            return this;
        }

        Item handle() {
            handle = true;
            return this;
        }

        Item lock() {
            lock = true;
            return this;
        }

        Item chip(String c) {
            chipText = c;
            return this;
        }
    }

    private static Item h(String t) {
        return new Item(Kind.HEADER, t);
    }

    private static Item row(String t) {
        return new Item(Kind.ROW, t);
    }

    private static Item tog(String t) {
        return new Item(Kind.TOGGLE, t);
    }

    private static Item info(String t) {
        return new Item(Kind.INFO, t);
    }

    private static Item gap() {
        return new Item(Kind.GAP, "");
    }

    private static Item person(String n, String s) {
        return new Item(Kind.PERSON, n).sub(s);
    }

    private static Item link(String t) {
        return new Item(Kind.LINK, t);
    }

    private static final int GREEN = 0xFF34C759, ORANGE = 0xFFFF9500, BLUE = 0xFF3390EC, PURPLE = 0xFFAF52DE, TEAL = 0xFF30B0C7;

    private static final String[] STORE_KIDS = {"themeStore", "themeStore.stickers", "themeStore.profile"};

    /** The screens that open from inside {@code scene} (empty = none): shown as a small strip over the phone. Only Kuro Themes has any for now. */
    public static String[] children(String scene) {
        if ("themeStore".equals(scene) || scene.startsWith("themeStore.")) {
            return STORE_KIDS;
        }
        if (isChat(scene)) {
            return CHAT_KIDS;
        }
        if ("kuroSettings".equals(scene) || scene.startsWith("kuroSettings.")) {
            return KURO_KIDS;
        }
        return new String[0];
    }

    private static final String[] KURO_KIDS = {"kuroSettings", "kuroSettings.general", "kuroSettings.appearance", "kuroSettings.chat", "kuroSettings.passcode", "kuroSettings.other"};

    private static final String[] CHAT_KIDS = {"chat", "chat.group", "chat.channel", "chat.bot"};

    /** The private chat and its variants (group, channel, bot): one screen of the app, shown with a strip over the phone. */
    public static boolean isChat(String scene) {
        return "chat".equals(scene) || scene.startsWith("chat.");
    }

    /** The screen a strip belongs to, or null when the scene has no sub-screens. */
    public static String parentOf(String scene) {
        if (isChat(scene)) {
            return "chat";
        }
        if ("kuroSettings".equals(scene) || scene.startsWith("kuroSettings.")) {
            return "kuroSettings";
        }
        return children(scene).length == 0 ? null : "themeStore";
    }

    /** The screens that have a detailed drawing. */
    public static boolean has(String scene) {
        return screen(scene) != null;
    }

    public static String title(String scene) {
        switch (scene) {
            case "kuroSettings": return "";
            case "kuroSettings.general": return "General";
            case "kuroSettings.appearance": return "Appearance";
            case "kuroSettings.chat": return "Chat";
            case "kuroSettings.passcode": return "Passcode";
            case "kuroSettings.other": return "Other";
            case "numberFinder": return "Number Finder";
            case "specialContacts": return "Special Contacts";
            case "onlineContacts": return "Online Contacts";
            case "contactChanges": return "Contacts Changes";
            case "rows.profile": return "Account";
            case "chatSettings": return "Chat Settings";
            case "rows.privacy": return "Privacy and Security";
            case "rows.notifications": return "Notifications and Sounds";
            case "rows.dataStorage": return "Data and Storage";
            case "folders": return "Folders";
            case "devices": return "Devices";
            case "powerSaving": return "Power Usage";
            case "language": return "Language";
            case "themeStore.stickers": return "Kuro Theme";
            case "themeStore.profile": return "Kuro Theme";
            default: return null;
        }
    }

    /** Which top-bar actions a screen shows: "search", "trash", "more". */
    public static String actions(String scene) {
        switch (scene) {
            case "kuroSettings":
            case "language":
                return "search";
            case "kuroSettings.general":
            case "kuroSettings.appearance":
            case "kuroSettings.chat":
            case "kuroSettings.passcode":
            case "kuroSettings.other":
                return "search";
            case "contactChanges":
                return "trash";
            case "chatSettings":
                return "more";
            default:
                return "";
        }
    }

    public static List<Item> screen(String scene) {
        List<Item> s = new ArrayList<>();
        switch (scene) {
            case "kuroSettings":
                s.add(new Item(Kind.LOGO, "Kurogram").sub("13.2.2 (7303)"));
                s.add(row("General").icon("ui_grid"));
                s.add(row("Appearance").icon("kuro_theme"));
                s.add(row("Chat").icon("ui_chat"));
                s.add(row("Passcode").icon("ui_lock"));
                s.add(row("Other").icon("ui_star"));
                s.add(gap());
                s.add(row("Official channel").icon("ui_megaphone").value("@KuroUpdates"));
                s.add(row("Support Group").icon("ui_people").value("@SupportGroup"));
                s.add(row("View source code").icon("ui_link").value("GitHub"));
                s.add(row("Donate").icon("ui_heart").sub("Support our development."));
                break;
            case "kuroSettings.general":
                s.add(h("Connection"));
                s.add(tog("Prefer connecting through IPv6").on(false));
                s.add(gap());
                s.add(h("Translator"));
                s.add(row("Type").value("In message").chevron());
                s.add(tog("With original text").on(true));
                s.add(row("Provider").value("Google").chevron());
                s.add(row("Target language").value("Follow app").chevron());
                s.add(row("Do Not Translate").value("English").chevron());
                s.add(tog("Auto translate").sub("Automatically translate messages that are in another language.").on(true));
                s.add(info("The ‘Translate’ button will appear when you make a single tap on a text message."));
                s.add(h("Notifications"));
                s.add(tog("Accent color as notification color").on(false));
                s.add(tog("Silence Non-Contacts").on(false));
                s.add(info("Notifications from people that are not your contacts will appear without sound. You can add users to contacts from their profile without knowing their phone number."));
                s.add(h("Profile"));
                s.add(row("Name order").value("First Last").chevron());
                s.add(row("Chat ID in profile").value("Telegram API").chevron());
                s.add(info("Telegram API uses IDs as-is, but Bot API adds minus in the beginning for groups, and -100 for channels and supergroups to fit it in one field."));
                s.add(h("Streaming"));
                s.add(row("External streaming protocol").value("Native").chevron());
                s.add(info("Choose how uncompleted videos are streamed to external players. Native works best with most modern players, switch to HTTP if videos freeze or fail to play."));
                s.add(h("General"));
                s.add(tog("Disable instant camera").on(false));
                s.add(tog("Ask before calling").on(true));
                s.add(tog("Open Archive on pulldown").on(false));
                s.add(gap());
                break;
            case "kuroSettings.appearance":
                s.add(h("Appearance"));
                s.add(row("Emoji Sets").chevron());
                s.add(tog("Predictive back animation").on(true));
                s.add(tog("\\\"Gooey\\\" avatar animation").on(true));
                s.add(tog("Format time with seconds").on(false));
                s.add(tog("Disable number rounding").sub("4.8K -> 4777").on(false));
                s.add(tog("Hide bottom navigation bar").on(false));
                s.add(row("Tablet mode").value("Auto").chevron());
                s.add(gap());
                s.add(h("Chats"));
                s.add(tog("Hide Stories").on(false));
                s.add(tog("Media preview in dialog list").on(true));
                s.add(tog("Sender mini photo").on(false));
                s.add(gap());
                s.add(h("Folders"));
                s.add(tog("Hide \\\"All Chats\\\" tab").on(false));
                s.add(row("Show on tabs").value("Icons with titles").chevron());
                s.add(row("Tabs position").value("Top").chevron());
                s.add(gap());
                s.add(h("Blur"));
                s.add(tog("Glare effects").on(true));
                s.add(gap());
                break;
            case "kuroSettings.chat":
                s.add(new Item(Kind.SLIDER, "Sticker size").value("14"));
                s.add(new Item(Kind.BUBBLES, ""));
                s.add(tog("Hide time on stickers").on(false));
                s.add(tog("Show time hint").sub("Show detailed sent date by tapping on time.").on(false));
                s.add(tog("Reduce colors").on(false));
                s.add(gap());
                s.add(h("Chat"));
                s.add(tog("Hide messages from blocked user").sub("IT IS NOT REALLY HIDE! Messages are still available to view, but text will be converted to Spoiler and media won't auto download.").on(false));
                s.add(tog("Use quick forward menu").on(false));
                s.add(tog("Hide keyboard on chat scroll").on(false));
                s.add(tog("Try to open all links in InstantView").on(false));
                s.add(tog("Disable \\\"Jump to Next Channel\\\"").on(false));
                s.add(tog("Disable greeting sticker").on(false));
                s.add(tog("Hide channel bottom buttons").on(false));
                s.add(row("Double tap action").value("Reactions").chevron());
                s.add(row("Max recent stickers").value("20").chevron());
                s.add(gap());
                s.add(h("Voice-to-Text Conversion"));
                s.add(row("Provider").value("Telegram Premium").chevron());
                s.add(row("Cloudflare credentials").chevron());
                s.add(info("Whisper (Workers AI)"));
                s.add(h("Markdown"));
                s.add(tog("Enable by default").on(true));
                s.add(row("Parser").value("Kurogram").chevron());
                s.add(tog("Parse links").on(true));
                s.add(info("Edit text in messages using markdown: ^1**bold**^1, ^2__italic__^2, ^3~~strikethrough~~^3, ^4`monospace`^4, ^5||spoiler||^5, ^6text^7url^8."));
                s.add(h("Media"));
                s.add(tog("Voice enhancements").sub("Noise Suppression and Voice Normalization").on(false));
                s.add(tog("Confirm sending video/voice message").on(false));
                s.add(tog("Disable proximity events").on(false));
                s.add(tog("Disable auto-play of voice messages").on(false));
                s.add(tog("Unmute videos with volume buttons").on(true));
                s.add(tog("Auto pause video").sub("When lock screen/switch to background.").on(true));
                s.add(tog("Prefer original quality").sub("View videos in original quality.").on(false));
                s.add(row("Camera in Video Messages").value("Front Camera").chevron());
                s.add(gap());
                s.add(h("Message menu"));
                s.add(tog("Delete Downloaded File").on(false));
                s.add(tog("Forward No Sender").on(false));
                s.add(tog("Save Message").on(true));
                s.add(tog("Repeat").on(true));
                s.add(tog("Peropero").on(false));
                s.add(tog("Translate").on(true));
                s.add(tog("Report").on(false));
                s.add(tog("Details").on(false));
                s.add(tog("Copy Photo").on(false));
                s.add(tog("Set a reminder").on(false));
                s.add(tog("QR Code").on(false));
                s.add(tog("Open in...").on(false));
                s.add(gap());
                break;
            case "kuroSettings.passcode":
                s.add(tog("Show in Kuro Settings").on(true));
                s.add(info("After hiding, you can ONLY open this page by link:\nhttps://t.me/kurosettings/a1b2c3d4"));
                s.add(h("Account"));
                s.add(person("Aye Aye", "+95 9•• ••• •••"));
                s.add(info("Set different passcodes for each account, and switch between them by entering the corresponding passcode."));
                s.add(h("Panic code"));
                s.add(row("Set panic code").chevron());
                s.add(info("Use the panic code to log out accounts if something goes wrong."));
                s.add(gap());
                break;
            case "kuroSettings.other":
                s.add(h("Experimental"));
                s.add(row("Download speed boost").value("Off").chevron());
                s.add(tog("Local custom emoji").on(false));
                s.add(tog("Preserve text formatting in translation").on(true));
                s.add(tog("Auto inline bot").sub("Automatically querying inline bot based on message text.").on(false));
                s.add(tog("Force font weight fallback").on(false));
                s.add(tog("Map drifting fix for Mainland China").on(false));
                s.add(tog("Toast all RPC errors").sub("FILE_REFERENCE_EXPIRED").on(false));
                s.add(gap());
                s.add(row("Check for update").sub("checkUpdate"));
                s.add(gap());
                s.add(h("Send anonymous data"));
                s.add(tog("Send bug report").sub("This will help us find problems faster.").on(true));
                s.add(row("Delete data").sub("Permanently block outgoing data from this instance and delete collected data."));
                s.add(row("Copy Report ID").sub("Attach Report ID when reporting crash issues."));
                s.add(info("Sentry"));
                s.add(row("Delete Telegram account").chevron());
                s.add(gap());
                break;
            case "numberFinder":
                s.add(info("Find a contact by their phone number, with their country code.").plainCentered());
                s.add(new Item(Kind.FIELD, "Country").value("Choose a country").chevron());
                s.add(new Item(Kind.FIELD, "Phone Number").value("Phone number").sub("+"));
                s.add(new Item(Kind.BUTTON, "Search"));
                // what the real screen shows after a search that found a contact
                s.add(new Item(Kind.RESULT_CARD, "Alex Morgan").sub("@alexmorgan"));
                break;
            case "specialContacts":
                s.add(tog("Enable Special Contacts").on(true));
                s.add(info("This feature helps by notifying you when your selected contacts do some specific actions. Like reading messages, changing profile details or going online."));
                s.add(tog("Enable for Background").on(true));
                s.add(info("Use Special Contacts while app is closed.\nKeep in mind that this might increase your phone battery usage."));
                s.add(link("Add New Contact"));
                s.add(person("Alex Morgan", "No new action").menu());
                s.add(person("Sam Rivera", "No new action").menu());
                s.add(person("Jamie Lee", "No new action").menu());
                s.add(person("Taylor Quinn", "No new action").menu());
                s.add(person("Robin Hale", "No new action").menu());
                s.add(person("Casey Ford", "No new action").menu());
                break;
            case "onlineContacts":
                s.add(person("Alex Morgan", "online"));
                s.add(person("Jamie Lee", "online"));
                s.add(person("Robin Hale", "online"));
                s.add(person("Casey Ford", "online"));
                break;
            case "contactChanges":
                s.add(person("Alex Morgan", "changed his/her Profile Photo.").value("11:49"));
                s.add(person("Sam Rivera", "changed his/her Profile Photo.").value("11:49"));
                s.add(person("Jamie Lee", "changed his/her Profile Photo.").value("Sat"));
                s.add(person("Taylor Quinn", "changed his/her name from \"Tay\" to \"Taylor Quinn\".").value("Fri"));
                s.add(person("Robin Hale", "changed his/her Profile Photo.").value("Fri"));
                s.add(person("Casey Ford", "changed his/her Profile Photo.").value("Thu"));
                s.add(person("Alex Morgan", "changed his/her Profile Photo.").value("Thu"));
                s.add(person("Sam Rivera", "changed his/her name from \"Sam\" to \"Sam Rivera\".").value("Wed"));
                break;
            case "rows.profile":
                s.add(h("Your name"));
                s.add(new Item(Kind.TEXT_ROW, "Alex"));
                s.add(new Item(Kind.TEXT_ROW, "Morgan"));
                s.add(gap());
                s.add(new Item(Kind.TEXT_ROW, "Everything is Temporary").value("47").hide("bio"));
                s.add(info("Choose who can see your bio in Settings."));
                s.add(h("Your Info"));
                s.add(row("+00 000 000 000").sub("Tap to change phone number").icon("ui_phone").tile(GREEN).hide("phone"));
                s.add(row("@username").sub("Username").icon("ui_at").tile(ORANGE).hide("username"));
                s.add(row("Jan 1, 2000").sub("Birthday").icon("ui_cake").tile(BLUE).hide("birthday"));
                s.add(info("Choose who can see your birthday in Settings."));
                s.add(row("Personal channel").value("Add").icon("ui_megaphone").tile(ORANGE));
                s.add(row("Chat Automation").icon("ui_ai").tile(PURPLE).badge());
                s.add(info("Add a bot to answer messages on your behalf."));
                s.add(link("Add Account").icon("ui_userplus"));
                s.add(link("Log Out").icon("ui_logout").error());
                break;
            case "chatSettings":
                s.add(h("Message text size"));
                s.add(new Item(Kind.SLIDER, "").value("16").on(false).sub("0.25"));
                s.add(new Item(Kind.BUBBLES, ""));
                s.add(link("Change Chat Background").icon("ui_wallpaper"));
                s.add(row("Change Name Color").icon("ui_namecolor").value("Alex").chevron().accentTitle());
                s.add(gap());
                s.add(h("Color theme"));
                s.add(new Item(Kind.SWATCHES, ""));
                s.add(gap());
                s.add(h("Message corners"));
                s.add(new Item(Kind.SLIDER, "").value("17").sub("1"));
                s.add(gap());
                s.add(h("Chat list view"));
                s.add(new Item(Kind.LIST_TILES, ""));
                s.add(gap());
                s.add(h("App Icon"));
                s.add(new Item(Kind.APP_ICONS, ""));
                s.add(gap());
                s.add(h("Chat list swipe gesture"));
                s.add(row("Swipe to left").value("Archive").chevron());
                s.add(info("Set up which action you want to perform each time you swipe to left in the chat list."));
                s.add(row("Auto-Night Mode").icon("ui_night").value("Off").chevron());
                s.add(row("In-App Browser").chevron());
                s.add(row("Power Usage").value("Off").chevron());
                s.add(row("Stickers").chevron());
                break;
            case "rows.privacy":
                s.add(h("Security"));
                s.add(row("Two-Step Verification").icon("settings_privacy").value("On"));
                s.add(row("Auto-Delete Messages").icon("ui_timer").value("Off"));
                s.add(row("Passcode Lock").icon("ui_lock").value("Off"));
                s.add(row("Passkeys").icon("ui_key").value("Off"));
                s.add(row("Login Email").icon("ui_mail").value("a•••@example.com"));
                s.add(row("Blocked Users").icon("ui_hand").value("12"));
                s.add(row("Devices").icon("settings_devices").value("3"));
                s.add(info("Review the list of devices where you are logged in to your Telegram account."));
                s.add(h("Privacy"));
                s.add(row("Phone Number").value("Nobody").hide("phoneNumber"));
                s.add(row("Last Seen & Online").value("Nobody").hide("lastSeen"));
                s.add(row("Profile Photos").value("Everybody").hide("profilePhoto"));
                s.add(row("Forwarded Messages").value("Nobody").hide("forwards"));
                s.add(row("Calls").value("Everybody").hide("calls"));
                s.add(row("Voice Messages").value("Everybody").star().hide("voices"));
                s.add(row("Messages").value("Everybody").star().hide("noncontacts"));
                s.add(row("Birthday").value("Everybody").hide("birthday"));
                s.add(row("Gifts").value("Everybody").hide("gifts"));
                s.add(row("Bio").value("Nobody").hide("bio"));
                s.add(row("Saved Music").value("Everybody").hide("music"));
                s.add(row("Invites").value("Everybody").hide("groups"));
                break;
            case "rows.notifications":
                s.add(h("Notifications for chats"));
                s.add(tog("Private Chats").sub("On, 3 exceptions").icon("ui_user").on(true).split());
                s.add(tog("Groups").sub("Off, 4 exceptions").icon("ui_people").split());
                s.add(tog("Channels").sub("Off, 9 exceptions").icon("ui_megaphone").split());
                s.add(tog("Stories").sub("Off, 2 automatic exceptions").icon("ui_stories").split());
                s.add(tog("Reactions").sub("Messages, Stories").icon("ui_heart").on(true).split().hide("reactions"));
                s.add(gap());
                s.add(h("Calls"));
                s.add(row("Vibrate").value("Default").hide("callsVibrate"));
                s.add(row("Ringtone").value("Default").hide("callsRingtone"));
                s.add(gap());
                s.add(h("Badge Counter"));
                s.add(tog("Show Badge Icon").on(true));
                s.add(tog("Include Muted Chats"));
                s.add(tog("Count Unread Messages").on(true));
                s.add(gap());
                s.add(h("In-app notifications"));
                s.add(tog("In-App Sounds").on(true).hide("inappSound"));
                s.add(tog("In-App Vibrate").on(true).hide("inappVibrate"));
                s.add(tog("In-App Preview").on(true).hide("inappPreview"));
                s.add(tog("In-Chat Sounds").on(true).hide("inchatSound"));
                s.add(tog("In-App Pop on Screen").sub("Show pop-up notifications while in app.").on(true).hide("inappPriority"));
                s.add(gap());
                s.add(h("Events"));
                s.add(tog("Contact joined Telegram").on(true));
                s.add(tog("Pinned Messages").on(true));
                s.add(gap());
                s.add(h("Other"));
                s.add(tog("Keep-Alive Service").sub("Relaunch app when shut down. Enable for reliable notifications.").on(true));
                s.add(tog("Background Connection").sub("Keep a low impact background connection to Telegram for reliable notifications.").on(true));
                s.add(row("Repeat Notifications").value("Never"));
                s.add(gap());
                s.add(link("Reset All Notifications").error());
                s.add(info("Undo all custom notification settings for all your contacts, groups and channels."));
                break;
            case "rows.dataStorage":
                s.add(h("Disk and network usage"));
                s.add(row("Storage Usage").value("233.0 MB").icon("ui_storage").tile(BLUE).hide("storageUsage"));
                s.add(row("Data Usage").value("315.8 MB").icon("ui_bars").tile(GREEN).hide("dataUsage"));
                s.add(gap());
                s.add(h("Automatic media download"));
                s.add(tog("When using mobile data").sub("Disabled").split());
                s.add(tog("When connected to Wi-Fi").sub("Disabled").split());
                s.add(tog("When roaming").sub("Photos").on(true).split());
                s.add(link("Reset Auto-Download Settings").error());
                s.add(gap());
                s.add(h("Save to Gallery"));
                s.add(tog("Private Chats").sub("Off").split());
                s.add(tog("Groups").sub("Off").split());
                s.add(tog("Channels").sub("Off").split());
                s.add(gap());
                s.add(h("Streaming"));
                s.add(tog("Stream Videos and Audio Files").on(true));
                s.add(info("When possible, Telegram will start playing videos and music right away, without waiting for the files to fully download."));
                s.add(h("Calls"));
                s.add(row("Use Less Data for Calls").value("Only while roaming"));
                s.add(gap());
                s.add(h("Proxy"));
                s.add(row("Proxy Settings").value("Disabled"));
                s.add(link("Delete All Cloud Drafts").error());
                break;
            case "folders":
                s.add(new Item(Kind.HERO, "folder").sub("Create folders for different groups of chats and quickly switch between them."));
                s.add(h("Folders"));
                s.add(new Item(Kind.TEXT_ROW, "All Chats").handle());
                s.add(new Item(Kind.TEXT_ROW, "Personal").handle().menu());
                s.add(new Item(Kind.TEXT_ROW, "Channels").handle().menu());
                s.add(new Item(Kind.TEXT_ROW, "Groups").handle().menu());
                s.add(new Item(Kind.TEXT_ROW, "Bots").handle().menu());
                s.add(new Item(Kind.TEXT_ROW, "Work").handle().menu());
                s.add(new Item(Kind.TEXT_ROW, "Movies").handle().menu());
                s.add(link("Create New Folder").icon("ui_plus"));
                s.add(gap());
                s.add(tog("Show Folder Tags").sub("").lock());
                s.add(info("Subscribe to Telegram Premium to display folder names for each chat in the chat list."));
                break;
            case "devices":
                s.add(new Item(Kind.HERO, "laptop").sub("Link Telegram Desktop or Telegram Web by scanning the QR."));
                s.add(new Item(Kind.CARD_BUTTON, "Link Desktop Device").icon("ui_qr"));
                s.add(gap());
                s.add(h("Current session"));
                s.add(new Item(Kind.DEVICE, "Phone Model X").sub("Kurogram 13.2.2").value("City, Country • online"));
                s.add(link("Terminate All Other Sessions").icon("ui_hand").error());
                s.add(info("Logs out all devices except for this one."));
                s.add(h("Active sessions"));
                s.add(new Item(Kind.DEVICE, "Phone Model X").sub("Telegram Android 13.2.2").value("City, Country • 16:07"));
                s.add(new Item(Kind.DEVICE, "Phone Model X").sub("Telegram Android X 0.29.1").value("City, Country • 15:40"));
                s.add(new Item(Kind.DEVICE, "Phone Model X").sub("Kurogram 13.2.2").value("City, Country • Thu"));
                s.add(new Item(Kind.DEVICE, "Phone Model X").sub("Kurogram 13.2.2").value("City, Country • Nov 14"));
                s.add(info("The official Telegram app is available for Android, iPhone, iPad, Windows, macOS and Linux."));
                s.add(h("Automatically terminate old sessions"));
                s.add(row("if inactive for").value("1 year"));
                break;
            case "powerSaving":
                s.add(h("Low power mode").chip("OFF"));
                s.add(new Item(Kind.MODE_SLIDER, "When below 10%"));
                s.add(info("Automatically reduce power usage and animations when your battery is below 10%."));
                s.add(h("Power saving options"));
                s.add(tog("Animated Stickers").icon("ui_sticker").value("0/2").chevron().split());
                s.add(tog("Animated Emoji").icon("ui_smile").value("0/3").chevron().split());
                s.add(tog("Effects in Chats").icon("ui_chatdots").value("1/5").chevron().on(true).split());
                s.add(tog("Animations in Calls").icon("ui_calls").split());
                s.add(tog("Autoplay Videos").icon("ui_video"));
                s.add(tog("Autoplay GIFs").icon("ui_gif").on(true));
                s.add(tog("Particles").icon("ui_star").on(true));
                s.add(gap());
                s.add(tog("Enable Smooth Transitions").on(true));
                s.add(info("You can disable animated transitions between different sections of the app."));
                break;
            case "language":
                s.add(h("Translate Messages"));
                s.add(row("Kurogram Settings"));
                s.add(gap());
                s.add(h("Language"));
                s.add(new Item(Kind.RADIO, "English").sub("English").on(true));
                s.add(new Item(Kind.RADIO, "日本語").sub("Japanese"));
                s.add(new Item(Kind.RADIO, "العربية").sub("Arabic"));
                s.add(new Item(Kind.RADIO, "Беларуская").sub("Belarusian"));
                s.add(new Item(Kind.RADIO, "Català").sub("Catalan"));
                s.add(new Item(Kind.RADIO, "简体中文").sub("Chinese (Simplified)"));
                s.add(new Item(Kind.RADIO, "Hrvatski").sub("Croatian"));
                s.add(new Item(Kind.RADIO, "Čeština").sub("Czech"));
                s.add(new Item(Kind.RADIO, "Nederlands").sub("Dutch"));
                s.add(new Item(Kind.RADIO, "Suomi").sub("Finnish"));
                s.add(new Item(Kind.RADIO, "Français").sub("French"));
                s.add(new Item(Kind.RADIO, "Deutsch").sub("German"));
                break;
            default:
                return null;
        }
        return s;
    }
}
