package tw.kurocore.kurogram.layout;

import android.os.Bundle;

import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.CallLogActivity;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.DataSettingsActivity;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.FiltersSetupActivity;
import org.telegram.ui.LanguageSelectActivity;
import org.telegram.ui.LiteModeSettingsActivity;
import org.telegram.ui.NotificationsSettingsActivity;
import org.telegram.ui.PrivacySettingsActivity;
import org.telegram.ui.SessionsActivity;
import org.telegram.ui.ThemeActivity;

import tw.kurocore.kurogram.settings.ContactChangesActivity;
import tw.kurocore.kurogram.settings.KuroSettingsActivity;
import tw.kurocore.kurogram.settings.KuroThemeActivity;
import tw.kurocore.kurogram.settings.NumberFinderActivity;
import tw.kurocore.kurogram.settings.OnlineContactsActivity;
import tw.kurocore.kurogram.settings.SpecialContactsActivity;

/**
 * The screens a custom bottom tab can open on top of the main tabs (every target except the four that are pages of
 * the main tabs: chats, contacts, settings, profile). The ids are the ones of CustomTabs.TARGETS.
 */
public final class TabTargets {

    private TabTargets() {
    }

    /** The page a target occupies in the main tabs (0 chats, 1 contacts, 2 settings, 3 profile), or -1 when it opens on top. */
    public static int page(String target) {
        switch (target) {
            case "chats": return 0;
            case "contacts": return 1;
            case "settings": return 2;
            case "profile": return 3;
            default: return -1;
        }
    }

    /** A fresh screen for a target that opens on top of the tabs; null for the page targets and unknown ids. */
    public static BaseFragment create(String target, int account) {
        Bundle b = new Bundle();
        switch (target) {
            case "calls":
                b.putBoolean("needFinishFragment", false);
                return new CallLogActivity(b);
            case "unread":
                return new UnreadChatsActivity(b);
            case "saved":
                b.putLong("user_id", UserConfig.getInstance(account).getClientUserId());
                return new ChatActivity(b);
            case "archive":
                b.putInt("folderId", 1);
                return new DialogsActivity(b);
            case "kuroTheme":
                return new KuroThemeActivity();
            case "kuroSettings":
                return new KuroSettingsActivity();
            case "numberFinder":
                return new NumberFinderActivity();
            case "specialContacts":
                return new SpecialContactsActivity();
            case "onlineContacts":
                return new OnlineContactsActivity(b);
            case "contactChanges":
                return new ContactChangesActivity();
            case "chatSettings":
                return new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC);
            case "privacy":
                return new PrivacySettingsActivity();
            case "notifications":
                return new NotificationsSettingsActivity();
            case "data":
                return new DataSettingsActivity();
            case "folders":
                return new FiltersSetupActivity();
            case "devices":
                return new SessionsActivity(0);
            case "power":
                return new LiteModeSettingsActivity();
            case "language":
                return new LanguageSelectActivity();
            default:
                return null;
        }
    }
}
